package com.focusguard.controller

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class AppDetailActivity : Activity() {

    private var pkg: String = ""
    private var rangeDays: Int = 7
    private var dayOffset: Int = 0

    private lateinit var dateText: TextView
    private lateinit var prevDayBtn: Button
    private lateinit var nextDayBtn: Button
    private lateinit var btn7d: Button
    private lateinit var btn30d: Button
    private lateinit var kpiText: TextView
    private lateinit var trendChart: TradingChartView
    private lateinit var hourlyChart: TradingChartView
    private lateinit var sessionsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pkg = intent.getStringExtra(EXTRA_PKG) ?: ""
        dayOffset = intent.getIntExtra(EXTRA_OFFSET, 0).coerceIn(0, 29)
        val appName = AppTimeTracker.resolveAppName(this, pkg)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            setPadding(dp(16), dp(14), dp(16), dp(24))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        val backBtn = makeSmallBtn("← Back", "#E2E8F0", "#0F172A") { finish() }
        val titleView = TextView(this).apply {
            text = appName
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(backBtn)
        topBar.addView(titleView)
        root.addView(topBar)

        // Date Navigator Card
        val dateCard = makeCard()
        dateText = TextView(this).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        val navRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prevDayBtn = makeSmallBtn("< Prev Day", "#E2E8F0", "#0F172A") {
            if (dayOffset < 29) {
                dayOffset++
                render()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(6), 0)
            }
        }
        nextDayBtn = makeSmallBtn("Next Day >", "#E2E8F0", "#0F172A") {
            if (dayOffset > 0) {
                dayOffset--
                render()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(6), 0, 0, 0)
            }
        }
        navRow.addView(prevDayBtn)
        navRow.addView(nextDayBtn)
        dateCard.addView(dateText)
        dateCard.addView(navRow)
        root.addView(dateCard, cardMargins())

        // Trading Trend Card (7D / 30D)
        val trendCard = makeCard()
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        headerRow.addView(TextView(this).apply {
            text = "Usage Trend"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        btn7d = makeSmallBtn("7D", "#2563EB", "#FFFFFF") {
            rangeDays = 7
            render()
        }.apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        btn30d = makeSmallBtn("30D", "#E2E8F0", "#0F172A") {
            rangeDays = 30
            render()
        }.apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        headerRow.addView(btn7d, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, dp(6), 0) })
        headerRow.addView(btn30d)

        kpiText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1E3A8A"))
            setPadding(0, 0, 0, dp(8))
        }
        trendChart = TradingChartView(this) { idx, _ ->
            dayOffset = (rangeDays - 1 - idx).coerceIn(0, 29)
            render()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(180))
        }
        trendCard.addView(headerRow)
        trendCard.addView(kpiText)
        trendCard.addView(trendChart)
        root.addView(trendCard, cardMargins())

        // 24-Hour Activity Graph Card
        val hourlyCard = makeCard()
        hourlyCard.addView(TextView(this).apply {
            text = "Hourly Activity (Selected Day)"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, dp(8))
        })
        hourlyChart = TradingChartView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(140))
        }
        hourlyCard.addView(hourlyChart)
        root.addView(hourlyCard, cardMargins())

        // Exact Sessions for this app on selected day
        val sessCard = makeCard()
        sessCard.addView(TextView(this).apply {
            text = "Sessions"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, 0, 0, dp(8))
        })
        sessionsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sessCard.addView(sessionsContainer)
        root.addView(sessCard, cardMargins(bottomDp = 0))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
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

        prevDayBtn.isEnabled = dayOffset < 29
        prevDayBtn.alpha = if (dayOffset < 29) 1f else 0.45f
        nextDayBtn.isEnabled = dayOffset > 0
        nextDayBtn.alpha = if (dayOffset > 0) 1f else 0.45f

        styleRangeBtn(btn7d, rangeDays == 7)
        styleRangeBtn(btn30d, rangeDays == 30)

        val trendData = AppTimeTracker.getLastNDaysSummary(this, rangeDays, pkg)
        val rangeTotal = trendData.sumOf { it.totalMs }
        val dayTotal = AppTimeTracker.getUsageForDay(this, selectedKey)
            .firstOrNull { it.first == pkg }?.second ?: 0L
        kpiText.text =
            "Selected Day: ${AppTimeTracker.formatDuration(dayTotal)}  •  ${rangeDays}D Total: ${AppTimeTracker.formatDuration(rangeTotal)}"
        trendChart.setData(trendData, selectedKey, useBarMode = false)

        val hourlyData = AppTimeTracker.getHourlySummaryForApp(this, pkg, selectedKey)
        hourlyChart.setData(hourlyData, "", useBarMode = true)

        val sessions = AppTimeTracker.getSessionsForDay(this, selectedKey, pkg)
        sessionsContainer.removeAllViews()
        if (sessions.isEmpty()) {
            sessionsContainer.addView(TextView(this).apply {
                text = "No sessions recorded on this day."
                textSize = 13f
                setTextColor(Color.parseColor("#64748B"))
            })
        } else {
            for ((index, s) in sessions.withIndex()) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeBox("#F8FAFC", "#E2E8F0", 8)
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                }
                row.addView(TextView(this).apply {
                    text = AppTimeTracker.formatTimeRange(s.startWallMs, s.endWallMs)
                    textSize = 13f
                    setTextColor(Color.parseColor("#334155"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(TextView(this).apply {
                    text = AppTimeTracker.formatDuration(s.durationMs)
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#1D4ED8"))
                })
                val gap = if (index == sessions.lastIndex) 0 else 6
                sessionsContainer.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(gap)) })
            }
        }
    }

    private fun styleRangeBtn(btn: Button, selected: Boolean) {
        val bg = if (selected) "#2563EB" else "#E2E8F0"
        val fg = if (selected) "#FFFFFF" else "#0F172A"
        btn.background = makeBox(bg, bg, 8)
        btn.setTextColor(Color.parseColor(fg))
    }

    private fun makeSmallBtn(label: String, bg: String, fg: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(fg))
            background = makeBox(bg, bg, 10)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeBox("#FFFFFF", "#E2E8F0", 14)
            setPadding(dp(14), dp(14), dp(14), dp(14))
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PKG = "extra_pkg"
        const val EXTRA_OFFSET = "extra_offset"
    }
}
