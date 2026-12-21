package com.focusguard.controller

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class PackageMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg == context.packageName) return

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isDeviceOwnerApp(context.packageName)) return
        val admin = FocusAdminReceiver.getComponentName(context)

        val isTarget = LockManager.targetPackages.any { it.first == pkg } ||
            pkg in ProtectionManager.autoRemoveDistractionPackages
        val appsLockOn = LockManager.prefs(context).getBoolean(LockManager.KEY_APPS_LOCK_ENABLED, false)
        val isBypassBrowser = pkg in ProtectionManager.bypassBrowserPackages ||
            ProtectionManager.isBrowserPackage(context, pkg)
        val browserLockOn = LockManager.browserPackages.any { bPkg ->
            LockManager.isPackageInstalled(context, bPkg) &&
                dpm.getApplicationRestrictions(admin, bPkg).getBoolean("ForceGoogleSafeSearch", false)
        }

        val shouldBlock = (isTarget && appsLockOn) || (isBypassBrowser && browserLockOn)
        if (!shouldBlock) return

        val appLabel = AppTimeTracker.resolveAppName(context, pkg)
        dpm.setApplicationHidden(admin, pkg, true)

        val callbackIntent = PendingIntent.getBroadcast(
            context,
            pkg.hashCode(),
            Intent("com.focusguard.controller.UNINSTALL_COMPLETE").setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        context.packageManager.packageInstaller.uninstall(pkg, callbackIntent.intentSender)

        val reason = if (isBypassBrowser && !isTarget) "Blocked bypass browser installed" else "Blocked distraction app installed"
        LockManager.appendReasonLog(context, "Auto-Removed: $appLabel", "$pkg ($reason)")
        showBlockedNotification(context, appLabel, pkg)
    }

    private fun showBlockedNotification(context: Context, appLabel: String, pkg: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "focusguard_alerts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "FocusGuard Protection Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when blocked apps or browsers are automatically removed"
            }
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Blocked App Auto-Removed")
            .setContentText("$appLabel was blocked and uninstalled automatically.")
            .setStyle(
                Notification.BigTextStyle()
                    .bigText("$appLabel ($pkg) was detected on install and automatically removed by FocusGuard.")
            )
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        nm.notify(pkg.hashCode(), notification)
    }
}
