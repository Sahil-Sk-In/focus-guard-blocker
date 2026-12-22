package com.focusguard.controller

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo

class UsageTrackerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            val topPkg = findTopApplicationPackage()
            enforceProtections(topPkg, null, null)
            if (AppTimeTracker.getActivePackage() != null) {
                AppTimeTracker.verifyActiveWindow(this@UsageTrackerService, topPkg)
                if (AppTimeTracker.getActivePackage() != null) {
                    handler.postDelayed(this, 15_000L)
                }
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_SHUTDOWN,
                Intent.ACTION_CLOSE_SYSTEM_DIALOGS -> {
                    AppTimeTracker.stopActiveSession(context)
                    LockOverlayHelper.dismissAll(context)
                    handler.removeCallbacks(watchdogRunnable)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ProtectionManager.clearPaymentPause(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        registerReceiver(screenReceiver, filter)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val topAppPkg = findTopApplicationPackage()

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString() ?: return
                val cls = event.className?.toString()
                val hintText = buildString {
                    event.text?.forEach { append(it).append(' ') }
                    event.contentDescription?.let { append(it) }
                }
                if (enforceProtections(topAppPkg ?: pkg, cls, hintText)) {
                    return
                }
                AppTimeTracker.onForegroundPackageChanged(this, pkg, cls, hintText, topAppPkg)
                scheduleWatchdogIfActive()
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                if (topAppPkg != null && enforceProtections(topAppPkg, null, null)) {
                    return
                }
                if (AppTimeTracker.getActivePackage() != null) {
                    AppTimeTracker.verifyActiveWindow(this, topAppPkg)
                    scheduleWatchdogIfActive()
                }
            }
        }
    }

    private fun enforceProtections(pkg: String?, className: String?, hintText: String?): Boolean {
        if (pkg.isNullOrBlank()) return false

        if (ProtectionManager.isSettingsTamperScreen(this, pkg, className, hintText)) {
            AppTimeTracker.stopActiveSession(this)
            LockOverlayHelper.showLockBox(this, LockOverlayHelper.MODE_TAMPER, pkg)
            return true
        }

        if (pkg in LockManager.getCustomBlockedPackages(this) ||
            (pkg in ProtectionManager.autoRemoveDistractionPackages &&
                LockManager.prefs(this).getBoolean(LockManager.KEY_APPS_LOCK_ENABLED, false))
        ) {
            AppTimeTracker.stopActiveSession(this)
            ProtectionManager.enforcePackageBlockAndUninstall(this, pkg, "Runtime block fallback")
            LockOverlayHelper.showLockBox(this, LockOverlayHelper.MODE_LIMIT, pkg)
            return true
        }

        if (ProtectionManager.isBedtimeActiveNow(this) &&
            ProtectionManager.isBlockedDuringBedtime(this, pkg)
        ) {
            AppTimeTracker.stopActiveSession(this)
            LockOverlayHelper.showLockBox(this, LockOverlayHelper.MODE_BEDTIME, pkg)
            return true
        }

        val activeTracked = AppTimeTracker.getActivePackage()
        val checkLimitPkg = if (pkg == AppTimeTracker.GOOGLE_APP_PKG && activeTracked == AppTimeTracker.VIRTUAL_GEMINI_PKG) {
            AppTimeTracker.VIRTUAL_GEMINI_PKG
        } else {
            pkg
        }
        if (ProtectionManager.isDailyLimitReached(this, checkLimitPkg)) {
            AppTimeTracker.stopActiveSession(this)
            LockOverlayHelper.showLockBox(this, LockOverlayHelper.MODE_LIMIT, checkLimitPkg)
            return true
        }

        val minsLeft = ProtectionManager.checkAndConsumeFiveMinWarning(this, checkLimitPkg)
        if (minsLeft != null) {
            val appName = AppTimeTracker.resolveAppName(this, checkLimitPkg)
            LockOverlayHelper.showWarningBanner(this, appName, minsLeft)
        }
        return false
    }

    private fun scheduleWatchdogIfActive() {
        handler.removeCallbacks(watchdogRunnable)
        if (AppTimeTracker.getActivePackage() != null) {
            handler.postDelayed(watchdogRunnable, 15_000L)
        }
    }

    private fun findTopApplicationPackage(): String? {
        val windowList = try {
            windows
        } catch (_: Exception) {
            null
        } ?: return null

        val appWindows = windowList.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        val activeWin = appWindows.firstOrNull { it.isActive } ?: appWindows.maxByOrNull { it.layer }
        return activeWin?.root?.packageName?.toString()
    }

    override fun onInterrupt() {
        handler.removeCallbacks(watchdogRunnable)
        LockOverlayHelper.dismissAll(this)
        AppTimeTracker.stopActiveSession(this)
    }

    override fun onDestroy() {
        handler.removeCallbacks(watchdogRunnable)
        LockOverlayHelper.dismissAll(this)
        AppTimeTracker.stopActiveSession(this)
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}
