package com.focusguard.controller

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import java.util.Locale

object ProtectionManager {

    const val KEY_SELF_PROTECTION = "self_protection_enabled"
    const val KEY_BEDTIME_ENABLED = "bedtime_enabled"
    const val KEY_BEDTIME_START_MIN = "bedtime_start_min"
    const val KEY_BEDTIME_END_MIN = "bedtime_end_min"
    const val KEY_BEDTIME_EMERGENCY_UNTIL = "bedtime_emergency_until"
    private const val KEY_LIMIT_PREFIX = "app_limit_min_"
    private const val KEY_BEDTIME_CUSTOM_PKGS = "bedtime_custom_pkgs"
    private const val KEY_PAYMENT_PAUSE_UNTIL = "payment_pause_until"

    const val DEFAULT_BEDTIME_START_MIN = 22 * 60 // 10:00 PM
    const val DEFAULT_BEDTIME_END_MIN = 6 * 60    // 6:00 AM

    val hardDailyLimitsMinutes: Map<String, Int> = mapOf(
        AppTimeTracker.VIRTUAL_GEMINI_PKG to 40
    )

    val autoRemoveDistractionPackages: Set<String> = setOf(
        "com.instagram.lite",
        "ai.character.app",
        "com.chai.app",
        "com.talkie.ai",
        "com.polyai.app",
        "ai.x.grok",
        "com.tongyi.intl",
        "ai.qwenlm.chat.android",
        "com.deepseek.chat",
        "ai.replika.app",
        "ai.mistral.chat",
        "com.moonshot.kimichat",
        "com.microsoft.copilot",
        "com.facebook.stella",
        "com.kindroid.app",
        "ai.nomi.twa",
        "mobile.dopple.ai",
        "ai.crushon.app",
        "com.chater.ai",
        "com.janitor.ai"
    )

    val preinstalledBrowsersToHide = listOf(
        "com.mi.globalbrowser",
        "com.miui.browser"
    )

    val bypassBrowserPackages = setOf(
        "com.mi.globalbrowser",
        "com.miui.browser",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "com.UCMobile.intl",
        "com.kiwibrowser.browser",
        "com.microsoft.emmx",
        "com.vivaldi.browser",
        "com.sec.android.app.sbrowser",
        "com.yandex.browser",
        "com.cloudmosa.puffinFree",
        "mark.via.gp"
    )

    private val bedtimeDefaultBlockedPackages = setOf(
        // AI & Gemini
        AppTimeTracker.VIRTUAL_GEMINI_PKG,
        AppTimeTracker.GOOGLE_APP_PKG,
        "com.openai.chatgpt",
        "ai.x.grok",
        "com.ai.venice",
        "com.anthropic.claude",
        "ai.perplexity.app.android",
        "com.poe.android",
        "ai.character.app",
        "com.chai.app",
        "com.talkie.ai",
        "com.polyai.app",
        "com.tongyi.intl",
        "ai.qwenlm.chat.android",
        "com.deepseek.chat",
        "ai.replika.app",
        "ai.mistral.chat",
        "com.moonshot.kimichat",
        "com.microsoft.copilot",
        "com.facebook.stella",
        "com.kindroid.app",
        "ai.nomi.twa",
        "mobile.dopple.ai",
        "ai.crushon.app",
        "com.chater.ai",
        "com.janitor.ai",
        // Browsers
        "com.android.chrome",
        "com.brave.browser",
        "com.mi.globalbrowser",
        "com.miui.browser",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "com.UCMobile.intl",
        "com.kiwibrowser.browser",
        "com.microsoft.emmx",
        "com.vivaldi.browser",
        "com.sec.android.app.sbrowser",
        "com.yandex.browser",
        "com.cloudmosa.puffinFree",
        "mark.via.gp",
        // Social, Video, Music, Gaming
        "com.facebook.katana",
        "com.facebook.lite",
        "com.instagram.android",
        "com.instagram.lite",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.music",
        "com.spotify.music",
        "com.gaana",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.garena.game.ffi",
        // Telegram (blocked at night; WhatsApp remains available)
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        // App Stores (prevent downloading new browsers/AI apps at night)
        "com.android.vending",
        "com.xiaomi.mipicks"
    )

    fun isSelfProtectionEnabled(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return false
        return LockManager.prefs(context).getBoolean(KEY_SELF_PROTECTION, true)
    }

