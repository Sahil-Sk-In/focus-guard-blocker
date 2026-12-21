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
    private const val KEY_LIMIT_LOCKED_PREFIX = "app_limit_locked_day_"

    const val DEFAULT_BEDTIME_START_MIN = 22 * 60 // 10:00 PM
    const val DEFAULT_BEDTIME_END_MIN = 6 * 60    // 6:00 AM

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

    private val bedtimeWhitelistedExact = setOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.miui.contacts",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.android.emergency",
        "com.android.systemui",
        "com.miui.home",
        "com.mi.android.globallauncher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.inputmethod.latin",
        "com.miui.securitycenter",
        "com.lbe.security.miui",
        "android"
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

    fun isWhitelistedDuringBedtime(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return true
        if (pkg in bedtimeWhitelistedExact) return true
        if (pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("telecom")) return true
        if (pkg.contains("deskclock") || pkg.contains("clock")) return true
        if (pkg.contains("inputmethod") || pkg.contains("keyboard") || pkg.contains("gboard")) return true

        // Allow default launcher / home screen so user isn't trapped in a loop on home,
        // while any non-whitelisted app launch triggers Bedtime lock screen.
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = context.packageManager.resolveActivity(homeIntent, 0)
        if (res?.activityInfo?.packageName == pkg) return true

        // Only block user-launchable apps (plus browsers/settings); system services stay untouched
        return context.packageManager.getLaunchIntentForPackage(pkg) == null &&
            pkg != AppTimeTracker.GOOGLE_APP_PKG &&
            pkg != AppTimeTracker.VIRTUAL_GEMINI_PKG
    }

    fun getDailyLimitMinutes(context: Context, pkg: String): Int {
        return LockManager.prefs(context).getInt(KEY_LIMIT_PREFIX + pkg, 0)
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

        return txt.contains("accessibility") ||
            txt.contains("usage tracker") ||
            txt.contains("device admin") ||
            txt.contains("deactivate") ||
            txt.contains("uninstall") ||
            txt.contains("force stop") ||
            txt.contains("clear data") ||
            txt.contains("battery") ||
            cls.contains("installedappdetails") ||
            cls.contains("deviceadmin") ||
            cls.contains("accessibility")
    }
}
