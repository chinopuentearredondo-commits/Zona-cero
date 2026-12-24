package com.example.game.audio

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates realistic, non-retro 16-bit mono PCM WAV clips once into app cache
 * so SoundPool can play overlapping low-latency SFX with pitch variation.
 */
object ProceduralSfxSynthesizer {
    const val SAMPLE_RATE = 22050
    private const val CACHE_DIR = "sfx_v1"

    fun ensureWavFiles(context: Context): Map<SoundEffect, File> {
        val dir = File(context.cacheDir, CACHE_DIR)
        if (!dir.exists()) dir.mkdirs()

        val result = mutableMapOf<SoundEffect, File>()
        for (effect in SoundEffect.entries) {
            val file = File(dir, "${effect.name.lowercase()}.wav")
            if (!file.exists() || file.length() < 64L) {
                val samples = synthesize(effect)
                writeWav(file, samples)
            }
            result[effect] = file
        }
        return result
    }

    private fun synthesize(effect: SoundEffect): ShortArray {
        val rng = Random(effect.ordinal * 7919 + 1337)
        return when (effect) {
            SoundEffect.STEP_WOOD -> synthWoodStep(rng)
            SoundEffect.STEP_ASPHALT -> synthAsphaltStep(rng)
            SoundEffect.STEP_DIRT -> synthDirtStep(rng)
            SoundEffect.STEP_GRASS -> synthGrassStep(rng)
            SoundEffect.STEP_PUDDLE -> synthPuddleStep(rng)
            SoundEffect.LOOT_PICKUP -> synthClothRustle(rng, 0.22f, 1.0f)
            SoundEffect.LOOT_METAL -> synthMetalPickup(rng)
            SoundEffect.CONTAINER_OPEN -> synthContainerOpen(rng)
            SoundEffect.USE_EAT -> synthEatCrunch(rng)
            SoundEffect.USE_DRINK -> synthDrinkGlug(rng)
            SoundEffect.USE_MED -> synthMedBandage(rng)
            SoundEffect.EQUIP_GEAR -> synthEquipBuckle(rng)
            SoundEffect.DROP_ITEM -> synthDropThud(rng)
            SoundEffect.WATER_FILL -> synthWaterFill(rng)
            SoundEffect.WATER_PURIFY -> synthWaterPurify(rng)
            SoundEffect.WATER_FIZZ -> synthWaterFizz(rng)
            SoundEffect.DOOR_ENTER -> synthDoorCreak(rng, closing = false)
            SoundEffect.DOOR_EXIT -> synthDoorCreak(rng, closing = true)
            SoundEffect.DOOR_LOCKED -> synthDoorLocked(rng)
            SoundEffect.DOOR_UNLOCK -> synthDoorUnlock(rng)
            SoundEffect.ATTACK_SWING -> synthAttackSwing(rng)
            SoundEffect.RAT_HIT -> synthRatHit(rng)
            SoundEffect.WEAPON_BREAK -> synthWeaponBreak(rng)
            SoundEffect.FLASHLIGHT_CLICK -> synthFlashlightClick(rng)
            SoundEffect.FLASHLIGHT_BURST -> synthFlashlightBurst(rng)
            SoundEffect.MAX_BARK -> synthMaxBark(rng)
            SoundEffect.MAX_WHIMPER -> synthMaxWhimper()
            SoundEffect.RADIO_STATIC -> synthRadioStatic(rng)
            SoundEffect.ROPE_USE -> synthRopeStretch(rng)
            SoundEffect.MATCH_STRIKE -> synthMatchStrike(rng)
            SoundEffect.UI_CLICK -> synthUiClick(rng)
            SoundEffect.GEIGER_CLICK -> synthGeigerClick(rng)
        }
    }

    private fun nSamples(sec: Float): Int = (sec * SAMPLE_RATE).toInt().coerceAtLeast(16)

