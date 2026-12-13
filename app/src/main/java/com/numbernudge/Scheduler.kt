package com.numbernudge

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object Scheduler {

    /** Schedules (or cancels, if disabled) the next question alarm. */
    fun scheduleNext(ctx: Context, from: Long = System.currentTimeMillis()) {
        val p = Prefs(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(ctx)
        if (!p.enabled) {
            am.cancel(pi)
            p.nextAt = 0L
            return
        }
        val t = nextTime(p.startHour, p.endHour, p.intervalMin, from)
        // Inexact-but-Doze-friendly alarm: no special "exact alarm" permission needed.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        p.nextAt = t
    }

    fun isActiveNow(p: Prefs): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return Window.contains(hour, p.startHour, p.endHour)
    }

    fun nextTime(startHour: Int, endHour: Int, intervalMin: Int, from: Long): Long {
        val candidate = from + intervalMin * 60_000L
        val c = Calendar.getInstance().apply { timeInMillis = candidate }
        if (Window.contains(c.get(Calendar.HOUR_OF_DAY), startHour, endHour)) return candidate

        // Outside active hours: jump to the next start of the window.
        val s = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (s.timeInMillis <= from) s.add(Calendar.DAY_OF_YEAR, 1)
        return s.timeInMillis
    }

    private fun alarmIntent(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
