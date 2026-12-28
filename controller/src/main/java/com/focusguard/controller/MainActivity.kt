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
import android.widget.HorizontalScrollView
import android.widget.ImageView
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
    private lateinit var usageSetupCard: LinearLayout
    private lateinit var trackerAccessText: TextView
    private lateinit var trackerBatteryText: TextView
    private lateinit var usageDateText: TextView
    private lateinit var usageDeltaText: TextView
    private lateinit var usagePrevDayBtn: TextView
    private lateinit var usageNextDayBtn: TextView
    private lateinit var usageDonutView: UsageDonutView
    private lateinit var usageLaunchesText: TextView
    private lateinit var usageAppsCountText: TextView
    private lateinit var usageRangeTitleText: TextView
    private lateinit var usageRangeSubText: TextView
    private lateinit var usage7dBtn: Button
    private lateinit var usage14dBtn: Button
    private lateinit var usage30dBtn: Button
    private lateinit var usageBarsScroll: HorizontalScrollView
    private lateinit var usageBarsRow: LinearLayout
    private lateinit var usageListContainer: LinearLayout
    private var selectedDayOffset: Int = 0
    private var selectedRangeDays: Int = 7
    private var showAllUsageApps: Boolean = false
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
    private lateinit var paymentPauseButton: Button
    private lateinit var appsSwitch: Switch
    private lateinit var appsSubText: TextView
    private lateinit var browserSwitch: Switch
    private lateinit var dnsLockSwitch: Switch
    private lateinit var dnsSubText: TextView
    private lateinit var hardeningSwitch: Switch
    private lateinit var selfProtectSwitch: Switch
    private lateinit var bedtimeSwitch: Switch
    private lateinit var bedtimeSubText: TextView
    private lateinit var bedtimeTimeBtn: Button
    private lateinit var bedtimeAppsBtn: Button
    private lateinit var bedtimeViewListBtn: Button
    private lateinit var customSitesInput: EditText
    private lateinit var addSitesButton: Button
    private lateinit var viewDomainsBtn: Button
    private lateinit var customPkgInput: EditText
    private lateinit var addPkgButton: Button
    private lateinit var viewPkgsBtn: Button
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
        paymentPauseButton = makeStyledButton(
            label = "Paytm / UPI Payment Pause (10m)",
            bgColor = "#0F766E",
            textColor = "#FFFFFF"
        ) { handlePaymentPauseClick() }
        infoCard.addView(statusDetailText)
        infoCard.addView(enableAllButton, itemMargins())
        infoCard.addView(paymentPauseButton)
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
            subtitle = "Lock Date/Time & Safe Boot"
        )
        hardeningSwitch = hardeningRow.first
        togglesCard.addView(hardeningRow.third, itemMargins())

        val selfProtectRow = makeToggleRow(
            title = "Force Stop & Tamper Guard",
            subtitle = "Disable Force Stop & block disabling Usage Tracker"
        )
        selfProtectSwitch = selfProtectRow.first
        togglesCard.addView(selfProtectRow.third, itemMargins(bottomDp = 0))
        col.addView(togglesCard, cardMargins())

        val bedtimeCard = makeCard()
        bedtimeCard.addView(makeSectionTitle("Bedtime Distraction Lock"))
        val bedtimeRow = makeToggleRow(
            title = "Scheduled Distraction Block",
            subtitle = "Blocks AI (Gemini, ChatGPT, Grok), Browsers, Spotify, Gaana, YouTube & Social"
        )
        bedtimeSwitch = bedtimeRow.first
        bedtimeSubText = bedtimeRow.second
        bedtimeCard.addView(bedtimeRow.third, itemMargins())

        bedtimeTimeBtn = makeStyledButton(
            label = "Change Bedtime Hours (10:00 PM - 6:00 AM)",
            bgColor = "#0F172A",
            textColor = "#FFFFFF"
        ) { openBedtimeTimePicker() }
        bedtimeCard.addView(bedtimeTimeBtn, itemMargins())

        bedtimeAppsBtn = makeStyledButton(
            label = "Add Extra Bedtime Apps",
            bgColor = "#334155",
            textColor = "#FFFFFF"
        ) { openExtraBedtimeAppsPicker() }
        bedtimeCard.addView(bedtimeAppsBtn, itemMargins())

        bedtimeViewListBtn = makeStyledButton(
            label = "View Blocked Bedtime Apps",
            bgColor = "#1E293B",
            textColor = "#FFFFFF"
        ) { openViewBedtimeBlockedDialog() }
        bedtimeCard.addView(bedtimeViewListBtn)
        col.addView(bedtimeCard, cardMargins())

        val customCard = makeCard()
        customCard.addView(makeSectionTitle("Web Filter, Custom Packages & DNS"))

        val sitesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customSitesInput = EditText(this).apply {
            hint = "Add domain (e.g. site.com)"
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
            label = "Block",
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

        viewDomainsBtn = makeStyledButton(
            label = "View All Blocked Domains",
            bgColor = "#312E81",
            textColor = "#FFFFFF"
        ) { openBlockedListDialog(isDomain = true) }
        customCard.addView(viewDomainsBtn, itemMargins())

        val pkgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        customPkgInput = EditText(this).apply {
            hint = "Add package ID (e.g. com.app.id)"
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setSingleLine(true)
            background = makeRoundedBox("#F8FAFC", "#CBD5E1", 8)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(8), 0)
            }
        }
        addPkgButton = makeStyledButton(
            label = "Block",
            bgColor = "#991B1B",
            textColor = "#FFFFFF"
        ) { addCustomPackages() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        pkgRow.addView(customPkgInput)
        pkgRow.addView(addPkgButton)
        customCard.addView(pkgRow, itemMargins())

        viewPkgsBtn = makeStyledButton(
            label = "View All Blocked Packages",
            bgColor = "#7F1D1D",
            textColor = "#FFFFFF"
        ) { openBlockedListDialog(isDomain = false) }
        customCard.addView(viewPkgsBtn, itemMargins())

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

        // Permission Setup Card (auto-hides once both Accessibility & Battery are enabled)
        usageSetupCard = makeCard()
        usageSetupCard.addView(makeSectionTitle("Usage Tracking Setup"))

        trackerAccessText = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(6))
        }
        val accessBtn = makeStyledButton(
            label = "Enable Usage Service",
            bgColor = "#1A73E8",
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

        usageSetupCard.addView(trackerAccessText)
        usageSetupCard.addView(accessBtn, itemMargins())
        usageSetupCard.addView(trackerBatteryText)
        usageSetupCard.addView(batteryBtn)
        col.addView(usageSetupCard, cardMargins())

        // 1. Hero Summary Card (Date + Donut + Quick Metrics)
        val heroCard = makeCard()
        val heroTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }

        usagePrevDayBtn = TextView(this).apply {
            text = "‹"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            gravity = Gravity.CENTER
            background = makeRoundedBox("#EEF2F8", "#EEF2F8", 99)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                setMargins(0, 0, dp(6), 0)
            }
            setOnClickListener {
                if (selectedDayOffset < 29) {
                    selectedDayOffset++
                    updateUsageTab()
                }
            }
        }

        usageDateText = TextView(this).apply {
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A73E8"))
            background = makeRoundedBox("#E3EDFD", "#E3EDFD", 99)
            setPadding(dp(11), dp(5), dp(11), dp(5))
        }

        usageNextDayBtn = TextView(this).apply {
            text = "›"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            gravity = Gravity.CENTER
            background = makeRoundedBox("#EEF2F8", "#EEF2F8", 99)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                setMargins(dp(6), 0, 0, 0)
            }
            setOnClickListener {
                if (selectedDayOffset > 0) {
                    selectedDayOffset--
                    updateUsageTab()
                }
            }
        }

        usageDeltaText = TextView(this).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#188038"))
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        heroTop.addView(usagePrevDayBtn)
        heroTop.addView(usageDateText)
        heroTop.addView(usageNextDayBtn)
        heroTop.addView(usageDeltaText)
        heroCard.addView(heroTop)

        val heroBody = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        usageDonutView = UsageDonutView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(128), dp(128)).apply {
                setMargins(0, 0, dp(14), 0)
            }
        }

        val statsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val launchesBox = makeMiniStatBox("App launches") { usageLaunchesText = it }
        val appsUsedBox = makeMiniStatBox("Apps used") { usageAppsCountText = it }

        statsCol.addView(launchesBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(8)) })
        statsCol.addView(appsUsedBox)

        heroBody.addView(usageDonutView)
        heroBody.addView(statsCol)
        heroCard.addView(heroBody)
        col.addView(heroCard, cardMargins())

        // 2. Daily History Card (7 / 14 / 30 Days with Duration + Clear Date on every bar)
        val historyCard = makeCard()
        usageRangeTitleText = TextView(this).apply {
            text = "Last 7 days"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
        }
        usageRangeSubText = TextView(this).apply {
            textSize = 11.5f
            setTextColor(Color.parseColor("#5F6672"))
            setPadding(0, dp(2), 0, dp(10))
        }
        historyCard.addView(usageRangeTitleText)
        historyCard.addView(usageRangeSubText)

        val segmented = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = makeRoundedBox("#EEF2F8", "#EEF2F8", 12)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        usage7dBtn = makeRangePillButton("7 Days") {
            selectedRangeDays = 7
            if (selectedDayOffset >= 7) selectedDayOffset = 0
            updateUsageTab()
        }
        usage14dBtn = makeRangePillButton("14 Days") {
            selectedRangeDays = 14
            if (selectedDayOffset >= 14) selectedDayOffset = 0
            updateUsageTab()
        }
        usage30dBtn = makeRangePillButton("30 Days") {
            selectedRangeDays = 30
            updateUsageTab()
        }
        segmented.addView(usage7dBtn)
        segmented.addView(usage14dBtn)
        segmented.addView(usage30dBtn)
        historyCard.addView(segmented, itemMargins(bottomDp = 10))

        usageBarsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        usageBarsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(usageBarsRow)
        }
        historyCard.addView(usageBarsScroll)
        col.addView(historyCard, cardMargins())

        // 3. Most Used Apps Card (with expandable Other apps)
        val appsCard = makeCard()
        val appsHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        appsHead.addView(TextView(this).apply {
            text = "Most used apps"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        appsHead.addView(TextView(this).apply {
            text = "Tap an app for details"
            textSize = 11.5f
            setTextColor(Color.parseColor("#5F6672"))
        })
        usageListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        appsCard.addView(appsHead)
        appsCard.addView(usageListContainer)
        col.addView(appsCard, cardMargins(bottomDp = 0))

        return col
    }

    private fun makeMiniStatBox(label: String, bindValue: (TextView) -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBox("#EEF2F8", "#EEF2F8", 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        box.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(Color.parseColor("#5F6672"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valView = TextView(this).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
        }
        bindValue(valView)
        box.addView(valView)
        return box
    }

    private fun makeRangePillButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            stateListAnimator = null
            setPadding(0, dp(6), 0, dp(6))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
        }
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
        LockManager.unlockDeveloperOptionsForBanking(this)
        LockManager.clearDnsLockIfAutomatic(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        if (dpm.isDeviceOwnerApp(packageName)) {
            val admin = FocusAdminReceiver.getComponentName(this)
            val browserActive = LockManager.browserPackages.any { bPkg ->
                LockManager.isPackageInstalled(this, bPkg) &&
                    dpm.getApplicationRestrictions(admin, bPkg).getBoolean("ForceGoogleSafeSearch", false)
            }
            if (browserActive) {
                LockManager.applyBrowserPolicies(this, true)
            }
        }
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
        paymentPauseButton.text = if (!isTrackerAccessibilityEnabled()) {
            "Re-enable Usage Tracker (After Payment)"
        } else {
            "Paytm / UPI Payment Pause (10m)"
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
        val um = getSystemService(Context.USER_SERVICE) as UserManager
        val dnsLocked = isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ((restrictions?.getBoolean(UserManager.DISALLOW_CONFIG_PRIVATE_DNS, false) == true) ||
                um.hasUserRestriction(UserManager.DISALLOW_CONFIG_PRIVATE_DNS))
        if (isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dnsLocked) {
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
        }
        val currentDns = if (isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            dpm.getGlobalPrivateDnsHost(admin) ?: "System Settings / Automatic"
        } else {
            "Requires Android 10+"
        }
        dnsSubText.text = "Current: $currentDns"

        val hardeningEnabled = isOwner &&
            (restrictions?.getBoolean(UserManager.DISALLOW_SAFE_BOOT, false) == true)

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
                Toast.makeText(this, "Private DNS setting locked", Toast.LENGTH_SHORT).show()
                refreshUi()
            }
        }
        bindPolicySwitch(hardeningSwitch, hardeningEnabled, isOwner) {
            LockManager.applySystemHardening(this, true)
            Toast.makeText(this, "Date/Time & Safe Boot locked", Toast.LENGTH_SHORT).show()
            refreshUi()
        }

        val selfProtectEnabled = ProtectionManager.isSelfProtectionEnabled(this)
        bindPolicySwitch(selfProtectSwitch, selfProtectEnabled, isOwner) {
            ProtectionManager.applySelfProtection(this, true)
            Toast.makeText(this, "Force Stop & Tamper Guard enabled", Toast.LENGTH_SHORT).show()
            refreshUi()
        }

        val bedtimeEnabled = ProtectionManager.isBedtimeEnabled(this)
        val bedtimeActiveNow = ProtectionManager.isBedtimeActiveNow(this)
        val startStr = ProtectionManager.formatMinutesOfDay(ProtectionManager.getBedtimeStartMin(this))
        val endStr = ProtectionManager.formatMinutesOfDay(ProtectionManager.getBedtimeEndMin(this))
        bedtimeSubText.text = if (bedtimeEnabled) {
            "Active $startStr - $endStr • AI, Browsers, Media & Social blocked"
        } else {
            "Schedule: $startStr - $endStr • Urgent apps stay open"
        }
        bedtimeTimeBtn.text = "Bedtime Hours: $startStr - $endStr"
        setButtonEnabled(bedtimeTimeBtn, !bedtimeActiveNow)
        val extraCount = ProtectionManager.getCustomBedtimePackages(this).size
        bedtimeAppsBtn.text = if (extraCount > 0) "Extra Bedtime Apps ($extraCount added)" else "Add Extra Bedtime Apps"
        setButtonEnabled(bedtimeAppsBtn, !bedtimeActiveNow)

        bedtimeSwitch.setOnCheckedChangeListener(null)
        bedtimeSwitch.isChecked = bedtimeEnabled
        bedtimeSwitch.isEnabled = !bedtimeActiveNow
        bedtimeSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (ProtectionManager.isBedtimeActiveNow(this)) {
                bedtimeSwitch.isChecked = true
                Toast.makeText(this, "Bedtime active right now. Unlocks at $endStr.", Toast.LENGTH_LONG).show()
                return@setOnCheckedChangeListener
            }
            if (isChecked && !isTrackerAccessibilityEnabled()) {
                bedtimeSwitch.isChecked = false
                Toast.makeText(this, "Enable FocusGuard Usage Tracker in Usage tab first", Toast.LENGTH_LONG).show()
                return@setOnCheckedChangeListener
            }
            ProtectionManager.setBedtimeConfig(
                this,
                isChecked,
                ProtectionManager.getBedtimeStartMin(this),
                ProtectionManager.getBedtimeEndMin(this)
            )
            if (isChecked && isOwner) {
                LockManager.applySystemHardening(this, true)
            }
            refreshUi()
        }

        setButtonEnabled(addSitesButton, isOwner)
        customSitesInput.isEnabled = isOwner
        setButtonEnabled(addPkgButton, isOwner)
        customPkgInput.isEnabled = isOwner
        val customDomCount = LockManager.getCustomBlockedDomains(this).size
        val totalDomCount = LockManager.getDefaultBlockedDomains().size + customDomCount
        viewDomainsBtn.text = "View All Blocked Domains ($totalDomCount)"
        val customPkgCount = LockManager.getCustomBlockedPackages(this).size
        val totalPkgCount = LockManager.targetPackages.size + ProtectionManager.autoRemoveDistractionPackages.size + customPkgCount
        viewPkgsBtn.text = "View All Blocked Packages ($totalPkgCount)"
        setButtonEnabled(setDnsButton, isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dnsLocked)
        dnsHostInput.isEnabled = isOwner && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dnsLocked

        updateUnlockTab(isOwner)
        updateSystemTab(isOwner, admin)
        updateUsageTab()
    }

    private fun updateUsageTab() {
        val accessOn = isTrackerAccessibilityEnabled()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryFree = pm.isIgnoringBatteryOptimizations(packageName)

        if (accessOn && batteryFree) {
            usageSetupCard.visibility = View.GONE
        } else {
            usageSetupCard.visibility = View.VISIBLE
            trackerAccessText.text = "Usage Service: ${if (accessOn) "ACTIVE" else "NOT ENABLED"}"
            trackerAccessText.setTextColor(Color.parseColor(if (accessOn) "#166534" else "#991B1B"))
            trackerBatteryText.text = "24/7 Battery Mode: ${if (batteryFree) "UNRESTRICTED" else "OPTIMIZED (Tap below)"}"
            trackerBatteryText.setTextColor(Color.parseColor(if (batteryFree) "#166534" else "#92400E"))
        }

        val selectedDateKey = AppTimeTracker.dateKeyForOffset(selectedDayOffset)
        usageDateText.text = AppTimeTracker.formatDateHeader(selectedDayOffset)
        usagePrevDayBtn.alpha = if (selectedDayOffset < 29) 1f else 0.38f
        usageNextDayBtn.alpha = if (selectedDayOffset > 0) 1f else 0.38f

        val items = AppTimeTracker.getUsageForDay(this, selectedDateKey)
        val totalMs = items.sumOf { it.second }
        val daySessions = AppTimeTracker.getSessionsForDay(this, selectedDateKey)

        // Compare with previous day
        val prevDayMs = if (selectedDayOffset < 29) {
            AppTimeTracker.getUsageForDay(this, AppTimeTracker.dateKeyForOffset(selectedDayOffset + 1))
                .sumOf { it.second }
        } else 0L
        val diffMs = totalMs - prevDayMs
        if (prevDayMs > 0L) {
            val sign = if (diffMs >= 0L) "↑" else "↓"
            val absStr = AppTimeTracker.formatDuration(kotlin.math.abs(diffMs))
            usageDeltaText.text = "$sign $absStr vs prev"
            usageDeltaText.setTextColor(Color.parseColor(if (diffMs <= 0L) "#188038" else "#D93025"))
        } else {
            usageDeltaText.text = ""
        }

        val palette = listOf(
            Color.parseColor("#EA4335"),
            Color.parseColor("#C13584"),
            Color.parseColor("#188038"),
            Color.parseColor("#1A73E8"),
            Color.parseColor("#00897B")
        )
        val otherColor = Color.parseColor("#7B3FE4")

        val donutSegs = mutableListOf<Pair<Int, Long>>()
        items.take(5).forEachIndexed { idx, (_, ms) ->
            donutSegs.add(palette[idx % palette.size] to ms)
        }
        if (items.size > 5) {
            donutSegs.add(otherColor to items.drop(5).sumOf { it.second })
        }
        usageDonutView.setData(donutSegs, AppTimeTracker.formatDuration(totalMs))
        usageLaunchesText.text = daySessions.size.toString()
        usageAppsCountText.text = items.size.toString()

        // Range pills styling
        styleRangePill(usage7dBtn, selectedRangeDays == 7)
        styleRangePill(usage14dBtn, selectedRangeDays == 14)
        styleRangePill(usage30dBtn, selectedRangeDays == 30)

        // Daily bars
        val trendData = AppTimeTracker.getLastNDaysSummary(this, selectedRangeDays)
        val rangeTotalMs = trendData.sumOf { it.totalMs }
        val dailyAvgMs = rangeTotalMs / selectedRangeDays.toLong()
        val firstDate = formatBarDate(trendData.firstOrNull()?.dateKey ?: selectedDateKey)
        val lastDate = formatBarDate(trendData.lastOrNull()?.dateKey ?: selectedDateKey)
        usageRangeTitleText.text = "Last $selectedRangeDays days"
        usageRangeSubText.text = "$firstDate – $lastDate  •  Avg ${AppTimeTracker.formatDuration(dailyAvgMs)}/day"

        val maxDayMs = trendData.maxOfOrNull { it.totalMs }?.coerceAtLeast(1L) ?: 1L
        usageBarsRow.removeAllViews()
        for ((idx, day) in trendData.withIndex()) {
            val isSelected = day.dateKey == selectedDateKey
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = if (isSelected) makeRoundedBox("#E3EDFD", "#E3EDFD", 12) else null
                setPadding(dp(3), dp(6), dp(3), dp(6))
                layoutParams = LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 0, dp(6), 0)
                }
                setOnClickListener {
                    selectedDayOffset = (selectedRangeDays - 1 - idx).coerceIn(0, 29)
                    updateUsageTab()
                }
            }

            col.addView(TextView(this).apply {
                text = formatShortHour(day.totalMs)
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(if (isSelected) "#1A73E8" else "#5F6672"))
                setPadding(0, 0, 0, dp(4))
            })

            val track = FrameLayout(this).apply {
                background = makeRoundedBox(
                    if (isSelected) "#D2E2FC" else "#EEF2F8",
                    if (isSelected) "#D2E2FC" else "#EEF2F8",
                    9
                )
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(72))
            }
            val pct = (day.totalMs.toFloat() / maxDayMs.toFloat()).coerceIn(0.06f, 1f)
            val fillHeight = if (day.totalMs == 0L) dp(3) else (dp(72) * pct).toInt().coerceAtLeast(dp(5))
            val fill = View(this).apply {
                background = makeRoundedBox(
                    if (isSelected) "#1A73E8" else "#96BCF7",
                    if (isSelected) "#1A73E8" else "#96BCF7",
                    9
                )
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    fillHeight,
                    Gravity.BOTTOM
                )
            }
            track.addView(fill)
            col.addView(track)

            col.addView(TextView(this).apply {
                text = formatBarDate(day.dateKey)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(if (isSelected) "#1A73E8" else "#5F6672"))
                setPadding(0, dp(5), 0, 0)
            })

            usageBarsRow.addView(col)
        }
        usageBarsScroll.post { usageBarsScroll.fullScroll(View.FOCUS_RIGHT) }

        // Apps list (top 5 + expandable Other apps)
        val opensByPkg = daySessions.groupingBy { it.pkg }.eachCount()
        usageListContainer.removeAllViews()
        if (items.isEmpty()) {
            usageListContainer.addView(TextView(this).apply {
                text = "No app usage recorded for this day."
                textSize = 13f
                setTextColor(Color.parseColor("#5F6672"))
            })
        } else {
            val maxMs = items.first().second.coerceAtLeast(1L)
            val primaryItems = items.take(5)
            val extraItems = if (items.size > 5) items.drop(5) else emptyList()

            primaryItems.forEachIndexed { idx, (pkg, ms) ->
                val color = palette[idx % palette.size]
                val opens = opensByPkg[pkg] ?: 1
                usageListContainer.addView(
                    createUsageAppRow(pkg, ms, maxMs, opens, color),
                    itemMargins(bottomDp = 8)
                )
            }

            if (extraItems.isNotEmpty()) {
                if (showAllUsageApps) {
                    extraItems.forEachIndexed { idx, (pkg, ms) ->
                        val color = palette[idx % palette.size]
                        val opens = opensByPkg[pkg] ?: 1
                        usageListContainer.addView(
                            createUsageAppRow(pkg, ms, maxMs, opens, color),
                            itemMargins(bottomDp = 8)
                        )
                    }
                }

                val otherMs = extraItems.sumOf { it.second }
                val toggleRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeRoundedBox("#FAFBFD", "#CFD7E6", 14)
                    setPadding(dp(10), dp(10), dp(12), dp(10))
                    setOnClickListener {
                        showAllUsageApps = !showAllUsageApps
                        updateUsageTab()
                    }
                }
                toggleRow.addView(TextView(this).apply {
                    text = if (showAllUsageApps) "−" else "+"
                    textSize = 16f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = makeRoundedBox("#7B3FE4", "#7B3FE4", 12)
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                        setMargins(0, 0, dp(12), 0)
                    }
                })
                toggleRow.addView(TextView(this).apply {
                    text = if (showAllUsageApps) "Hide extra apps" else "Other apps (${extraItems.size})"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#181C23"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                toggleRow.addView(TextView(this).apply {
                    text = if (showAllUsageApps) "Collapse ▴" else "${AppTimeTracker.formatDuration(otherMs)} ▾"
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#5F6672"))
                })
                usageListContainer.addView(toggleRow)
            }
        }
    }

    private fun createUsageAppRow(
        pkg: String,
        ms: Long,
        maxMs: Long,
        opens: Int,
        accentColor: Int
    ): LinearLayout {
        val appName = AppTimeTracker.resolveAppName(this, pkg)
        val isLive = selectedDayOffset == 0 && pkg == AppTimeTracker.getActivePackage()
        val colorHex = String.format("#%06X", 0xFFFFFF and accentColor)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBox("#F8FAFD", "#E4E8F0", 14)
            setPadding(dp(10), dp(10), dp(12), dp(10))
            setOnClickListener {
                startActivity(
                    Intent(this@MainActivity, AppDetailActivity::class.java).apply {
                        putExtra(AppDetailActivity.EXTRA_PKG, pkg)
                        putExtra(AppDetailActivity.EXTRA_OFFSET, selectedDayOffset)
                    }
                )
            }
        }

        row.addView(buildAppIconView(pkg, appName, colorHex))

        val mid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(12), 0, dp(8), 0)
            }
        }

        val topLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(5))
        }
        topLine.addView(TextView(this).apply {
            text = if (isLive) "$appName (Live) • ${opens} opens" else "$appName • ${opens} opens"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topLine.addView(TextView(this).apply {
            text = AppTimeTracker.formatDuration(ms)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#181C23"))
        })

        val pct = (ms.toFloat() / maxMs.toFloat()).coerceIn(0.04f, 1f)
        val barBg = FrameLayout(this).apply {
            background = makeRoundedBox("#EEF2F8", "#EEF2F8", 99)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6))
        }
        val maxBarWidth = (resources.displayMetrics.widthPixels - dp(156)).coerceAtLeast(dp(60))
        val barFill = View(this).apply {
            background = makeRoundedBox(colorHex, colorHex, 99)
            layoutParams = FrameLayout.LayoutParams(
                (maxBarWidth * pct).toInt().coerceAtLeast(dp(8)),
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        barBg.addView(barFill)

        mid.addView(topLine)
        mid.addView(barBg)
        row.addView(mid)

        row.addView(TextView(this).apply {
            text = "›"
            textSize = 16f
            setTextColor(Color.parseColor("#5F6672"))
        })
        return row
    }

    private fun buildAppIconView(pkg: String, appName: String, fallbackColorHex: String): View {
        try {
            val drawable = packageManager.getApplicationIcon(pkg)
            return ImageView(this).apply {
                setImageDrawable(drawable)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            }
        } catch (_: Exception) {
            val initials = appName.trim().take(2).uppercase(Locale.getDefault()).ifEmpty { "AP" }
            return TextView(this).apply {
                text = initials
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = makeRoundedBox(fallbackColorHex, fallbackColorHex, 12)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            }
        }
    }

    private fun styleRangePill(btn: Button, selected: Boolean) {
        val bg = if (selected) "#FFFFFF" else "#EEF2F8"
        val fg = if (selected) "#1A73E8" else "#5F6672"
        btn.background = makeRoundedBox(bg, bg, 9)
        btn.setTextColor(Color.parseColor(fg))
    }

    private fun formatShortHour(ms: Long): String {
        val mins = ms / 60000L
        return if (mins >= 60L) {
            String.format(Locale.US, "%.1fh", mins / 60f)
        } else {
            "${mins}m"
        }
    }

    private fun formatBarDate(dateKey: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("d MMM", Locale.getDefault())
            val d = inFmt.parse(dateKey)
            if (d != null) outFmt.format(d) else dateKey
        } catch (_: Exception) {
            dateKey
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
            if (installed && isOwner) {
                val delBtn = makeStyledButton("Delete", "#FEE2E2", "#991B1B") {
                    AlertDialog.Builder(this)
                        .setTitle("Uninstall $label?")
                        .setMessage("This will unblock and uninstall $pkg immediately.")
                        .setPositiveButton("Uninstall") { _, _ ->
                            LockManager.uninstallPackage(this, pkg)
                            Toast.makeText(this, "Uninstalling $label...", Toast.LENGTH_SHORT).show()
                            uiHandler.postDelayed({ refreshUi() }, 1200L)
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }.apply {
                    textSize = 11.5f
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(dp(8), 0, 0, 0) }
                }
                row.addView(delBtn)
            }

            val bottomGap = if (index == LockManager.targetPackages.lastIndex) 0 else 8
            packagesContainer.addView(row, itemMargins(bottomDp = bottomGap))
        }

        val installedTargets = LockManager.targetPackages.filter { (pkg, _) ->
            LockManager.isPackageInstalled(this, pkg)
        }
        if (isOwner && installedTargets.isNotEmpty()) {
            val removeAllStubsBtn = makeStyledButton(
                label = "Unlock & Delete All Installed (${installedTargets.size})",
                bgColor = "#DC2626",
                textColor = "#FFFFFF"
            ) {
                AlertDialog.Builder(this)
                    .setTitle("Delete All Installed Stubs?")
                    .setMessage("This will immediately unlock and uninstall all ${installedTargets.size} installed package(s) without disabling any FocusGuard protections.")
                    .setPositiveButton("Delete All") { _, _ ->
                        for ((pkg, _) in installedTargets) {
                            LockManager.uninstallPackage(this, pkg)
                        }
                        Toast.makeText(this, "Uninstalling ${installedTargets.size} package(s)...", Toast.LENGTH_LONG).show()
                        uiHandler.postDelayed({ refreshUi() }, 1500L)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            packagesContainer.addView(removeAllStubsBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(12), 0, 0) })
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
        val domains = input.split(",", "\n", " ")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && !it.contains("\"") && !it.contains("\\") }
        if (domains.isEmpty()) return

        confirmThreeSteps(
            title = "Block Domain",
            itemLabel = domains.joinToString(", "),
            actionDesc = "Once blocked, removing this domain requires a 3-step confirmation and a 7-day wait."
        ) {
            LockManager.addCustomBlockedDomains(this, domains)
            customSitesInput.setText("")
            LockManager.applyBrowserPolicies(this, true)
            Toast.makeText(this, "Domain(s) blocked & locked for 7 days", Toast.LENGTH_SHORT).show()
            refreshUi()
        }
    }

    private fun addCustomPackages() {
        val input = customPkgInput.text.toString().trim()
        if (input.isEmpty()) return
        val pkgs = input.split(",", "\n", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != packageName }
        if (pkgs.isEmpty()) return

        confirmThreeSteps(
            title = "Block App Package",
            itemLabel = pkgs.joinToString(", "),
            actionDesc = "Installed packages will be auto-uninstalled (or hidden & locked as fallback). Removing takes 7 days."
        ) {
            LockManager.addCustomBlockedPackages(this, pkgs)
            customPkgInput.setText("")
            for (p in pkgs) {
                if (LockManager.isPackageInstalled(this, p)) {
                    ProtectionManager.enforcePackageBlockAndUninstall(this, p, "Custom package blocked")
                }
            }
            Toast.makeText(this, "Package(s) blocked & locked for 7 days", Toast.LENGTH_SHORT).show()
            refreshUi()
        }
    }

    private fun confirmThreeSteps(
        title: String,
        itemLabel: String,
        actionDesc: String,
        onConfirmed: () -> Unit
    ) {
        AlertDialog.Builder(this)
            .setTitle("$title (Step 1 of 3)")
            .setMessage("Target: $itemLabel\n\n$actionDesc")
            .setPositiveButton("Continue (1/3)") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("$title (Step 2 of 3)")
                    .setMessage("Are you sure? This will be locked with a 7-day cooldown.\n\nTarget: $itemLabel")
                    .setPositiveButton("Yes, Continue (2/3)") { _, _ ->
                        AlertDialog.Builder(this)
                            .setTitle("$title (Final Step 3 of 3)")
                            .setMessage("Final confirmation to apply 7-day lock for:\n$itemLabel")
                            .setPositiveButton("Confirm & Lock (3/3)") { _, _ ->
                                onConfirmed()
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openBlockedListDialog(isDomain: Boolean) {
        val builtIn = if (isDomain) {
            LockManager.getDefaultBlockedDomains()
        } else {
            (LockManager.targetPackages.map { it.first } + ProtectionManager.autoRemoveDistractionPackages).distinct()
        }
        val custom = if (isDomain) {
            LockManager.getCustomBlockedDomains(this)
        } else {
            LockManager.getCustomBlockedPackages(this)
        }

        val allItems = custom.map { it to true } + builtIn.map { it to false }

        val listView = android.widget.ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            dividerHeight = dp(8)
            setBackgroundColor(Color.parseColor("#F4F6FB"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            clipToPadding = false
        }
        lateinit var dialog: AlertDialog

        val adapter = object : android.widget.BaseAdapter() {
            override fun getCount(): Int = allItems.size
            override fun getItem(position: Int): Any = allItems[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
                val (item, isCustom) = allItems[position]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeRoundedBox("#FFFFFF", "#E2E8F0", 14)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                if (!isDomain) {
                    val appName = AppTimeTracker.resolveAppName(this@MainActivity, item)
                    row.addView(buildAppIconView(item, appName, "#334155"))
                } else {
                    val globeIcon = TextView(this@MainActivity).apply {
                        text = "WEB"
                        textSize = 10f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#4338CA"))
                        gravity = Gravity.CENTER
                        background = makeRoundedBox("#EEF2FF", "#C7D2FE", 10)
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    }
                    row.addView(globeIcon)
                }
                val textCol = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dp(10), 0, dp(8), 0)
                    }
                }
                val primaryText = TextView(this@MainActivity).apply {
                    text = if (isDomain) item else AppTimeTracker.resolveAppName(this@MainActivity, item)
                    textSize = 13.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    maxLines = 1
                }
                textCol.addView(primaryText)
                if (!isDomain) {
                    val subPkg = TextView(this@MainActivity).apply {
                        text = item
                        textSize = 11f
                        setTextColor(Color.parseColor("#64748B"))
                        maxLines = 1
                    }
                    textCol.addView(subPkg)
                }
                row.addView(textCol)

                if (!isCustom) {
                    val tag = TextView(this@MainActivity).apply {
                        text = "Built-in"
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#991B1B"))
                        background = makeRoundedBox("#FEE2E2", "#FECACA", 10)
                        setPadding(dp(8), dp(3), dp(8), dp(3))
                    }
                    row.addView(tag)
                } else {
                    val readyAt = LockManager.getRemoveItemReadyAt(this@MainActivity, isDomain, item)
                    val now = System.currentTimeMillis()
                    val btnText = when {
                        readyAt == 0L -> "Remove"
                        now < readyAt -> {
                            val d = TimeUnit.MILLISECONDS.toDays(readyAt - now)
                            val h = TimeUnit.MILLISECONDS.toHours(readyAt - now) % 24
                            "${d}d ${h}h left"
                        }
                        else -> "Confirm Remove"
                    }
                    val actionBtn = TextView(this@MainActivity).apply {
                        text = btnText
                        textSize = 11f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        background = makeRoundedBox(
                            when {
                                readyAt == 0L -> "#D97706"
                                now < readyAt -> "#64748B"
                                else -> "#DC2626"
                            },
                            "#00000000",
                            10
                        )
                        setPadding(dp(10), dp(5), dp(10), dp(5))
                        setOnClickListener {
                            when {
                                readyAt == 0L -> {
                                    confirmThreeSteps(
                                        title = if (isDomain) "Remove Domain" else "Remove Package",
                                        itemLabel = item,
                                        actionDesc = "Removing this requires a 7-day waiting period."
                                    ) {
                                        LockManager.requestRemoveCustomItem(this@MainActivity, isDomain, item, "User requested removal")
                                        Toast.makeText(this@MainActivity, "7-day wait started for $item", Toast.LENGTH_LONG).show()
                                        dialog.dismiss()
                                        openBlockedListDialog(isDomain)
                                    }
                                }
                                now < readyAt -> {
                                    AlertDialog.Builder(this@MainActivity)
                                        .setTitle("7-Day Wait Pending")
                                        .setMessage("Still waiting to remove: $item\n\nCancel removal request?")
                                        .setPositiveButton("Keep Blocked (Cancel Request)") { _, _ ->
                                            LockManager.cancelRemoveItemRequest(this@MainActivity, isDomain, item)
                                            dialog.dismiss()
                                            openBlockedListDialog(isDomain)
                                        }
                                        .setNegativeButton("Close", null)
                                        .show()
                                }
                                else -> {
                                    LockManager.executeRemoveCustomItem(this@MainActivity, isDomain, item)
                                    Toast.makeText(this@MainActivity, "Removed $item", Toast.LENGTH_SHORT).show()
                                    dialog.dismiss()
                                    refreshUi()
                                }
                            }
                        }
                    }
                    row.addView(actionBtn)
                }
                return row
            }
        }
        listView.adapter = adapter

        dialog = AlertDialog.Builder(this)
            .setTitle(if (isDomain) "Blocked Domains (${allItems.size})" else "Blocked App Packages (${allItems.size})")
            .setView(listView)
            .setPositiveButton("Close", null)
            .show()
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

    private fun handlePaymentPauseClick() {
        if (!isTrackerAccessibilityEnabled()) {
            startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Paytm / UPI Payment Pause")
            .setMessage("Apps like Paytm block payments while Accessibility is ON.\n\nTap 'Open Accessibility' to turn OFF FocusGuard Usage Tracker for 10 minutes, complete your payment, then turn it back ON.")
            .setPositiveButton("Open Accessibility (10m Pause)") { _, _ ->
                ProtectionManager.startPaymentPause(this)
                Toast.makeText(this, "10-min Accessibility pause active. Turn it off, pay, then turn back on!", Toast.LENGTH_LONG).show()
                startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openBedtimeTimePicker() {
        if (ProtectionManager.isBedtimeActiveNow(this)) {
            Toast.makeText(this, "Cannot change hours while Bedtime Lock is active", Toast.LENGTH_SHORT).show()
            return
        }
        val curStart = ProtectionManager.getBedtimeStartMin(this)
        val curEnd = ProtectionManager.getBedtimeEndMin(this)
        android.app.TimePickerDialog(this, { _, startH, startM ->
            val newStart = startH * 60 + startM
            android.app.TimePickerDialog(this, { _, endH, endM ->
                val newEnd = endH * 60 + endM
                if (newStart == newEnd) {
                    Toast.makeText(this, "Start and end time cannot be the same", Toast.LENGTH_SHORT).show()
                    return@TimePickerDialog
                }
                ProtectionManager.setBedtimeConfig(
                    this,
                    ProtectionManager.isBedtimeEnabled(this),
                    newStart,
                    newEnd
                )
                Toast.makeText(
                    this,
                    "Bedtime set: ${ProtectionManager.formatMinutesOfDay(newStart)} - ${ProtectionManager.formatMinutesOfDay(newEnd)}",
                    Toast.LENGTH_SHORT
                ).show()
                refreshUi()
            }, curEnd / 60, curEnd % 60, false).apply {
                setTitle("Select Wake-up Time")
            }.show()
        }, curStart / 60, curStart % 60, false).apply {
            setTitle("Select Bedtime Start")
        }.show()
    }

    private fun openExtraBedtimeAppsPicker() {
        if (ProtectionManager.isBedtimeActiveNow(this)) {
            Toast.makeText(this, "Cannot edit Bedtime apps while Bedtime Lock is active", Toast.LENGTH_SHORT).show()
            return
        }
        val pm = packageManager
        val mainIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val apps = resolved
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != packageName }
            .map { pkg -> pkg to AppTimeTracker.resolveAppName(this, pkg) }
            .sortedBy { it.second.lowercase(Locale.getDefault()) }

        if (apps.isEmpty()) return

        val selected = ProtectionManager.getCustomBedtimePackages(this).toMutableSet()
        val listView = android.widget.ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            dividerHeight = dp(8)
            setBackgroundColor(Color.parseColor("#F4F6FB"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            clipToPadding = false
        }
        val adapter = object : android.widget.BaseAdapter() {
            override fun getCount(): Int = apps.size
            override fun getItem(position: Int): Any = apps[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
                val (pkg, appName) = apps[position]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeRoundedBox("#FFFFFF", "#E2E8F0", 14)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                val iconView = buildAppIconView(pkg, appName, "#334155")
                val nameView = TextView(this@MainActivity).apply {
                    text = appName
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dp(12), 0, dp(8), 0)
                    }
                }
                val checkBox = android.widget.CheckBox(this@MainActivity).apply {
                    isChecked = pkg in selected
                    isClickable = false
                    isFocusable = false
                }
                row.addView(iconView)
                row.addView(nameView)
                row.addView(checkBox)
                row.setOnClickListener {
                    val nowChecked = pkg !in selected
                    if (nowChecked) selected.add(pkg) else selected.remove(pkg)
                    ProtectionManager.toggleCustomBedtimePackage(this@MainActivity, pkg, nowChecked)
                    checkBox.isChecked = nowChecked
                }
                return row
            }
        }
        listView.adapter = adapter

        android.app.AlertDialog.Builder(this)
            .setTitle("Extra Apps to Block at Bedtime")
            .setView(listView)
            .setPositiveButton("Done") { _, _ -> refreshUi() }
            .show()
    }

    private fun openViewBedtimeBlockedDialog() {
        val blocked = ProtectionManager.getInstalledBedtimeBlockedApps(this)
        if (blocked.isEmpty()) {
            Toast.makeText(this, "No matching apps found on device", Toast.LENGTH_SHORT).show()
            return
        }
        val listView = android.widget.ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            dividerHeight = dp(8)
            setBackgroundColor(Color.parseColor("#F4F6FB"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            clipToPadding = false
        }
        val adapter = object : android.widget.BaseAdapter() {
            override fun getCount(): Int = blocked.size
            override fun getItem(position: Int): Any = blocked[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup?): View {
                val (pkg, appName, tag) = blocked[position]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeRoundedBox("#FFFFFF", "#E2E8F0", 14)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                val iconView = buildAppIconView(pkg, appName, "#334155")
                val nameView = TextView(this@MainActivity).apply {
                    text = appName
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#0F172A"))
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dp(12), 0, dp(8), 0)
                    }
                }
                val tagView = TextView(this@MainActivity).apply {
                    text = tag
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(if (tag == "Extra") "#1D4ED8" else "#991B1B"))
                    background = makeRoundedBox(
                        if (tag == "Extra") "#EFF6FF" else "#FEE2E2",
                        if (tag == "Extra") "#BFDBFE" else "#FECACA",
                        10
                    )
                    setPadding(dp(8), dp(3), dp(8), dp(3))
                }
                row.addView(iconView)
                row.addView(nameView)
                row.addView(tagView)
                return row
            }
        }
        listView.adapter = adapter

        android.app.AlertDialog.Builder(this)
            .setTitle("Blocked in Bedtime (${blocked.size} apps)")
            .setView(listView)
            .setPositiveButton("Close", null)
            .show()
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
