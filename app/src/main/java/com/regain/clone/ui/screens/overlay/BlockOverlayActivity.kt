package com.regain.clone.ui.screens.overlay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.regain.clone.MainActivity
import com.regain.clone.RegainApp
import com.regain.clone.data.engine.CognitiveChallengeEngine
import com.regain.clone.data.engine.ContentFilterLists
import com.regain.clone.data.model.BlockReason
import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.RegainThemeId
import com.regain.clone.ui.components.BreathingCircle
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainScreenBackdrop
import com.regain.clone.ui.components.StatusPill
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.theme.RegainTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BlockOverlayData(
    val pkg: String,
    val targetLabel: String,
    val reason: BlockReason,
    val detail: String,
    val isStrict: Boolean,
    val pauseSeconds: Int,
    val quote: String,
    val nonce: Long = System.nanoTime(),
)

/**
 * Full-screen Block Shield with:
 * - Persisted Urge/Trigger Intent Picker (feeds Insights analytics)
 * - Escalating Mindful Breathing Pause
 * - Cognitive Unlock Challenge (Math puzzle or exact typing code)
 * - Optional Step-Walk Unlock via Sensor.TYPE_STEP_DETECTOR
 * - Paced Session Cooldown support
 */
class BlockOverlayActivity : ComponentActivity() {

