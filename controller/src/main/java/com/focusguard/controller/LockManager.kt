package com.focusguard.controller

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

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
        "app.venice.ai",
        "gemini.google.com",
        "bard.google.com",
        "aistudio.google.com",
        "grok.com",
        "x.ai",
        "qwen.ai",
        "chat.qwen.ai",
        "deepseek.com",
        "chat.deepseek.com",
        "character.ai",
        "chai.ml",
        "janitorai.com",
        "spicychat.ai",
        "crushon.ai",
        "replika.com",
        "kindroid.ai",
        "nomi.ai",
        "dopple.ai",
        "talkieai.com",
        "polybuzz.ai",
        "kimi.moonshot.cn",
        "kimi.ai",
        "chat.mistral.ai"
    )

    private const val PREFS_NAME = "focus_guard_prefs"
    const val KEY_CUSTOM_SITES = "custom_blocked_sites"
    const val KEY_CUSTOM_PACKAGES = "custom_blocked_packages"
    const val KEY_REMOVAL_HISTORY = "removal_history"
    const val KEY_APPS_LOCK_ENABLED = "apps_lock_enabled"
    const val KEY_UNLOCK_READY_AT = "unlock_ready_at"
    const val KEY_UNLOCK_TYPE = "unlock_type" // "policies" or "owner"
    private const val KEY_DOMAIN_UNLOCK_PREFIX = "domain_unlock_at_"
    private const val KEY_PKG_UNLOCK_PREFIX = "pkg_unlock_at_"

    fun getDefaultBlockedDomains(): List<String> = defaultBlockedDomains

    fun getCustomBlockedDomains(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_CUSTOM_SITES, "") ?: ""
        return raw.split(",", "\n", " ")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && !it.contains("\"") && !it.contains("\\") }
            .distinct()
    }

    fun addCustomBlockedDomains(context: Context, domains: List<String>) {
        val cleaned = domains.map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && !it.contains("\"") && !it.contains("\\") }
        val combined = (getCustomBlockedDomains(context) + cleaned).distinct()
        prefs(context).edit().putString(KEY_CUSTOM_SITES, combined.joinToString(",")).apply()
    }

    fun getCustomBlockedPackages(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_CUSTOM_PACKAGES, "") ?: ""
        return raw.split(",", "\n", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun addCustomBlockedPackages(context: Context, pkgs: List<String>) {
        val cleaned = pkgs.map { it.trim() }.filter { it.isNotEmpty() && it != context.packageName }
        val combined = (getCustomBlockedPackages(context) + cleaned).distinct()
        prefs(context).edit().putString(KEY_CUSTOM_PACKAGES, combined.joinToString(",")).apply()
    }

    fun requestRemoveCustomItem(context: Context, isDomain: Boolean, item: String, reason: String) {
        val key = (if (isDomain) KEY_DOMAIN_UNLOCK_PREFIX else KEY_PKG_UNLOCK_PREFIX) + item
        prefs(context).edit().putLong(key, System.currentTimeMillis() + COOLDOWN_MS).apply()
        val label = if (isDomain) "Requested Remove Domain: $item" else "Requested Remove Package: $item"
        appendReasonLog(context, label, reason)
    }

    fun getRemoveItemReadyAt(context: Context, isDomain: Boolean, item: String): Long {
        val key = (if (isDomain) KEY_DOMAIN_UNLOCK_PREFIX else KEY_PKG_UNLOCK_PREFIX) + item
        return prefs(context).getLong(key, 0L)
    }

    fun cancelRemoveItemRequest(context: Context, isDomain: Boolean, item: String) {
        val key = (if (isDomain) KEY_DOMAIN_UNLOCK_PREFIX else KEY_PKG_UNLOCK_PREFIX) + item
        prefs(context).edit().remove(key).apply()
    }

    fun executeRemoveCustomItem(context: Context, isDomain: Boolean, item: String): Boolean {
        val readyAt = getRemoveItemReadyAt(context, isDomain, item)
        if (readyAt <= 0L || System.currentTimeMillis() < readyAt) return false
        val key = (if (isDomain) KEY_DOMAIN_UNLOCK_PREFIX else KEY_PKG_UNLOCK_PREFIX) + item
        if (isDomain) {
            val remaining = getCustomBlockedDomains(context).filter { it != item }
            prefs(context).edit()
                .putString(KEY_CUSTOM_SITES, remaining.joinToString(","))
                .remove(key)
                .apply()
            applyBrowserPolicies(context, true)
        } else {
            val remaining = getCustomBlockedPackages(context).filter { it != item }
            prefs(context).edit()
                .putString(KEY_CUSTOM_PACKAGES, remaining.joinToString(","))
                .remove(key)
                .apply()
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (dpm.isDeviceOwnerApp(context.packageName)) {
                val admin = FocusAdminReceiver.getComponentName(context)
                if (isPackageInstalled(context, item)) {
                    dpm.setApplicationHidden(admin, item, false)
                    dpm.setPackagesSuspended(admin, arrayOf(item), false)
                }
            }
        }
        return true
    }

    val COOLDOWN_MS = TimeUnit.DAYS.toMillis(7)

    fun prefs(context: Context): SharedPreferences {
        val storageCtx = context.createDeviceProtectedStorageContext()
        return storageCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun isUnlockReady(context: Context): Boolean {
        val readyAt = prefs(context).getLong(KEY_UNLOCK_READY_AT, 0L)
        return readyAt > 0L && System.currentTimeMillis() >= readyAt
    }

    fun isUnlockPending(context: Context): Boolean {
        val readyAt = prefs(context).getLong(KEY_UNLOCK_READY_AT, 0L)
        return readyAt > 0L && System.currentTimeMillis() < readyAt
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

    fun applyTargetAppsPolicy(context: Context, enable: Boolean) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        prefs(context).edit().putBoolean(KEY_APPS_LOCK_ENABLED, enable).apply()
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setUninstallBlocked(admin, pkg, enable)
                dpm.setApplicationHidden(admin, pkg, enable)
            }
        }
    }

    fun applyBrowserPolicies(context: Context, enable: Boolean) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        val bundle = if (enable) buildBrowserRestrictions(context) else Bundle()
        for (pkg in browserPackages) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setApplicationRestrictions(admin, pkg, bundle)
            }
        }
        for (pkg in ProtectionManager.preinstalledBrowsersToHide) {
            if (isPackageInstalled(context, pkg)) {
                dpm.setApplicationHidden(admin, pkg, enable)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun applySystemHardening(context: Context, enable: Boolean) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)

        if (enable) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                dpm.setAutoTimeEnabled(admin, true)
            } else {
                dpm.setAutoTimeRequired(admin, true)
            }
        } else {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME)
            }
        }
    }

    fun unlockDeveloperOptionsForBanking(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_DEBUGGING_FEATURES)
        try {
            dpm.setGlobalSetting(admin, android.provider.Settings.Global.ADB_ENABLED, "0")
        } catch (_: Exception) {
        }
    }

    fun clearDnsLockIfAutomatic(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val mode = android.provider.Settings.Global.getString(
            context.contentResolver,
            "private_dns_mode"
        )
        if (mode != "hostname") {
            val admin = FocusAdminReceiver.getComponentName(context)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
    }

    fun enableAllProtections(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        applyTargetAppsPolicy(context, true)
        applyBrowserPolicies(context, true)
        applySystemHardening(context, true)
        ProtectionManager.applySelfProtection(context, true)
        // Private DNS is NOT locked automatically here so the user can configure it in Settings first,
        // then lock it manually via the 'Lock Private DNS Setting' toggle.
    }

    fun instantUnlockPoliciesAndStubs(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)

        applyTargetAppsPolicy(context, false)
        applyBrowserPolicies(context, false)
        applySystemHardening(context, false)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
    }

    fun uninstallPackage(context: Context, pkg: String) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)
        dpm.setApplicationHidden(admin, pkg, false)
        dpm.setUninstallBlocked(admin, pkg, false)

        val callbackIntent = android.app.PendingIntent.getBroadcast(
            context,
            pkg.hashCode(),
            android.content.Intent("com.focusguard.controller.UNINSTALL_COMPLETE").setPackage(context.packageName),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        context.packageManager.packageInstaller.uninstall(pkg, callbackIntent.intentSender)
    }

    @Suppress("DEPRECATION")
    fun executePendingUnlock(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return false
        if (!isUnlockReady(context)) return false

        val p = prefs(context)
        val type = p.getString(KEY_UNLOCK_TYPE, "policies") ?: "policies"
        val admin = FocusAdminReceiver.getComponentName(context)

        applyTargetAppsPolicy(context, false)
        applyBrowserPolicies(context, false)
        applySystemHardening(context, false)
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }

        p.edit()
            .remove(KEY_UNLOCK_READY_AT)
            .remove(KEY_UNLOCK_TYPE)
            .apply()

        if (type == "owner") {
            ProtectionManager.applySelfProtection(context, false)
            ProtectionManager.setBedtimeConfig(
                context,
                false,
                ProtectionManager.getBedtimeStartMin(context),
                ProtectionManager.getBedtimeEndMin(context)
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dpm.setGlobalPrivateDnsModeOpportunistic(admin)
            }
            dpm.clearDeviceOwnerApp(context.packageName)
        }
        return true
    }

    fun startUnlockRequest(context: Context, type: String, reason: String) {
        val actionLabel = if (type == "owner") "Requested Remove Device Owner" else "Requested Policy Unlock"
        appendReasonLog(context, actionLabel, reason)
        prefs(context).edit()
            .putLong(KEY_UNLOCK_READY_AT, System.currentTimeMillis() + COOLDOWN_MS)
            .putString(KEY_UNLOCK_TYPE, type)
            .apply()
    }

    fun cancelUnlockRequest(context: Context) {
        prefs(context).edit()
            .remove(KEY_UNLOCK_READY_AT)
            .remove(KEY_UNLOCK_TYPE)
            .apply()
    }

    fun appendReasonLog(context: Context, action: String, reason: String) {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val stamp = fmt.format(Date())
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
