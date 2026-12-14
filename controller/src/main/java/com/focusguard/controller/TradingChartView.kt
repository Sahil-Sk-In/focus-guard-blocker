package com.focusguard.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

class TradingChartView(
    context: Context,
    private val onPointSelected: ((Int, DaySummary) -> Unit)? = null
) : View(context) {

    private var items: List<DaySummary> = emptyList()
    private var selectedKey: String = ""
    private var barMode: Boolean = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        strokeWidth = 1f * resources.displayMetrics.density
        pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(70, 56, 189, 248)
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        strokeWidth = 1f * resources.displayMetrics.density
    }
    private val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 10f * resources.displayMetrics.density
    }
    private val tooltipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
    }
    private val tooltipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        textSize = 11f * resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
    }

    private val linePath = Path()
    private val fillPath = Path()
    private val bgRect = RectF()
    private val barRect = RectF()

    fun setData(data: List<DaySummary>, selectedKey: String, useBarMode: Boolean = false) {
        this.items = data
        this.selectedKey = selectedKey
        this.barMode = useBarMode
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()

        bgRect.set(0f, 0f, w, h)
        canvas.drawRoundRect(bgRect, 14f * d, 14f * d, bgPaint)

        if (items.isEmpty()) return

        val padLeft = 14f * d
        val padRight = 14f * d
        val padTop = 30f * d
        val padBottom = 26f * d
        val chartW = (w - padLeft - padRight).coerceAtLeast(10f)
        val chartH = (h - padTop - padBottom).coerceAtLeast(10f)
        val bottomY = padTop + chartH

        val maxMs = (items.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(60_000L)

        // Horizontal trading gridlines (0%, 50%, 100%)
        for (frac in listOf(0f, 0.5f, 1f)) {
            val y = bottomY - chartH * frac
            canvas.drawLine(padLeft, y, w - padRight, y, gridPaint)
        }
        axisTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(AppTimeTracker.formatDuration(maxMs), w - padRight, padTop - 6f * d, axisTextPaint)

        val count = items.size
        val stepX = if (count > 1) chartW / (count - 1) else chartW

        if (barMode) {
            val colW = chartW / count
            val barW = (colW * 0.55f).coerceAtMost(18f * d)
            for ((i, item) in items.withIndex()) {
                val cx = padLeft + colW * i + colW / 2f
                val ratio = (item.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val barH = if (item.totalMs > 0L) (chartH * ratio).coerceAtLeast(4f * d) else 2f * d
                barPaint.color = Color.parseColor(
                    if (item.dateKey == selectedKey) "#38BDF8" else if (item.totalMs > 0L) "#0284C7" else "#1E293B"
                )
                barRect.set(cx - barW / 2f, bottomY - barH, cx + barW / 2f, bottomY)
                canvas.drawRoundRect(barRect, 3f * d, 3f * d, barPaint)

                if (item.shortLabel.isNotEmpty()) {
                    axisTextPaint.textAlign = Paint.Align.CENTER
                    axisTextPaint.color = Color.parseColor("#94A3B8")
                    canvas.drawText(item.shortLabel, cx, h - 7f * d, axisTextPaint)
                }
            }
            return
        }

        // Line + Area Gradient (Trading-app style)
        linePath.reset()
        fillPath.reset()
        var selectedX = -1f
        var selectedY = -1f
        var selectedItem: DaySummary? = null

        for ((i, item) in items.withIndex()) {
            val x = if (count == 1) padLeft + chartW / 2f else padLeft + stepX * i
            val ratio = (item.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
            val y = bottomY - chartH * ratio

            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, bottomY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (item.dateKey == selectedKey) {
                selectedX = x
                selectedY = y
                selectedItem = item
            }

            // X-axis labels (every item for 7D, every 5th + Today for 30D)
            val showLabel = count <= 7 || i % 5 == 0 || i == count - 1
            if (showLabel && item.shortLabel.isNotEmpty()) {
                axisTextPaint.textAlign = Paint.Align.CENTER
                axisTextPaint.color = Color.parseColor(
                    if (item.dateKey == selectedKey) "#38BDF8" else "#94A3B8"
                )
                canvas.drawText(item.shortLabel, x, h - 7f * d, axisTextPaint)
            }
        }

        val lastX = if (count == 1) padLeft + chartW / 2f else padLeft + stepX * (count - 1)
        fillPath.lineTo(lastX, bottomY)
        fillPath.close()

        fillPaint.shader = LinearGradient(
            0f,
            padTop,
            0f,
            bottomY,
            Color.argb(95, 56, 189, 248),
            Color.argb(5, 56, 189, 248),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Selected point crosshair + tooltip
        if (selectedItem != null && selectedX >= 0f) {
            canvas.drawLine(selectedX, padTop, selectedX, bottomY, crosshairPaint)
            canvas.drawCircle(selectedX, selectedY, 9f * d, glowPaint)
            canvas.drawCircle(selectedX, selectedY, 4.5f * d, dotPaint)

            val label = "${selectedItem.shortLabel}: ${AppTimeTracker.formatDuration(selectedItem.totalMs)}"
            val boxW = tooltipTextPaint.measureText(label) + 18f * d
            val cx = selectedX.coerceIn(padLeft + boxW / 2f, w - padRight - boxW / 2f)
            barRect.set(cx - boxW / 2f, 6f * d, cx + boxW / 2f, 24f * d)
            canvas.drawRoundRect(barRect, 8f * d, 8f * d, tooltipBgPaint)
            canvas.drawText(label, cx, 18.5f * d, tooltipTextPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (onPointSelected != null && items.isNotEmpty() &&
            (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE || event.action == MotionEvent.ACTION_UP)
        ) {
            val d = resources.displayMetrics.density
            val padLeft = 14f * d
            val chartW = (width - 28f * d).coerceAtLeast(10f)
            val norm = ((event.x - padLeft) / chartW).coerceIn(0f, 1f)
            val idx = (norm * (items.size - 1)).toInt().coerceIn(0, items.lastIndex)
            onPointSelected.invoke(idx, items[idx])
            return true
        }
        return super.onTouchEvent(event)
    }
}
