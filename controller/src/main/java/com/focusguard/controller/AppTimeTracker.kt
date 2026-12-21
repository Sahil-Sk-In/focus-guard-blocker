package com.focusguard.controller

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class UsageSession(
    val pkg: String,
    val appName: String,
    val startWallMs: Long,
    val endWallMs: Long,
    val durationMs: Long
)

data class DaySummary(
    val dateKey: String,
    val shortLabel: String,
    val totalMs: Long
)

object AppTimeTracker {

    private const val PREFS_NAME = "focus_guard_usage"
    private const val KEY_DAY_PREFIX = "day_"
    private const val KEY_SESSIONS_PREFIX = "sessions_"
    private const val KEY_LABEL_PREFIX = "label_"
    private const val GOOGLE_APP_PKG = "com.google.android.googlequicksearchbox"
    private const val VIRTUAL_GEMINI_PKG = "com.google.android.apps.bard"

    /**
     * System services, overlays, permission dialogs, and Xiaomi HyperOS/MIUI helper packages
     * that are NOT user-facing apps and must never be counted as screen time.
     */
    private val ignoredSystemPackages = setOf(
        "com.android.systemui",
        "miui.systemui.plugin",
        "com.miui.systemui.plugin",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.miui.securitycenter",
        "com.miui.securityadd",
        "com.miui.guardprovider",
        "com.lbe.security.miui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.miui.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.aod",
        "com.xiaomi.joyose",
        "com.miui.powerkeeper",
        "com.miui.daemon",
        "com.miui.analytics",
        "com.miui.core",
        "com.xiaomi.finddevice",
        "com.xiaomi.xmsf",
        "android"
    )

    /**
     * Transient overlay packages that temporarily sit over a real app (e.g. volume, sidebar,
     * app lock prompt, permission dialog) without meaning the user exited the underlying app.
     */
    private val transientOverlayPackages = setOf(
        "miui.systemui.plugin",
        "com.miui.systemui.plugin",
        "com.miui.securitycenter",
        "com.miui.securityadd",
        "com.lbe.security.miui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.gms"
    )

    @Volatile
    private var activePkg: String? = null

    @Volatile
    private var activeStartElapsedMs: Long = 0L

    @Volatile
    private var activeStartWallMs: Long = 0L

    private var cachedImePackages: Set<String>? = null
    private var cachedLauncherPackages: Set<String>? = null
    private val launchableCache = mutableMapOf<String, Boolean>()

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun dateKeyForOffset(daysAgo: Int): String {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun formatDateHeader(daysAgo: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time)
        return when (daysAgo) {
            0 -> "Today • $dateStr"
            1 -> "Yesterday • $dateStr"
            else -> "${SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)} • $dateStr"
        }
    }

    private fun todayKey(): String = dateKeyForOffset(0)

    fun isDeviceScreenUnlockedAndInteractive(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val interactive = pm?.isInteractive ?: true
        val locked = km?.isKeyguardLocked ?: false
        return interactive && !locked
    }

    fun isUserTrackablePackage(context: Context, pkg: String): Boolean {
        if (pkg == VIRTUAL_GEMINI_PKG || pkg == GOOGLE_APP_PKG || pkg == "com.android.settings") return true
        if (ignoredSystemPackages.contains(pkg)) return false
        if (isKeyboardPackage(context, pkg) || isLauncherPackage(context, pkg)) return false
        return hasLauncherEntry(context, pkg)
    }

    @Synchronized
    fun onForegroundPackageChanged(
        context: Context,
        rawPkg: String?,
        className: String? = null,
        hintText: String? = null,
        topAppWindowPkg: String? = null
    ) {
        if (!isDeviceScreenUnlockedAndInteractive(context)) {
            flushActiveSessionLocked(context)
            return
        }

        // If an event came from a transient overlay or keyboard, verify if a real app window is underneath
        if (rawPkg.isNullOrBlank() || isKeyboardPackage(context, rawPkg) || transientOverlayPackages.contains(rawPkg)) {
            if (topAppWindowPkg != null && isUserTrackablePackage(context, topAppWindowPkg)) {
                switchActiveToLocked(context, topAppWindowPkg, null, null)
            }
            return
        }

        // Pressing Home / Back to Launcher / SystemUI stops tracking immediately
        if (rawPkg == "com.android.systemui" || isLauncherPackage(context, rawPkg) || rawPkg == "com.miui.aod") {
            flushActiveSessionLocked(context)
            return
        }

        // If the package is a non-launchable system/background component, check topAppWindowPkg or stop
        if (!isUserTrackablePackage(context, rawPkg)) {
            if (topAppWindowPkg != null && isUserTrackablePackage(context, topAppWindowPkg)) {
                switchActiveToLocked(context, topAppWindowPkg, null, null)
            } else {
                flushActiveSessionLocked(context)
            }
            return
        }

        switchActiveToLocked(context, rawPkg, className, hintText)
    }

