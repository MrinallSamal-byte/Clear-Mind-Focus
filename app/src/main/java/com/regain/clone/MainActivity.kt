package com.regain.clone

import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import com.regain.clone.ui.theme.RegainColors
import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import com.regain.clone.data.model.MainTab
import com.regain.clone.ui.theme.paletteFor
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.ui.components.RegainBottomNavBar
import com.regain.clone.ui.components.RegainScreenBackdrop
import com.regain.clone.ui.screens.blocks.BlocksScreen
import com.regain.clone.ui.screens.focus.FocusHomeOverlay
import com.regain.clone.ui.screens.focus.FocusScreen
import com.regain.clone.ui.screens.insights.InsightsScreen
import com.regain.clone.ui.screens.onboarding.OnboardingScreen
import com.regain.clone.ui.screens.profile.ProPaywallDialog
import com.regain.clone.ui.screens.profile.ProfileScreen
import com.regain.clone.ui.screens.rooms.RoomsScreen
import com.regain.clone.ui.theme.RegainTheme
import com.regain.clone.ui.viewmodel.RegainViewModel

class MainActivity : ComponentActivity(), SensorEventListener {

    private val viewModel: RegainViewModel by viewModels()
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var nfcAdapter: NfcAdapter? = null
    private var lastFlipTriggeredAt = 0L

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshSystemState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        handleIncomingIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val timer by viewModel.timerState.collectAsState()
            val activeTab by viewModel.activeTab.collectAsState()
            val showPaywall by viewModel.showPaywall.collectAsState()
            val paywallReason by viewModel.paywallReason.collectAsState()
            val toastMessage by viewModel.toastMessage.collectAsState()
            val showFocusHome by viewModel.openFocusHomeRequest.collectAsState()

            LaunchedEffect(toastMessage) {
                toastMessage?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    viewModel.clearToast()
                }
            }

            LaunchedEffect(settings.activeTheme) {
                val isLight = paletteFor(settings.activeTheme).isLight
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }

            LaunchedEffect(timer.isRunning, settings.keepScreenOn) {
                if (timer.isRunning && settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            RegainTheme(themeId = settings.activeTheme) {
                if (!settings.onboardingCompleted) {
                    OnboardingScreen(vm = viewModel)
                } else {
                    RegainScreenBackdrop {
                        Scaffold(
                            containerColor = Color.Transparent,
                            bottomBar = {
                                RegainBottomNavBar(
                                    activeTab = activeTab,
                                    onSelect = { viewModel.selectTab(it) },
                                )
                            },
                        ) { innerPadding ->
                            Box(Modifier.fillMaxSize()) {
                                Crossfade(
                                    targetState = activeTab,
                                    modifier = Modifier.fillMaxSize(),
                                    animationSpec = tween(220),
                                    label = "tab",
                                ) { tab ->
                                    when (tab) {
                                        MainTab.FOCUS -> FocusScreen(vm = viewModel, contentPadding = innerPadding)
                                        MainTab.BLOCKS -> BlocksScreen(vm = viewModel, contentPadding = innerPadding)
                                        MainTab.INSIGHTS -> InsightsScreen(vm = viewModel, contentPadding = innerPadding)
                                        MainTab.ROOMS -> RoomsScreen(vm = viewModel, contentPadding = innerPadding)
                                        MainTab.PROFILE -> ProfileScreen(vm = viewModel, contentPadding = innerPadding)
                                    }
                                }
                                // Scrolled content must not run into the clock and battery icons.
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .windowInsetsTopHeight(WindowInsets.statusBars)
                                        .background(RegainColors.palette.background),
                                )
                            }
                        }
                    }
                }

                if (showPaywall) {
                    ProPaywallDialog(
                        isProUnlocked = settings.isProUnlocked,
                        reasonPrompt = paywallReason,
                        onSetPro = { unlocked, label -> viewModel.toggleProStatus(unlocked, label) },
                        onDismiss = { viewModel.closePaywall() },
                    )
                }

                if (showFocusHome) {
                    FocusHomeOverlay(
                        vm = viewModel,
                        onDismiss = { viewModel.setFocusHomeOpen(false) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            "com.regain.clone.shortcut.POMO_25" -> {
                intent.action = Intent.ACTION_MAIN
                viewModel.startQuickFocus(25, com.regain.clone.data.model.TimerMode.POMODORO)
            }
            "com.regain.clone.shortcut.DEEP_45" -> {
                intent.action = Intent.ACTION_MAIN
                viewModel.startQuickFocus(45, com.regain.clone.data.model.TimerMode.TIMER)
            }
            "com.regain.clone.shortcut.FOCUS_HOME" -> {
                intent.action = Intent.ACTION_MAIN
                viewModel.setFocusHomeOpen(true)
            }
            "com.regain.clone.shortcut.OPEN_BLOCKS" -> {
                intent.action = Intent.ACTION_MAIN
                viewModel.selectTab(MainTab.BLOCKS)
            }
            NfcAdapter.ACTION_TAG_DISCOVERED,
            NfcAdapter.ACTION_NDEF_DISCOVERED,
            NfcAdapter.ACTION_TECH_DISCOVERED,
            -> {
                val tag = IntentCompat.getParcelableExtra(intent, NfcAdapter.EXTRA_TAG, Tag::class.java)
                val hex = tag?.id?.joinToString("") { "%02X".format(it) }.orEmpty()
                if (hex.isNotEmpty()) {
                    RegainApp.instance.emitNfcTag(hex)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemState()
        com.regain.clone.service.UsageMonitorService.ensureStartedIfAllowed(this)
        accelerometer?.let { sensor ->
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        nfcAdapter?.let { adapter ->
            val pi = PendingIntent.getActivity(
                this,
                0,
                Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_MUTABLE,
            )
            runCatching { adapter.enableForegroundDispatch(this, pi, null, null) }
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
        nfcAdapter?.let { runCatching { it.disableForegroundDispatch(this) } }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !viewModel.settings.value.onboardingCompleted || !viewModel.settings.value.flipToFocusEnabled) return
        val z = event.values.getOrNull(2) ?: return
        val now = System.currentTimeMillis()
        // Phone flipped face-down starts focus session automatically only when idle
        if (z < -8.6f && viewModel.timerState.value.phase == TimerPhase.IDLE && !viewModel.timerState.value.isRunning && now - lastFlipTriggeredAt > 6000L) {
            lastFlipTriggeredAt = now
            viewModel.startTimer()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
