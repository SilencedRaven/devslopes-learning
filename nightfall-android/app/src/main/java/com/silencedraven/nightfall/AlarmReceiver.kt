package com.silencedraven.nightfall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ScheduleEngine.ACTION_ALARM -> {
                val id = intent.getIntExtra(ScheduleEngine.EXTRA_ID, -1)
                val alarm = NightfallPrefs(context).alarms().firstOrNull { it.id == id && it.enabled }
                if (alarm != null) {
                    ScheduleEngine.scheduleAlarm(context, alarm)
                    val ring = Intent(context, AlarmSoundService::class.java).putExtra(ScheduleEngine.EXTRA_ID, id)
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(ring)
                    else context.startService(ring)
                }
            }
            ScheduleEngine.ACTION_BOUNDARY -> {
                ScheduleEngine.scheduleBoundaries(context)
                NightfallAccessibilityService.refresh()
            }
        }
    }
}
