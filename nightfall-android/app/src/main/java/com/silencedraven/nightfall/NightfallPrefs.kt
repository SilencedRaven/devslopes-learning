package com.silencedraven.nightfall

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class AlarmEntry(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val mode: String = "Mixed",
    val difficulty: Int = 2,
    val rounds: Int = 3,
    val daysMask: Int = 127
)

class NightfallPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("nightfall", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()
    var lockHour: Int
        get() = prefs.getInt("lockHour", 21)
        set(value) = prefs.edit().putInt("lockHour", value).apply()
    var lockMinute: Int
        get() = prefs.getInt("lockMinute", 0)
        set(value) = prefs.edit().putInt("lockMinute", value).apply()
    var unlockHour: Int
        get() = prefs.getInt("unlockHour", 5)
        set(value) = prefs.edit().putInt("unlockHour", value).apply()
    var unlockMinute: Int
        get() = prefs.getInt("unlockMinute", 0)
        set(value) = prefs.edit().putInt("unlockMinute", value).apply()

    fun alarms(): MutableList<AlarmEntry> = try {
        val input = JSONArray(prefs.getString("alarms", "[]"))
        (0 until input.length()).map { i ->
            val a = input.getJSONObject(i)
            AlarmEntry(
                a.getInt("id"), a.getInt("hour"), a.getInt("minute"),
                a.optBoolean("enabled", true), a.optString("mode", "Mixed"),
                a.optInt("difficulty", 2), a.optInt("rounds", 3),
                a.optInt("daysMask", 127)
            )
        }.toMutableList()
    } catch (_: Exception) { mutableListOf() }

    fun saveAlarms(alarms: List<AlarmEntry>) {
        val json = JSONArray()
        alarms.forEach {
            json.put(JSONObject().apply {
                put("id", it.id); put("hour", it.hour); put("minute", it.minute)
                put("enabled", it.enabled); put("mode", it.mode)
                put("difficulty", it.difficulty); put("rounds", it.rounds)
                put("daysMask", it.daysMask)
            })
        }
        prefs.edit().putString("alarms", json.toString()).apply()
    }

    fun nextAlarmId(): Int {
        val id = prefs.getInt("nextId", 1)
        prefs.edit().putInt("nextId", id + 1).apply()
        return id
    }
}
