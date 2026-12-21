package com.focusguard.controller

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.AlarmClock
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.TimeUnit

class LockScreenActivity : Activity() {

    private var mode: String = MODE_BEDTIME
    private var blockedPkg: String = ""
    private var emergencyTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readIntent(intent)
        renderUi()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            readIntent(intent)
            renderUi()
        }
    }

    private fun readIntent(i: Intent) {
        mode = i.getStringExtra(EXTRA_MODE) ?: MODE_BEDTIME
        blockedPkg = i.getStringExtra(EXTRA_PKG) ?: ""
    }

    private fun renderUi() {
        val isBedtime = mode == MODE_BEDTIME
        val bgHex = if (isBedtime) "#0F172A" else "#1E1B4B"
        val cardBgHex = if (isBedtime) "#1E293B" else "#312E81"
        val borderHex = if (isBedtime) "#334155" else "#4338CA"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(bgHex))
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor(cardBgHex))
                setStroke(dp(1), Color.parseColor(borderHex))
                cornerRadius = dp(20).toFloat()
            }
            setPadding(dp(24), dp(28), dp(24), dp(24))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val badge = TextView(this).apply {
            text = if (isBedtime) "BEDTIME LOCK" else "DAILY LIMIT REACHED"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#93C5FD"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#172554"))
                cornerRadius = dp(20).toFloat()
            }
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }

        val titleText = TextView(this).apply {
            text = if (isBedtime) {
                "Time to Rest"
            } else {
                AppTimeTracker.resolveAppName(this@LockScreenActivity, blockedPkg)
            }
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        }

        val subtitleText = TextView(this).apply {
            text = if (isBedtime) {
                val endMin = ProtectionManager.getBedtimeEndMin(this@LockScreenActivity)
                val remMs = ProtectionManager.getRemainingBedtimeMs(this@LockScreenActivity)
                val remH = TimeUnit.MILLISECONDS.toHours(remMs)
                val remM = TimeUnit.MILLISECONDS.toMinutes(remMs) % 60
                "Phone is locked until ${ProtectionManager.formatMinutesOfDay(endMin)} (${remH}h ${remM}m left).\nOnly Phone Calls & Alarms are available."
            } else {
                val limitM = ProtectionManager.getDailyLimitMinutes(this@LockScreenActivity, blockedPkg)
                val usedStr = AppTimeTracker.formatDuration(
                    AppTimeTracker.getTodayDurationMs(this@LockScreenActivity, blockedPkg)
                )
                "Today's usage: $usedStr (Limit: ${limitM}m).\nThis app unlocks automatically tomorrow."
            }
            textSize = 14f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1.15f)
            setPadding(0, 0, 0, dp(22))
        }

        card.addView(badge)
        card.addView(titleText)
        card.addView(subtitleText)

        if (isBedtime) {
            card.addView(makeActionButton("Open Phone (Calls)", "#2563EB") {
                try {
                    startActivity(Intent(Intent.ACTION_DIAL))
                } catch (_: Exception) {
                    Toast.makeText(this, "Dialer not found", Toast.LENGTH_SHORT).show()
                }
            }, btnMargins())

            card.addView(makeActionButton("Open Clock / Alarm", "#0284C7") {
                try {
                    startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                } catch (_: Exception) {
                    Toast.makeText(this, "Clock app not found", Toast.LENGTH_SHORT).show()
                }
            }, btnMargins())

            card.addView(makeActionButton("Emergency Unlock (5-Min Wait)", "#334155") {
                showEmergencyDialog()
            }, btnMargins(bottomDp = 0))
        } else {
            card.addView(makeActionButton("Return to Home", "#4F46E5") {
                goHome()
            }, btnMargins(bottomDp = 0))
        }

        root.addView(card)
        setContentView(root)
    }

    private fun showEmergencyDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(6))
        }
        val info = TextView(this).apply {
            text = "Write your emergency reason below. After a 5-minute wait, you will get a 15-minute pass."
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, 0, 0, dp(10))
        }
        val input = EditText(this).apply {
            hint = "Emergency reason (min 10 characters)..."
            minLines = 2
            textSize = 13f
        }
        val timerLabel = TextView(this).apply {
            text = "Waiting: 05:00"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#B91C1C"))
            setPadding(0, dp(10), 0, 0)
        }
        box.addView(info)
        box.addView(input)
        box.addView(timerLabel)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Bedtime Emergency Pass")
            .setView(box)
            .setPositiveButton("Unlock 15m", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            val posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            posBtn.isEnabled = false

            emergencyTimer?.cancel()
            emergencyTimer = object : CountDownTimer(5 * 60_000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    val m = millisUntilFinished / 60_000L
                    val s = (millisUntilFinished % 60_000L) / 1000L
                    timerLabel.text = String.format("Wait remaining: %02d:%02d", m, s)
                }

                override fun onFinish() {
                    timerLabel.text = "Ready to unlock 15-minute pass"
                    timerLabel.setTextColor(Color.parseColor("#166534"))
                    posBtn.isEnabled = true
                }
            }.start()

            posBtn.setOnClickListener {
                val reason = input.text.toString().trim()
                if (reason.length < 10) {
                    Toast.makeText(this, "Enter at least 10 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                ProtectionManager.grantBedtimeEmergencyPass(this, reason)
                dialog.dismiss()
                Toast.makeText(this, "15-minute emergency pass granted", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
        dialog.setOnDismissListener {
            emergencyTimer?.cancel()
            emergencyTimer = null
        }
        dialog.show()
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (mode == MODE_LIMIT) {
            goHome()
        }
        // In Bedtime mode, Back does nothing unless they tap Phone/Clock/Emergency
    }

    override fun onDestroy() {
        emergencyTimer?.cancel()
        super.onDestroy()
    }

    private fun makeActionButton(label: String, bgColor: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { onClick() }
        }
    }

    private fun btnMargins(bottomDp: Int = 10): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 0, 0, dp(bottomDp))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_MODE = "lock_mode"
        const val EXTRA_PKG = "lock_pkg"
        const val MODE_BEDTIME = "bedtime"
        const val MODE_LIMIT = "limit"

        fun launchBedtime(context: Context) {
            val i = Intent(context, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_BEDTIME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(i)
        }

        fun launchLimit(context: Context, pkg: String) {
            val i = Intent(context, LockScreenActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_LIMIT)
                putExtra(EXTRA_PKG, pkg)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(i)
        }
    }
}
