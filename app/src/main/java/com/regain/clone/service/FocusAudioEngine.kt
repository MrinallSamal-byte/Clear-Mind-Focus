package com.regain.clone.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.regain.clone.data.model.SoundTrackId
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure procedural stereo AudioTrack mixer that synthesizes all 12 Regain ambient
 * focus tracks and binaural beats locally on-device with zero external audio assets.
 *
 * Fixed:
 * - Independent per-track filter state (OCEAN_WAVES & FIREPLACE work standalone)
 * - Phase-accumulated crossfaded LOFI_DRONE chords (click-free 4s chord transitions)
 * - Serialized worker instance token (zero AudioTrack overlap on rapid stop/start)
 */
class FocusAudioEngine {
    private val sampleRate = 22050
    private val lock = Any()
    @Volatile private var activeToken: Long = 0L
    private var workerThread: Thread? = null
    @Volatile private var trackVolumes: Map<SoundTrackId, Float> = emptyMap()
    @Volatile private var isMuted: Boolean = false

    fun updateVolumes(volumes: Map<String, Float>) {
        val parsed = volumes.mapNotNull { (k, v) ->
            val id = SoundTrackId.entries.firstOrNull { it.name == k }
            if (id != null && v > 0.01f) id to v.coerceIn(0f, 1f) else null
        }.toMap()
        trackVolumes = parsed
        if (parsed.isNotEmpty() && !isMuted) {
            ensureStarted()
        } else if (parsed.isEmpty()) {
            stop()
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) stop() else if (trackVolumes.isNotEmpty()) ensureStarted()
    }

    fun activeTrackCount(): Int = trackVolumes.size

    private fun ensureStarted() {
        synchronized(lock) {
            if (workerThread?.isAlive == true && activeToken != 0L) return
            val myToken = System.nanoTime()
            activeToken = myToken
            val thread = Thread({ renderLoop(myToken) }, "RegainAudioMixer").apply {
                priority = Thread.NORM_PRIORITY
                isDaemon = true
            }
            workerThread = thread
            thread.start()
        }
    }

    fun stop() {
        val old: Thread?
        synchronized(lock) {
            activeToken = 0L
            old = workerThread
            workerThread = null
        }
        old?.interrupt()
    }

    private fun renderLoop(myToken: Long) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val frameCount = 1024
        val buffer = ShortArray(frameCount * 2)
        val rng = Random(System.nanoTime())

        // Shared base filters updated unconditionally so every track works standalone
        var brownState = 0.0
        var rainFilter = 0.0
        var pinkB0 = 0.0
        var pinkB1 = 0.0
        var pinkB2 = 0.0
        var windFilter = 0.0
        var oceanPhase = 0.0
        var spacePhase = 0.0
        var gammaPhaseL = 0.0
        var gammaPhaseR = 0.0
        var alphaPhaseL = 0.0
        var alphaPhaseR = 0.0
        var lofiPhase0 = 0.0
        var lofiPhase1 = 0.0
        var lofiPhase2 = 0.0
        var lofiLfoPhase = 0.0
        var sampleIndex = 0L
        val barSamples = sampleRate * 4L

        runCatching { track.play() }

