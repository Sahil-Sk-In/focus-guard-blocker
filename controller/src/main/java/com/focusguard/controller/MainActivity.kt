package com.focusguard.controller

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val targetPackages = listOf(
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube",
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.garena.game.ffi" to "Free Fire India"
    )

    private val chromePackage = "com.android.chrome"
    private val defaultFamilyDns = "family.adguard-dns.com"

    private val prefsName = "focus_guard_prefs"
    private val keyUnlockRequestedAt = "unlock_requested_at"
    private val keyUnlockDurationDays = "unlock_duration_days"
    private val defaultCooldownDays = 180L

    private lateinit var dpm: DevicePolicyManager
    private lateinit var statusBadge: TextView
    private lateinit var statusDetailText: TextView
    private lateinit var packagesContainer: LinearLayout
    private lateinit var webGuardStatusText: TextView
    private lateinit var dnsHostInput: EditText
    private lateinit var unlockStatusText: TextView

    private lateinit var lockAllButton: Button
    private lateinit var applyChromePolicyButton: Button
    private lateinit var lockDnsButton: Button
    private lateinit var lockDnsSettingsOnlyButton: Button
    private lateinit var toggleUnknownSourcesButton: Button
    private lateinit var requestSixMonthButton: Button
    private lateinit var requestOneYearButton: Button
    private lateinit var completeUnlockButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }

        // 1. Header & Device Owner Status Card
        val headerCard = makeCard()
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "FocusGuard Controller"
            textSize = 20f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusBadge = TextView(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        headerRow.addView(title)
        headerRow.addView(statusBadge)

        statusDetailText = TextView(this).apply {
            textSize = 13.5f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setPadding(0, dp(10), 0, 0)
        }
        headerCard.addView(headerRow)
        headerCard.addView(statusDetailText)
        root.addView(headerCard, cardMargins())

        // 2. Protected Apps Card
        val packagesCard = makeCard()
        packagesCard.addView(makeSectionTitle("Protected Apps (Stubs & YouTube)"))
        packagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        packagesCard.addView(packagesContainer)
        root.addView(packagesCard, cardMargins())

        // 3. Web, Chrome & NSFW DNS Filter Card
        val webCard = makeCard()
        webCard.addView(makeSectionTitle("YouTube Web & NSFW Filter"))

        webGuardStatusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        dnsHostInput = EditText(this).apply {
            setText(defaultFamilyDns)
            hint = "Private DNS Host (e.g. family.adguard-dns.com)"
            textSize = 13.5f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#FFFFFF", "#CBD5E1", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        applyChromePolicyButton = makeStyledButton(
            label = "Lock Chrome (Block YouTube + SafeSearch + No Incognito)",
            bgColor = "#4F46E5",
            textColor = "#FFFFFF"
        ) { applyChromePolicies() }

        lockDnsButton = makeStyledButton(
            label = "Lock Private DNS (NSFW & Adult Filter)",
            bgColor = "#0284C7",
            textColor = "#FFFFFF"
        ) { lockPrivateDns() }

        lockDnsSettingsOnlyButton = makeStyledButton(
            label = "Lock Current Private DNS Setting (If Already Set)",
            bgColor = "#0369A1",
            textColor = "#FFFFFF"
        ) { lockPrivateDnsSettingsOnly() }

        webCard.addView(webGuardStatusText, buttonMargins())
        webCard.addView(dnsHostInput, buttonMargins())
        webCard.addView(applyChromePolicyButton, buttonMargins())
        webCard.addView(lockDnsButton, buttonMargins())
        webCard.addView(lockDnsSettingsOnlyButton, buttonMargins(bottomDp = 0))
        root.addView(webCard, cardMargins())

        // 4. Controls Card
        val controlsCard = makeCard()
        controlsCard.addView(makeSectionTitle("App & Install Controls"))

        lockAllButton = makeStyledButton(
            label = "Lock & Hide Target Apps (Stubs + YouTube)",
            bgColor = "#2563EB",
            textColor = "#FFFFFF"
        ) { lockAndHideTargets() }

        toggleUnknownSourcesButton = makeStyledButton(
            label = "Block Unknown Sources",
            bgColor = "#0F172A",
            textColor = "#FFFFFF"
        ) { toggleUnknownSources() }

        val refreshButton = makeStyledButton(
            label = "Refresh Status",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) { refreshUi() }

        controlsCard.addView(lockAllButton, buttonMargins())
        controlsCard.addView(toggleUnknownSourcesButton, buttonMargins())
        controlsCard.addView(refreshButton, buttonMargins(bottomDp = 0))
        root.addView(controlsCard, cardMargins())

        // 5. Emergency Unlock Timer Card
        val unlockCard = makeCard(borderColor = "#FCA5A5", bgColor = "#FFFBFB")
        unlockCard.addView(makeSectionTitle("Emergency Unlock Timer", color = "#991B1B"))

        unlockStatusText = TextView(this).apply {
            textSize = 13.5f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            background = makeRoundedBox("#FEF2F2", "#FECACA", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        requestSixMonthButton = makeStyledButton(
            label = "Start 6-Month Unlock Timer (180 Days)",
            bgColor = "#D97706",
            textColor = "#FFFFFF"
        ) { requestUnlock(180L) }

        requestOneYearButton = makeStyledButton(
            label = "Start 1-Year Unlock Timer (365 Days)",
            bgColor = "#B45309",
            textColor = "#FFFFFF"
        ) { requestUnlock(365L) }

        completeUnlockButton = makeStyledButton(
            label = "Complete Unlock (Remove Device Owner)",
            bgColor = "#DC2626",
            textColor = "#FFFFFF"
        ) { completeUnlock() }

        unlockCard.addView(unlockStatusText, buttonMargins())
        unlockCard.addView(requestSixMonthButton, buttonMargins())
        unlockCard.addView(requestOneYearButton, buttonMargins())
        unlockCard.addView(completeUnlockButton, buttonMargins(bottomDp = 0))
        root.addView(unlockCard, cardMargins(bottomDp = 0))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            isFillViewport = true
            addView(root)
        }

        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val topInset: Int
            val bottomInset: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sysBars = insets.getInsets(WindowInsets.Type.systemBars())
                topInset = sysBars.top
                bottomInset = sysBars.bottom
            } else {
                @Suppress("DEPRECATION")
                topInset = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottomInset = insets.systemWindowInsetBottom
            }
            v.setPadding(0, topInset, 0, bottomInset)
            insets
        }

        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        val admin = FocusAdminReceiver.getComponentName(this)

        if (isOwner) {
            statusBadge.text = "ACTIVE"
            statusBadge.setTextColor(Color.parseColor("#166534"))
            statusBadge.background = makeRoundedBox("#DCFCE7", "#86EFAC", 20)
            statusDetailText.text =
                "Device Owner is active. Settings and ADB uninstall are blocked."
        } else {
            statusBadge.text = "NOT ACTIVE"
            statusBadge.setTextColor(Color.parseColor("#991B1B"))
            statusBadge.background = makeRoundedBox("#FEE2E2", "#FCA5A5", 20)
            statusDetailText.text =
                "Setup steps:\n" +
                    "1. Install all stub APKs.\n" +
                    "2. Temporarily remove all Google/device accounts.\n" +
                    "3. Run in ADB or Shizuku shell:\n" +
                    "dpm set-device-owner $packageName/.FocusAdminReceiver\n" +
                    "4. Re-add accounts and enable protections below."
        }

        packagesContainer.removeAllViews()
        for ((index, entry) in targetPackages.withIndex()) {
            val (pkg, label) = entry
            val installed = isPackageInstalled(pkg)
            val statusLine: String
            val boxBg: String
            val boxBorder: String
            val badgeColor: String

            if (!installed) {
                statusLine = "Not installed"
                boxBg = "#F8FAFC"
                boxBorder = "#E2E8F0"
                badgeColor = "#64748B"
            } else if (isOwner) {
                val blocked = dpm.isUninstallBlocked(admin, pkg)
                val hidden = dpm.isApplicationHidden(admin, pkg)
                statusLine = "Installed • UninstallBlocked: $blocked • Hidden: $hidden"
                if (hidden) {
                    boxBg = "#F0FDF4"
                    boxBorder = "#BBF7D0"
                    badgeColor = "#166534"
                } else {
                    boxBg = "#FFFBEB"
                    boxBorder = "#FDE68A"
                    badgeColor = "#92400E"
                }
            } else {
                statusLine = "Installed (waiting for Device Owner)"
                boxBg = "#EFF6FF"
                boxBorder = "#BFDBFE"
                badgeColor = "#1E40AF"
            }

            val rowBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = makeRoundedBox(boxBg, boxBorder, 10)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val appNameView = TextView(this).apply {
                text = "$label ($pkg)"
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
            }
            val appStateView = TextView(this).apply {
                text = statusLine
                textSize = 12.5f
                setTextColor(Color.parseColor(badgeColor))
                setPadding(0, dp(3), 0, 0)
            }
            rowBox.addView(appNameView)
            rowBox.addView(appStateView)

            val bottomGap = if (index == targetPackages.lastIndex) 0 else 8
            packagesContainer.addView(rowBox, buttonMargins(bottomDp = bottomGap))
        }

        setButtonEnabled(lockAllButton, isOwner)
        setButtonEnabled(applyChromePolicyButton, isOwner)
        setButtonEnabled(lockDnsButton, isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        setButtonEnabled(lockDnsSettingsOnlyButton, isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        setButtonEnabled(toggleUnknownSourcesButton, isOwner)

        if (isOwner) {
            val restrictions = dpm.getUserRestrictions(admin)
            val unknownBlocked =
                restrictions.getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, false)
            toggleUnknownSourcesButton.text = if (unknownBlocked) {
                "Allow Unknown Sources (Currently Blocked)"
            } else {
                "Block Unknown Sources (Sideloading)"
            }

            val chromeBundle = dpm.getApplicationRestrictions(admin, chromePackage)
            val chromeLocked = chromeBundle.getBoolean("ForceGoogleSafeSearch", false)
            val dnsLocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                restrictions.getBoolean(UserManager.DISALLOW_CONFIG_PRIVATE_DNS, false)
            } else {
                false
            }
            val currentDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dpm.getGlobalPrivateDnsHost(admin) ?: "Auto / Not Set"
            } else {
                "Requires Android 10+"
            }
            webGuardStatusText.text =
                "Chrome Policy: ${if (chromeLocked) "LOCKED (SafeSearch + No Incognito + No YouTube)" else "Not applied"}\n" +
                    "Private DNS: $currentDns (${if (dnsLocked) "LOCKED" else "Unlocked"})"
        } else {
            toggleUnknownSourcesButton.text = "Block Unknown Sources (Requires Device Owner)"
            webGuardStatusText.text =
                "Requires Device Owner to enforce Chrome policies and lock Private DNS."
        }

        updateUnlockUi(isOwner)
    }

    private fun updateUnlockUi(isOwner: Boolean) {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val requestedAt = prefs.getLong(keyUnlockRequestedAt, 0L)
        val durationDays = prefs.getLong(keyUnlockDurationDays, defaultCooldownDays)
        val cooldownMillis = TimeUnit.DAYS.toMillis(durationDays)

        if (!isOwner) {
            unlockStatusText.text = "Only active when Device Owner is enabled."
            setButtonEnabled(requestSixMonthButton, false)
            setButtonEnabled(requestOneYearButton, false)
            setButtonEnabled(completeUnlockButton, false)
            return
        }

        if (requestedAt == 0L) {
            unlockStatusText.text =
                "Inactive. Protection stays permanent unless you start a 6-month (180d) or 1-year (365d) unlock timer."
            setButtonEnabled(requestSixMonthButton, true)
            setButtonEnabled(requestOneYearButton, true)
            setButtonEnabled(completeUnlockButton, false)
        } else {
            val elapsed = System.currentTimeMillis() - requestedAt
            val remaining = cooldownMillis - elapsed
            if (remaining > 0) {
                val hours = TimeUnit.MILLISECONDS.toHours(remaining)
                val days = hours / 24
                val remHours = hours % 24
                unlockStatusText.text =
                    "Unlock timer active (${durationDays}d): ${days}d ${remHours}h remaining before unlock is allowed."
                setButtonEnabled(requestSixMonthButton, false)
                setButtonEnabled(requestOneYearButton, false)
                setButtonEnabled(completeUnlockButton, false)
            } else {
                unlockStatusText.text =
                    "Unlock timer finished (${durationDays}d). You may now remove Device Owner and unlock everything."
                setButtonEnabled(requestSixMonthButton, false)
                setButtonEnabled(requestOneYearButton, false)
                setButtonEnabled(completeUnlockButton, true)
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
        Toast.makeText(this, "Locked & hid $count app(s)", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun applyChromePolicies() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val restrictions = Bundle().apply {
            putInt("IncognitoModeAvailability", 1)
            putBoolean("BrowserGuestModeEnabled", false)
            putBoolean("ForceGoogleSafeSearch", true)
            putInt("ForceYouTubeRestrict", 2)
            putString(
                "URLBlocklist",
                "[\"youtube.com\",\"m.youtube.com\",\"youtu.be\",\"youtube-nocookie.com\"]"
            )
        }
        dpm.setApplicationRestrictions(admin, chromePackage, restrictions)
        Toast.makeText(this, "Chrome policies applied", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun lockPrivateDns() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Private DNS lock requires Android 10+", Toast.LENGTH_SHORT).show()
            return
        }

        val host = dnsHostInput.text.toString().trim().ifEmpty { defaultFamilyDns }
        val result = dpm.setGlobalPrivateDnsModeSpecifiedHost(admin, host)
        if (result == DevicePolicyManager.PRIVATE_DNS_SET_NO_ERROR) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
            Toast.makeText(this, "Private DNS locked to $host", Toast.LENGTH_SHORT).show()
        } else {
            val reason = when (result) {
                DevicePolicyManager.PRIVATE_DNS_SET_ERROR_HOST_NOT_SERVING ->
                    "Host unreachable (check internet or try family.cloudflare-dns.com)"
                DevicePolicyManager.PRIVATE_DNS_SET_ERROR_FAILURE_SETTING ->
                    "System rejected DNS host"
                else -> "Error code $result"
            }
            Toast.makeText(this, "Private DNS failed: $reason", Toast.LENGTH_LONG).show()
        }
        refreshUi()
    }

    private fun lockPrivateDnsSettingsOnly() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Private DNS lock requires Android 10+", Toast.LENGTH_SHORT).show()
            return
        }
        dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        Toast.makeText(this, "Private DNS Settings locked (cannot be changed)", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun toggleUnknownSources() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val restrictions = dpm.getUserRestrictions(admin)
        val currentlyBlocked =
            restrictions.getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, false)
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
        dpm.setApplicationRestrictions(admin, chromePackage, Bundle())
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
            dpm.setGlobalPrivateDnsModeOpportunistic(admin)
        }
        dpm.clearDeviceOwnerApp(packageName)
        prefs.edit().remove(keyUnlockRequestedAt).remove(keyUnlockDurationDays).apply()
        Toast.makeText(this, "Device Owner cleared and all restrictions unlocked", Toast.LENGTH_LONG).show()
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

    private fun makeCard(
        bgColor: String = "#FFFFFF",
        borderColor: String = "#E2E8F0"
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makeRoundedBox(bgColor, borderColor, 14)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
    }

    private fun makeSectionTitle(text: String, color: String = "#0F172A"): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(color))
            setPadding(0, 0, 0, dp(10))
        }
    }

    private fun makeStyledButton(
        label: String,
        bgColor: String,
        textColor: String,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(textColor))
            background = makeRoundedBox(bgColor, bgColor, 10)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    private fun setButtonEnabled(button: Button, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) 1.0f else 0.45f
    }

    private fun makeRoundedBox(bgColor: String, borderColor: String, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(bgColor))
            setStroke(dp(1), Color.parseColor(borderColor))
        }
    }

    private fun cardMargins(bottomDp: Int = 14): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 0, 0, dp(bottomDp))
        }
    }

    private fun buttonMargins(bottomDp: Int = 8): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 0, 0, dp(bottomDp))
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
