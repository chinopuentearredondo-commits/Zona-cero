package com.example.game.audio

import android.content.Context

data class AudioSettings(
    val masterEnabled: Boolean = true,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val ambientVolume: Float = 0.72f,
    val musicVolume: Float = 0.70f,
    val geigerVolume: Float = 0.80f,
    val vibrationEnabled: Boolean = true,
) {
    fun effectiveSfx(): Float = if (masterEnabled) (masterVolume * sfxVolume).coerceIn(0f, 1f) else 0f
    fun effectiveAmbient(): Float = if (masterEnabled) (masterVolume * ambientVolume).coerceIn(0f, 1f) else 0f
    fun effectiveMusic(): Float = if (masterEnabled) (masterVolume * musicVolume).coerceIn(0f, 1f) else 0f
    fun effectiveGeiger(): Float = if (masterEnabled) (masterVolume * geigerVolume).coerceIn(0f, 1f) else 0f
}

enum class FootstepSurface {
    WOOD,
    ASPHALT,
    DIRT,
    GRASS,
    PUDDLE,
}

enum class SoundEffect {
    STEP_WOOD,
    STEP_ASPHALT,
    STEP_DIRT,
    STEP_GRASS,
    STEP_PUDDLE,
    LOOT_PICKUP,
    LOOT_METAL,
    CONTAINER_OPEN,
    USE_EAT,
    USE_DRINK,
    USE_MED,
    EQUIP_GEAR,
    DROP_ITEM,
    WATER_FILL,
    WATER_PURIFY,
    WATER_FIZZ,
    DOOR_ENTER,
    DOOR_EXIT,
    DOOR_LOCKED,
    DOOR_UNLOCK,
    ATTACK_SWING,
    RAT_HIT,
    WEAPON_BREAK,
    FLASHLIGHT_CLICK,
    FLASHLIGHT_BURST,
    MAX_BARK,
    MAX_WHIMPER,
    RADIO_STATIC,
    ROPE_USE,
    MATCH_STRIKE,
    UI_CLICK,
    GEIGER_CLICK,
}

class AudioSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AudioSettings = AudioSettings(
        masterEnabled = prefs.getBoolean(KEY_ENABLED, true),
        masterVolume = prefs.getFloat(KEY_MASTER, 0.85f).coerceIn(0f, 1f),
        sfxVolume = prefs.getFloat(KEY_SFX, 0.90f).coerceIn(0f, 1f),
        ambientVolume = prefs.getFloat(KEY_AMBIENT, 0.72f).coerceIn(0f, 1f),
        musicVolume = prefs.getFloat(KEY_MUSIC, 0.70f).coerceIn(0f, 1f),
        geigerVolume = prefs.getFloat(KEY_GEIGER, 0.80f).coerceIn(0f, 1f),
        vibrationEnabled = prefs.getBoolean(KEY_VIBRATION, true),
    )

    fun save(settings: AudioSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.masterEnabled)
            .putFloat(KEY_MASTER, settings.masterVolume.coerceIn(0f, 1f))
            .putFloat(KEY_SFX, settings.sfxVolume.coerceIn(0f, 1f))
            .putFloat(KEY_AMBIENT, settings.ambientVolume.coerceIn(0f, 1f))
            .putFloat(KEY_MUSIC, settings.musicVolume.coerceIn(0f, 1f))
            .putFloat(KEY_GEIGER, settings.geigerVolume.coerceIn(0f, 1f))
            .putBoolean(KEY_VIBRATION, settings.vibrationEnabled)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "zona_cero_audio_prefs"
        const val KEY_ENABLED = "master_enabled"
        const val KEY_MASTER = "master_volume"
        const val KEY_SFX = "sfx_volume"
        const val KEY_AMBIENT = "ambient_volume"
        const val KEY_MUSIC = "music_volume"
        const val KEY_GEIGER = "geiger_volume"
        const val KEY_VIBRATION = "vibration_enabled"
    }
}
