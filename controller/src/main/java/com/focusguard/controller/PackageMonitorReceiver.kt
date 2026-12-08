package com.focusguard.controller

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PackageMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        val isTarget = LockManager.targetPackages.any { it.first == pkg }
        if (!isTarget) return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return

        val shouldBlock = LockManager.isTimerActive(context) ||
            LockManager.prefs(context).getBoolean(LockManager.KEY_APPS_LOCK_ENABLED, false)
        if (!shouldBlock) return

        val admin = FocusAdminReceiver.getComponentName(context)
        dpm.setApplicationHidden(admin, pkg, true)

        val callbackIntent = PendingIntent.getBroadcast(
            context,
            pkg.hashCode(),
            Intent("com.focusguard.controller.UNINSTALL_COMPLETE").setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        context.packageManager.packageInstaller.uninstall(pkg, callbackIntent.intentSender)
    }
}