    private var overlayState by mutableStateOf<BlockOverlayData?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Defend against tapjacking overlays without privileged HIDE_OVERLAY_WINDOWS permission
        window.decorView.filterTouchesWhenObscured = true
        overlayState = parseIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                persistAndGoHome("Walked Away")
            }
        })

        setContent {
            val settings = runCatching { RegainApp.instance.settingsStore.current }
                .getOrNull()
            val themeId = settings?.activeTheme ?: RegainThemeId.AURORA
            val cognitiveMode = settings?.cognitiveChallengeMode ?: CognitiveChallengeMode.OFF
            val stepEnabled = settings?.stepUnlockEnabled == true
            val stepTarget = (settings?.stepUnlockTarget ?: 40).coerceIn(10, 200)
            val data = overlayState ?: parseIntent(intent)
            val scope = rememberCoroutineScope()

            RegainTheme(themeId = themeId) {
                val p = RegainColors.palette
                var secondsLeft by remember(data.nonce) { mutableIntStateOf(data.pauseSeconds) }
                var selectedIntent by remember(data.nonce) { mutableStateOf("") }
                var cognitiveInput by remember(data.nonce) { mutableStateOf("") }
                val cognitivePrompt = remember(data.nonce, cognitiveMode) {
                    CognitiveChallengeEngine.generate(cognitiveMode)
                }
                val cognitiveSolved = cognitivePrompt == null ||
                    CognitiveChallengeEngine.verify(cognitivePrompt, cognitiveInput)

                var stepsTaken by remember(data.nonce) { mutableIntStateOf(0) }
                val hasStepPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(this@BlockOverlayActivity, Manifest.permission.ACTIVITY_RECOGNITION) ==
                    PackageManager.PERMISSION_GRANTED
                val stepSensorAvailable = remember {
                    val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                    sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
                }
                val needSteps = stepEnabled && stepSensorAvailable && hasStepPerm && stepsTaken < stepTarget
                val stepFallbackActive = stepEnabled && (!stepSensorAvailable || !hasStepPerm)
                var fallbackSecondsLeft by remember(data.nonce) { mutableIntStateOf(if (stepFallbackActive) 10 else 0) }

                DisposableEffect(data.nonce, stepEnabled, hasStepPerm, stepSensorAvailable) {
                    if (stepEnabled && hasStepPerm && stepSensorAvailable) {
                        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                        val detector = sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
                        val listener = object : SensorEventListener {
                            override fun onSensorChanged(event: SensorEvent?) {
                                if (event != null) stepsTaken++
                            }
                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                        }
                        if (detector != null) sm.registerListener(listener, detector, SensorManager.SENSOR_DELAY_UI)
                        onDispose { sm?.unregisterListener(listener) }
                    } else {
                        onDispose { }
                    }
                }

                LaunchedEffect(data.nonce, data.reason, stepFallbackActive) {
                    if (data.reason == BlockReason.MINDFUL_PAUSE) {
                        while (secondsLeft > 0) {
                            delay(1000L)
                            secondsLeft--
                        }
                    }
                    if (stepFallbackActive) {
                        while (fallbackSecondsLeft > 0) {
                            delay(1000L)
                            fallbackSecondsLeft--
                        }
                    }
                }

                val allowTempBreak = !data.isStrict &&
                    data.reason != BlockReason.ADULT_CONTENT &&
                    data.reason != BlockReason.UNINSTALL_PROTECTED &&
                    data.reason != BlockReason.BLOCKED_WEBSITE &&
                    data.reason != BlockReason.YOUTUBE_STUDY_MODE &&
                    data.reason != BlockReason.REELS_SHORTS &&
                    data.reason != BlockReason.SESSION_COOLDOWN

                RegainScreenBackdrop {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        StatusPill(
                            text = if (data.isStrict) "STRICT LOCK ACTIVE" else data.reason.title.uppercase(),
                            color = if (data.isStrict) p.proGold else p.danger,
                        )
                        Spacer(Modifier.height(16.dp))

                        if (data.reason == BlockReason.MINDFUL_PAUSE) {
                            BreathingCircle(secondsLeft = secondsLeft)
                        } else {
                            RegaMascot(
                                mood = if (data.isStrict) RegaMood.SHIELD else RegaMood.WARNING,
                                size = 112.dp,
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Why are you opening ${data.targetLabel}?",
                            style = MaterialTheme.typography.labelLarge,
                            color = p.textSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Urgent message", "Study / Work", "Habit / Boredom").forEach { intentLabel ->
                                val picked = selectedIntent == intentLabel
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (picked) p.primaryDim else p.surfaceElevated)
                                        .border(1.dp, if (picked) p.primary else p.surfaceBorder, RoundedCornerShape(50))
                                        .clickable {
                                            selectedIntent = intentLabel
                                            scope.launch {
                                                runCatching {
                                                    RegainApp.instance.repository.recordBlockIntent(
                                                        data.pkg,
                                                        intentLabel,
                                                        bypassed = false,
                                                    )
                                                }
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        intentLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (picked) p.primary else p.textMuted,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = data.targetLabel,
                            style = MaterialTheme.typography.headlineLarge,
                            color = p.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = data.detail.ifBlank { data.reason.title },
                            style = MaterialTheme.typography.bodyLarge,
                            color = p.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))

                        GlassCard {
                            Text(
                                text = "“${data.quote}”",
                                style = MaterialTheme.typography.bodyLarge,
                                color = p.textPrimary,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Optional Cognitive Challenge gate
                        if (allowTempBreak && cognitivePrompt != null) {
                            Spacer(Modifier.height(12.dp))
                            GlassCard(borderColor = p.secondary.copy(alpha = 0.5f)) {
                                Text("COGNITIVE FRICTION GATE", style = MaterialTheme.typography.labelSmall, color = p.secondary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(cognitivePrompt.promptText, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = cognitiveInput,
                                    onValueChange = { cognitiveInput = it },
                                    placeholder = { Text(cognitivePrompt.hint) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // Optional Step-Walk gate (with honest fallback delay if permission/sensor unavailable)
                        if (allowTempBreak && stepEnabled && stepSensorAvailable && hasStepPerm) {
                            Spacer(Modifier.height(12.dp))
                            GlassCard(borderColor = p.primary.copy(alpha = 0.5f)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Walk to Unlock", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Text("$stepsTaken / $stepTarget steps", style = MaterialTheme.typography.labelLarge, color = p.primary, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (stepsTaken.toFloat() / stepTarget).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                    color = p.primary,
                                    trackColor = p.surfaceBorder,
                                )
                            }
                        } else if (allowTempBreak && stepFallbackActive) {
                            Spacer(Modifier.height(12.dp))
                            GlassCard(borderColor = p.warning.copy(alpha = 0.5f)) {
                                Text(
                                    "Step sensor or Physical Activity permission unavailable — applying ${fallbackSecondsLeft}s calm delay instead.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.warning,
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))
                        RegainPrimaryButton(
                            text = "Back to Focus",
                            onClick = { persistAndGoHome(selectedIntent.ifBlank { "Walked Away" }) },
                            height = 54.dp,
                        )

                        if (allowTempBreak) {
                            val pauseDone = data.reason != BlockReason.MINDFUL_PAUSE || secondsLeft == 0
                            val canBypass = pauseDone && cognitiveSolved && !needSteps && fallbackSecondsLeft == 0
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (canBypass) {
                                        scope.launch {
                                            runCatching {
                                                RegainApp.instance.repository.recordBlockIntent(
                                                    data.pkg,
                                                    selectedIntent.ifBlank { "Bypassed" },
                                                    bypassed = true,
                                                )
                                            }
                                            RegainApp.instance.repository.grantTempAllow(data.pkg, data.targetLabel, 3)
                                            finish()
                                        }
                                    }
                                },
                                enabled = canBypass,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(
                                    text = when {
                                        !pauseDone -> "Wait ${secondsLeft}s to decide"
                                        fallbackSecondsLeft > 0 -> "Wait ${fallbackSecondsLeft}s (step fallback)"
                                        !cognitiveSolved -> "Solve challenge to unlock"
                                        needSteps -> "Walk ${stepTarget - stepsTaken} more steps"
                                        else -> "Allow 3-min break"
                                    },
                                    color = if (canBypass) p.textSecondary else p.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        overlayState = parseIntent(intent)
    }

    private fun parseIntent(src: Intent?): BlockOverlayData {
        val pkg = src?.getStringExtra(EXTRA_PACKAGE).orEmpty().take(160)
        val label = src?.getStringExtra(EXTRA_TARGET_LABEL).orEmpty().take(80).ifBlank { "Blocked App" }
        val reason = runCatching {
            BlockReason.valueOf(src?.getStringExtra(EXTRA_REASON).orEmpty())
        }.getOrDefault(BlockReason.FOCUS_SESSION)
        val detail = src?.getStringExtra(EXTRA_DETAIL).orEmpty().take(240)
        val isStrict = src?.getBooleanExtra(EXTRA_STRICT, false) ?: false
        val pauseSeconds = (src?.getIntExtra(EXTRA_PAUSE_SECONDS, 5) ?: 5).coerceIn(3, 60)
        return BlockOverlayData(
            pkg = pkg,
            targetLabel = label,
            reason = reason,
            detail = detail,
            isStrict = isStrict,
            pauseSeconds = pauseSeconds,
            quote = ContentFilterLists.motivationalQuotes.random(),
        )
    }

    private fun persistAndGoHome(intentTag: String) {
        val data = overlayState ?: parseIntent(intent)
        if (data.pkg.isNotBlank()) {
            RegainApp.instance.appScope.launch {
                runCatching {
                    RegainApp.instance.repository.recordBlockIntent(data.pkg, intentTag, bypassed = false)
                }
            }
        }
        val openRegain = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(openRegain)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_TARGET_LABEL = "extra_target_label"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_STRICT = "extra_strict"
        const val EXTRA_PAUSE_SECONDS = "extra_pause_seconds"
    }
}
