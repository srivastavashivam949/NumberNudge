package com.numbernudge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build

object Notifier {
    const val CHANNEL_ID = "questions"
    const val NOTIF_ID = 1001
    const val KEY_REPLY = "answer"
    const val EXTRA_TEXT = "q_text"
    const val EXTRA_ANSWER = "q_answer"
    const val ACTION_ANSWER = "com.numbernudge.ANSWER"
    const val ACTION_REVEAL = "com.numbernudge.REVEAL"

    private const val RESULT_TIMEOUT_MS = 30 * 60_000L

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Math questions", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Scheduled mental-math questions you can answer from the notification"
                }
            )
        }
    }

    /**
     * Shows a question with an inline "Answer" reply box.
     * [note] is used when re-showing the same question (e.g. the reply wasn't a number).
     */
    fun postQuestion(ctx: Context, q: Question, note: String? = null) {
        ensureChannel(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)

        val replyPi = PendingIntent.getBroadcast(
            ctx, 1,
            Intent(ctx, AnswerReceiver::class.java)
                .setAction(ACTION_ANSWER)
                .putExtra(EXTRA_TEXT, q.text)
                .putExtra(EXTRA_ANSWER, q.answer),
            // RemoteInput needs a mutable PendingIntent so the system can attach the typed reply.
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
        )
        val replyAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_notif), "Answer", replyPi,
        )
            .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Type your answer").build())
            .setAllowGeneratedReplies(false)
            .build()

        val revealPi = PendingIntent.getBroadcast(
            ctx, 2,
            Intent(ctx, AnswerReceiver::class.java)
                .setAction(ACTION_REVEAL)
                .putExtra(EXTRA_TEXT, q.text)
                .putExtra(EXTRA_ANSWER, q.answer),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val revealAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_notif), "Show answer", revealPi,
        ).build()

        val body = "${q.text}  =  ?"
        val builder = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(note ?: "Quick math 🧮")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent(ctx))
            .addAction(replyAction)
            .addAction(revealAction)

        if (note == null) {
            // A brand-new question: cancel any old one first so this one alerts again.
            nm.cancel(NOTIF_ID)
        } else {
            builder.setOnlyAlertOnce(true)
        }
        nm.notify(NOTIF_ID, builder.build())
    }

    /** Replaces the question with the verdict (this also stops the reply spinner). */
    fun postResult(ctx: Context, title: String, body: String) {
        ensureChannel(ctx)
        val n = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(body.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setTimeoutAfter(RESULT_TIMEOUT_MS)
            .setContentIntent(openAppIntent(ctx))
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
    }

    private fun openAppIntent(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