    @Synchronized
    fun verifyActiveWindow(context: Context, topAppWindowPkg: String?) {
        if (activePkg == null) return
        if (!isDeviceScreenUnlockedAndInteractive(context)) {
            flushActiveSessionLocked(context)
            return
        }
        if (topAppWindowPkg == null) {
            flushActiveSessionLocked(context)
            return
        }
        if (isLauncherPackage(context, topAppWindowPkg) || topAppWindowPkg == "com.android.systemui") {
            flushActiveSessionLocked(context)
            return
        }
        if (topAppWindowPkg != activePkg && isUserTrackablePackage(context, topAppWindowPkg)) {
            switchActiveToLocked(context, topAppWindowPkg, null, null)
        }
    }

    private fun switchActiveToLocked(
        context: Context,
        rawPkg: String,
        className: String?,
        hintText: String?
    ) {
        val newPkg = resolveEffectivePackage(rawPkg, className, hintText)
        if (newPkg == activePkg) return

        flushActiveSessionLocked(context)
        cacheAppLabel(context, newPkg)

        activePkg = newPkg
        activeStartElapsedMs = SystemClock.elapsedRealtime()
        activeStartWallMs = System.currentTimeMillis()
    }

    private fun resolveEffectivePackage(
        rawPkg: String,
        className: String?,
        hintText: String?
    ): String {
        if (rawPkg != GOOGLE_APP_PKG) return rawPkg
        val cls = className?.lowercase(Locale.US) ?: ""
        val txt = hintText?.lowercase(Locale.US) ?: ""
        val isGemini = cls.contains("robin") ||
            cls.contains("bard") ||
            cls.contains("gemini") ||
            cls.contains("assistant") ||
            cls.contains("opa") ||
            txt.contains("gemini")
        if (isGemini) return VIRTUAL_GEMINI_PKG

        if (activePkg == VIRTUAL_GEMINI_PKG && !cls.contains("search") && !cls.contains("velvet")) {
            return VIRTUAL_GEMINI_PKG
        }
        return rawPkg
    }

    @Synchronized
    fun stopActiveSession(context: Context) {
        flushActiveSessionLocked(context)
    }

    @Synchronized
    fun getTodayDurationMs(context: Context, pkg: String): Long {
        val p = prefs(context)
        val map = parseDayMap(p.getString(KEY_DAY_PREFIX + todayKey(), "") ?: "")
        var total = map[pkg] ?: 0L
        if (activePkg == pkg && activeStartElapsedMs > 0L) {
            total += (SystemClock.elapsedRealtime() - activeStartElapsedMs).coerceAtLeast(0L)
        }
        return total
    }

    private fun flushActiveSessionLocked(context: Context) {
        val pkg = activePkg ?: return
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val delta = nowElapsed - activeStartElapsedMs
        val startWall = activeStartWallMs

        activePkg = null
        activeStartElapsedMs = 0L
        activeStartWallMs = 0L

        if (delta < 1000L) return

        val p = prefs(context)
        val dKey = todayKey()
        val dayPrefKey = KEY_DAY_PREFIX + dKey
        val map = parseDayMap(p.getString(dayPrefKey, "") ?: "")
        map[pkg] = (map[pkg] ?: 0L) + delta

        val editor = p.edit().putString(dayPrefKey, serializeDayMap(map))

        if (delta >= 3000L) {
            val sessPrefKey = KEY_SESSIONS_PREFIX + dKey
            val existing = p.getString(sessPrefKey, "") ?: ""
            val line = "$pkg,$startWall,$nowWall,$delta"
            val updated = if (existing.isBlank()) line else "$line\n$existing"
            val trimmed = updated.lineSequence().take(300).joinToString("\n")
            editor.putString(sessPrefKey, trimmed)
        }
        editor.apply()
    }

    @Synchronized
    fun getUsageForDay(context: Context, dateKey: String): List<Pair<String, Long>> {
        val p = prefs(context)
        val map = parseDayMap(p.getString(KEY_DAY_PREFIX + dateKey, "") ?: "")

        // Exclude previously recorded non-user system/overlay packages from past days too
        val keysToRemove = map.keys.filter { ignoredSystemPackages.contains(it) || isLauncherPackage(context, it) }
        for (k in keysToRemove) map.remove(k)

        if (dateKey == todayKey()) {
            val curPkg = activePkg
            if (curPkg != null && activeStartElapsedMs > 0L) {
                val liveDelta = SystemClock.elapsedRealtime() - activeStartElapsedMs
                if (liveDelta > 0L) {
                    map[curPkg] = (map[curPkg] ?: 0L) + liveDelta
                }
            }
        }

        return map.entries
            .filter { it.value >= 1000L }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    @Synchronized
    fun getLastNDaysSummary(context: Context, days: Int, filterPkg: String? = null): List<DaySummary> {
        val dayFmt = SimpleDateFormat(if (days <= 7) "EEE" else "dd", Locale.getDefault())
        val result = mutableListOf<DaySummary>()
        for (offset in (days - 1) downTo 0) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            val label = if (offset == 0) "Today" else dayFmt.format(cal.time)
            val dayItems = getUsageForDay(context, dateKey)
            val total = if (filterPkg == null) {
                dayItems.sumOf { it.second }
            } else {
                dayItems.firstOrNull { it.first == filterPkg }?.second ?: 0L
            }
            result.add(DaySummary(dateKey, label, total))
        }
        return result
    }

