package com.regain.clone.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.regain.clone.RegainApp
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.util.TimeFormatters

/**
 * 1-tap Quick Settings Tile for launching or inspecting Instant Focus from Android's pull-down shade.
 */
class RegainQuickSettingsTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        val timer = app.timerState.value
        val nextRunning = if (timer.isRunning) {
            val isStrict = timer.protectionMode == FocusProtectionMode.STRICT && app.settingsStore.current.isProUnlocked
            if (!isStrict) {
                FocusTimerService.sendAction(this, FocusTimerService.ACTION_PAUSE)
                false
            } else true
        } else {
            FocusTimerService.sendAction(this, FocusTimerService.ACTION_START_QUICK)
            true
        }
        refreshTile(overrideRunning = nextRunning)
    }

    private fun refreshTile(overrideRunning: Boolean? = null) {
        val tile = qsTile ?: return
        val app = runCatching { RegainApp.instance }.getOrNull() ?: return
        val timer = app.timerState.value
        val running = overrideRunning ?: timer.isRunning
        tile.label = if (running) "Focusing" else "Regain Focus"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (running) TimeFormatters.formatClock(timer.remainingSeconds) else "Tap to start"
        }
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, RegainQuickSettingsTile::class.java))
            }
        }
    }
}
