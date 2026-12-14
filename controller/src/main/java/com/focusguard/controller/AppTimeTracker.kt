package com.focusguard.controller

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppTimeTracker {

    private const val PREFS_NAME = "focus_guard_usage"
    private const val KEY_PREFIX = "day_"

    @Volatile
    private var activePkg: String? = null

    @Volatile
    private var activeStartElapsedMs: Long = 0L

    private var cachedImePackages: Set<String>? = null
    private var cachedLauncherPackages: Set<String>? = null

    private fun prefs(context: Context) =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun todayKey(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return KEY_PREFIX + fmt.format(Date())
    }

    @Synchronized
    fun onForegroundPackageChanged(context: Context, newPkg: String?) {
        if (newPkg.isNullOrBlank()) return

        // Ignore keyboards so typing inside an app never interrupts or duplicates its timer
        if (isKeyboardPackage(context, newPkg)) return

        // Pressing Home / Back to Launcher / SystemUI stops tracking immediately
        if (newPkg == "com.android.systemui" || isLauncherPackage(context, newPkg)) {
            flushActiveSessionLocked(context)
            return
        }

        // Same app (e.g. internal activity switch or dialog): do nothing (no duplicate!)
        if (newPkg == activePkg) return

        // Flush previous app before starting new app
        flushActiveSessionLocked(context)

        activePkg = newPkg
        activeStartElapsedMs = SystemClock.elapsedRealtime()
    }

    @Synchronized
    fun stopActiveSession(context: Context) {
        flushActiveSessionLocked(context)
    }

    private fun flushActiveSessionLocked(context: Context) {
        val pkg = activePkg ?: return
        val now = SystemClock.elapsedRealtime()
        val delta = now - activeStartElapsedMs
        activePkg = null
        activeStartElapsedMs = 0L

        if (delta < 500L) return

        val p = prefs(context)
        val key = todayKey()
        val map = parseDayMap(p.getString(key, "") ?: "")
        map[pkg] = (map[pkg] ?: 0L) + delta
        p.edit().putString(key, serializeDayMap(map)).apply()
    }

    @Synchronized
    fun getTodayUsage(context: Context): List<Pair<String, Long>> {
        val p = prefs(context)
        val map = parseDayMap(p.getString(todayKey(), "") ?: "")

        val curPkg = activePkg
        if (curPkg != null && activeStartElapsedMs > 0L) {
            val liveDelta = SystemClock.elapsedRealtime() - activeStartElapsedMs
            if (liveDelta > 0L) {
                map[curPkg] = (map[curPkg] ?: 0L) + liveDelta
            }
        }

        return map.entries
            .filter { it.value >= 1000L }
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    @Synchronized
    fun getActivePackage(): String? = activePkg

    fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return when {
            h > 0L -> "${h}h ${m}m ${s}s"
            m > 0L -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }

    fun resolveAppName(context: Context, pkg: String): String {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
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