    private fun finalize(buf: FloatArray, gain: Float = 0.88f): ShortArray {
        var peak = 0.001f
        for (v in buf) {
            val a = kotlin.math.abs(v)
            if (a > peak) peak = a
        }
        val scale = (gain / peak).coerceAtMost(3.0f)
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            out[i] = (buf[i] * scale * 32767f).coerceIn(-32767f, 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthWoodStep(rng: Random): ShortArray {
        val len = nSamples(0.28f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val noise = rng.nextFloat() * 2f - 1f
            lp += (noise - lp) * 0.19f
            // Hollow plank knock (115Hz + 245Hz) + heel scrape + faint indoor creak
            val heel = sin(2.0 * PI * 98.0 * t).toFloat() * exp(-t * 42f) * 0.9f
            val body = sin(2.0 * PI * 215.0 * t).toFloat() * exp(-t * 36f) * 0.55f
            val knock = lp * exp(-t * 50f) * 0.6f
            val creak = if (t in 0.025f..0.11f) {
                val ct = t - 0.025f
                sin(2.0 * PI * (480.0 - ct * 950.0) * ct).toFloat() * exp(-ct * 35f) * 0.14f
            } else 0f
            buf[i] = heel + body + knock + creak
        }
        // Subtle indoor wooden room slapback echo (~68ms)
        val echoDelay = (0.068f * SAMPLE_RATE).toInt()
        for (i in echoDelay until len) {
            buf[i] += buf[i - echoDelay] * 0.24f
        }
        return finalize(buf, 0.85f)
    }

    private fun synthAsphaltStep(rng: Random): ShortArray {
        val len = nSamples(0.14f)
        val buf = FloatArray(len)
        var lp = 0f
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.30f
            val grit = n - prev
            prev = n
            val thud = sin(2.0 * PI * 85.0 * t).toFloat() * exp(-t * 68f) * 0.72f
            val scuff = (lp * 0.5f + grit * 0.25f) * exp(-t * 34f)
            buf[i] = thud + scuff
        }
        return finalize(buf, 0.80f)
    }

    private fun synthDirtStep(rng: Random): ShortArray {
        val len = nSamples(0.19f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.22f
            val env = exp(-t * 22f) * (1f - exp(-t * 160f))
            val pebbles = if (rng.nextFloat() < 0.015f) (rng.nextFloat() * 2f - 1f) * 0.9f else 0f
            val thud = sin(2.0 * PI * 72.0 * t).toFloat() * exp(-t * 50f) * 0.45f
            buf[i] = lp * env * 0.9f + pebbles * env + thud
        }
        return finalize(buf, 0.75f)
    }

    private fun synthGrassStep(rng: Random): ShortArray {
        val len = nSamples(0.18f)
        val buf = FloatArray(len)
        var prev = 0f
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev
            prev = n
            lp += (hp - lp) * 0.36f
            val env = sin((t / 0.18f) * PI).toFloat().coerceAtLeast(0f) * exp(-t * 8f)
            val softThud = sin(2.0 * PI * 64.0 * t).toFloat() * exp(-t * 48f) * 0.22f
            buf[i] = lp * env * 0.85f + softThud
        }
        return finalize(buf, 0.62f)
    }

