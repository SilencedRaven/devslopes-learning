package com.silencedraven.nightfall

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object ScheduleEngine {
    const val ACTION_ALARM = "com.silencedraven.nightfall.ALARM"
    const val ACTION_BOUNDARY = "com.silencedraven.nightfall.BOUNDARY"
    const val EXTRA_ID = "alarm_id"

    private fun alarmManager(c: Context) = c.getSystemService(AlarmManager::class.java)

    fun lockedNow(p: NightfallPrefs): Boolean {
        if (!p.enabled) return false
        val start = p.lockHour * 60 + p.lockMinute
        val end = p.unlockHour * 60 + p.unlockMinute
        if (start == end) return false
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return if (start < end) minute >= start && minute < end
               else minute >= start || minute < end
    }

    private fun nextOccurrence(hour: Int, minute: Int, daysMask: Int = 127): Long? {
        if (daysMask == 0) return null
        val now = System.currentTimeMillis()
        for (offset in 0..7) {
            val date = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayIndex = (date.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday=0
            if (date.timeInMillis > now && daysMask and (1 shl dayIndex) != 0) {
                return date.timeInMillis
            }
        }
        return null
    }

    private fun pending(c: Context, request: Int, action: String, id: Int = -1): PendingIntent {
        val intent = Intent(c, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ID, id)
        }
        return PendingIntent.getBroadcast(
            c, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancelAlarm(c: Context, id: Int) =
        alarmManager(c).cancel(pending(c, 10000 + id, ACTION_ALARM, id))

    fun scheduleAlarm(c: Context, a: AlarmEntry) {
        cancelAlarm(c, a.id)
        if (!a.enabled) return
        val at = nextOccurrence(a.hour, a.minute, a.daysMask) ?: return
        val am = alarmManager(c)
        val pi = pending(c, 10000 + a.id, ACTION_ALARM, a.id)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            val openApp = PendingIntent.getActivity(
                c, 5000 + a.id, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openApp), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun scheduleBoundaries(c: Context) {
        val am = alarmManager(c)
        val p = NightfallPrefs(c)
        for ((request, hour, minute) in listOf(
            Triple(1, p.lockHour, p.lockMinute),
            Triple(2, p.unlockHour, p.unlockMinute)
        )) {
            val pi = pending(c, request, ACTION_BOUNDARY)
            am.cancel(pi)
            if (!p.enabled || (p.lockHour == p.unlockHour && p.lockMinute == p.unlockMinute)) continue
            val at = nextOccurrence(hour, minute) ?: continue
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun rescheduleAll(c: Context) {
        val p = NightfallPrefs(c)
        p.alarms().forEach { scheduleAlarm(c, it) }
        scheduleBoundaries(c)
        NightfallAccessibilityService.refresh()
    }
}
