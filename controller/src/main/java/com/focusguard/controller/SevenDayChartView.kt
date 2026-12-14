package com.focusguard.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

class SevenDayChartView(
    context: Context,
    private val onDaySelected: (String) -> Unit
) : View(context) {

    private var days: List<DaySummary> = emptyList()
    private var selectedDateKey: String = ""

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textAlign = Paint.Align.CENTER
        textSize = 11f * resources.displayMetrics.density
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textAlign = Paint.Align.CENTER
        textSize = 10f * resources.displayMetrics.density
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 1f * resources.displayMetrics.density
    }
    private val barRect = RectF()

    fun setData(data: List<DaySummary>, selectedKey: String) {
        days = data
        selectedDateKey = selectedKey
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (days.isEmpty()) return

        val d = resources.displayMetrics.density
        val padTop = 22f * d
        val padBottom = 26f * d
        val chartHeight = (height - padTop - padBottom).coerceAtLeast(10f)
        val colWidth = width.toFloat() / days.size
        val barWidth = (colWidth * 0.46f).coerceAtMost(28f * d)
        val maxMs = (days.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(60_000L)

        // Subtle baseline & mid-line
        canvas.drawLine(0f, padTop + chartHeight, width.toFloat(), padTop + chartHeight, gridPaint)
        canvas.drawLine(0f, padTop + chartHeight / 2f, width.toFloat(), padTop + chartHeight / 2f, gridPaint)

        for ((index, day) in days.withIndex()) {
            val centerX = colWidth * index + colWidth / 2f
            val ratio = (day.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
            val barH = if (day.totalMs > 0L) (chartHeight * ratio).coerceAtLeast(6f * d) else 3f * d

            val left = centerX - barWidth / 2f
            val right = centerX + barWidth / 2f
            val bottom = padTop + chartHeight
            val top = bottom - barH

            val isSelected = day.dateKey == selectedDateKey
            barPaint.color = Color.parseColor(
                when {
                    isSelected -> "#2563EB"
                    day.totalMs > 0L -> "#93C5FD"
                    else -> "#E2E8F0"
                }
            )
            barRect.set(left, top, right, bottom)
            canvas.drawRoundRect(barRect, 6f * d, 6f * d, barPaint)

            if (day.totalMs > 0L) {
                canvas.drawText(
                    AppTimeTracker.formatDuration(day.totalMs),
                    centerX,
                    top - 5f * d,
                    valuePaint
                )
            }

            labelPaint.color = Color.parseColor(if (isSelected) "#1D4ED8" else "#64748B")
            canvas.drawText(day.shortLabel, centerX, height - 6f * d, labelPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && days.isNotEmpty()) {
            val colWidth = width.toFloat() / days.size
            val idx = (event.x / colWidth).toInt().coerceIn(0, days.lastIndex)
            onDaySelected(days[idx].dateKey)
            return true
        }
        return true
    }
}
