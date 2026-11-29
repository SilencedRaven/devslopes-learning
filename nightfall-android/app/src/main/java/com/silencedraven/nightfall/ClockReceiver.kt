package com.silencedraven.nightfall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ScheduleEngine.rescheduleAll(context)
    }
}