    fun applySelfProtection(context: Context, enable: Boolean) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        LockManager.prefs(context).edit().putBoolean(KEY_SELF_PROTECTION, enable).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                dpm.setUserControlDisabledPackages(
                    admin,
                    if (enable) listOf(context.packageName) else emptyList()
                )
            } catch (_: Exception) {
            }
        }
    }

    fun isBedtimeEnabled(context: Context): Boolean {
        return LockManager.prefs(context).getBoolean(KEY_BEDTIME_ENABLED, false)
    }

    fun getBedtimeStartMin(context: Context): Int {
        return LockManager.prefs(context).getInt(KEY_BEDTIME_START_MIN, DEFAULT_BEDTIME_START_MIN)
    }

    fun getBedtimeEndMin(context: Context): Int {
        return LockManager.prefs(context).getInt(KEY_BEDTIME_END_MIN, DEFAULT_BEDTIME_END_MIN)
    }

    fun setBedtimeConfig(context: Context, enabled: Boolean, startMin: Int, endMin: Int) {
        LockManager.prefs(context).edit()
            .putBoolean(KEY_BEDTIME_ENABLED, enabled)
            .putInt(KEY_BEDTIME_START_MIN, startMin)
            .putInt(KEY_BEDTIME_END_MIN, endMin)
            .apply()
    }

    fun isBedtimeActiveNow(context: Context): Boolean {
        val p = LockManager.prefs(context)
        if (!p.getBoolean(KEY_BEDTIME_ENABLED, false)) return false
        val emergencyUntil = p.getLong(KEY_BEDTIME_EMERGENCY_UNTIL, 0L)
        if (System.currentTimeMillis() < emergencyUntil) return false

        val start = p.getInt(KEY_BEDTIME_START_MIN, DEFAULT_BEDTIME_START_MIN)
        val end = p.getInt(KEY_BEDTIME_END_MIN, DEFAULT_BEDTIME_END_MIN)
        if (start == end) return false

        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (start < end) {
            nowMin in start until end
        } else {
            nowMin >= start || nowMin < end
        }
    }

    fun getRemainingBedtimeMs(context: Context): Long {
        val p = LockManager.prefs(context)
        val endMin = p.getInt(KEY_BEDTIME_END_MIN, DEFAULT_BEDTIME_END_MIN)
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val diffMin = if (endMin > nowMin) {
            endMin - nowMin
        } else {
            (24 * 60 - nowMin) + endMin
        }
        return diffMin * 60_000L
    }

    fun grantBedtimeEmergencyPass(context: Context, reason: String) {
        val until = System.currentTimeMillis() + 15 * 60_000L
        LockManager.prefs(context).edit().putLong(KEY_BEDTIME_EMERGENCY_UNTIL, until).apply()
        LockManager.appendReasonLog(context, "Bedtime Emergency 15m Pass", reason)
    }

    fun formatMinutesOfDay(totalMin: Int): String {
        val h24 = (totalMin / 60) % 24
        val m = totalMin % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", h12, m, amPm)
    }

    fun getCustomBedtimePackages(context: Context): Set<String> {
        val raw = LockManager.prefs(context).getString(KEY_BEDTIME_CUSTOM_PKGS, "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun toggleCustomBedtimePackage(context: Context, pkg: String, blocked: Boolean) {
        val cur = getCustomBedtimePackages(context).toMutableSet()
        if (blocked) cur.add(pkg) else cur.remove(pkg)
        LockManager.prefs(context).edit()
            .putString(KEY_BEDTIME_CUSTOM_PKGS, cur.joinToString(","))
            .apply()
    }

    fun isBlockedDuringBedtime(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return false
        if (pkg in bedtimeDefaultBlockedPackages) return true
        if (pkg in getCustomBedtimePackages(context)) return true
        if (pkg in LockManager.getCustomBlockedPackages(context)) return true

        // Automatically block ANY installed browser capable of opening web links
        return isBrowserPackage(context, pkg)
    }

    fun getInstalledBedtimeBlockedApps(context: Context): List<Triple<String, String, String>> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installedLaunchable = pm.queryIntentActivities(mainIntent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .toMutableSet()
        // Include Google App / Gemini if installed even if launcher alias differs
        for (pkg in bedtimeDefaultBlockedPackages) {
            if (LockManager.isPackageInstalled(context, pkg)) {
                installedLaunchable.add(pkg)
            }
        }
        val custom = getCustomBedtimePackages(context)
        val result = mutableListOf<Triple<String, String, String>>()
        for (pkg in installedLaunchable) {
            if (pkg == context.packageName) continue
            val tag = when {
                pkg in bedtimeDefaultBlockedPackages -> "Built-in"
                pkg in custom -> "Extra"
                isBrowserPackage(context, pkg) -> "Browser"
                else -> continue
            }
            val label = AppTimeTracker.resolveAppName(context, pkg)
            result.add(Triple(pkg, label, tag))
        }
        return result.sortedBy { it.second.lowercase(Locale.getDefault()) }
    }

    fun isBrowserPackage(context: Context, pkg: String): Boolean {
        return try {
            val browserIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_BROWSER)
                `package` = pkg
            }
            val resolved = context.packageManager.queryIntentActivities(browserIntent, 0)
            resolved.isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    fun isHardLimitedPackage(pkg: String): Boolean = hardDailyLimitsMinutes.containsKey(pkg)

    fun getDailyLimitMinutes(context: Context, pkg: String): Int {
        val hard = hardDailyLimitsMinutes[pkg] ?: 0
        val custom = LockManager.prefs(context).getInt(KEY_LIMIT_PREFIX + pkg, 0)
        return when {
            hard > 0 && custom > 0 -> minOf(hard, custom)
            hard > 0 -> hard
            else -> custom
        }
    }

    fun setDailyLimitMinutes(context: Context, pkg: String, minutes: Int) {
        val editor = LockManager.prefs(context).edit()
        if (minutes <= 0) {
            editor.remove(KEY_LIMIT_PREFIX + pkg)
        } else {
            editor.putInt(KEY_LIMIT_PREFIX + pkg, minutes)
        }
        editor.apply()
    }

    fun isDailyLimitReached(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return false
        val limitMins = getDailyLimitMinutes(context, pkg)
        if (limitMins <= 0) return false
        val usedMs = AppTimeTracker.getTodayDurationMs(context, pkg)
        return usedMs >= limitMins * 60_000L
    }

    fun checkAndConsumeFiveMinWarning(context: Context, pkg: String): Int? {
        if (pkg == context.packageName) return null
        val limitMins = getDailyLimitMinutes(context, pkg)
        if (limitMins <= 5) return null
        val usedMs = AppTimeTracker.getTodayDurationMs(context, pkg)
        val remMs = limitMins * 60_000L - usedMs
        if (remMs <= 0L || remMs > 5 * 60_000L) return null

        val today = AppTimeTracker.dateKeyForOffset(0)
        val warnKey = "warned_5m_${today}_$pkg"
        val p = LockManager.prefs(context)
        if (p.getBoolean(warnKey, false)) return null
        p.edit().putBoolean(warnKey, true).apply()
        val minsLeft = ((remMs + 59_999L) / 60_000L).toInt().coerceIn(1, 5)
        return minsLeft
    }

    fun enforcePackageBlockAndUninstall(context: Context, pkg: String, reasonLabel: String) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)

        // Ensure uninstall is NOT blocked for this package; apply hide + suspend fallback immediately
        try {
            dpm.setUninstallBlocked(admin, pkg, false)
        } catch (_: Exception) {
        }
        try {
            dpm.setApplicationHidden(admin, pkg, true)
        } catch (_: Exception) {
        }
        try {
            dpm.setPackagesSuspended(admin, arrayOf(pkg), true)
        } catch (_: Exception) {
        }

        val callbackIntent = android.app.PendingIntent.getBroadcast(
            context,
            pkg.hashCode(),
            Intent("com.focusguard.controller.UNINSTALL_COMPLETE").setPackage(context.packageName),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        try {
            context.packageManager.packageInstaller.uninstall(pkg, callbackIntent.intentSender)
        } catch (_: Exception) {
        }

        val appLabel = AppTimeTracker.resolveAppName(context, pkg)
        LockManager.appendReasonLog(context, "Blocked & Auto-Removed: $appLabel", "$pkg ($reasonLabel)")
        PackageMonitorReceiver.showBlockedNotification(context, appLabel, pkg)
    }

    fun isPaymentPauseActive(context: Context): Boolean {
        return System.currentTimeMillis() < LockManager.prefs(context).getLong(KEY_PAYMENT_PAUSE_UNTIL, 0L)
    }

    fun startPaymentPause(context: Context) {
        val until = System.currentTimeMillis() + 10 * 60_000L
        LockManager.prefs(context).edit().putLong(KEY_PAYMENT_PAUSE_UNTIL, until).apply()
        LockManager.appendReasonLog(context, "Payment Pause (10m)", "Temporary Accessibility pause for UPI/Paytm")

        val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val pi = android.app.PendingIntent.getBroadcast(
            context,
            9090,
            Intent(context, PaymentReminderReceiver::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        am.set(android.app.AlarmManager.RTC_WAKEUP, until, pi)
    }

    fun clearPaymentPause(context: Context) {
        LockManager.prefs(context).edit().remove(KEY_PAYMENT_PAUSE_UNTIL).apply()
    }

    fun isSettingsTamperScreen(
        context: Context,
        pkg: String,
        className: String?,
        hintText: String?
    ): Boolean {
        if (!isSelfProtectionEnabled(context)) return false
        val isSettingsPkg = pkg == "com.android.settings" ||
            pkg == "com.miui.securitycenter" ||
            pkg == "com.android.packageinstaller" ||
            pkg == "com.google.android.packageinstaller" ||
            pkg == "com.miui.packageinstaller"
        if (!isSettingsPkg) return false

        val cls = className?.lowercase(Locale.US) ?: ""
        val txt = hintText?.lowercase(Locale.US) ?: ""
        val mentionsFocusGuard = txt.contains("focusguard") || txt.contains("focus guard")
        if (!mentionsFocusGuard) return false

        val paymentPause = isPaymentPauseActive(context)
        val isDangerScreen = txt.contains("device admin") ||
            txt.contains("deactivate") ||
            txt.contains("uninstall") ||
            txt.contains("force stop") ||
            txt.contains("clear data") ||
            txt.contains("battery") ||
            cls.contains("installedappdetails") ||
            cls.contains("deviceadmin")
        if (isDangerScreen) return true

        if (paymentPause) return false

        return txt.contains("accessibility") ||
            txt.contains("usage tracker") ||
            cls.contains("accessibility")
    }
}
