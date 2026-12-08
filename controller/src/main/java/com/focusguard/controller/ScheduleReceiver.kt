package com.focusguard.controller

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val p = LockManager.prefs(context)
        if (!p.getBoolean(LockManager.KEY_NIGHT_ENABLED, false)) return

        when (intent.action) {
            LockManager.ACTION_NIGHT_START -> {
                val endHour = p.getInt(LockManager.KEY_NIGHT_END_HOUR, 6)
                val endMin = p.getInt(LockManager.KEY_NIGHT_END_MIN, 0)
                val endAt = LockManager.nextOccurrence(endHour, endMin)
                LockManager.activateFocusLock(context, endAt, "Daily Night Schedule")
                LockManager.scheduleNightAlarms(context)
            }
            LockManager.ACTION_NIGHT_END -> {
                LockManager.unlockAllProtections(context, removeOwner = false)
                LockManager.scheduleNightAlarms(context)
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                LockManager.scheduleNightAlarms(context)
            }
        }
    }
}
