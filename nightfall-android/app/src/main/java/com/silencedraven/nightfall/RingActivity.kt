package com.silencedraven.nightfall

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import kotlin.random.Random

data class BrainChallenge(val question: String, val expected: String, val memory: Boolean = false)

object ChallengeMaker {
    private val logic = listOf(
        "Which is larger: 7 × 8 or 9 × 6?" to "7 × 8",
        "How many months have 28 days?" to "12",
        "How many sides do 3 triangles have in total?" to "9",
        "How many minutes are in 2.5 hours?" to "150",
        "If today is Tuesday, what day is two days later?" to "thursday"
    )

    fun make(mode: String, difficulty: Int): BrainChallenge {
        val kind = if (mode == "Mixed") listOf("Math", "Pattern", "Memory", "Logic").random() else mode
        return when (kind) {
            "Math" -> {
                val a = Random.nextInt(if (difficulty == 1) 3 else 12, if (difficulty == 3) 39 else 20)
                val b = Random.nextInt(if (difficulty == 1) 3 else 4, if (difficulty == 3) 19 else 12)
                val c = Random.nextInt(3, if (difficulty == 3) 60 else 20)
                if (difficulty == 1) BrainChallenge("$a + $b = ?", (a + b).toString())
                else BrainChallenge("$a × $b − $c = ?", (a * b - c).toString())
            }
            "Pattern" -> {
                val start = Random.nextInt(2, 25)
                val step = Random.nextInt(2, 6 + difficulty * 3)
                BrainChallenge("$start, ${start + step}, ${start + 2 * step}, ${start + 3 * step}, ?", (start + 4 * step).toString())
            }
            "Memory" -> {
                val count = 3 + difficulty
                val code = (1..count).joinToString("") { Random.nextInt(0, 10).toString() }
                BrainChallenge(code, code, true)
            }
            else -> {
                val (q, answer) = logic.random()
                BrainChallenge(q, answer)
            }
        }
    }
}

class RingActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var challenge = BrainChallenge("", "")
    private lateinit var prompt: TextView
    private lateinit var input: EditText
    private lateinit var countLabel: TextView
    private lateinit var feedback: TextView
    private var remaining = 1
    private var alarm: AlarmEntry = AlarmEntry(-1, 5, 0)
    private var currentSerial = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        NightfallAccessibilityService.setAlarmActive(true)

        val id = intent.getIntExtra(ScheduleEngine.EXTRA_ID, -1)
        alarm = NightfallPrefs(this).alarms().firstOrNull { it.id == id }
            ?: AlarmEntry(-1, 5, 0, mode = "Mixed", difficulty = 2, rounds = 3)
        remaining = alarm.rounds.coerceIn(1, 5)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(42, 42, 42, 42)
            setBackgroundColor(Color.BLACK)
        }
        fun label(text: String, size: Float): TextView = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 20)
            layout.addView(this)
        }
        label("WAKE UP", 18f)
        countLabel = label("", 17f)
        prompt = label("", 32f)
        input = EditText(this).apply {
            setSingleLine(true)
            textSize = 24f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            hint = "Your answer"
            gravity = Gravity.CENTER
            layout.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        feedback = label("", 14f)
        layout.addView(Button(this).apply {
            text = "Submit answer"
            isAllCaps = false
            setOnClickListener { submit() }
        })
        setContentView(layout)
        nextQuestion()
    }

    private fun nextQuestion() {
        currentSerial++
        val serial = currentSerial
        challenge = ChallengeMaker.make(alarm.mode, alarm.difficulty)
        countLabel.text = "${remaining} correct answer(s) remaining"
        feedback.text = ""
        input.setText("")
        if (challenge.memory) {
            prompt.text = "Memorize: ${challenge.question}"
            input.isEnabled = false
            handler.postDelayed({
                if (serial == currentSerial && !isFinishing) {
                    prompt.text = "Enter the number you memorized"
                    input.isEnabled = true
                }
            }, (3 + alarm.difficulty * 2) * 1000L)
        } else {
            prompt.text = challenge.question
            input.isEnabled = true
        }
    }

    private fun submit() {
        if (!input.isEnabled) return
        if (input.text.toString().trim().lowercase(Locale.ROOT) ==
            challenge.expected.lowercase(Locale.ROOT)) {
            remaining--
            if (remaining <= 0) {
                stopService(Intent(this, AlarmSoundService::class.java))
                NightfallAccessibilityService.setAlarmActive(false)
                finish()
            } else nextQuestion()
        } else {
            feedback.text = "Incorrect — try again"
            input.setText("")
        }
    }

    @Deprecated("Intentional: challenge must be completed")
    override fun onBackPressed() {
        feedback.text = "Solve the challenge to dismiss the alarm"
    }

    override fun onDestroy() {
        currentSerial++
        super.onDestroy()
    }
}
