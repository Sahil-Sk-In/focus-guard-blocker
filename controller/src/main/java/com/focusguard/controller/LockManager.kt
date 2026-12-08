package com.focusguard.controller

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import java.util.Calendar

object LockManager {

    val targetPackages = listOf(
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube",
        "com.ai.venice" to "Venice AI",
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.garena.game.ffi" to "Free Fire India"
    )

    val browserPackages = listOf(
        "com.android.chrome",
        "com.brave.browser"
    )

    private val defaultBlockedDomains = listOf(
        "youtube.com",
        "m.youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "venice.ai",
        "app.venice.ai"
    )

    private const val PREFS_NAME = "focus_guard_prefs"
    const val KEY_LOCK_END_AT = "lock_end_at"
    const val KEY_LOCK_LABEL = "lock_label"
    const val KEY_CUSTOM_SITES = "custom_blocked_sites"
    const val KEY_NIGHT_ENABLED = "night_schedule_enabled"
    const val KEY_NIGHT_START_HOUR = "night_start_hour"
    const val KEY_NIGHT_START_MIN = "night_start_min"
    const val KEY_NIGHT_END_HOUR = "night_end_hour"
    const val KEY_NIGHT_END_MIN = "night_end_min"
    const val KEY_REMOVAL_HISTORY = "removal_history"
    const val KEY_APPS_LOCK_ENABLED = "apps_lock_enabled"

    const val ACTION_NIGHT_START = "com.focusguard.controller.ACTION_NIGHT_START"
    const val ACTION_NIGHT_END = "com.focusguard.controller.ACTION_NIGHT_END"

    fun prefs(context: Context): SharedPreferences {
        val storageCtx = context.createDeviceProtectedStorageContext()
        return storageCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isTimerActive(context: Context): Boolean {
        val endAt = prefs(context).getLong(KEY_LOCK_END_AT, 0L)
        return endAt > System.currentTimeMillis()
    }

    fun clearExpiredHardRestrictions(context: Context) {
        val p = prefs(context)
        val endAt = p.getLong(KEY_LOCK_END_AT, 0L)
        if (endAt <= 0L || endAt > System.currentTimeMillis()) return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        }
    }

    fun buildBrowserRestrictions(context: Context): Bundle {
        val raw = prefs(context).getString(KEY_CUSTOM_SITES, "") ?: ""
        val customDomains = raw.split(",", "\n", " ")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && !it.contains("\"") && !it.contains("\\") }

        val allDomains = (defaultBlockedDomains + customDomains).distinct()
        val jsonArray = allDomains.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }

        return Bundle().apply {
            putInt("IncognitoModeAvailability", 1)
            putBoolean("BrowserGuestModeEnabled", false)
            putBoolean("ForceGoogleSafeSearch", true)
            putInt("ForceYouTubeRestrict", 2)
            putString("DnsOverHttpsMode", "off")
            putString("URLBlocklist", jsonArray)
        }
    }

    fun applyBrowserPolicies(context: Context, lock: Boolean) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        val bundle = if (lock) buildBrowserRestrictions(context) else Bundle()
        for (pkg in browserPackages) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setApplicationRestrictions(admin, pkg, bundle)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun activateFocusLock(context: Context, endAt: Long, label: String) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)

        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setUninstallBlocked(admin, pkg, true)
                dpm.setApplicationHidden(admin, pkg, true)
            }
        }
        applyBrowserPolicies(context, true)

        dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
        dpm.addUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            dpm.setAutoTimeEnabled(admin, true)
        } else {
            dpm.setAutoTimeRequired(admin, true)
        }

        prefs(context).edit()
            .putBoolean(KEY_APPS_LOCK_ENABLED, true)
            .putLong(KEY_LOCK_END_AT, endAt)
            .putString(KEY_LOCK_LABEL, label)
            .apply()
    }

    @Suppress("DEPRECATION")
    fun unlockAllProtections(context: Context, removeOwner: Boolean): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return false
        if (isTimerActive(context)) return false

        val admin = FocusAdminReceiver.getComponentName(context)
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setApplicationHidden(admin, pkg, false)
                dpm.setUninstallBlocked(admin, pkg, false)
            }
        }
        applyBrowserPolicies(context, false)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }

        prefs(context).edit()
            .putBoolean(KEY_APPS_LOCK_ENABLED, false)
            .remove(KEY_LOCK_END_AT)
            .remove(KEY_LOCK_LABEL)
            .apply()

        if (removeOwner) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dpm.setGlobalPrivateDnsModeOpportunistic(admin)
            }
            dpm.clearDeviceOwnerApp(context.packageName)
        }
        return true
    }

    fun appendReasonLog(context: Context, action: String, reason: String) {
        val fmt = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
        val stamp = fmt.format(java.util.Date())
        val entry = "[$stamp] $action\nReason: ${reason.trim()}"
        val existing = prefs(context).getString(KEY_REMOVAL_HISTORY, "") ?: ""
        val updated = if (existing.isBlank()) entry else "$entry\n---\n$existing"
        prefs(context).edit().putString(KEY_REMOVAL_HISTORY, updated).apply()
    }

    fun getReasonLogs(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_REMOVAL_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("\n---\n").filter { it.isNotBlank() }
    }

    fun scheduleNightAlarms(context: Context) {
        val p = prefs(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val startIntent = PendingIntent.getBroadcast(
            context,
            101,
            Intent(context, ScheduleReceiver::class.java).setAction(ACTION_NIGHT_START),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val endIntent = PendingIntent.getBroadcast(
            context,
            102,
            Intent(context, ScheduleReceiver::class.java).setAction(ACTION_NIGHT_END),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(startIntent)
        alarmManager.cancel(endIntent)

        if (!p.getBoolean(KEY_NIGHT_ENABLED, false)) return

        val startHour = p.getInt(KEY_NIGHT_START_HOUR, 21)
        val startMin = p.getInt(KEY_NIGHT_START_MIN, 0)
        val endHour = p.getInt(KEY_NIGHT_END_HOUR, 6)
        val endMin = p.getInt(KEY_NIGHT_END_MIN, 0)

        val nextStart = nextOccurrence(startHour, startMin)
        val nextEnd = nextOccurrence(endHour, endMin)

        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextStart, startIntent)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextEnd, endIntent)
    }

    fun nextOccurrence(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun isPackageInstalled(context: Context, pkg: String): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    pkg,
                    PackageManager.PackageInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