        try {
            while (activeToken == myToken && !Thread.currentThread().isInterrupted) {
                val active = trackVolumes
                if (active.isEmpty() || isMuted) {
                    Thread.sleep(60)
                    continue
                }

                for (i in 0 until frameCount) {
                    var mixL = 0.0
                    var mixR = 0.0
                    val white = rng.nextDouble(-1.0, 1.0)
                    sampleIndex++
                    val t = sampleIndex.toDouble() / sampleRate

                    // Always advance core noise state so Ocean/Fireplace work standalone
                    brownState = (brownState + 0.025 * white) / 1.025
                    rainFilter = rainFilter * 0.80 + white * 0.20

                    active[SoundTrackId.WHITE_NOISE]?.let { vol ->
                        val s = white * 0.16 * vol
                        mixL += s
                        mixR += s
                    }

                    active[SoundTrackId.BROWN_NOISE]?.let { vol ->
                        val s = (brownState * 3.0).coerceIn(-1.0, 1.0) * 0.34 * vol
                        mixL += s
                        mixR += s
                    }

                    active[SoundTrackId.PINK_NOISE]?.let { vol ->
                        pinkB0 = 0.997 * pinkB0 + white * 0.029
                        pinkB1 = 0.985 * pinkB1 + white * 0.032
                        pinkB2 = 0.950 * pinkB2 + white * 0.048
                        val s = (pinkB0 + pinkB1 + pinkB2 + white * 0.08).coerceIn(-1.0, 1.0) * 0.25 * vol
                        mixL += s
                        mixR += s
                    }

                    active[SoundTrackId.RAIN]?.let { vol ->
                        val droplet = if (rng.nextDouble() > 0.9992) rng.nextDouble(-0.45, 0.45) else 0.0
                        val s = (rainFilter * 0.55 + droplet * 0.35) * 0.32 * vol
                        mixL += s
                        mixR += s * 0.96
                    }

                    active[SoundTrackId.OCEAN_WAVES]?.let { vol ->
                        oceanPhase += 2.0 * PI * 0.11 / sampleRate
                        val swell = 0.25 + 0.75 * ((sin(oceanPhase) + 1.0) * 0.5)
                        val wave = (rainFilter * 0.65 + brownState * 1.4) * swell * 0.35 * vol
                        mixL += wave
                        mixR += wave
                    }

                    active[SoundTrackId.FOREST_WIND]?.let { vol ->
                        val lfo = 0.35 + 0.65 * ((sin(2.0 * PI * 0.18 * t) + 1.0) * 0.5)
                        windFilter = windFilter * 0.94 + white * 0.06
                        val s = windFilter * lfo * 0.42 * vol
                        mixL += s * 0.9
                        mixR += s
                    }

                    active[SoundTrackId.FIREPLACE]?.let { vol ->
                        val rumble = (brownState * 2.6).coerceIn(-1.0, 1.0) * 0.22
                        val pop = if (rng.nextDouble() > 0.9994) rng.nextDouble(-0.7, 0.7) else 0.0
                        val s = (rumble + pop * 0.35) * vol
                        mixL += s
                        mixR += s
                    }

                    active[SoundTrackId.BINAURAL_GAMMA]?.let { vol ->
                        gammaPhaseL += 2.0 * PI * 200.0 / sampleRate
                        gammaPhaseR += 2.0 * PI * 240.0 / sampleRate
                        mixL += sin(gammaPhaseL) * 0.14 * vol
                        mixR += sin(gammaPhaseR) * 0.14 * vol
                    }

                    active[SoundTrackId.BINAURAL_ALPHA]?.let { vol ->
                        alphaPhaseL += 2.0 * PI * 180.0 / sampleRate
                        alphaPhaseR += 2.0 * PI * 190.0 / sampleRate
                        mixL += sin(alphaPhaseL) * 0.15 * vol
                        mixR += sin(alphaPhaseR) * 0.15 * vol
                    }

                    active[SoundTrackId.LOFI_DRONE]?.let { vol ->
                        lofiLfoPhase += 2.0 * PI * 0.25 / sampleRate
                        val bar = (sampleIndex / barSamples).toInt() % 4
                        val barPos = (sampleIndex % barSamples).toDouble() / barSamples.toDouble()
                        // Smooth fade-in/fade-out at bar edges removes clicks on chord change
                        val barFade = when {
                            barPos < 0.08 -> barPos / 0.08
                            barPos > 0.92 -> (1.0 - barPos) / 0.08
                            else -> 1.0
                        }
                        val freqs = when (bar) {
                            0 -> doubleArrayOf(130.81, 164.81, 196.00) // C maj
                            1 -> doubleArrayOf(110.00, 130.81, 164.81) // A min
                            2 -> doubleArrayOf(174.61, 220.00, 261.63) // F maj
                            else -> doubleArrayOf(146.83, 196.00, 220.00) // G/D
                        }
                        lofiPhase0 += 2.0 * PI * freqs[0] / sampleRate
                        lofiPhase1 += 2.0 * PI * freqs[1] / sampleRate
                        lofiPhase2 += 2.0 * PI * freqs[2] / sampleRate
                        val env = (0.75 + 0.25 * sin(lofiLfoPhase)) * barFade
                        val chord = (sin(lofiPhase0) + sin(lofiPhase1) + sin(lofiPhase2)) / 3.0
                        val s = chord * env * 0.16 * vol
                        mixL += s
                        mixR += s * (0.94 + 0.06 * sin(lofiLfoPhase * 2.0))
                    }

                    active[SoundTrackId.SPACE_AMBIANCE]?.let { vol ->
                        spacePhase += 2.0 * PI * 0.07 / sampleRate
                        val pad = sin(2 * PI * 73.42 * t) * 0.5 +
                            sin(2 * PI * 110.0 * t + sin(spacePhase)) * 0.35 +
                            sin(2 * PI * 146.83 * t) * 0.2
                        val s = pad * 0.13 * vol
                        mixL += s
                        mixR += s * 0.92
                    }

                    active[SoundTrackId.CLOCK_TICK]?.let { vol ->
                        val pos = sampleIndex % sampleRate
                        if (pos < 180) {
                            val decay = 1.0 - pos.toDouble() / 180.0
                            val freq = if ((sampleIndex / sampleRate) % 2L == 0L) 1200.0 else 950.0
                            val click = sin(2 * PI * freq * t) * decay * decay * 0.24 * vol
                            mixL += click
                            mixR += click
                        }
                    }

                    val outL = (mixL.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                    val outR = (mixR.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                    buffer[i * 2] = outL
                    buffer[i * 2 + 1] = outR
                }
                val written = track.write(buffer, 0, buffer.size)
                if (written < 0) break
            }
        } catch (_: InterruptedException) {
            // graceful shutdown
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
