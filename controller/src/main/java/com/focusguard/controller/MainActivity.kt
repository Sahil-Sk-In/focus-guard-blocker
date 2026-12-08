package com.focusguard.controller

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val targetPackages = listOf(
        "com.instagram.android" to "Instagram",
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.garena.game.ffi" to "Free Fire India"
    )

    private val prefsName = "focus_guard_prefs"
    private val keyUnlockRequestedAt = "unlock_requested_at"
    private val keyUnlockDurationDays = "unlock_duration_days"
    private val defaultCooldownDays = 180L

    private lateinit var dpm: DevicePolicyManager
    private lateinit var statusText: TextView
    private lateinit var packagesText: TextView
    private lateinit var unlockStatusText: TextView

    private lateinit var lockAllButton: Button
    private lateinit var toggleUnknownSourcesButton: Button
    private lateinit var requestSixMonthButton: Button
    private lateinit var requestOneYearButton: Button
    private lateinit var completeUnlockButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            text = "FocusGuard Controller"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(0, pad / 2, 0, pad)
        }

        packagesText = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, pad)
        }

        lockAllButton = Button(this).apply {
            text = "Lock & Hide Installed Stubs"
            setOnClickListener { lockAndHideTargets() }
        }

        toggleUnknownSourcesButton = Button(this).apply {
            setOnClickListener { toggleUnknownSources() }
        }

        unlockStatusText = TextView(this).apply {
            textSize = 13f
            setPadding(0, pad, 0, pad / 2)
        }

        requestSixMonthButton = Button(this).apply {
            text = "Start 6-Month Unlock Timer (180 Days)"
            setOnClickListener { requestUnlock(180L) }
        }

        requestOneYearButton = Button(this).apply {
            text = "Start 1-Year Unlock Timer (365 Days)"
            setOnClickListener { requestUnlock(365L) }
        }

        completeUnlockButton = Button(this).apply {
            text = "Complete Unlock (Remove Device Owner)"
            setOnClickListener { completeUnlock() }
        }

        val refreshButton = Button(this).apply {
            text = "Refresh Status"
            setOnClickListener { refreshUi() }
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(packagesText)
        root.addView(lockAllButton)
        root.addView(toggleUnknownSourcesButton)
        root.addView(refreshButton)
        root.addView(unlockStatusText)
        root.addView(requestSixMonthButton)
        root.addView(requestOneYearButton)
        root.addView(completeUnlockButton)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        val admin = FocusAdminReceiver.getComponentName(this)

        statusText.text = if (isOwner) {
            "Device Owner: ACTIVE\nUninstall via Settings and ADB is blocked."
        } else {
            "Device Owner: NOT ACTIVE\n\nSetup steps:\n" +
                "1. Install the 3 stub APKs first.\n" +
                "2. Temporarily remove all Google/device accounts.\n" +
                "3. Run via ADB:\n" +
                "adb shell dpm set-device-owner $packageName/.FocusAdminReceiver\n" +
                "4. Re-add your accounts and tap Lock & Hide."
        }

        val sb = StringBuilder("Target Packages:\n")
        for ((pkg, label) in targetPackages) {
            val installed = isPackageInstalled(pkg)
            if (!installed) {
                sb.append("- $label ($pkg): NOT INSTALLED\n")
            } else if (isOwner) {
                val blocked = dpm.isUninstallBlocked(admin, pkg)
                val hidden = dpm.isApplicationHidden(admin, pkg)
                sb.append("- $label ($pkg): Installed | UninstallBlocked=$blocked | Hidden=$hidden\n")
            } else {
                sb.append("- $label ($pkg): Installed (waiting for Device Owner)\n")
            }
        }
        packagesText.text = sb.toString().trimEnd()

        lockAllButton.isEnabled = isOwner
        toggleUnknownSourcesButton.isEnabled = isOwner

        if (isOwner) {
            val restrictions = dpm.getUserRestrictions(admin)
            val unknownBlocked = restrictions.getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, false)
            toggleUnknownSourcesButton.text = if (unknownBlocked) {
                "Allow Unknown Sources (Currently Blocked)"
            } else {
                "Block Unknown Sources (Sideloading)"
            }
        } else {
            toggleUnknownSourcesButton.text = "Block Unknown Sources (Requires Device Owner)"
        }

        updateUnlockUi(isOwner)
    }

    private fun updateUnlockUi(isOwner: Boolean) {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val requestedAt = prefs.getLong(keyUnlockRequestedAt, 0L)
        val durationDays = prefs.getLong(keyUnlockDurationDays, defaultCooldownDays)
        val cooldownMillis = TimeUnit.DAYS.toMillis(durationDays)

        if (!isOwner) {
            unlockStatusText.text = "Cooldown Unlock: Only applies when Device Owner is active."
            requestSixMonthButton.isEnabled = false
            requestOneYearButton.isEnabled = false
            completeUnlockButton.isEnabled = false
            return
        }

        if (requestedAt == 0L) {
            unlockStatusText.text = "Emergency Unlock: Inactive (6-month or 1-year timer required to remove protection)."
            requestSixMonthButton.isEnabled = true
            requestOneYearButton.isEnabled = true
            completeUnlockButton.isEnabled = false
        } else {
            val elapsed = System.currentTimeMillis() - requestedAt
            val remaining = cooldownMillis - elapsed
            if (remaining > 0) {
                val hours = TimeUnit.MILLISECONDS.toHours(remaining)
                val days = hours / 24
                val remHours = hours % 24
                unlockStatusText.text = "Unlock timer active (${durationDays}d): ${days}d ${remHours}h remaining before unlock is allowed."
                requestSixMonthButton.isEnabled = false
                requestOneYearButton.isEnabled = false
                completeUnlockButton.isEnabled = false
            } else {
                unlockStatusText.text = "Unlock timer finished (${durationDays}d). You may now remove Device Owner and unlock stubs."
                requestSixMonthButton.isEnabled = false
                requestOneYearButton.isEnabled = false
                completeUnlockButton.isEnabled = true
            }
        }
    }

    private fun lockAndHideTargets() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        var count = 0
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setUninstallBlocked(admin, pkg, true)
                dpm.setApplicationHidden(admin, pkg, true)
                count++
            }
        }
        Toast.makeText(this, "Locked & hid $count target package(s)", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun toggleUnknownSources() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val restrictions = dpm.getUserRestrictions(admin)
        val currentlyBlocked = restrictions.getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, false)
        if (currentlyBlocked) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        } else {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        }
        refreshUi()
    }

    private fun requestUnlock(days: Long) {
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .edit()
            .putLong(keyUnlockRequestedAt, System.currentTimeMillis())
            .putLong(keyUnlockDurationDays, days)
            .apply()
        Toast.makeText(this, "${days}-day unlock timer started", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    @Suppress("DEPRECATION")
    private fun completeUnlock() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val requestedAt = prefs.getLong(keyUnlockRequestedAt, 0L)
        val durationDays = prefs.getLong(keyUnlockDurationDays, defaultCooldownDays)
        val cooldownMillis = TimeUnit.DAYS.toMillis(durationDays)
        if (requestedAt == 0L || System.currentTimeMillis() - requestedAt < cooldownMillis) {
            Toast.makeText(this, "Unlock timer not complete", Toast.LENGTH_SHORT).show()
            return
        }

        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setApplicationHidden(admin, pkg, false)
                dpm.setUninstallBlocked(admin, pkg, false)
            }
        }
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        dpm.clearDeviceOwnerApp(packageName)
        prefs.edit().remove(keyUnlockRequestedAt).remove(keyUnlockDurationDays).apply()
        Toast.makeText(this, "Device Owner cleared and stubs unlocked", Toast.LENGTH_LONG).show()
        refreshUi()
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    pkg,
                    PackageManager.PackageInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
