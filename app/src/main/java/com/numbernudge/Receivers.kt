package com.numbernudge

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Fires on schedule: posts a question, then books the next one. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val p = Prefs(ctx)
        // Alarms can be delayed by battery saving; don't ping outside active hours.
        if (p.enabled && Scheduler.isActiveNow(p)) {
            Notifier.postQuestion(ctx, QuestionGenerator.generate(p.questionConfig()))
        }
        Scheduler.scheduleNext(ctx)
    }
}

/** Alarms are wiped on reboot/update; put the schedule back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> Scheduler.scheduleNext(ctx)
        }
    }
}

/** Handles the inline reply (and the "Show answer" button). */
class AnswerReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val text = intent.getStringExtra(Notifier.EXTRA_TEXT) ?: return
        val answer = intent.getLongExtra(Notifier.EXTRA_ANSWER, 0L)
        val p = Prefs(ctx)
        val q = Question(text, answer)

        if (intent.action == Notifier.ACTION_REVEAL) {
            p.skipped += 1
            p.streak = 0
            p.addHistory("⏭  ${stamp()}  $text = ${fmt(answer)}  (revealed)")
            Notifier.postResult(ctx, "Answer: ${fmt(answer)}", "$text  =  ${fmt(answer)}")
            return
        }

        val raw = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(Notifier.KEY_REPLY)?.toString()
        val given = Grader.parse(raw)
        if (given == null) {
            Notifier.postQuestion(ctx, q, note = "“${raw.orEmpty().take(20)}” isn't a number. Try again")
            return
        }

        val verdict = Grader.grade(given, answer, p.tolerancePct)
        val off = Grader.percentOff(given, answer)
        val diff = given - answer
        val diffStr = (if (diff > 0) "+" else "−") + fmt(kotlin.math.abs(diff))

        p.answered += 1
        if (verdict != Verdict.WRONG) {
            p.correct += 1
            p.streak += 1
            if (p.streak > p.bestStreak) p.bestStreak = p.streak
        } else {
            p.streak = 0
        }
        if (verdict == Verdict.EXACT) p.exact += 1

        val title: String
        val body: String
        when (verdict) {
            Verdict.EXACT -> {
                title = "✅ Exactly right!"
                body = "$text  =  ${fmt(answer)}\nStreak: ${p.streak}"
            }
            Verdict.CLOSE -> {
                title = "✅ Close enough (off by ${pct(off)})"
                body = "$text  =  ${fmt(answer)}\nYou said ${fmt(given)} ($diffStr). Streak: ${p.streak}"
            }
            Verdict.WRONG -> {
                title = "❌ Not quite (off by ${pct(off)})"
                body = "$text  =  ${fmt(answer)}\nYou said ${fmt(given)} ($diffStr)."
            }
        }

        val mark = when (verdict) { Verdict.EXACT -> "🎯"; Verdict.CLOSE -> "✅"; Verdict.WRONG -> "❌" }
        p.addHistory("$mark  ${stamp()}  $text = ${fmt(answer)}  (you: ${fmt(given)})")
        Notifier.postResult(ctx, title, body)
    }

    private fun pct(x: Double) = when {
        x < 0.05 -> "less than 0.1%"   // a near miss would otherwise read "off by 0.0%"
        x < 10 -> "%.1f%%".format(x)
        else -> "%.0f%%".format(x)
    }

    private fun stamp() = SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date())
}
