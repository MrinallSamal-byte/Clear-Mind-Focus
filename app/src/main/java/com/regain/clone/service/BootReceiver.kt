package com.regain.clone.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.regain.clone.RegainApp
import com.regain.clone.widget.WidgetUpdater

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appCtx = context.applicationContext
            runCatching {
                val app = RegainApp.instance
                if (app.settingsStore.current.grayscaleOverlayEnabled && app.settingsStore.current.isProUnlocked) {
                    FloatingTimerOverlay.setGrayscaleDimOverlay(
                        appCtx,
                        enabled = true,
                        strength = app.settingsStore.current.grayscaleStrength,
                    )
                }
                UsageMonitorService.ensureStartedIfAllowed(appCtx)
                DigestReceiver.scheduleAll(appCtx)
                if (app.settingsStore.current.dnsVpnEnabled && android.net.VpnService.prepare(appCtx) == null) {
                    RegainDnsVpnService.start(appCtx)
                }
            }
            WidgetUpdater.updateAll(appCtx)
        }
    }
}