    @Synchronized
    fun getSessionsForDay(context: Context, dateKey: String, filterPkg: String? = null): List<UsageSession> {
        val list = mutableListOf<UsageSession>()
        if (dateKey == todayKey()) {
            val curPkg = activePkg
            if (curPkg != null && (filterPkg == null || curPkg == filterPkg) && activeStartElapsedMs > 0L) {
                val liveDelta = SystemClock.elapsedRealtime() - activeStartElapsedMs
                if (liveDelta >= 1000L) {
                    list.add(
                        UsageSession(
                            pkg = curPkg,
                            appName = resolveAppName(context, curPkg),
                            startWallMs = activeStartWallMs,
                            endWallMs = System.currentTimeMillis(),
                            durationMs = liveDelta
                        )
                    )
                }
            }
        }

        val raw = prefs(context).getString(KEY_SESSIONS_PREFIX + dateKey, "") ?: ""
        for (line in raw.lineSequence()) {
            val parts = line.split(",")
            if (parts.size == 4) {
                val pkg = parts[0]
                if (ignoredSystemPackages.contains(pkg) || isLauncherPackage(context, pkg)) continue
                if (filterPkg != null && pkg != filterPkg) continue
                val s = parts[1].toLongOrNull() ?: continue
                val e = parts[2].toLongOrNull() ?: continue
                val d = parts[3].toLongOrNull() ?: continue
                list.add(UsageSession(pkg, resolveAppName(context, pkg), s, e, d))
            }
        }
        return list
    }

    @Synchronized
    fun getHourlySummaryForApp(context: Context, pkg: String, dateKey: String): List<DaySummary> {
        val hourly = LongArray(24)
        val sessions = getSessionsForDay(context, dateKey, pkg)
        val cal = Calendar.getInstance()
        for (s in sessions) {
            cal.timeInMillis = s.startWallMs
            val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            hourly[hour] += s.durationMs
        }
        return (0..23).map { h ->
            val label = when (h) {
                0 -> "12a"
                6 -> "6a"
                12 -> "12p"
                18 -> "6p"
                else -> ""
            }
            DaySummary(h.toString(), label, hourly[h])
        }
    }

    @Synchronized
    fun getActivePackage(): String? = activePkg

    fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return when {
            h > 0L -> "${h}h ${m}m"
            m > 0L -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }

    fun formatTimeRange(startMs: Long, endMs: Long): String {
        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return "${fmt.format(Date(startMs))} – ${fmt.format(Date(endMs))}"
    }

    fun resolveAppName(context: Context, pkg: String): String {
        if (pkg == VIRTUAL_GEMINI_PKG) return "Gemini"
        try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            val label = pm.getApplicationLabel(info).toString()
            prefs(context).edit().putString(KEY_LABEL_PREFIX + pkg, label).apply()
            return label
        } catch (_: Exception) {
            val cached = prefs(context).getString(KEY_LABEL_PREFIX + pkg, null)
            return if (!cached.isNullOrBlank()) "$cached (Uninstalled)" else "$pkg (Uninstalled)"
        }
    }

    private fun cacheAppLabel(context: Context, pkg: String) {
        if (pkg == VIRTUAL_GEMINI_PKG) return
        try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            val label = pm.getApplicationLabel(info).toString()
            prefs(context).edit().putString(KEY_LABEL_PREFIX + pkg, label).apply()
        } catch (_: Exception) {
        }
    }

    private fun hasLauncherEntry(context: Context, pkg: String): Boolean {
        launchableCache[pkg]?.let { return it }
        val launchable = context.packageManager.getLaunchIntentForPackage(pkg) != null
        launchableCache[pkg] = launchable
        return launchable
    }

    private fun isKeyboardPackage(context: Context, pkg: String): Boolean {
        val cached = cachedImePackages
        if (cached != null) return cached.contains(pkg)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val imes = imm?.enabledInputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
        cachedImePackages = imes
        return imes.contains(pkg)
    }

    private fun isLauncherPackage(context: Context, pkg: String): Boolean {
        val cached = cachedLauncherPackages
        if (cached != null) return cached.contains(pkg)
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(homeIntent, 0)
        }.map { it.activityInfo.packageName }.toSet()
        cachedLauncherPackages = resolved
        return resolved.contains(pkg)
    }

    private fun parseDayMap(raw: String): MutableMap<String, Long> {
        val map = mutableMapOf<String, Long>()
        if (raw.isBlank()) return map
        for (entry in raw.split("|")) {
            val idx = entry.indexOf('=')
            if (idx > 0) {
                val pkg = entry.substring(0, idx)
                val ms = entry.substring(idx + 1).toLongOrNull() ?: 0L
                if (ms > 0L) map[pkg] = ms
            }
        }
        return map
    }

    private fun serializeDayMap(map: Map<String, Long>): String {
        return map.entries.joinToString("|") { "${it.key}=${it.value}" }
    }
}
