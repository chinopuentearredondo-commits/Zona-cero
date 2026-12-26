package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.model.GameMode
import com.example.game.model.RegionId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full offline audio engine combining:
 * 1) SoundPool with realistic procedural WAV clips for low-latency overlapping SFX & surface footsteps.
 * 2) Streaming AudioTrack daemon thread for continuous exterior wind gusts, optional rain,
 *    muffled indoor wooden room tone, and tense bass-pulse battle music with smooth crossfading.
 * 3) Haptic feedback for Geiger clicks.
 */
class ZonaCeroAudioEngine(context: Context) {
    private val appContext = context.applicationContext

    @Volatile private var settings = AudioSettings()
    @Volatile private var targetWindGain = 0.65f
    @Volatile private var targetRainGain = 0f
    @Volatile private var targetIndoorGain = 0f
    @Volatile private var targetMusicGain = 0f
    @Volatile private var redZoneTension = 0f
    @Volatile private var paused = false
    @Volatile private var released = false

    private val soundIds = ConcurrentHashMap<SoundEffect, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private var streamThread: Thread? = null
    private var initThread: Thread? = null

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedIds.add(sampleId)
        }
        initThread = Thread({
            runCatching {
                val files = ProceduralSfxSynthesizer.ensureWavFiles(appContext)
                if (released) return@runCatching
                for ((effect, file) in files) {
                    val id = soundPool.load(file.absolutePath, 1)
                    if (id > 0) soundIds[effect] = id
                }
            }
        }, "ZonaCero-SfxLoader").apply {
            isDaemon = true
            start()
        }
        startAmbienceStream()
    }

    fun updateSettings(newSettings: AudioSettings) {
        settings = newSettings
    }

    fun updateAmbience(
        mode: GameMode,
        region: RegionId,
        isRaining: Boolean,
        inCombat: Boolean,
    ) {
        when (mode) {
            GameMode.TITLE -> {
                targetWindGain = 0.50f
                targetRainGain = 0f
                targetIndoorGain = 0f
                targetMusicGain = 0f
                redZoneTension = 0.15f
            }
            GameMode.PLAYING_2D -> {
                // Exterior: strictly wind ambience (+ rain layer if actively raining)
                targetWindGain = when (region) {
                    RegionId.PUEBLO -> 0.72f
                    RegionId.CARRETERA -> 0.85f
                    RegionId.GRANJAS -> 0.76f
                    RegionId.BOSQUE -> 0.80f
                    RegionId.ZONA_ROJA -> 0.98f
                }
                targetRainGain = if (isRaining) 0.52f else 0f
                targetIndoorGain = 0f
                targetMusicGain = if (inCombat) 0.90f else 0f
                redZoneTension = if (region == RegionId.ZONA_ROJA) 1f else 0f
            }
            GameMode.PLAYING_INTERIOR -> {
                // Inside house: muffled distant wind + subtle hollow wooden room tone
                targetWindGain = 0.16f
                targetRainGain = if (isRaining) 0.18f else 0f
                targetIndoorGain = 0.45f
                targetMusicGain = if (inCombat) 1.0f else 0f
                redZoneTension = if (region == RegionId.ZONA_ROJA) 0.75f else 0.1f
            }
            GameMode.GAME_OVER -> {
                targetWindGain = 0.38f
                targetRainGain = 0f
                targetIndoorGain = 0.25f
                targetMusicGain = 0f
                redZoneTension = 0.6f
            }
        }
    }

    fun play(effect: SoundEffect, volumeScale: Float = 1f, pitchJitter: Float = 0.04f) {
        if (released || paused) return
        val baseGain = if (effect == SoundEffect.GEIGER_CLICK) settings.effectiveGeiger() else settings.effectiveSfx()
        val vol = (baseGain * volumeScale).coerceIn(0f, 1f)
        if (vol <= 0.005f) return
        val id = soundIds[effect] ?: return
        if (!loadedIds.contains(id)) return
        val rate = if (pitchJitter > 0f) {
            (1f + (Random.nextFloat() * 2f - 1f) * pitchJitter).coerceIn(0.65f, 1.45f)
        } else 1f
        runCatching {
            soundPool.play(id, vol, vol, 1, 0, rate)
        }
    }

    fun playFootstep(surface: FootstepSurface, sprinting: Boolean) {
        val effect = when (surface) {
            FootstepSurface.WOOD -> SoundEffect.STEP_WOOD
            FootstepSurface.ASPHALT -> SoundEffect.STEP_ASPHALT
            FootstepSurface.DIRT -> SoundEffect.STEP_DIRT
            FootstepSurface.GRASS -> SoundEffect.STEP_GRASS
            FootstepSurface.PUDDLE -> SoundEffect.STEP_PUDDLE
        }
        val vol = if (surface == FootstepSurface.WOOD) {
            if (sprinting) 0.72f else 0.56f
        } else {
            if (sprinting) 0.56f else 0.42f
        }
        play(effect, volumeScale = vol, pitchJitter = 0.09f)
    }

    fun tickGeiger(intensity: Float) {
        if (released || paused) return
        val clamped = intensity.coerceIn(0.1f, 1f)
        play(SoundEffect.GEIGER_CLICK, volumeScale = 0.45f + clamped * 0.5f, pitchJitter = 0.08f)
        if (settings.masterEnabled && settings.vibrationEnabled) {
            val ms = (8 + (clamped * 16).toInt()).coerceIn(8, 28)
            runCatching {
                vibrator?.let {
                    if (it.hasVibrator()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            it.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
                        } else {
                            @Suppress("DEPRECATION")
                            it.vibrate(ms.toLong())
                        }
                    }
                }
            }
        }
    }

    fun pause() {
        paused = true
        runCatching { soundPool.autoPause() }
    }

    fun resume() {
        paused = false
        runCatching { soundPool.autoResume() }
    }

    fun release() {
        released = true
        paused = true
        runCatching { streamThread?.interrupt() }
        streamThread = null
        runCatching { initThread?.interrupt() }
        initThread = null
        runCatching { soundPool.release() }
    }

    private fun startAmbienceStream() {
        streamThread = Thread({
            val sr = ProceduralSfxSynthesizer.SAMPLE_RATE
            val chunkSamples = 1024
            val minBytes = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(chunkSamples * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            val outBuf = ShortArray(chunkSamples)
            val rng = Random(4207)

            // Smooth pink-noise filter state for realistic wind & rain
            var b0 = 0f; var b1 = 0f; var b2 = 0f
            var windLpLow = 0f
            var windLpMid = 0f
            var windPrev = 0f
            var rainHpPrev = 0f
            var rainLp = 0f
            var indoorLp = 0f

            // Smoothed envelope gains
            var curWind = 0f
            var curRain = 0f
            var curIndoor = 0f
            var curMusic = 0f
            var curTension = 0f

            // Clock in seconds for wind LFO gusts & tense battle music sequencer
            var sampleIdx = 0L
            val bpm = 126.0
            val sixteenthSec = (60.0 / bpm) / 4.0
            var bassPhase = 0.0
            var dronePhase = 0.0
            // D minor / Phrygian tense bass ostinato (Hz)
            val bassNotes = doubleArrayOf(
                73.42, 0.0, 73.42, 77.78, 73.42, 0.0, 87.31, 0.0,
                73.42, 0.0, 73.42, 77.78, 65.41, 0.0, 69.30, 0.0,
            )

            runCatching { track.play() }

            try {
                while (!released && !Thread.currentThread().isInterrupted) {
                    if (paused) {
                        Thread.sleep(80)
                        continue
                    }
                    val effAmb = settings.effectiveAmbient()
                    val effMus = settings.effectiveMusic()
                    val wTarget = targetWindGain * effAmb
                    val rTarget = targetRainGain * effAmb
                    val iTarget = targetIndoorGain * effAmb
                    val mTarget = targetMusicGain * effMus
                    val tTarget = redZoneTension

                    // Fast silence short-circuit when everything is muted
                    if (wTarget < 0.002f && rTarget < 0.002f && iTarget < 0.002f && mTarget < 0.002f &&
                        curWind < 0.002f && curRain < 0.002f && curIndoor < 0.002f && curMusic < 0.002f
                    ) {
                        outBuf.fill(0)
                        track.write(outBuf, 0, chunkSamples)
                        Thread.sleep(25)
                        continue
                    }

                    val smooth = 0.0007f
                    for (i in 0 until chunkSamples) {
                        curWind += (wTarget - curWind) * smooth
                        curRain += (rTarget - curRain) * smooth
                        curIndoor += (iTarget - curIndoor) * smooth
                        curMusic += (mTarget - curMusic) * 0.00045f
                        curTension += (tTarget - curTension) * 0.0002f

                        val t = sampleIdx.toDouble() / sr
                        sampleIdx++

                        val white = rng.nextFloat() * 2f - 1f
                        // Paul Kellet's lightweight pink noise filter
                        b0 = 0.99765f * b0 + white * 0.099046f
                        b1 = 0.96300f * b1 + white * 0.2965164f
                        b2 = 0.57000f * b2 + white * 1.0526913f
                        val pink = (b0 + b1 + b2 + white * 0.1848f) * 0.16f

                        var mix = 0f

                        // 1) EXTERIOR WIND (filtered gusts + faint howling whistle in open/red zones)
                        if (curWind > 0.001f) {
                            val gustA = 0.5f + 0.5f * sin(2.0 * PI * 0.09 * t).toFloat()
                            val gustB = 0.5f + 0.5f * sin(2.0 * PI * 0.17 * t + 1.4).toFloat()
                            val gust = (0.40f + 0.45f * gustA + 0.30f * gustB).coerceIn(0.25f, 1.25f)
                            val cutoff = (0.025f + 0.055f * gustA + 0.025f * curTension).coerceIn(0.018f, 0.14f)
                            windLpLow += (pink - windLpLow) * cutoff
                            // Gentle band-pass air layer
                            val hpAir = pink - windPrev * 0.92f
                            windPrev = pink
                            windLpMid += (hpAir - windLpMid) * (0.08f + 0.09f * gustB)
                            val rumble = sin(2.0 * PI * (48.0 + 11.0 * gustA) * t).toFloat() * 0.04f * curTension
                            mix += (windLpLow * 1.15f + windLpMid * 0.48f + rumble) * gust * curWind * 0.52f
                        }

                        // 2) RAIN (when raining outdoors or muffled indoors)
                        if (curRain > 0.001f) {
                            val rHp = white - rainHpPrev * 0.72f
                            rainHpPrev = white
                            rainLp += (rHp - rainLp) * 0.36f
                            val patter = if (rng.nextFloat() < 0.0045f) white * 0.55f else 0f
                            mix += (rainLp * 0.22f + patter * 0.18f) * curRain
                        }

                        // 3) INDOOR ROOM TONE (dark low hollow ambience inside houses)
                        if (curIndoor > 0.001f) {
                            indoorLp += (pink - indoorLp) * 0.014f
                            val drone = sin(2.0 * PI * 54.0 * t).toFloat() * 0.025f
                            mix += (indoorLp * 0.75f + drone) * curIndoor * 0.42f
                        }

                        // 4) BATTLE ACTION MUSIC (tense realistic 126 BPM pulse when fighting rats)
                        if (curMusic > 0.001f) {
                            val stepFloat = t / sixteenthSec
                            val stepIdx = stepFloat.toLong() % 16L
                            val stepTime = ((stepFloat - kotlin.math.floor(stepFloat)) * sixteenthSec).toFloat()

                            // Punchy dark sub-kick on 0, 4, 8, 12 + syncopated beat 14
                            var kick = 0f
                            if (stepIdx == 0L || stepIdx == 4L || stepIdx == 8L || stepIdx == 12L || stepIdx == 14L) {
                                val kFreq = 52.0 + 95.0 * exp(-stepTime * 38.0)
                                kick = sin(2.0 * PI * kFreq * stepTime).toFloat() * exp(-stepTime * 15f) * 0.42f
                            }

                            // Crisp muted industrial percussive tick
                            var tick = 0f
                            if (stepIdx % 2L == 1L) {
                                tick = white * exp(-stepTime * 68f) * 0.09f
                            } else if (stepIdx == 6L || stepIdx == 12L) {
                                tick = white * exp(-stepTime * 34f) * 0.16f
                            }

                            // Driving muted bass ostinato
                            val note = bassNotes[stepIdx.toInt()]
                            var bass = 0f
                            if (note > 0.0) {
                                bassPhase += (2.0 * PI * note) / sr
                                val raw = sin(bassPhase).toFloat() * 0.75f + sin(bassPhase * 2.0).toFloat() * 0.25f
                                bass = raw * exp(-stepTime * 11f) * 0.24f
                            }

                            // Tense low string/drone swell
                            dronePhase += (2.0 * PI * 146.83) / sr // D3
                            val swell = 0.5f + 0.5f * sin(2.0 * PI * 0.25 * t).toFloat()
                            val tension = sin(dronePhase).toFloat() * (0.045f + 0.035f * swell)

                            mix += (kick + tick + bass + tension) * curMusic * 0.78f
                        }

                        // Soft limiter to prevent clipping
                        val limited = when {
                            mix > 0.92f -> 0.92f + (mix - 0.92f) * 0.12f
                            mix < -0.92f -> -0.92f + (mix + 0.92f) * 0.12f
                            else -> mix
                        }.coerceIn(-0.98f, 0.98f)
                        outBuf[i] = (limited * 32767f).toInt().toShort()
                    }
                    track.write(outBuf, 0, chunkSamples)
                }
            } catch (_: InterruptedException) {
                // Clean shutdown
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }, "ZonaCero-AmbienceStream").apply {
            isDaemon = true
            start()
        }
    }
}