    private fun synthPuddleStep(rng: Random): ShortArray {
        val len = nSamples(0.28f)
        val buf = FloatArray(len)
        var lp = 0f
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev
            prev = n
            lp += (hp - lp) * 0.45f
            val splash = lp * exp(-t * 14f) * (1f - exp(-t * 90f))
            val drop1 = if (t > 0.04f) sin(2.0 * PI * (540.0 + (t - 0.04f) * 1800.0) * t).toFloat() * exp(-(t - 0.04f) * 45f) * 0.22f else 0f
            val drop2 = if (t > 0.11f) sin(2.0 * PI * (720.0 + (t - 0.11f) * 1500.0) * t).toFloat() * exp(-(t - 0.11f) * 52f) * 0.16f else 0f
            buf[i] = splash * 0.85f + drop1 + drop2
        }
        return finalize(buf, 0.78f)
    }

    private fun synthClothRustle(rng: Random, dur: Float, brightness: Float): ShortArray {
        val len = nSamples(dur)
        val buf = FloatArray(len)
        var lp = 0f
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.75f
            prev = n
            lp += (hp - lp) * (0.28f * brightness)
            val env = sin((t / dur) * PI).toFloat().coerceAtLeast(0f) * (0.7f + 0.3f * sin(2.0 * PI * 18.0 * t).toFloat())
            val zip = if (t in 0.03f..0.11f) sin(2.0 * PI * (950.0 + t * 4200.0) * t).toFloat() * 0.18f else 0f
            buf[i] = lp * env + zip
        }
        return finalize(buf, 0.78f)
    }

    private fun synthMetalPickup(rng: Random): ShortArray {
        val len = nSamples(0.28f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.5f
            val clink1 = (sin(2.0 * PI * 2420.0 * t) + 0.6 * sin(2.0 * PI * 3810.0 * t)).toFloat() * exp(-t * 28f)
            val clink2 = if (t > 0.065f) {
                val u = t - 0.065f
                (sin(2.0 * PI * 2890.0 * u) + 0.5 * sin(2.0 * PI * 4320.0 * u)).toFloat() * exp(-u * 26f) * 0.7f
            } else 0f
            buf[i] = (clink1 + clink2) * 0.55f + lp * exp(-t * 45f) * 0.2f
        }
        return finalize(buf, 0.76f)
    }

    private fun synthContainerOpen(rng: Random): ShortArray {
        val len = nSamples(0.32f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.16f
            val latch = sin(2.0 * PI * 760.0 * t).toFloat() * exp(-t * 70f) * 0.6f
            val hinge = if (t > 0.05f) sin(2.0 * PI * (280.0 + (t - 0.05f) * 320.0) * t).toFloat() * exp(-(t - 0.05f) * 14f) * 0.3f else 0f
            val slide = lp * exp(-t * 10f) * 0.55f
            buf[i] = latch + hinge + slide
        }
        return finalize(buf, 0.80f)
    }

    private fun synthEatCrunch(rng: Random): ShortArray {
        val len = nSamples(0.34f)
        val buf = FloatArray(len)
        var lp = 0f
        val bites = floatArrayOf(0.01f, 0.12f, 0.22f)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.48f
            var v = 0f
            for (b in bites) {
                if (t >= b) {
                    val u = t - b
                    v += lp * exp(-u * 36f) * (0.7f + 0.3f * sin(2.0 * PI * 90.0 * u).toFloat())
                }
            }
            buf[i] = v
        }
        return finalize(buf, 0.72f)
    }

    private fun synthDrinkGlug(rng: Random): ShortArray {
        val len = nSamples(0.45f)
        val buf = FloatArray(len)
        var lp = 0f
        val gulps = floatArrayOf(0.02f, 0.18f, 0.32f)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.20f
            var v = 0f
            for ((idx, g) in gulps.withIndex()) {
                if (t >= g) {
                    val u = t - g
                    val f = 190f + idx * 35f + u * 520f
                    v += sin(2.0 * PI * f * u).toFloat() * exp(-u * 26f) * 0.65f + lp * exp(-u * 20f) * 0.3f
                }
            }
            buf[i] = v
        }
        return finalize(buf, 0.80f)
    }

    private fun synthMedBandage(rng: Random): ShortArray {
        val len = nSamples(0.32f)
        val buf = FloatArray(len)
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.85f
            prev = n
            val rip = if (t < 0.16f) hp * sin((t / 0.16f) * PI).toFloat() * 0.65f else 0f
            val pop = if (t > 0.17f) sin(2.0 * PI * 520.0 * (t - 0.17f)).toFloat() * exp(-(t - 0.17f) * 32f) * 0.4f else 0f
            buf[i] = rip + pop
        }
        return finalize(buf, 0.72f)
    }

    private fun synthEquipBuckle(rng: Random): ShortArray {
        val len = nSamples(0.20f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.35f
            val click = sin(2.0 * PI * 1450.0 * t).toFloat() * exp(-t * 85f) * 0.65f
            val lock = if (t > 0.05f) sin(2.0 * PI * 860.0 * (t - 0.05f)).toFloat() * exp(-(t - 0.05f) * 60f) * 0.5f else 0f
            val strap = lp * exp(-t * 22f) * 0.4f
            buf[i] = click + lock + strap
        }
        return finalize(buf, 0.78f)
    }

    private fun synthDropThud(rng: Random): ShortArray {
        val len = nSamples(0.18f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.14f
            val f = 140f - t * 380f
            buf[i] = sin(2.0 * PI * f.coerceAtLeast(48f) * t).toFloat() * exp(-t * 34f) * 0.85f + lp * exp(-t * 26f) * 0.45f
        }
        return finalize(buf, 0.78f)
    }

    private fun synthWaterFill(rng: Random): ShortArray {
        val len = nSamples(0.55f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.32f
            val env = sin((t / 0.55f) * PI).toFloat().coerceAtLeast(0f)
            // Rising resonance as bottle fills!
            val fillFreq = 260f + t * 920f
            val gurgle = sin(2.0 * PI * (fillFreq + 55f * sin(2.0 * PI * 19.0 * t).toFloat()) * t).toFloat() * 0.25f
            buf[i] = (lp * 0.75f + gurgle) * env
        }
        return finalize(buf, 0.82f)
    }

    private fun synthWaterPurify(rng: Random): ShortArray {
        val len = nSamples(0.50f)
        val buf = FloatArray(len)
        var prev = 0f
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.6f
            prev = n
            lp += (hp - lp) * 0.26f
            val env = sin((t / 0.50f) * PI).toFloat().coerceAtLeast(0f)
            val shimmer = if (t > 0.28f) sin(2.0 * PI * 1120.0 * (t - 0.28f)).toFloat() * exp(-(t - 0.28f) * 18f) * 0.20f else 0f
            buf[i] = lp * env * 0.85f + shimmer
        }
        return finalize(buf, 0.76f)
    }

    private fun synthWaterFizz(rng: Random): ShortArray {
        val len = nSamples(0.45f)
        val buf = FloatArray(len)
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev
            prev = n
            val env = exp(-t * 4.5f) * (1f - exp(-t * 80f))
            buf[i] = hp * env * 0.65f + (if (rng.nextFloat() < 0.03f) n * env else 0f)
        }
        return finalize(buf, 0.70f)
    }

    private fun synthDoorCreak(rng: Random, closing: Boolean): ShortArray {
        val len = nSamples(0.52f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.14f
            // Creaky metallic hinge sweep
            val hingeFreq = if (closing) 420f - t * 210f else 285f + t * 230f
            val wobble = 18f * sin(2.0 * PI * 27.0 * t).toFloat()
            val creak = (sin(2.0 * PI * (hingeFreq + wobble) * t) + 0.35 * sin(2.0 * PI * (hingeFreq * 2.02) * t)).toFloat() *
                sin((t / 0.38f).coerceIn(0f, 1f) * PI).toFloat() * 0.28f
            // Wood door thud / latch settle
            val thudAt = if (closing) 0.32f else 0.04f
            val thud = if (t >= thudAt) {
                val u = t - thudAt
                sin(2.0 * PI * 82.0 * u).toFloat() * exp(-u * 26f) * 0.85f + lp * exp(-u * 30f) * 0.45f
            } else 0f
            buf[i] = creak + thud
        }
        return finalize(buf, 0.86f)
    }

    private fun synthDoorLocked(rng: Random): ShortArray {
        val len = nSamples(0.24f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.25f
            val r1 = sin(2.0 * PI * 220.0 * t).toFloat() * exp(-t * 50f) * 0.7f
            val r2 = if (t > 0.10f) sin(2.0 * PI * 195.0 * (t - 0.10f)).toFloat() * exp(-(t - 0.10f) * 52f) * 0.65f else 0f
            buf[i] = r1 + r2 + lp * exp(-t * 25f) * 0.28f
        }
        return finalize(buf, 0.82f)
    }

    private fun synthDoorUnlock(rng: Random): ShortArray {
        val len = nSamples(0.34f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.4f
            val keyIn = sin(2.0 * PI * 1840.0 * t).toFloat() * exp(-t * 48f) * 0.45f
            val bolt = if (t > 0.12f) {
                val u = t - 0.12f
                sin(2.0 * PI * 680.0 * u).toFloat() * exp(-u * 38f) * 0.75f + lp * exp(-u * 35f) * 0.4f
            } else 0f
            buf[i] = keyIn + bolt
        }
        return finalize(buf, 0.84f)
    }

    private fun synthAttackSwing(rng: Random): ShortArray {
        val len = nSamples(0.22f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val cutoff = 0.08f + 0.42f * sin((t / 0.22f) * PI).toFloat()
            lp += (n - lp) * cutoff
            buf[i] = lp * sin((t / 0.22f) * PI).toFloat().coerceAtLeast(0f)
        }
        return finalize(buf, 0.80f)
    }

    private fun synthRatHit(rng: Random): ShortArray {
        val len = nSamples(0.26f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.22f
            val impact = sin(2.0 * PI * 115.0 * t).toFloat() * exp(-t * 42f) * 0.9f + lp * exp(-t * 36f) * 0.65f
            val squeak = if (t > 0.03f) {
                val u = t - 0.03f
                sin(2.0 * PI * (1950.0 - u * 4200.0) * u).toFloat() * exp(-u * 19f) * 0.36f
            } else 0f
            buf[i] = impact + squeak
        }
        return finalize(buf, 0.88f)
    }

    private fun synthWeaponBreak(rng: Random): ShortArray {
        val len = nSamples(0.36f)
        val buf = FloatArray(len)
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.6f
            prev = n
            val snap = hp * exp(-t * 18f) * 0.9f
            val crack = sin(2.0 * PI * (240.0 - t * 350.0) * t).toFloat() * exp(-t * 22f) * 0.55f
            buf[i] = snap + crack
        }
        return finalize(buf, 0.86f)
    }

    private fun synthFlashlightClick(rng: Random): ShortArray {
        val len = nSamples(0.08f)
        val buf = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val click = sin(2.0 * PI * 2100.0 * t).toFloat() * exp(-t * 130f)
            val snap = (rng.nextFloat() * 2f - 1f) * exp(-t * 180f) * 0.5f
            buf[i] = click + snap
        }
        return finalize(buf, 0.72f)
    }

    private fun synthFlashlightBurst(rng: Random): ShortArray {
        val len = nSamples(0.38f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.35f
            val hum = sin(2.0 * PI * (180.0 + t * 880.0) * t).toFloat() * exp(-t * 9f) * 0.5f
            val arc = lp * exp(-t * 11f) * 0.5f
            buf[i] = hum + arc
        }
        return finalize(buf, 0.82f)
    }

    private fun synthMaxBark(rng: Random): ShortArray {
        val len = nSamples(0.34f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.25f
            val f0 = when {
                t < 0.08f -> 260f + t * 1900f
                else -> (412f - (t - 0.08f) * 780f).coerceAtLeast(180f)
            }
            val env = sin((t / 0.24f).coerceIn(0f, 1f) * PI).toFloat()
            val voice = (sin(2.0 * PI * f0 * t) + 0.5 * sin(2.0 * PI * f0 * 2.0 * t) + 0.25 * sin(2.0 * PI * f0 * 3.0 * t)).toFloat()
            buf[i] = (voice * 0.55f + lp * 0.35f) * env
        }
        return finalize(buf, 0.82f)
    }

    private fun synthMaxWhimper(): ShortArray {
        val len = nSamples(0.55f)
        val buf = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = sin((t / 0.55f) * PI).toFloat().coerceAtLeast(0f)
            val f = 680f - t * 240f + 18f * sin(2.0 * PI * 9.0 * t).toFloat()
            buf[i] = (sin(2.0 * PI * f * t) + 0.25 * sin(2.0 * PI * f * 2.0 * t)).toFloat() * env
        }
        return finalize(buf, 0.58f)
    }

    private fun synthRadioStatic(rng: Random): ShortArray {
        val len = nSamples(0.55f)
        val buf = FloatArray(len)
        var prev = 0f
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.7f
            prev = n
            lp += (hp - lp) * 0.45f
            val env = sin((t / 0.55f) * PI).toFloat().coerceAtLeast(0f)
            val beep = if (t in 0.14f..0.28f) sin(2.0 * PI * 1020.0 * t).toFloat() * 0.35f else 0f
            buf[i] = lp * env * 0.75f + beep
        }
        return finalize(buf, 0.76f)
    }

    private fun synthRopeStretch(rng: Random): ShortArray {
        val len = nSamples(0.32f)
        val buf = FloatArray(len)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.18f
            val env = sin((t / 0.32f) * PI).toFloat().coerceAtLeast(0f)
            val tension = sin(2.0 * PI * (120.0 + t * 240.0) * t).toFloat() * env * 0.28f
            buf[i] = lp * env * 0.75f + tension
        }
        return finalize(buf, 0.74f)
    }

    private fun synthMatchStrike(rng: Random): ShortArray {
        val len = nSamples(0.36f)
        val buf = FloatArray(len)
        var prev = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val n = rng.nextFloat() * 2f - 1f
            val hp = n - prev * 0.8f
            prev = n
            val strike = if (t < 0.08f) hp * sin((t / 0.08f) * PI).toFloat() * 0.9f else 0f
            val whoosh = if (t >= 0.06f) n * exp(-(t - 0.06f) * 9f) * 0.65f else 0f
            buf[i] = strike + whoosh
        }
        return finalize(buf, 0.78f)
    }

    private fun synthUiClick(rng: Random): ShortArray {
        val len = nSamples(0.055f)
        val buf = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            val tone = sin(2.0 * PI * 980.0 * t).toFloat() * exp(-t * 115f)
            val n = (rng.nextFloat() * 2f - 1f) * exp(-t * 160f) * 0.2f
            buf[i] = tone + n
        }
        return finalize(buf, 0.50f)
    }

    private fun synthGeigerClick(rng: Random): ShortArray {
        val len = nSamples(0.032f)
        val buf = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / SAMPLE_RATE
            // Authentic crisp Geiger-Müller tube click impulse
            val impulse = (rng.nextFloat() * 2f - 1f) * exp(-t * 420f)
            val crack = sin(2.0 * PI * 3200.0 * t).toFloat() * exp(-t * 520f)
            buf[i] = impulse * 0.85f + crack * 0.55f
        }
        return finalize(buf, 0.92f)
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // mono
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2) // byte rate
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)

        val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcm.putShort(s)

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(pcm.array())
        }
    }
}
