package com.focusguard.controller

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppDetailActivity : Activity() {

    private var pkg: String = ""
    private var dayOffset: Int = 0

    private lateinit var dateText: TextView
    private lateinit var prevDayBtn: TextView
    private lateinit var nextDayBtn: TextView
    private lateinit var totalStatText: TextView
    private lateinit var opensStatText: TextView
    private lateinit var avgStatText: TextView
    private lateinit var sessionsHeaderDate: TextView
    private lateinit var sessionsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(EXTRA_PKG) ?: ""
        dayOffset = intent.getIntExtra(EXTRA_OFFSET, 0).coerceIn(0, 29)
        val appName = AppTimeTracker.resolveAppName(this, pkg)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F4F6FB"))
            setPadding(dp(16), dp(14), dp(16), dp(24))
        }

        // Clean Header Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }

        val backBtn = TextView(this).apply {
            text = "←"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            gravity = Gravity.CENTER
            background = makeBox("#FFFFFF", "#E4E8F0", 99)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                setMargins(0, 0, dp(10), 0)
            }
            setOnClickListener { finish() }
        }

        val iconView = buildAppIconView(pkg, appName)
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(10), 0, 0, 0)
            }
        }
        titleCol.addView(TextView(this).apply {
            text = appName
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            maxLines = 1
        })

        topBar.addView(backBtn)
        topBar.addView(iconView)
        topBar.addView(titleCol)

        val limitBtn = TextView(this).apply {
            val isHard = ProtectionManager.isHardLimitedPackage(pkg)
            val curLimit = ProtectionManager.getDailyLimitMinutes(this@AppDetailActivity, pkg)
            text = when {
                isHard -> "Hard Limit: ${curLimit}m"
                curLimit > 0 -> "Limit: ${curLimit}m"
                else -> "Set Limit"
            }
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (curLimit > 0) "#991B1B" else "#1D4ED8"))
            background = makeBox(
                if (curLimit > 0) "#FEE2E2" else "#EFF6FF",
                if (curLimit > 0) "#FCA5A5" else "#BFDBFE",
                99
            )
            setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener {
                if (isHard) {
                    android.widget.Toast.makeText(
                        this@AppDetailActivity,
                        "Built-in hard limit (${curLimit}m/day) cannot be disabled.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                } else {
                    showDailyLimitDialog(this)
                }
            }
        }
        if (pkg != packageName) {
            topBar.addView(limitBtn)
        }
        root.addView(topBar)

        // Compact Date Navigator Pill Row
        val dateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeBox("#FFFFFF", "#E4E8F0", 16)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        prevDayBtn = TextView(this).apply {
            text = "‹"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            gravity = Gravity.CENTER
            background = makeBox("#EEF2F8", "#EEF2F8", 99)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            setOnClickListener {
                if (dayOffset < 29) {
                    dayOffset++
                    render()
                }
            }
        }
        dateText = TextView(this).apply {
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A73E8"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        nextDayBtn = TextView(this).apply {
            text = "›"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            gravity = Gravity.CENTER
            background = makeBox("#EEF2F8", "#EEF2F8", 99)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            setOnClickListener {
                if (dayOffset > 0) {
                    dayOffset--
                    render()
                }
            }
        }
        dateRow.addView(prevDayBtn)
        dateRow.addView(dateText)
        dateRow.addView(nextDayBtn)
        root.addView(dateRow, cardMargins(14))

        // 3 Stat Cards Row
        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val totalCard = makeStatCard("Total time") { totalStatText = it }
        val opensCard = makeStatCard("Opens") { opensStatText = it }
        val avgCard = makeStatCard("Avg session") { avgStatText = it }

        statsRow.addView(totalCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, dp(8), 0)
        })
        statsRow.addView(opensCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, dp(8), 0)
        })
        statsRow.addView(avgCard, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(statsRow, cardMargins(16))

        // Usage Sessions Header
        val sessHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(10))
        }
        sessHeader.addView(TextView(this).apply {
            text = "Usage Sessions"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        sessionsHeaderDate = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#5F6672"))
        }
        sessHeader.addView(sessionsHeaderDate)
        root.addView(sessHeader)

        sessionsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(sessionsContainer)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F4F6FB"))
            isFillViewport = true
            addView(root)
        }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val topInset: Int
            val bottomInset: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sysBars = insets.getInsets(WindowInsets.Type.systemBars())
                topInset = sysBars.top
                bottomInset = sysBars.bottom
            } else {
                @Suppress("DEPRECATION")
                topInset = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottomInset = insets.systemWindowInsetBottom
            }
            v.setPadding(0, topInset, 0, bottomInset)
            insets
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val selectedKey = AppTimeTracker.dateKeyForOffset(dayOffset)
        dateText.text = AppTimeTracker.formatDateHeader(dayOffset)
        sessionsHeaderDate.text = formatShortDate(selectedKey)

        prevDayBtn.alpha = if (dayOffset < 29) 1f else 0.35f
        nextDayBtn.alpha = if (dayOffset > 0) 1f else 0.35f

        val dayTotal = AppTimeTracker.getUsageForDay(this, selectedKey)
            .firstOrNull { it.first == pkg }?.second ?: 0L
        val sessions = AppTimeTracker.getSessionsForDay(this, selectedKey, pkg)

        totalStatText.text = AppTimeTracker.formatDuration(dayTotal)
        opensStatText.text = sessions.size.toString()
        val avgMs = if (sessions.isNotEmpty()) dayTotal / sessions.size.toLong() else 0L
        avgStatText.text = AppTimeTracker.formatDuration(avgMs)

        sessionsContainer.removeAllViews()
        if (sessions.isEmpty()) {
            val emptyCard = LinearLayout(this).apply {
                background = makeBox("#FFFFFF", "#E4E8F0", 16)
                setPadding(dp(16), dp(18), dp(16), dp(18))
            }
            emptyCard.addView(TextView(this).apply {
                text = "No usage sessions recorded on this day."
                textSize = 13f
                setTextColor(Color.parseColor("#5F6672"))
            })
            sessionsContainer.addView(emptyCard)
        } else {
            val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
            for ((index, s) in sessions.withIndex()) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeBox("#FFFFFF", "#E4E8F0", 16)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }

                val leftCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                leftCol.addView(TextView(this).apply {
                    text = "${timeFmt.format(Date(s.startWallMs))} – ${timeFmt.format(Date(s.endWallMs))}"
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#181C23"))
                })
                leftCol.addView(TextView(this).apply {
                    text = "Session ${sessions.size - index}"
                    textSize = 11.5f
                    setTextColor(Color.parseColor("#5F6672"))
                    setPadding(0, dp(2), 0, 0)
                })

                val durBadge = TextView(this).apply {
                    text = AppTimeTracker.formatDuration(s.durationMs)
                    textSize = 12.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#1A73E8"))
                    background = makeBox("#E3EDFD", "#E3EDFD", 99)
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                }

                card.addView(leftCol)
                card.addView(durBadge)

                val gap = if (index == sessions.lastIndex) 0 else 10
                sessionsContainer.addView(card, cardMargins(gap))
            }
        }
    }

    private fun makeStatCard(label: String, bindValue: (TextView) -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = makeBox("#FFFFFF", "#E4E8F0", 16)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        val valueView = TextView(this).apply {
            textSize = 14.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            setPadding(0, 0, 0, dp(2))
        }
        bindValue(valueView)
        card.addView(valueView)
        card.addView(TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.parseColor("#5F6672"))
        })
        return card
    }

    private fun buildAppIconView(pkg: String, appName: String): View {
        try {
            val drawable = packageManager.getApplicationIcon(pkg)
            return ImageView(this).apply {
                setImageDrawable(drawable)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }
        } catch (_: Exception) {
            val initials = appName.trim().take(2).uppercase(Locale.getDefault()).ifEmpty { "AP" }
            return TextView(this).apply {
                text = initials
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = makeBox("#1A73E8", "#1A73E8", 11)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }
        }
    }

    private fun formatShortDate(dateKey: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("d MMM", Locale.getDefault())
            val d = inFmt.parse(dateKey)
            if (d != null) outFmt.format(d) else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    private fun makeBox(bg: String, border: String, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(bg))
            setStroke(dp(1), Color.parseColor(border))
        }
    }

    private fun cardMargins(bottomDp: Int = 12): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(bottomDp)) }
    }

    private fun showDailyLimitDialog(badge: TextView) {
        val options = arrayOf("Off (No limit)", "15 minutes", "30 minutes", "45 minutes", "60 minutes (1h)", "90 minutes", "120 minutes (2h)")
        val values = intArrayOf(0, 15, 30, 45, 60, 90, 120)
        android.app.AlertDialog.Builder(this)
            .setTitle("Daily Time Limit")
            .setItems(options) { _, which ->
                val mins = values[which]
                ProtectionManager.setDailyLimitMinutes(this, pkg, mins)
                badge.text = if (mins > 0) "Limit: ${mins}m" else "Set Limit"
                badge.setTextColor(Color.parseColor(if (mins > 0) "#991B1B" else "#1D4ED8"))
                badge.background = makeBox(
                    if (mins > 0) "#FEE2E2" else "#EFF6FF",
                    if (mins > 0) "#FCA5A5" else "#BFDBFE",
                    99
                )
                android.widget.Toast.makeText(
                    this,
                    if (mins > 0) "Daily limit set to ${mins}m" else "Daily limit removed",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PKG = "extra_pkg"
        const val EXTRA_OFFSET = "extra_offset"
    }
}
