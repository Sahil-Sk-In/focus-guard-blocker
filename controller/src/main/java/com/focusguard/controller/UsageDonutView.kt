package com.focusguard.controller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min

class UsageDonutView(context: Context) : View(context) {

    private var segments: List<Pair<Int, Long>> = emptyList()
    private var totalText: String = "0s"
    private var subText: String = "Total screen"

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EEF2F8")
    }

    private val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    private val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181C23")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5F6672")
        textAlign = Paint.Align.CENTER
    }

    private val arcRect = RectF()

    fun setData(segments: List<Pair<Int, Long>>, totalText: String, subText: String = "Total screen") {
        this.segments = segments
        this.totalText = totalText
        this.subText = subText
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        val stroke = dp(13f)
        trackPaint.strokeWidth = stroke
        segPaint.strokeWidth = stroke

        val pad = stroke / 2f + dp(2f)
        val left = (width - size) / 2f + pad
        val top = (height - size) / 2f + pad
        val right = left + size - pad * 2f
        val bottom = top + size - pad * 2f
        arcRect.set(left, top, right, bottom)

        canvas.drawOval(arcRect, trackPaint)

        val total = segments.sumOf { it.second }.coerceAtLeast(1L)
        if (segments.isNotEmpty() && segments.sumOf { it.second } > 0L) {
            var startAngle = -90f
            val gapDeg = if (segments.size > 1) 2.5f else 0f
            for ((color, value) in segments) {
                if (value <= 0L) continue
                val sweep = (value.toFloat() / total.toFloat()) * 360f
                val drawSweep = (sweep - gapDeg).coerceAtLeast(2f)
                segPaint.color = color
                canvas.drawArc(arcRect, startAngle, drawSweep, false, segPaint)
                startAngle += sweep
            }
        }

        val cx = width / 2f
        val cy = height / 2f
        totalPaint.textSize = dp(17f)
        subPaint.textSize = dp(10.5f)
        canvas.drawText(totalText, cx, cy + dp(2f), totalPaint)
        canvas.drawText(subText, cx, cy + dp(16f), subPaint)
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
}
