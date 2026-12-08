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
import android.text.InputType
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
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

    private val browserPackages = listOf(
        "com.android.chrome",
        "com.brave.browser"
    )
    private val defaultFamilyDns = "family.cloudflare-dns.com"

    private val prefsName = "focus_guard_prefs"
    private val keyLockEndAt = "lock_end_at"
    private val keyLockDays = "lock_days"

    private lateinit var dpm: DevicePolicyManager
    private lateinit var statusBadge: TextView
    private lateinit var statusDetailText: TextView

    private lateinit var appsSwitch: Switch
    private lateinit var appsSubText: TextView
    private lateinit var browserSwitch: Switch
    private lateinit var dnsLockSwitch: Switch
    private lateinit var dnsSubText: TextView
    private lateinit var unknownSourcesSwitch: Switch

    private lateinit var dnsHostInput: EditText
    private lateinit var setDnsButton: Button
    private lateinit var packagesContainer: LinearLayout

    private lateinit var lockStatusText: TextView
    private lateinit var customDaysInput: EditText
    private lateinit var startLockButton: Button
    private lateinit var unlockProtectionsButton: Button
    private lateinit var removeDeviceOwnerButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }

        // 1. Header Card
        val headerCard = makeCard()
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "FocusGuard"
            textSize = 21f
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
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setPadding(0, dp(8), 0, 0)
        }
        headerCard.addView(headerRow)
        headerCard.addView(statusDetailText)
        root.addView(headerCard, cardMargins())

        // 2. Focus Lock Timer Card (Custom Days: 7, 14, etc.)
        val timerCard = makeCard(borderColor = "#93C5FD", bgColor = "#F8FAFF")
        timerCard.addView(makeSectionTitle("Focus Lock Timer (Custom Days)", color = "#1E3A8A"))

        lockStatusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#1E293B"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            background = makeRoundedBox("#EFF6FF", "#BFDBFE", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val daysRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customDaysInput = EditText(this).apply {
            setText("7")
            hint = "Days (e.g. 7, 14)"
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 14f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#FFFFFF", "#CBD5E1", 8)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        startLockButton = makeStyledButton(
            label = "Start Focus Lock",
            bgColor = "#2563EB",
            textColor = "#FFFFFF"
        ) { startCustomFocusLock() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(11), dp(16), dp(11))
        }
        daysRow.addView(customDaysInput)
        daysRow.addView(startLockButton)

        unlockProtectionsButton = makeStyledButton(
            label = "Unlock All Protections (Keep App)",
            bgColor = "#0F766E",
            textColor = "#FFFFFF"
        ) { unlockAllProtections(removeOwner = false) }

        removeDeviceOwnerButton = makeStyledButton(
            label = "Remove Device Owner (Allow Uninstall)",
            bgColor = "#DC2626",
            textColor = "#FFFFFF"
        ) { unlockAllProtections(removeOwner = true) }

        timerCard.addView(lockStatusText, itemMargins())
        timerCard.addView(daysRow, itemMargins())
        timerCard.addView(unlockProtectionsButton, itemMargins())
        timerCard.addView(removeDeviceOwnerButton, itemMargins(bottomDp = 0))
        root.addView(timerCard, cardMargins())

        // 3. Protection Toggles Card
        val togglesCard = makeCard()
        togglesCard.addView(makeSectionTitle("Protections"))

        val appsRow = makeToggleRow(
            title = "Lock & Hide Target Apps",
            subtitle = "Hides & blocks uninstall for Instagram, YouTube & Free Fire"
        )
        appsSwitch = appsRow.first
        appsSubText = appsRow.second
        togglesCard.addView(appsRow.third, itemMargins())

        val browserRow = makeToggleRow(
            title = "Browser Safe Mode (Chrome & Brave)",
            subtitle = "Blocks YouTube, forces SafeSearch, disables Incognito & DoH bypass"
        )
        browserSwitch = browserRow.first
        togglesCard.addView(browserRow.third, itemMargins())

        val dnsRow = makeToggleRow(
            title = "Lock Private DNS Setting",
            subtitle = "Prevents changing Private DNS in Android Settings"
        )
        dnsLockSwitch = dnsRow.first
        dnsSubText = dnsRow.second
        togglesCard.addView(dnsRow.third, itemMargins())

        val unknownRow = makeToggleRow(
            title = "Block Unknown Sources",
            subtitle = "Blocks installing APKs outside Google Play Store"
        )
        unknownSourcesSwitch = unknownRow.first
        togglesCard.addView(unknownRow.third, itemMargins(bottomDp = 12))

        val dnsSetterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        dnsHostInput = EditText(this).apply {
            setText(defaultFamilyDns)
            hint = "family.cloudflare-dns.com"
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#F8FAFC", "#CBD5E1", 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        setDnsButton = makeStyledButton(
            label = "Set DNS",
            bgColor = "#0284C7",
            textColor = "#FFFFFF"
        ) { applyPrivateDnsHost() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(14), dp(9), dp(14), dp(9))
        }
        dnsSetterRow.addView(dnsHostInput)
        dnsSetterRow.addView(setDnsButton)
        togglesCard.addView(dnsSetterRow)

        root.addView(togglesCard, cardMargins())

        // 4. Target Apps Status Card
        val packagesCard = makeCard()
        packagesCard.addView(makeSectionTitle("Target Apps Status"))
        packagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        packagesCard.addView(packagesContainer)
        root.addView(packagesCard, cardMargins(bottomDp = 0))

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

    private fun isTimerActive(): Boolean {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val endAt = prefs.getLong(keyLockEndAt, 0L)
        return endAt > System.currentTimeMillis()
    }

    private fun refreshUi() {
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        val admin = FocusAdminReceiver.getComponentName(this)
        val timerActive = isOwner && isTimerActive()

        if (isOwner) {
            statusBadge.text = if (timerActive) "LOCKED" else "ACTIVE"
            statusBadge.setTextColor(Color.parseColor("#166534"))
            statusBadge.background = makeRoundedBox("#DCFCE7", "#86EFAC", 20)
            statusDetailText.text = if (timerActive) {
                "Focus Lock timer is running. Toggles & uninstall are locked until timer ends."
            } else {
                "Device Owner active. Set a custom days timer above to lock all switches."
            }
        } else {
            statusBadge.text = "INACTIVE"
            statusBadge.setTextColor(Color.parseColor("#991B1B"))
            statusBadge.background = makeRoundedBox("#FEE2E2", "#FCA5A5", 20)
            statusDetailText.text =
                "Run in ADB or Shizuku shell (after removing all accounts):\n" +
                    "dpm set-device-owner $packageName/.FocusAdminReceiver"
        }

        // Compute current states
        var installedCount = 0
        var hiddenCount = 0
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                installedCount++
                if (isOwner && dpm.isApplicationHidden(admin, pkg)) {
                    hiddenCount++
                }
            }
        }
        val allAppsLocked = isOwner && installedCount > 0 && hiddenCount == installedCount
        appsSubText.text = if (installedCount == 0) {
            "No target apps installed"
        } else {
            "$hiddenCount of $installedCount installed target app(s) locked & hidden"
        }

        val browserLocked = isOwner && browserPackages.any { pkg ->
            isPackageInstalled(pkg) && dpm.getApplicationRestrictions(admin, pkg)
                .getBoolean("ForceGoogleSafeSearch", false)
        }

        val restrictions = if (isOwner) dpm.getUserRestrictions(admin) else null
        val dnsLocked = isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (restrictions?.getBoolean(UserManager.DISALLOW_CONFIG_PRIVATE_DNS, false) == true)
        val currentDns = if (isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.getGlobalPrivateDnsHost(admin) ?: "Set in Settings / Auto"
        } else {
            "Android 10+ required"
        }
        dnsSubText.text = "Current: $currentDns"

        val unknownBlocked = isOwner &&
            (restrictions?.getBoolean(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, false) == true)

        val switchesEditable = isOwner && !timerActive
        bindSwitch(appsSwitch, allAppsLocked, switchesEditable) { checked ->
            setTargetAppsLocked(checked)
        }
        bindSwitch(browserSwitch, browserLocked, switchesEditable) { checked ->
            setBrowserPoliciesLocked(checked)
        }
        bindSwitch(
            dnsLockSwitch,
            dnsLocked,
            switchesEditable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) { checked ->
            setPrivateDnsSettingLocked(checked)
        }
        bindSwitch(unknownSourcesSwitch, unknownBlocked, switchesEditable) { checked ->
            setUnknownSourcesBlocked(checked)
        }

        setButtonEnabled(
            setDnsButton,
            switchesEditable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        )
        dnsHostInput.isEnabled = switchesEditable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        // Refresh Target Apps card
        packagesContainer.removeAllViews()
        for ((index, entry) in targetPackages.withIndex()) {
            val (pkg, label) = entry
            val installed = isPackageInstalled(pkg)
            val pillText: String
            val pillBg: String
            val pillTextColor: String

            if (!installed) {
                pillText = "Not Installed"
                pillBg = "#F1F5F9"
                pillTextColor = "#64748B"
            } else if (isOwner && dpm.isApplicationHidden(admin, pkg)) {
                pillText = "Locked & Hidden"
                pillBg = "#DCFCE7"
                pillTextColor = "#166534"
            } else {
                pillText = "Unlocked"
                pillBg = "#FEF3C7"
                pillTextColor = "#92400E"
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val nameView = TextView(this).apply {
                text = label
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val pillView = TextView(this).apply {
                text = pillText
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(pillTextColor))
                background = makeRoundedBox(pillBg, pillBg, 14)
                setPadding(dp(9), dp(3), dp(9), dp(3))
            }
            row.addView(nameView)
            row.addView(pillView)

            val bottomGap = if (index == targetPackages.lastIndex) 0 else 8
            packagesContainer.addView(row, itemMargins(bottomDp = bottomGap))
        }

        updateTimerUi(isOwner)
    }

    private fun updateTimerUi(isOwner: Boolean) {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val endAt = prefs.getLong(keyLockEndAt, 0L)
        val daysSet = prefs.getLong(keyLockDays, 0L)

        if (!isOwner) {
            lockStatusText.text = "Activate Device Owner first to use Focus Lock."
            customDaysInput.isEnabled = false
            setButtonEnabled(startLockButton, false)
            setButtonEnabled(unlockProtectionsButton, false)
            setButtonEnabled(removeDeviceOwnerButton, false)
            return
        }

        val now = System.currentTimeMillis()
        if (endAt > now) {
            val remaining = endAt - now
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(remaining)
            val days = totalMinutes / (60 * 24)
            val hours = (totalMinutes % (60 * 24)) / 60
            val mins = totalMinutes % 60
            lockStatusText.text =
                "Focus Lock active (${daysSet}d): ${days}d ${hours}h ${mins}m remaining.\nAll protections are locked until the timer finishes."
            customDaysInput.isEnabled = false
            setButtonEnabled(startLockButton, false)
            setButtonEnabled(unlockProtectionsButton, false)
            setButtonEnabled(removeDeviceOwnerButton, false)
        } else {
            lockStatusText.text = if (endAt > 0L) {
                "Focus Lock finished (${daysSet}d)! You can now unlock protections or start a new timer."
            } else {
                "No timer running. Enter days (e.g. 7, 14) and tap Start Focus Lock to lock all protections."
            }
            customDaysInput.isEnabled = true
            setButtonEnabled(startLockButton, true)
            setButtonEnabled(unlockProtectionsButton, true)
            setButtonEnabled(removeDeviceOwnerButton, true)
        }
    }

    private fun startCustomFocusLock() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val days = customDaysInput.text.toString().trim().toLongOrNull()
        if (days == null || days <= 0L || days > 3650L) {
            Toast.makeText(this, "Enter valid days (1 to 3650)", Toast.LENGTH_SHORT).show()
            return
        }

        // Turn on all protections and lock them until timer ends
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setUninstallBlocked(admin, pkg, true)
                dpm.setApplicationHidden(admin, pkg, true)
            }
        }
        val browserBundle = Bundle().apply {
            putInt("IncognitoModeAvailability", 1)
            putBoolean("BrowserGuestModeEnabled", false)
            putBoolean("ForceGoogleSafeSearch", true)
            putInt("ForceYouTubeRestrict", 2)
            putString("DnsOverHttpsMode", "off")
            putString(
                "URLBlocklist",
                "[\"youtube.com\",\"m.youtube.com\",\"youtu.be\",\"youtube-nocookie.com\"]"
            )
        }
        for (pkg in browserPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setApplicationRestrictions(admin, pkg, browserBundle)
            }
        }
        dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }

        val endAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .edit()
            .putLong(keyLockEndAt, endAt)
            .putLong(keyLockDays, days)
            .apply()

        Toast.makeText(this, "Focus Lock started for $days day(s)", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    @Suppress("DEPRECATION")
    private fun unlockAllProtections(removeOwner: Boolean) {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        if (isTimerActive()) {
            Toast.makeText(this, "Cannot unlock while Focus Lock timer is active", Toast.LENGTH_SHORT).show()
            return
        }

        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setApplicationHidden(admin, pkg, false)
                dpm.setUninstallBlocked(admin, pkg, false)
            }
        }
        for (pkg in browserPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setApplicationRestrictions(admin, pkg, Bundle())
            }
        }
        dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .edit()
            .remove(keyLockEndAt)
            .remove(keyLockDays)
            .apply()

        if (removeOwner) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dpm.setGlobalPrivateDnsModeOpportunistic(admin)
            }
            dpm.clearDeviceOwnerApp(packageName)
            Toast.makeText(this, "Device Owner removed! You can uninstall FocusGuard now.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "All protections unlocked (Device Owner kept).", Toast.LENGTH_SHORT).show()
        }
        refreshUi()
    }

    private fun bindSwitch(
        sw: Switch,
        checked: Boolean,
        enabled: Boolean,
        onToggle: (Boolean) -> Unit
    ) {
        sw.setOnCheckedChangeListener(null)
        sw.isChecked = checked
        sw.isEnabled = enabled
        sw.setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
    }

    private fun setTargetAppsLocked(lock: Boolean) {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return
        for ((pkg, _) in targetPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setUninstallBlocked(admin, pkg, lock)
                dpm.setApplicationHidden(admin, pkg, lock)
            }
        }
        Toast.makeText(
            this,
            if (lock) "Target apps locked & hidden" else "Target apps unlocked",
            Toast.LENGTH_SHORT
        ).show()
        refreshUi()
    }

    private fun setBrowserPoliciesLocked(lock: Boolean) {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        val restrictions = if (lock) {
            Bundle().apply {
                putInt("IncognitoModeAvailability", 1)
                putBoolean("BrowserGuestModeEnabled", false)
                putBoolean("ForceGoogleSafeSearch", true)
                putInt("ForceYouTubeRestrict", 2)
                putString("DnsOverHttpsMode", "off")
                putString(
                    "URLBlocklist",
                    "[\"youtube.com\",\"m.youtube.com\",\"youtu.be\",\"youtube-nocookie.com\"]"
                )
            }
        } else {
            Bundle()
        }

        for (pkg in browserPackages) {
            if (isPackageInstalled(pkg)) {
                dpm.setApplicationRestrictions(admin, pkg, restrictions)
            }
        }
        Toast.makeText(
            this,
            if (lock) "Chrome & Brave policies locked" else "Browser policies cleared",
            Toast.LENGTH_SHORT
        ).show()
        refreshUi()
    }

    private fun setPrivateDnsSettingLocked(lock: Boolean) {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        if (lock) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        } else {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
        Toast.makeText(
            this,
            if (lock) "Private DNS setting locked" else "Private DNS setting unlocked",
            Toast.LENGTH_SHORT
        ).show()
        refreshUi()
    }

    private fun applyPrivateDnsHost() {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return

        val host = dnsHostInput.text.toString().trim().ifEmpty { defaultFamilyDns }
        val result = dpm.setGlobalPrivateDnsModeSpecifiedHost(admin, host)
        if (result == DevicePolicyManager.PRIVATE_DNS_SET_NO_ERROR) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
            Toast.makeText(this, "Private DNS set & locked to $host", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "Device rejected direct DNS probe (code $result). Set in Settings then toggle 'Lock Private DNS Setting'.",
                Toast.LENGTH_LONG
            ).show()
        }
        refreshUi()
    }

    private fun setUnknownSourcesBlocked(block: Boolean) {
        val admin = FocusAdminReceiver.getComponentName(this)
        if (!dpm.isDeviceOwnerApp(packageName)) return

        if (block) {
            dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        } else {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        }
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

    private fun makeToggleRow(
        title: String,
        subtitle: String
    ): Triple<Switch, TextView, LinearLayout> {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(10), 0)
            }
        }
        val titleView = TextView(this).apply {
            text = title
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }
        val subView = TextView(this).apply {
            text = subtitle
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, dp(2), 0, 0)
        }
        textCol.addView(titleView)
        textCol.addView(subView)

        val sw = Switch(this)
        row.addView(textCol)
        row.addView(sw)
        return Triple(sw, subView, row)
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

    private fun itemMargins(bottomDp: Int = 8): LinearLayout.LayoutParams {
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
