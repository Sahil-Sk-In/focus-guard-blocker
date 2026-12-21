package com.focusguard.controller

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.TimeUnit

object LockOverlayHelper {

    const val MODE_LIMIT = "limit"
    const val MODE_BEDTIME = "bedtime"
    const val MODE_TAMPER = "tamper"

    private var currentOverlay: View? = null
    private var currentBanner: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private val bannerDismissRunnable = Runnable { dismissBannerInternal() }

    fun isShowing(): Boolean = currentOverlay != null

    fun showLockBox(service: AccessibilityService, mode: String, pkg: String) {
        handler.post {
            dismissLockBoxInternal(service)

            val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val density = service.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            val isBedtime = mode == MODE_BEDTIME
            val isTamper = mode == MODE_TAMPER

            val accentStart = when {
                isBedtime -> "#1E3A8A"
                isTamper -> "#991B1B"
                else -> "#6D28D9"
            }
            val accentEnd = when {
                isBedtime -> "#2563EB"
                isTamper -> "#DC2626"
                else -> "#EC4899"
            }
            val badgeBg = when {
                isBedtime -> "#DBEAFE"
                isTamper -> "#FEE2E2"
                else -> "#F3E8FF"
            }
            val badgeFg = when {
                isBedtime -> "#1E40AF"
                isTamper -> "#991B1B"
                else -> "#6B21A8"
            }

            val scrim = FrameLayout(service).apply {
                setBackgroundColor(Color.parseColor("#B80F172A"))
                setPadding(dp(22), dp(24), dp(22), dp(24))
                isClickable = true
                isFocusable = true
            }

            val card = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = dp(24).toFloat()
                }
                elevation = dp(12).toFloat()
                clipToOutline = true
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            }

            // Colorful Gradient Top Header
            val header = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor(accentStart), Color.parseColor(accentEnd))
                )
                setPadding(dp(20), dp(22), dp(20), dp(18))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val iconWrap = FrameLayout(service).apply {
                background = GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = dp(18).toFloat()
                }
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
            }

            val iconView = ImageView(service).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                val drawable = try {
                    if (pkg.isNotBlank() && !isTamper) {
                        service.packageManager.getApplicationIcon(pkg)
                    } else {
                        service.packageManager.getApplicationIcon(service.packageName)
                    }
                } catch (_: Exception) {
                    null
                }
                if (drawable != null) {
                    setImageDrawable(drawable)
                }
            }
            iconWrap.addView(iconView)

            val headerTitle = TextView(service).apply {
                text = when {
                    isBedtime -> "Bedtime Lock Active"
                    isTamper -> "Protected by FocusGuard"
                    else -> "Daily Limit Reached"
                }
                textSize = 20f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(2))
            }

            header.addView(iconWrap)
            header.addView(headerTitle)
            card.addView(header)

            // Body Content
            val body = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(20), dp(18), dp(20), dp(20))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            val appName = if (pkg.isNotBlank() && !isTamper) {
                AppTimeTracker.resolveAppName(service, pkg)
            } else {
                "FocusGuard"
            }

            val badge = TextView(service).apply {
                text = when {
                    isBedtime -> "BEDTIME • $appName"
                    isTamper -> "STRICT GUARD"
                    else -> appName.uppercase()
                }
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(badgeFg))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(badgeBg))
                    cornerRadius = dp(20).toFloat()
                }
                setPadding(dp(12), dp(5), dp(12), dp(5))
            }

            val infoBox = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#F8FAFC"))
                    setStroke(dp(1), Color.parseColor("#E2E8F0"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, dp(14), 0, dp(14))
                }
            }

            val statText = TextView(service).apply {
                text = when {
                    isBedtime -> {
                        val endMin = ProtectionManager.getBedtimeEndMin(service)
                        val remMs = ProtectionManager.getRemainingBedtimeMs(service)
                        val remH = TimeUnit.MILLISECONDS.toHours(remMs)
                        val remM = TimeUnit.MILLISECONDS.toMinutes(remMs) % 60
                        "Unlocks at ${ProtectionManager.formatMinutesOfDay(endMin)} (${remH}h ${remM}m left)"
                    }
                    isTamper -> "Force Stop, Uninstall & Accessibility disable are locked."
                    else -> {
                        val limitM = ProtectionManager.getDailyLimitMinutes(service, pkg)
                        val usedStr = AppTimeTracker.formatDuration(
                            AppTimeTracker.getTodayDurationMs(service, pkg)
                        )
                        "Used today: $usedStr / Limit: ${limitM}m"
                    }
                }
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                gravity = Gravity.CENTER
            }

            val subMsg = TextView(service).apply {
                text = when {
                    isBedtime -> "Take rest tonight. Essential apps like Phone, WhatsApp & Alarms stay open."
                    isTamper -> "Use the Unlock tab inside FocusGuard to request changes."
                    else -> "Time's up for today! Take a break and focus on what matters."
                }
                textSize = 13f
                setTextColor(Color.parseColor("#475569"))
                gravity = Gravity.CENTER
                setLineSpacing(dp(2).toFloat(), 1.15f)
                setPadding(0, dp(6), 0, 0)
            }

            infoBox.addView(statText)
            infoBox.addView(subMsg)

            val okBtn = Button(service).apply {
                text = "Close App & Go Home"
                isAllCaps = false
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor(accentStart), Color.parseColor(accentEnd))
                ).apply {
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(16), dp(13), dp(16), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    dismissLockBoxInternal(service)
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                }
            }

            body.addView(badge)
            body.addView(infoBox)
            body.addView(okBtn)
            card.addView(body)
            scrim.addView(card)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            try {
                wm.addView(scrim, params)
                currentOverlay = scrim
            } catch (_: Exception) {
                // Fallback to Home + Activity if overlay fails
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            }
        }
    }

    fun showWarningBanner(service: AccessibilityService, appName: String, minsLeft: Int) {
        handler.post {
            dismissBannerInternal(service)
            val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val density = service.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            val banner = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#B45309"), Color.parseColor("#EA580C"))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                }
                elevation = dp(8).toFloat()
                setPadding(dp(16), dp(11), dp(16), dp(11))
            }

            val label = TextView(service).apply {
                text = "$appName: Only $minsLeft min left for today!"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
            }
            banner.addView(label)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(48)
            }

            try {
                wm.addView(banner, params)
                currentBanner = banner
                handler.removeCallbacks(bannerDismissRunnable)
                handler.postDelayed({ dismissBannerInternal(service) }, 4500L)
            } catch (_: Exception) {
            }
        }
    }

    fun dismissAll(context: Context) {
        handler.post {
            dismissLockBoxInternal(context)
            dismissBannerInternal(context)
        }
    }

    private fun dismissLockBoxInternal(context: Context) {
        val view = currentOverlay ?: return
        currentOverlay = null
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }

    private fun dismissBannerInternal(context: Context? = null) {
        val view = currentBanner ?: return
        currentBanner = null
        if (context == null) return
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }
}
