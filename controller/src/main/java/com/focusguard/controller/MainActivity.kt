package com.focusguard.controller

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.UserManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val defaultFamilyDns = "family.cloudflare-dns.com"

    private lateinit var dpm: DevicePolicyManager
    private lateinit var statusBadge: TextView
    private lateinit var statusDetailText: TextView

    // Tab views
    private lateinit var tabShieldView: LinearLayout
    private lateinit var tabUsageView: LinearLayout
    private lateinit var tabUnlockView: LinearLayout
    private lateinit var tabSystemView: LinearLayout
    private lateinit var navShieldBtn: TextView
    private lateinit var navUsageBtn: TextView
    private lateinit var navUnlockBtn: TextView
    private lateinit var navSystemBtn: TextView
    private var currentTab = 0

    // Usage tab
    private lateinit var trackerAccessText: TextView
    private lateinit var trackerBatteryText: TextView
    private lateinit var usageDateText: TextView
    private lateinit var usagePrevDayBtn: Button
    private lateinit var usageNextDayBtn: Button
    private lateinit var usage7dBtn: Button
    private lateinit var usage30dBtn: Button
    private lateinit var sevenDayKpiText: TextView
    private lateinit var tradingChart: TradingChartView
    private lateinit var totalTimeText: TextView
    private lateinit var usageListContainer: LinearLayout
    private var selectedDayOffset: Int = 0
    private var selectedRangeDays: Int = 7
    private val uiHandler = Handler(Looper.getMainLooper())
    private val usageTicker = object : Runnable {
        override fun run() {
            if (currentTab == 1) {
                updateUsageTab()
                uiHandler.postDelayed(this, 2000L)
            }
        }
    }

    // Shield tab
    private lateinit var enableAllButton: Button
    private lateinit var appsSwitch: Switch
    private lateinit var appsSubText: TextView
    private lateinit var browserSwitch: Switch
    private lateinit var dnsLockSwitch: Switch
    private lateinit var dnsSubText: TextView
    private lateinit var hardeningSwitch: Switch
    private lateinit var customSitesInput: EditText
    private lateinit var addSitesButton: Button
    private lateinit var dnsHostInput: EditText
    private lateinit var setDnsButton: Button

    // Unlock tab
    private lateinit var unlockStatusText: TextView
    private lateinit var requestPolicyUnlockButton: Button
    private lateinit var requestOwnerRemoveButton: Button
    private lateinit var confirmUnlockButton: Button
    private lateinit var cancelUnlockButton: Button

    // System tab
    private lateinit var packagesContainer: LinearLayout
    private lateinit var logsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }

        // Top App Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#FFFFFF"))
            setPadding(dp(16), dp(12), dp(12), dp(12))
        }
        val appTitle = TextView(this).apply {
            text = "FocusGuard"
            textSize = 20f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusBadge = TextView(this).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        val menuButton = TextView(this).apply {
            text = "⋮"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#334155"))
            setPadding(dp(10), dp(2), dp(10), dp(2))
            setOnClickListener { openTopMenu(it) }
        }
        topBar.addView(appTitle)
        topBar.addView(statusBadge)
        topBar.addView(menuButton)

        val topDivider = View(this).apply {
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }

        val contentHost = FrameLayout(this).apply {
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }

        tabShieldView = buildShieldTab()
        tabUsageView = buildUsageTab()
        tabUnlockView = buildUnlockTab()
        tabSystemView = buildSystemTab()

        contentHost.addView(tabShieldView)
        contentHost.addView(tabUsageView)
        contentHost.addView(tabUnlockView)
        contentHost.addView(tabSystemView)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(contentHost)
        }

        val bottomDivider = View(this).apply {
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#FFFFFF"))
            setPadding(dp(8), dp(6), dp(8), dp(8))
        }
        navShieldBtn = makeNavItem("Shield") { switchTab(0) }
        navUsageBtn = makeNavItem("Usage") { switchTab(1) }
        navUnlockBtn = makeNavItem("Unlock") { switchTab(2) }
        navSystemBtn = makeNavItem("System") { switchTab(3) }
        bottomBar.addView(navShieldBtn)
        bottomBar.addView(navUsageBtn)
        bottomBar.addView(navUnlockBtn)
        bottomBar.addView(navSystemBtn)

        outer.addView(topBar)
        outer.addView(topDivider)
        outer.addView(scroll)
        outer.addView(bottomDivider)
        outer.addView(bottomBar)

        outer.setOnApplyWindowInsetsListener { v, insets ->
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

        setContentView(outer)
        switchTab(0)
    }

    private fun buildShieldTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val infoCard = makeCard()
        statusDetailText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setPadding(0, 0, 0, dp(10))
        }
        enableAllButton = makeStyledButton(
            label = "Enable All Protections",
            bgColor = "#2563EB",
            textColor = "#FFFFFF"
        ) {
            LockManager.enableAllProtections(this)
            Toast.makeText(this, "All policies enabled & locked", Toast.LENGTH_SHORT).show()
            refreshUi()
        }
        infoCard.addView(statusDetailText)
        infoCard.addView(enableAllButton)
        col.addView(infoCard, cardMargins())

        val togglesCard = makeCard()
        togglesCard.addView(makeSectionTitle("Active Policies (7-Day Wait to Disable)"))

        val appsRow = makeToggleRow(
            title = "Restricted Applications",
            subtitle = "Hide, block uninstall & auto-remove restricted packages"
        )
        appsSwitch = appsRow.first
        appsSubText = appsRow.second
        togglesCard.addView(appsRow.third, itemMargins())

        val browserRow = makeToggleRow(
            title = "Browser Content Policy",
            subtitle = "SafeSearch, URL blocklist & disable Incognito/DoH (Chrome & Brave)"
        )
        browserSwitch = browserRow.first
        togglesCard.addView(browserRow.third, itemMargins())

        val dnsRow = makeToggleRow(
            title = "Lock Private DNS Setting",
            subtitle = "Prevent modifying system Private DNS configuration"
        )
        dnsLockSwitch = dnsRow.first
        dnsSubText = dnsRow.second
        togglesCard.addView(dnsRow.third, itemMargins())

        val hardeningRow = makeToggleRow(
            title = "System Hardening",
            subtitle = "Lock ADB, Date/Time & Safe Boot"
        )
        hardeningSwitch = hardeningRow.first
        togglesCard.addView(hardeningRow.third, itemMargins(bottomDp = 0))
        col.addView(togglesCard, cardMargins())

        val customCard = makeCard()
        customCard.addView(makeSectionTitle("Web Filter & Network DNS"))

        val sitesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customSitesInput = EditText(this).apply {
            setText(LockManager.prefs(this@MainActivity).getString(LockManager.KEY_CUSTOM_SITES, "") ?: "")
            hint = "Add domains (e.g. reddit.com, x.com)"
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#F8FAFC", "#CBD5E1", 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        addSitesButton = makeStyledButton(
            label = "Add",
            bgColor = "#4F46E5",
            textColor = "#FFFFFF"
        ) { addCustomSites() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        sitesRow.addView(customSitesInput)
        sitesRow.addView(addSitesButton)
        customCard.addView(sitesRow, itemMargins())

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
        customCard.addView(dnsSetterRow)
        col.addView(customCard, cardMargins(bottomDp = 0))

        return col
    }

    private fun buildUnlockTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val unlockCard = makeCard(borderColor = "#FCA5A5", bgColor = "#FFFBFB")
        unlockCard.addView(makeSectionTitle("7-Day Sensitive Unlock", color = "#991B1B"))

        unlockStatusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setLineSpacing(dp(2).toFloat(), 1.15f)
            background = makeRoundedBox("#FEF2F2", "#FECACA", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        requestPolicyUnlockButton = makeStyledButton(
            label = "Request Policy Unlock (7-Day Wait)",
            bgColor = "#D97706",
            textColor = "#FFFFFF"
        ) { openRequestReasonDialog("policies") }

        requestOwnerRemoveButton = makeStyledButton(
            label = "Request Remove Device Owner (7-Day Wait)",
            bgColor = "#B91C1C",
            textColor = "#FFFFFF"
        ) { openRequestReasonDialog("owner") }

        confirmUnlockButton = makeStyledButton(
            label = "Confirm Unlock",
            bgColor = "#DC2626",
            textColor = "#FFFFFF"
        ) { executeUnlock() }

        cancelUnlockButton = makeStyledButton(
            label = "Cancel Unlock Request",
            bgColor = "#E2E8F0",
            textColor = "#0F172A"
        ) {
            LockManager.cancelUnlockRequest(this)
            Toast.makeText(this, "Unlock request cancelled", Toast.LENGTH_SHORT).show()
            refreshUi()
        }

        unlockCard.addView(unlockStatusText, itemMargins())
        unlockCard.addView(requestPolicyUnlockButton, itemMargins())
        unlockCard.addView(requestOwnerRemoveButton, itemMargins())
        unlockCard.addView(confirmUnlockButton, itemMargins())
        unlockCard.addView(cancelUnlockButton, itemMargins(bottomDp = 0))
        col.addView(unlockCard, cardMargins(bottomDp = 0))

        return col
    }

    private fun buildUsageTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val setupCard = makeCard()
        setupCard.addView(makeSectionTitle("Real-Time Usage Tracker (24/7)"))

        trackerAccessText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(6))
        }
        val accessBtn = makeStyledButton(
            label = "Enable Accessibility Tracker",
            bgColor = "#0284C7",
            textColor = "#FFFFFF"
        ) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        trackerBatteryText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(6))
        }
        val batteryBtn = makeStyledButton(
            label = "Allow Unrestricted Battery (24/7)",
            bgColor = "#0F766E",
            textColor = "#FFFFFF"
        ) {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        setupCard.addView(trackerAccessText)
        setupCard.addView(accessBtn, itemMargins())
        setupCard.addView(trackerBatteryText)
        setupCard.addView(batteryBtn)
        col.addView(setupCard, cardMargins())

        // Date Navigator Card (Date + Prev/Next Day buttons)
        val dateCard = makeCard()
        usageDateText = TextView(this).apply {
            textSize = 15.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(8))
        }
        val navDayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        usagePrevDayBtn = makeStyledButton("< Prev Day", "#E2E8F0", "#0F172A") {
            if (selectedDayOffset < 29) {
                selectedDayOffset++
                updateUsageTab()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(6), 0)
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
        }
        usageNextDayBtn = makeStyledButton("Next Day >", "#E2E8F0", "#0F172A") {
            if (selectedDayOffset > 0) {
                selectedDayOffset--
                updateUsageTab()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(6), 0, 0, 0)
            }
            setPadding(dp(10), dp(9), dp(10), dp(9))
        }
        navDayRow.addView(usagePrevDayBtn)
        navDayRow.addView(usageNextDayBtn)
        dateCard.addView(usageDateText)
        dateCard.addView(navDayRow)
        col.addView(dateCard, cardMargins())

        // Trading-Style Chart Card (7D / 30D)
        val chartCard = makeCard()
        val chartHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        chartHeader.addView(TextView(this).apply {
            text = "Screen Time Trend"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        usage7dBtn = makeStyledButton("7D", "#2563EB", "#FFFFFF") {
            selectedRangeDays = 7
            updateUsageTab()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dp(6), 0) }
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        usage30dBtn = makeStyledButton("30D", "#E2E8F0", "#0F172A") {
            selectedRangeDays = 30
            updateUsageTab()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        chartHeader.addView(usage7dBtn)
        chartHeader.addView(usage30dBtn)

        sevenDayKpiText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1E3A8A"))
            setPadding(0, 0, 0, dp(8))
        }
        tradingChart = TradingChartView(this) { idx, _ ->
            selectedDayOffset = (selectedRangeDays - 1 - idx).coerceIn(0, 29)
            updateUsageTab()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(185)
            )
        }
        chartCard.addView(chartHeader)
        chartCard.addView(sevenDayKpiText)
        chartCard.addView(tradingChart)
        col.addView(chartCard, cardMargins())

        // Selected Day Apps Breakdown Card (tap any app for its own graph & timeline)
        val statsCard = makeCard()
        statsCard.addView(makeSectionTitle("App Usage (Tap App for Graph & Timeline)"))

        totalTimeText = TextView(this).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        usageListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        statsCard.addView(totalTimeText, itemMargins())
        statsCard.addView(usageListContainer)
        col.addView(statsCard, cardMargins(bottomDp = 0))

        return col
    }

    private fun buildSystemTab(): LinearLayout {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val packagesCard = makeCard()
        packagesCard.addView(makeSectionTitle("Managed Applications"))
        packagesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        packagesCard.addView(packagesContainer)
        col.addView(packagesCard, cardMargins())

        val logsCard = makeCard()
        logsCard.addView(makeSectionTitle("Audit Log"))
        logsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        logsCard.addView(logsContainer)
        col.addView(logsCard, cardMargins(bottomDp = 0))

        return col
    }

    private fun switchTab(index: Int) {
        currentTab = index
        tabShieldView.visibility = if (index == 0) View.VISIBLE else View.GONE
        tabUsageView.visibility = if (index == 1) View.VISIBLE else View.GONE
        tabUnlockView.visibility = if (index == 2) View.VISIBLE else View.GONE
        tabSystemView.visibility = if (index == 3) View.VISIBLE else View.GONE

        styleNavItem(navShieldBtn, index == 0)
        styleNavItem(navUsageBtn, index == 1)
        styleNavItem(navUnlockBtn, index == 2)
        styleNavItem(navSystemBtn, index == 3)

        uiHandler.removeCallbacks(usageTicker)
        if (index == 1) {
            updateUsageTab()
            uiHandler.postDelayed(usageTicker, 2000L)
        }
    }

    private fun openTopMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 0, 0, "Policy Shield")
        popup.menu.add(0, 1, 1, "App Usage Tracker")
        popup.menu.add(0, 2, 2, "7-Day Unlock")
        popup.menu.add(0, 3, 3, "Managed Apps & Audit Log")
        popup.menu.add(0, 4, 4, "Refresh Status")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                0, 1, 2, 3 -> switchTab(item.itemId)
                4 -> refreshUi()
            }
            true
        }
        popup.show()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
        if (currentTab == 1) {
            uiHandler.removeCallbacks(usageTicker)
            uiHandler.postDelayed(usageTicker, 2000L)
        }
    }

    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(usageTicker)
    }

    private fun refreshUi() {
        val isOwner = dpm.isDeviceOwnerApp(packageName)
        val admin = FocusAdminReceiver.getComponentName(this)

        if (isOwner) {
            statusBadge.text = "PROTECTED"
            statusBadge.setTextColor(Color.parseColor("#166534"))
            statusBadge.background = makeRoundedBox("#DCFCE7", "#86EFAC", 20)
            statusDetailText.text =
                "Device Owner active. Disabling any active policy or removing Device Owner requires a 7-day request."
        } else {
            statusBadge.text = "INACTIVE"
            statusBadge.setTextColor(Color.parseColor("#991B1B"))
            statusBadge.background = makeRoundedBox("#FEE2E2", "#FCA5A5", 20)
            statusDetailText.text =
                "Device Owner inactive. Provision via ADB or Shizuku shell:\n" +
                    "dpm set-device-owner $packageName/.FocusAdminReceiver"
        }

        setButtonEnabled(enableAllButton, isOwner)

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
        val appsEnabled = isOwner &&
            (LockManager.prefs(this).getBoolean(LockManager.KEY_APPS_LOCK_ENABLED, false) ||
                (installedCount > 0 && hiddenCount == installedCount))
        appsSubText.text = if (installedCount == 0) {
            "Auto-remove active on new installs • 0 stubs installed"
        } else {
            "$hiddenCount of $installedCount managed app(s) restricted"
        }

        val browserEnabled = isOwner && LockManager.browserPackages.any { pkg ->
            LockManager.isPackageInstalled(this, pkg) &&
                dpm.getApplicationRestrictions(admin, pkg).getBoolean("ForceGoogleSafeSearch", false)
        }

        val restrictions = if (isOwner) dpm.getUserRestrictions(admin) else null
        val dnsLocked = isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (restrictions?.getBoolean(UserManager.DISALLOW_CONFIG_PRIVATE_DNS, false) == true)
        val currentDns = if (isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.getGlobalPrivateDnsHost(admin) ?: "System Settings / Automatic"
        } else {
            "Requires Android 10+"
        }
        dnsSubText.text = "Current: $currentDns"

        val hardeningEnabled = isOwner &&
            (restrictions?.getBoolean(UserManager.DISALLOW_DEBUGGING_FEATURES, false) == true) &&
            (restrictions.getBoolean(UserManager.DISALLOW_SAFE_BOOT, false))

        // Enabling is instant; disabling requires 7-day unlock request in Unlock tab
        bindPolicySwitch(appsSwitch, appsEnabled, isOwner) {
            LockManager.applyTargetAppsPolicy(this, true)
            refreshUi()
        }
        bindPolicySwitch(browserSwitch, browserEnabled, isOwner) {
            LockManager.applyBrowserPolicies(this, true)
            Toast.makeText(this, "Browser content policy enabled", Toast.LENGTH_SHORT).show()
            refreshUi()
        }
        bindPolicySwitch(
            dnsLockSwitch,
            dnsLocked,
            isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
                refreshUi()
            }
        }
        bindPolicySwitch(hardeningSwitch, hardeningEnabled, isOwner) {
            LockManager.applySystemHardening(this, true)
            Toast.makeText(this, "ADB, Date/Time & Safe Boot locked", Toast.LENGTH_SHORT).show()
            refreshUi()
        }

        setButtonEnabled(addSitesButton, isOwner)
        customSitesInput.isEnabled = isOwner
        setButtonEnabled(setDnsButton, isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dnsLocked)
        dnsHostInput.isEnabled = isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dnsLocked

        updateUnlockTab(isOwner)
        updateSystemTab(isOwner, admin)
        updateUsageTab()
    }

    private fun updateUsageTab() {
        val accessOn = isTrackerAccessibilityEnabled()
        trackerAccessText.text = "Accessibility Tracker: ${if (accessOn) "ACTIVE (Real-Time)" else "NOT ENABLED"}"
        trackerAccessText.setTextColor(Color.parseColor(if (accessOn) "#166534" else "#991B1B"))

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryFree = pm.isIgnoringBatteryOptimizations(packageName)
        trackerBatteryText.text = "24/7 Battery Mode: ${if (batteryFree) "UNRESTRICTED" else "OPTIMIZED (Tap below)"}"
        trackerBatteryText.setTextColor(Color.parseColor(if (batteryFree) "#166534" else "#92400E"))

        val selectedDateKey = AppTimeTracker.dateKeyForOffset(selectedDayOffset)
        usageDateText.text = AppTimeTracker.formatDateHeader(selectedDayOffset)
        setButtonEnabled(usagePrevDayBtn, selectedDayOffset < 29)
        setButtonEnabled(usageNextDayBtn, selectedDayOffset > 0)

        usage7dBtn.background = makeRoundedBox(
            if (selectedRangeDays == 7) "#2563EB" else "#E2E8F0",
            if (selectedRangeDays == 7) "#2563EB" else "#E2E8F0",
            8
        )
        usage7dBtn.setTextColor(Color.parseColor(if (selectedRangeDays == 7) "#FFFFFF" else "#0F172A"))
        usage30dBtn.background = makeRoundedBox(
            if (selectedRangeDays == 30) "#2563EB" else "#E2E8F0",
            if (selectedRangeDays == 30) "#2563EB" else "#E2E8F0",
            8
        )
        usage30dBtn.setTextColor(Color.parseColor(if (selectedRangeDays == 30) "#FFFFFF" else "#0F172A"))

        val trendData = AppTimeTracker.getLastNDaysSummary(this, selectedRangeDays)
        val rangeTotalMs = trendData.sumOf { it.totalMs }
        val dailyAvgMs = rangeTotalMs / selectedRangeDays.toLong()
        sevenDayKpiText.text =
            "${selectedRangeDays}D Total: ${AppTimeTracker.formatDuration(rangeTotalMs)}  •  Daily Avg: ${AppTimeTracker.formatDuration(dailyAvgMs)}"
        tradingChart.setData(trendData, selectedDateKey, useBarMode = false)

        val items = AppTimeTracker.getUsageForDay(this, selectedDateKey)
        val totalMs = items.sumOf { it.second }
        totalTimeText.text = "Total Screen Time: ${AppTimeTracker.formatDuration(totalMs)}"

        usageListContainer.removeAllViews()
        if (items.isEmpty()) {
            usageListContainer.addView(TextView(this).apply {
                text = "No foreground app usage recorded for this day."
                textSize = 13f
                setTextColor(Color.parseColor("#64748B"))
            })
        } else {
            val maxMs = items.first().second.coerceAtLeast(1L)
            for ((index, entry) in items.withIndex()) {
                val (pkg, ms) = entry
                val appName = AppTimeTracker.resolveAppName(this, pkg)
                val isLive = selectedDayOffset == 0 && pkg == AppTimeTracker.getActivePackage()

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    setOnClickListener {
                        startActivity(
                            Intent(this@MainActivity, AppDetailActivity::class.java).apply {
                                putExtra(AppDetailActivity.EXTRA_PKG, pkg)
                                putExtra(AppDetailActivity.EXTRA_OFFSET, selectedDayOffset)
                            }
                        )
                    }
                }
                val topLine = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                topLine.addView(TextView(this).apply {
                    text = if (isLive) "$appName (Live)" else appName
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                topLine.addView(TextView(this).apply {
                    text = "${AppTimeTracker.formatDuration(ms)}  ›"
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#1D4ED8"))
                })

                val pkgLine = TextView(this).apply {
                    text = pkg
                    textSize = 11f
                    setTextColor(Color.parseColor("#64748B"))
                    setPadding(0, dp(2), 0, dp(6))
                }

                val pct = ((ms * 100f) / maxMs).coerceIn(3f, 100f)
                val barBg = FrameLayout(this).apply {
                    background = makeRoundedBox("#E2E8F0", "#E2E8F0", 4)
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6))
                }
                val barFill = View(this).apply {
                    background = makeRoundedBox("#2563EB", "#2563EB", 4)
                    layoutParams = FrameLayout.LayoutParams(
                        ((resources.displayMetrics.widthPixels - dp(80)) * (pct / 100f)).toInt().coerceAtLeast(dp(8)),
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                barBg.addView(barFill)

                row.addView(topLine)
                row.addView(pkgLine)
                row.addView(barBg)

                val gap = if (index == items.lastIndex) 0 else 8
                usageListContainer.addView(row, itemMargins(bottomDp = gap))
            }
        }
    }

    private fun isTrackerAccessibilityEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabled.any {
            it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name == UsageTrackerService::class.java.name
        }
    }

    private fun bindPolicySwitch(
        sw: Switch,
        isCurrentlyOn: Boolean,
        isOwner: Boolean,
        onEnable: () -> Unit
    ) {
        sw.setOnCheckedChangeListener(null)
        sw.isChecked = isCurrentlyOn
        // Once ON, cannot be turned off directly — must use 7-day Unlock tab
        sw.isEnabled = isOwner && !isCurrentlyOn
        sw.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                onEnable()
            } else {
                refreshUi()
            }
        }
    }

    private fun updateUnlockTab(isOwner: Boolean) {
        if (!isOwner) {
            unlockStatusText.text = "Device Owner provisioning required."
            requestPolicyUnlockButton.visibility = View.GONE
            requestOwnerRemoveButton.visibility = View.GONE
            confirmUnlockButton.visibility = View.GONE
            cancelUnlockButton.visibility = View.GONE
            return
        }

        val p = LockManager.prefs(this)
        val readyAt = p.getLong(LockManager.KEY_UNLOCK_READY_AT, 0L)
        val type = p.getString(LockManager.KEY_UNLOCK_TYPE, "policies") ?: "policies"
        val now = System.currentTimeMillis()

        if (readyAt == 0L) {
            unlockStatusText.text =
                "No unlock request active. Any sensitive change requires a 7-day waiting period."
            requestPolicyUnlockButton.visibility = View.VISIBLE
            requestOwnerRemoveButton.visibility = View.VISIBLE
            setButtonEnabled(requestPolicyUnlockButton, true)
            setButtonEnabled(requestOwnerRemoveButton, true)
            confirmUnlockButton.visibility = View.GONE
            cancelUnlockButton.visibility = View.GONE
        } else if (now < readyAt) {
            val totalMins = TimeUnit.MILLISECONDS.toMinutes(readyAt - now)
            val d = totalMins / (60 * 24)
            val h = (totalMins % (60 * 24)) / 60
            val m = totalMins % 60
            val readyFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(readyAt))
            val label = if (type == "owner") "Remove Device Owner" else "Policy Unlock"
            unlockStatusText.text =
                "Pending: $label\nRemaining: ${d}d ${h}h ${m}m\nReady at: $readyFmt"
            requestPolicyUnlockButton.visibility = View.GONE
            requestOwnerRemoveButton.visibility = View.GONE
            confirmUnlockButton.visibility = View.VISIBLE
            confirmUnlockButton.text = "Confirm ($d d $h h remaining)"
            setButtonEnabled(confirmUnlockButton, false)
            cancelUnlockButton.visibility = View.VISIBLE
            setButtonEnabled(cancelUnlockButton, true)
        } else {
            val label = if (type == "owner") "Remove Device Owner" else "Policy Unlock"
            unlockStatusText.text = "7-day wait complete for: $label."
            requestPolicyUnlockButton.visibility = View.GONE
            requestOwnerRemoveButton.visibility = View.GONE
            confirmUnlockButton.visibility = View.VISIBLE
            confirmUnlockButton.text = if (type == "owner") "Confirm Remove Device Owner" else "Confirm Policy Unlock"
            setButtonEnabled(confirmUnlockButton, true)
            cancelUnlockButton.visibility = View.VISIBLE
            setButtonEnabled(cancelUnlockButton, true)
        }
    }

    private fun updateSystemTab(isOwner: Boolean, admin: android.content.ComponentName) {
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
                pillText = "Restricted"
                pillBg = "#DCFCE7"
                pillTextColor = "#166534"
            } else {
                pillText = "Active"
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

        logsContainer.removeAllViews()
        val logs = LockManager.getReasonLogs(this)
        if (logs.isEmpty()) {
            logsContainer.addView(TextView(this).apply {
                text = "No administrative events recorded."
                textSize = 13f
                setTextColor(Color.parseColor("#64748B"))
            })
        } else {
            for ((index, entry) in logs.take(20).withIndex()) {
                val box = TextView(this).apply {
                    text = entry
                    textSize = 12.5f
                    setTextColor(Color.parseColor("#334155"))
                    background = makeRoundedBox("#F8FAFC", "#E2E8F0", 10)
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                }
                val bottomGap = if (index == minOf(logs.lastIndex, 19)) 0 else 8
                logsContainer.addView(box, itemMargins(bottomDp = bottomGap))
            }
        }
    }

    private fun openRequestReasonDialog(type: String) {
        val pad = dp(16)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(8), pad, 0)
        }
        val prompt = TextView(this).apply {
            text = "Enter a reason (minimum 15 characters) for the Audit Log. A 7-day waiting period will begin."
            textSize = 13f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, 0, 0, dp(10))
        }
        val reasonBox = EditText(this).apply {
            hint = "Enter reason..."
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
            background = makeRoundedBox("#F8FAFC", "#CBD5E1", 8)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        container.addView(prompt)
        container.addView(reasonBox)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (type == "owner") "Request Remove Device Owner" else "Request Policy Unlock")
            .setView(container)
            .setPositiveButton("Start 7-Day Wait", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            val posBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            posBtn.setOnClickListener {
                val reason = reasonBox.text.toString().trim()
                if (reason.length < 15) {
                    reasonBox.error = "Minimum 15 characters required"
                    return@setOnClickListener
                }
                LockManager.startUnlockRequest(this, type, reason)
                Toast.makeText(this, "7-day wait started", Toast.LENGTH_LONG).show()
                dialog.dismiss()
                refreshUi()
            }
        }
        dialog.show()
    }

    private fun executeUnlock() {
        val ok = LockManager.executePendingUnlock(this)
        if (!ok) {
            Toast.makeText(this, "7-day waiting period is not complete yet", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Unlock completed", Toast.LENGTH_LONG).show()
        refreshUi()
    }

    private fun addCustomSites() {
        val input = customSitesInput.text.toString().trim()
        if (input.isEmpty()) return
        val existing = LockManager.prefs(this).getString(LockManager.KEY_CUSTOM_SITES, "") ?: ""
        val combined = listOf(existing, input)
            .flatMap { it.split(",", "\n", " ") }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")

        LockManager.prefs(this).edit().putString(LockManager.KEY_CUSTOM_SITES, combined).apply()
        customSitesInput.setText(combined)
        if (browserSwitch.isChecked) {
            LockManager.applyBrowserPolicies(this, true)
        }
        Toast.makeText(this, "Blocked domains updated", Toast.LENGTH_SHORT).show()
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
            Toast.makeText(this, "Private DNS locked to $host", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "DNS verification failed (code $result). Configure in System Settings, then lock the setting.",
                Toast.LENGTH_LONG
            ).show()
        }
        refreshUi()
    }

    private fun makeNavItem(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 13f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun styleNavItem(item: TextView, selected: Boolean) {
        if (selected) {
            item.setTextColor(Color.parseColor("#1D4ED8"))
            item.background = makeRoundedBox("#EFF6FF", "#BFDBFE", 10)
        } else {
            item.setTextColor(Color.parseColor("#64748B"))
            item.background = null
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
