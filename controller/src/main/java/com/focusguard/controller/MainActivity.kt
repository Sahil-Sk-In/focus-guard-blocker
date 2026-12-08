package com.focusguard.controller

import android.app.Activity
import android.app.TimePickerDialog
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val defaultFamilyDns = "family.cloudflare-dns.com"

    private lateinit var dpm: DevicePolicyManager
    private lateinit var statusBadge: TextView
    private lateinit var statusDetailText: TextView

    private lateinit var appsSwitch: Switch
    private lateinit var appsSubText: TextView
    private lateinit var browserSwitch: Switch
    private lateinit var dnsLockSwitch: Switch
    private lateinit var dnsSubText: TextView
    private lateinit var unknownSourcesSwitch: Switch

    private lateinit var customSitesInput: EditText
    private lateinit var saveSitesButton: Button
    private lateinit var dnsHostInput: EditText
    private lateinit var setDnsButton: Button

    private lateinit var nightScheduleSwitch: Switch
    private lateinit var nightSubText: TextView
    private lateinit var nightStartButton: Button
    private lateinit var nightEndButton: Button

    private lateinit var toggleAppsListButton: Button
    private lateinit var packagesCard: LinearLayout
    private lateinit var packagesContainer: LinearLayout
    private var showAppsStatus = false

    private lateinit var lockStatusText: TextView
    private lateinit var customDurationInput: EditText
    private lateinit var unitSpinner: Spinner
    private lateinit var startLockButton: Button
    private lateinit var lockUntilTimeButton: Button
    private lateinit var unlockProtectionsButton: Button
    private lateinit var requestRemoveOwnerButton: Button
    private lateinit var confirmRemoveOwnerButton: Button
    private lateinit var cancelRemoveOwnerButton: Button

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

        // 2. Focus Lock Timer Card
        val timerCard = makeCard(borderColor = "#93C5FD", bgColor = "#F8FAFF")
        timerCard.addView(makeSectionTitle("Focus Lock Timer", color = "#1E3A8A"))

        lockStatusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#1E293B"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            background = makeRoundedBox("#EFF6FF", "#BFDBFE", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val durationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customDurationInput = EditText(this).apply {
            setText("7")
            hint = "Amount"
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 14f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#FFFFFF", "#CBD5E1", 8)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f).apply {
                setMargins(0, 0, dp(6), 0)
            }
        }
        unitSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Minutes", "Hours", "Days")
            )
            setSelection(2)
            background = makeRoundedBox("#FFFFFF", "#CBD5E1", 8)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f).apply {
                setMargins(0, 0, dp(6), 0)
            }
        }
        startLockButton = makeStyledButton(
            label = "Lock",
            bgColor = "#2563EB",
            textColor = "#FFFFFF"
        ) { startDurationFocusLock() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        durationRow.addView(customDurationInput)
        durationRow.addView(unitSpinner)
        durationRow.addView(startLockButton)

        lockUntilTimeButton = makeStyledButton(
            label = "Lock Until Specific Time (e.g. 6:00 AM)",
            bgColor = "#1D4ED8",
            textColor = "#FFFFFF"
        ) { openTimePickerLock() }

        unlockProtectionsButton = makeStyledButton(
            label = "Unlock All Protections (Keep App)",
            bgColor = "#0F766E",
            textColor = "#FFFFFF"
        ) { handleUnlock(removeOwner = false) }

        requestRemoveOwnerButton = makeStyledButton(
            label = "Request Remove Device Owner (7-Day Cooldown)",
            bgColor = "#B91C1C",
            textColor = "#FFFFFF"
        ) { requestOwnerRemoval() }

        confirmRemoveOwnerButton = makeStyledButton(
            label = "Confirm Remove Device Owner",
            bgColor = "#DC2626",
            textColor = "#FFFFFF"
        ) { handleUnlock(removeOwner = true) }

        cancelRemoveOwnerButton = makeStyledButton(
            label = "Cancel Removal Request",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) { cancelOwnerRemoval() }

        timerCard.addView(lockStatusText, itemMargins())
        timerCard.addView(durationRow, itemMargins())
        timerCard.addView(lockUntilTimeButton, itemMargins())
        timerCard.addView(unlockProtectionsButton, itemMargins())
        timerCard.addView(requestRemoveOwnerButton, itemMargins())
        timerCard.addView(confirmRemoveOwnerButton, itemMargins())
        timerCard.addView(cancelRemoveOwnerButton, itemMargins(bottomDp = 0))
        root.addView(timerCard, cardMargins())

        // 3. Daily Auto-Night Schedule Card
        val nightCard = makeCard()
        nightCard.addView(makeSectionTitle("Daily Auto-Night Schedule"))

        val nightRow = makeToggleRow(
            title = "Auto-Lock Every Night",
            subtitle = "Automatically locks at start time and unlocks at end time"
        )
        nightScheduleSwitch = nightRow.first
        nightSubText = nightRow.second
        nightCard.addView(nightRow.third, itemMargins())

        val nightTimesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        nightStartButton = makeStyledButton(
            label = "Start: 9:00 PM",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) { pickNightTime(isStart = true) }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(6), 0)
            }
        }
        nightEndButton = makeStyledButton(
            label = "End: 6:00 AM",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) { pickNightTime(isStart = false) }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(6), 0, 0, 0)
            }
        }
        nightTimesRow.addView(nightStartButton)
        nightTimesRow.addView(nightEndButton)
        nightCard.addView(nightTimesRow)
        root.addView(nightCard, cardMargins())

        // 4. Protection Toggles & Custom Blocklist Card
        val togglesCard = makeCard()
        togglesCard.addView(makeSectionTitle("Protections & Custom Websites"))

        val appsRow = makeToggleRow(
            title = "Lock & Hide Target Apps",
            subtitle = "Instagram, YouTube, Venice AI & Free Fire"
        )
        appsSwitch = appsRow.first
        appsSubText = appsRow.second
        togglesCard.addView(appsRow.third, itemMargins())

        val browserRow = makeToggleRow(
            title = "Browser Safe Mode (Chrome & Brave)",
            subtitle = "Blocks YouTube, Venice & custom sites, SafeSearch, No Incognito/DoH"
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

        // Custom Website Blocklist row
        val sitesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customSitesInput = EditText(this).apply {
            setText(LockManager.prefs(this@MainActivity).getString(LockManager.KEY_CUSTOM_SITES, "") ?: "")
            hint = "Extra sites: reddit.com, x.com"
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#F8FAFC", "#CBD5E1", 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        saveSitesButton = makeStyledButton(
            label = "Save Sites",
            bgColor = "#4F46E5",
            textColor = "#FFFFFF"
        ) { saveCustomSites() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        sitesRow.addView(customSitesInput)
        sitesRow.addView(saveSitesButton)
        togglesCard.addView(sitesRow, itemMargins())

        // DNS Host row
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

        // 5. Collapsible Target Apps Status Button + Card (hidden by default)
        toggleAppsListButton = makeStyledButton(
            label = "Show Target Apps Status (${LockManager.targetPackages.size})",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) {
            showAppsStatus = !showAppsStatus
            packagesCard.visibility = if (showAppsStatus) View.VISIBLE else View.GONE
            toggleAppsListButton.text = if (showAppsStatus) {
                "Hide Target Apps Status"
            } else {
                "Show Target Apps Status (${LockManager.targetPackages.size})"
            }
        }
        root.addView(toggleAppsListButton, cardMargins())

        packagesCard = makeCard().apply {
            visibility = View.GONE
        }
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
        LockManager.clearExpiredHardRestrictions(this)
        refreshUi()
    }

    private fun refreshUi() {
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        val admin = FocusAdminReceiver.getComponentName(this)
        val timerActive = isOwner && LockManager.isTimerActive(this)

        if (isOwner) {
            statusBadge.text = if (timerActive) "LOCKED" else "ACTIVE"
            statusBadge.setTextColor(Color.parseColor("#166534"))
            statusBadge.background = makeRoundedBox("#DCFCE7", "#86EFAC", 20)
            statusDetailText.text = if (timerActive) {
                "Hard Lock active: Toggles, Date/Time, Safe Boot & ADB are locked until timer ends."
            } else {
                "Device Owner active. Start a timer or enable Night Schedule below."
            }
        } else {
            statusBadge.text = "INACTIVE"
            statusBadge.setTextColor(Color.parseColor("#991B1B"))
            statusBadge.background = makeRoundedBox("#FEE2E2", "#FCA5A5", 20)
            statusDetailText.text =
                "Run in ADB or Shizuku shell (after removing all accounts):\n" +
                    "dpm set-device-owner $packageName/.FocusAdminReceiver"
        }

        var installedCount = 0
        var hiddenCount = 0
        for ((pkg, _) in LockManager.targetPackages) {
            if (LockManager.isPackageInstalled(this, pkg)) {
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

        val browserLocked = isOwner && LockManager.browserPackages.any { pkg ->
            LockManager.isPackageInstalled(this, pkg) &&
                dpm.getApplicationRestrictions(admin, pkg).getBoolean("ForceGoogleSafeSearch", false)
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
            LockManager.applyBrowserPolicies(this, checked)
            Toast.makeText(
                this,
                if (checked) "Chrome & Brave policies locked" else "Browser policies cleared",
                Toast.LENGTH_SHORT
            ).show()
            refreshUi()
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

        setButtonEnabled(saveSitesButton, switchesEditable)
        customSitesInput.isEnabled = switchesEditable
        setButtonEnabled(
            setDnsButton,
            switchesEditable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        )
        dnsHostInput.isEnabled = switchesEditable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        // Night schedule UI
        val p = LockManager.prefs(this)
        val nightEnabled = p.getBoolean(LockManager.KEY_NIGHT_ENABLED, false)
        val sH = p.getInt(LockManager.KEY_NIGHT_START_HOUR, 21)
        val sM = p.getInt(LockManager.KEY_NIGHT_START_MIN, 0)
        val eH = p.getInt(LockManager.KEY_NIGHT_END_HOUR, 6)
        val eM = p.getInt(LockManager.KEY_NIGHT_END_MIN, 0)
        nightStartButton.text = "Start: ${formatTime(sH, sM)}"
        nightEndButton.text = "End: ${formatTime(eH, eM)}"
        nightSubText.text = if (nightEnabled) {
            "Active daily: ${formatTime(sH, sM)} → ${formatTime(eH, eM)}"
        } else {
            "Automatically locks at start time and unlocks at end time"
        }
        bindSwitch(nightScheduleSwitch, nightEnabled, switchesEditable) { checked ->
            p.edit().putBoolean(LockManager.KEY_NIGHT_ENABLED, checked).apply()
            LockManager.scheduleNightAlarms(this)
            refreshUi()
        }
        setButtonEnabled(nightStartButton, switchesEditable)
        setButtonEnabled(nightEndButton, switchesEditable)

        // Target Apps status list
        packagesContainer.removeAllViews()
        for ((index, entry) in LockManager.targetPackages.withIndex()) {
            val (pkg, label) = entry
            val installed = LockManager.isPackageInstalled(this, pkg)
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

            val bottomGap = if (index == LockManager.targetPackages.lastIndex) 0 else 8
            packagesContainer.addView(row, itemMargins(bottomDp = bottomGap))
        }

        updateTimerUi(isOwner)
    }

    private fun updateTimerUi(isOwner: Boolean) {
        val prefs = LockManager.prefs(this)
        val endAt = prefs.getLong(LockManager.KEY_LOCK_END_AT, 0L)
        val label = prefs.getString(LockManager.KEY_LOCK_LABEL, "") ?: ""

        if (!isOwner) {
            lockStatusText.text = "Activate Device Owner first to use Focus Lock."
            customDurationInput.isEnabled = false
            unitSpinner.isEnabled = false
            setButtonEnabled(startLockButton, false)
            setButtonEnabled(lockUntilTimeButton, false)
            setButtonEnabled(unlockProtectionsButton, false)
            requestRemoveOwnerButton.visibility = View.GONE
            confirmRemoveOwnerButton.visibility = View.GONE
            cancelRemoveOwnerButton.visibility = View.GONE
            return
        }

        val now = System.currentTimeMillis()
        val timerActive = endAt > now
        if (timerActive) {
            val remaining = endAt - now
            val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(remaining)
            val days = totalSeconds / 86400
            val hours = (totalSeconds % 86400) / 3600
            val mins = (totalSeconds % 3600) / 60
            val secs = totalSeconds % 60
            val timeStr = when {
                days > 0 -> "${days}d ${hours}h ${mins}m"
                hours > 0 -> "${hours}h ${mins}m"
                else -> "${mins}m ${secs}s"
            }
            val endFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(endAt))
            lockStatusText.text = "Locked ($label): $timeStr left\nUnlocks at: $endFmt"
            customDurationInput.isEnabled = false
            unitSpinner.isEnabled = false
            setButtonEnabled(startLockButton, false)
            setButtonEnabled(lockUntilTimeButton, false)
            setButtonEnabled(unlockProtectionsButton, false)
        } else {
            lockStatusText.text = if (endAt > 0L) {
                "Focus Lock finished ($label)! You can unlock now or start a new lock."
            } else {
                "No timer running. Pick Minutes / Hours / Days or a specific end time (e.g. 6:00 AM)."
            }
            customDurationInput.isEnabled = true
            unitSpinner.isEnabled = true
            setButtonEnabled(startLockButton, true)
            setButtonEnabled(lockUntilTimeButton, true)
            setButtonEnabled(unlockProtectionsButton, true)
        }

        // Device Owner removal always requires its own 7-day cooldown
        val removalReadyAt = prefs.getLong(LockManager.KEY_OWNER_REMOVAL_READY_AT, 0L)
        if (removalReadyAt == 0L) {
            requestRemoveOwnerButton.visibility = View.VISIBLE
            setButtonEnabled(requestRemoveOwnerButton, !timerActive)
            confirmRemoveOwnerButton.visibility = View.GONE
            cancelRemoveOwnerButton.visibility = View.GONE
        } else if (now < removalReadyAt) {
            val remHours = TimeUnit.MILLISECONDS.toHours(removalReadyAt - now)
            val d = remHours / 24
            val h = remHours % 24
            requestRemoveOwnerButton.visibility = View.GONE
            confirmRemoveOwnerButton.visibility = View.VISIBLE
            confirmRemoveOwnerButton.text = "Confirm Remove Device Owner (${d}d ${h}h left)"
            setButtonEnabled(confirmRemoveOwnerButton, false)
            cancelRemoveOwnerButton.visibility = View.VISIBLE
            setButtonEnabled(cancelRemoveOwnerButton, true)
        } else {
            requestRemoveOwnerButton.visibility = View.GONE
            confirmRemoveOwnerButton.visibility = View.VISIBLE
            confirmRemoveOwnerButton.text = "Confirm Remove Device Owner (Ready)"
            setButtonEnabled(confirmRemoveOwnerButton, !timerActive)
            cancelRemoveOwnerButton.visibility = View.VISIBLE
            setButtonEnabled(cancelRemoveOwnerButton, true)
        }
    }

    private fun startDurationFocusLock() {
        if (!dpm.isDeviceOwnerApp(packageName)) return
        val amount = customDurationInput.text.toString().trim().toLongOrNull()
        if (amount == null || amount <= 0L) {
            Toast.makeText(this, "Enter a valid number greater than 0", Toast.LENGTH_SHORT).show()
            return
        }

        val (millis, unitLabel) = when (unitSpinner.selectedItemPosition) {
            0 -> TimeUnit.MINUTES.toMillis(amount) to "${amount}m"
            1 -> TimeUnit.HOURS.toMillis(amount) to "${amount}h"
            else -> TimeUnit.DAYS.toMillis(amount) to "${amount}d"
        }
        if (millis > TimeUnit.DAYS.toMillis(3650)) {
            Toast.makeText(this, "Maximum duration is 3650 days", Toast.LENGTH_SHORT).show()
            return
        }

        LockManager.activateFocusLock(this, System.currentTimeMillis() + millis, unitLabel)
        Toast.makeText(this, "Focus Lock started ($unitLabel)", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun openTimePickerLock() {
        if (!dpm.isDeviceOwnerApp(packageName)) return
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                val endAt = LockManager.nextOccurrence(hourOfDay, minute)
                val label = "Until ${formatTime(hourOfDay, minute)}"
                LockManager.activateFocusLock(this, endAt, label)
                Toast.makeText(this, "Focus Lock started ($label)", Toast.LENGTH_SHORT).show()
                refreshUi()
            },
            6,
            0,
            false
        ).show()
    }

    private fun pickNightTime(isStart: Boolean) {
        val p = LockManager.prefs(this)
        val curH = if (isStart) p.getInt(LockManager.KEY_NIGHT_START_HOUR, 21) else p.getInt(LockManager.KEY_NIGHT_END_HOUR, 6)
        val curM = if (isStart) p.getInt(LockManager.KEY_NIGHT_START_MIN, 0) else p.getInt(LockManager.KEY_NIGHT_END_MIN, 0)
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                p.edit().apply {
                    if (isStart) {
                        putInt(LockManager.KEY_NIGHT_START_HOUR, hourOfDay)
                        putInt(LockManager.KEY_NIGHT_START_MIN, minute)
                    } else {
                        putInt(LockManager.KEY_NIGHT_END_HOUR, hourOfDay)
                        putInt(LockManager.KEY_NIGHT_END_MIN, minute)
                    }
                }.apply()
                LockManager.scheduleNightAlarms(this)
                refreshUi()
            },
            curH,
            curM,
            false
        ).show()
    }

    private fun saveCustomSites() {
        val sites = customSitesInput.text.toString().trim()
        LockManager.prefs(this).edit().putString(LockManager.KEY_CUSTOM_SITES, sites).apply()
        if (browserSwitch.isChecked) {
            LockManager.applyBrowserPolicies(this, true)
        }
        Toast.makeText(this, "Custom blocklist saved", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun requestOwnerRemoval() {
        val readyAt = System.currentTimeMillis() + LockManager.OWNER_REMOVAL_COOLDOWN_MS
        LockManager.prefs(this).edit()
            .putLong(LockManager.KEY_OWNER_REMOVAL_READY_AT, readyAt)
            .apply()
        Toast.makeText(this, "7-day cooldown started before Device Owner can be removed", Toast.LENGTH_LONG).show()
        refreshUi()
    }

    private fun cancelOwnerRemoval() {
        LockManager.prefs(this).edit()
            .remove(LockManager.KEY_OWNER_REMOVAL_READY_AT)
            .apply()
        Toast.makeText(this, "Device Owner removal request cancelled", Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun handleUnlock(removeOwner: Boolean) {
        val ok = LockManager.unlockAllProtections(this, removeOwner)
        if (!ok) {
            Toast.makeText(this, "Cannot unlock while Focus Lock timer is active", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(
            this,
            if (removeOwner) "Device Owner removed! You can uninstall FocusGuard now." else "All protections unlocked (Device Owner kept).",
            Toast.LENGTH_LONG
        ).show()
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
        for ((pkg, _) in LockManager.targetPackages) {
            if (LockManager.isPackageInstalled(this, pkg)) {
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

    private fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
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
