package com.silencedraven.nightfall

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.app.Activity
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var preferences: NightfallPrefs
    private lateinit var content: LinearLayout
    private val white = Color.rgb(235, 235, 235)
    private val grey = Color.rgb(154, 154, 154)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = NightfallPrefs(this)
        ScheduleEngine.rescheduleAll(this)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized) render()
    }

    private fun label(text: String, size: Float = 16f, muted: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(if (muted) grey else white)
            setPadding(4, 12, 4, 12)
        }

    private fun button(text: String, action: () -> Unit): Button = Button(this).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun section(text: String) {
        val view = label(text, 22f)
        view.setPadding(4, 34, 4, 8)
        content.addView(view)
    }

    private fun row(vararg views: View): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 8)
        }
        views.forEach { child ->
            r.addView(child, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        content.addView(r)
        return r
    }

    private fun time(h: Int, m: Int): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(
            Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
            }.time
        )

    private fun selectTime(hour: Int, minute: Int, result: (Int, Int) -> Unit) {
        TimePickerDialog(this, { _, h, m -> result(h, m) }, hour, minute, false).show()
    }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.BLACK) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 64)
        }
        scroll.addView(content)
        setContentView(scroll)
        content.addView(label("NIGHTFALL", 34f))
        content.addView(label("Local time · private · offline", 13f, true))

        section("Nighttime lockdown")
        val lockSwitch = Switch(this).apply {
            text = if (preferences.enabled) "Enabled" else "Disabled"
            setTextColor(white)
            isChecked = preferences.enabled
            setOnCheckedChangeListener { _, checked ->
                preferences.enabled = checked
                ScheduleEngine.rescheduleAll(this@MainActivity)
                render()
            }
        }
        content.addView(lockSwitch)
        row(
            button("Lock: ${time(preferences.lockHour, preferences.lockMinute)}") {
                selectTime(preferences.lockHour, preferences.lockMinute) { h, m ->
                    preferences.lockHour = h
                    preferences.lockMinute = m
                    ScheduleEngine.rescheduleAll(this)
                    render()
                }
            },
            button("Unlock: ${time(preferences.unlockHour, preferences.unlockMinute)}") {
                selectTime(preferences.unlockHour, preferences.unlockMinute) { h, m ->
                    preferences.unlockHour = h
                    preferences.unlockMinute = m
                    ScheduleEngine.rescheduleAll(this)
                    render()
                }
            }
        )
        content.addView(label(
            if (ScheduleEngine.lockedNow(preferences)) "Lockdown active" else "Outside lockdown hours",
            14f, true
        ))
        content.addView(label(
            "During lockdown, Accessibility displays a black clock over ordinary apps. " +
            "This is not Android device-owner/kiosk control.", 13f, true
        ))

        section("Cognitive alarms")
        val alarms = preferences.alarms()
        if (alarms.isEmpty()) content.addView(label("No alarms. Add your first one.", 14f, true))
        alarms.forEach { a ->
            val sw = Switch(this).apply {
                text = "${time(a.hour, a.minute)}  ·  ${a.mode}  ·  ${a.rounds} answer(s)"
                textSize = 14f
                setTextColor(white)
                isChecked = a.enabled
                setOnCheckedChangeListener { _, value ->
                    updateAlarm(a.copy(enabled = value))
                }
            }
            content.addView(sw)
            content.addView(button("Edit ${time(a.hour, a.minute)}") { editAlarm(a) })
        }
        content.addView(button("+ Add alarm") {
            selectTime(5, 0) { h, m ->
                val a = AlarmEntry(preferences.nextAlarmId(), h, m)
                updateAlarm(a)
                editAlarm(a)
            }
        })
        content.addView(button("Test alarm now") {
            NightfallAccessibilityService.setAlarmActive(true)
            startForegroundService(Intent(this, AlarmSoundService::class.java).putExtra(ScheduleEngine.EXTRA_ID, -1))
            startActivity(Intent(this, RingActivity::class.java).putExtra(ScheduleEngine.EXTRA_ID, -1))
        })

        section("Permissions & readiness")
        val am = getSystemService(AlarmManager::class.java)
        val nm = getSystemService(NotificationManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        val notifications = Build.VERSION.SDK_INT < 33 || nm.areNotificationsEnabled()
        val fullscreen = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent()
        val access = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("${packageName}/.NightfallAccessibilityService", ignoreCase = true) == true ||
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains("${packageName}/com.silencedraven.nightfall.NightfallAccessibilityService", ignoreCase = true) == true
        content.addView(button("${if (exact) "✓" else "○"} Exact alarms") {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:$packageName")))
            }
        })
        content.addView(button("${if (notifications) "✓" else "○"} Notifications") {
            if (Build.VERSION.SDK_INT >= 33)
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 301)
        })
        content.addView(button("${if (fullscreen) "✓" else "○"} Full-screen alarms") {
            if (Build.VERSION.SDK_INT >= 34)
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:$packageName")))
        })
        content.addView(button("${if (access) "✓" else "○"} Nightfall lock overlay (Accessibility)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        val power = getSystemService(PowerManager::class.java)
        content.addView(button("${if (power.isIgnoringBatteryOptimizations(packageName)) "✓" else "○"} Battery settings") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        })
        content.addView(label(
            "Nightfall cannot automatically grant itself permissions. Complete Android's " +
            "system prompts, then test alarms and the overlay before relying on the app.", 13f, true
        ))
    }

    private fun updateAlarm(alarm: AlarmEntry) {
        val list = preferences.alarms()
        val idx = list.indexOfFirst { it.id == alarm.id }
        if (idx >= 0) list[idx] = alarm else list.add(alarm)
        preferences.saveAlarms(list)
        ScheduleEngine.scheduleAlarm(this, alarm)
        render()
    }

    private fun editAlarm(a: AlarmEntry) {
        AlertDialog.Builder(this).setTitle("Edit alarm ${time(a.hour, a.minute)}")
            .setItems(arrayOf("Time", "Challenge type", "Difficulty", "Correct answers", "Repeat days", "Delete")) { _, index ->
                when (index) {
                    0 -> selectTime(a.hour, a.minute) { h, m -> updateAlarm(a.copy(hour = h, minute = m)) }
                    1 -> {
                        val choices = arrayOf("Mixed", "Math", "Pattern", "Memory", "Logic")
                        AlertDialog.Builder(this).setTitle("Challenge type")
                            .setSingleChoiceItems(choices, choices.indexOf(a.mode)) { d, selected ->
                                d.dismiss(); updateAlarm(a.copy(mode = choices[selected]))
                            }.show()
                    }
                    2 -> AlertDialog.Builder(this).setTitle("Difficulty")
                        .setSingleChoiceItems(arrayOf("Easy", "Medium", "Hard"), a.difficulty - 1) { d, i ->
                            d.dismiss(); updateAlarm(a.copy(difficulty = i + 1))
                        }.show()
                    3 -> AlertDialog.Builder(this).setTitle("Consecutive correct answers")
                        .setSingleChoiceItems(arrayOf("1", "2", "3", "4", "5"), a.rounds - 1) { d, i ->
                            d.dismiss(); updateAlarm(a.copy(rounds = i + 1))
                        }.show()
                    4 -> {
                        val chosen = BooleanArray(7) { a.daysMask and (1 shl it) != 0 }
                        AlertDialog.Builder(this).setTitle("Repeat days (Mon–Sun)")
                            .setMultiChoiceItems(arrayOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), chosen) {
                                _, day, checked -> chosen[day] = checked
                            }.setPositiveButton("Save") { _, _ ->
                                val mask = chosen.indices.fold(0) { acc, i -> if (chosen[i]) acc or (1 shl i) else acc }
                                updateAlarm(a.copy(daysMask = mask))
                            }.setNegativeButton("Cancel", null).show()
                    }
                    5 -> AlertDialog.Builder(this).setTitle("Delete this alarm?")
                        .setPositiveButton("Delete") { _, _ ->
                            ScheduleEngine.cancelAlarm(this, a.id)
                            preferences.saveAlarms(preferences.alarms().filter { it.id != a.id })
                            render()
                        }.setNegativeButton("Cancel", null).show()
                }
            }.show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }
}
