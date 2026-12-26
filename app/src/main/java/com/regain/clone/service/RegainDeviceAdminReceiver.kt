package com.regain.clone.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.regain.clone.RegainApp

class RegainDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val app = runCatching { RegainApp.instance }.getOrNull()
        val strict = app != null && (
            (app.timerState.value.isRunning && app.timerState.value.protectionMode.isPro && app.settingsStore.current.isProUnlocked) ||
                app.settingsStore.current.isStrictLockedNow(System.currentTimeMillis())
            )
        return if (strict) {
            "Strict Mode is currently active in Regain! Complete your focus lock before turning off Uninstall Protection."
        } else {
            "Disabling Uninstall Protection turns off Strict Mode anti-uninstall defense."
        }
    }
}
