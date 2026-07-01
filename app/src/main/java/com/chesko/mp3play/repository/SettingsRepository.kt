package com.chesko.mp3play.repository

import android.content.Context
import android.content.SharedPreferences

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("music_settings", Context.MODE_PRIVATE)

    fun getUserName(): String = prefs.getString("user_name", "Chesko") ?: "Chesko"
    fun setUserName(name: String) = prefs.edit().putString("user_name", name).apply()

    fun getUserEmail(): String = prefs.getString("user_email", "cheskomusic@gmail.com") ?: "cheskomusic@gmail.com"
    fun setUserEmail(email: String) = prefs.edit().putString("user_email", email).apply()

    fun getEqualizerEnabled(): Boolean = prefs.getBoolean("eq_enabled", true)
    fun setEqualizerEnabled(enabled: Boolean) = prefs.edit().putBoolean("eq_enabled", enabled).apply()

    fun getEqualizerPreset(): String = prefs.getString("eq_preset", "Normal") ?: "Normal"
    fun setEqualizerPreset(preset: String) = prefs.edit().putString("eq_preset", preset).apply()

    fun getEqualizerBands(): List<Float> {
        val bandsString = prefs.getString("eq_bands", "0.5,0.5,0.5,0.5,0.5") ?: "0.5,0.5,0.5,0.5,0.5"
        return bandsString.split(",").mapNotNull { it.toFloatOrNull() }
    }
    fun setEqualizerBands(bands: List<Float>) = prefs.edit().putString("eq_bands", bands.joinToString(",")).apply()

    fun getBassBoost(): Float = prefs.getFloat("eq_bass", 0.5f)
    fun setBassBoost(value: Float) = prefs.edit().putFloat("eq_bass", value).apply()

    fun getVirtualizer(): Float = prefs.getFloat("eq_virtualizer", 0.3f)
    fun setVirtualizer(value: Float) = prefs.edit().putFloat("eq_virtualizer", value).apply()

    fun getReverb(): Float = prefs.getFloat("eq_reverb", 0.2f)
    fun setReverb(value: Float) = prefs.edit().putFloat("eq_reverb", value).apply()

    fun getAudioQuality(): String = prefs.getString("audio_quality", "High") ?: "High"
    fun setAudioQuality(quality: String) = prefs.edit().putString("audio_quality", quality).apply()

    fun isDarkMode(): Boolean = prefs.getBoolean("dark_mode", true)
    fun setDarkMode(enabled: Boolean) = prefs.edit().putBoolean("dark_mode", enabled).apply()

    fun getMusicFolderMode(): String = prefs.getString("music_folder_mode", "Automatic") ?: "Automatic"
    fun setMusicFolderMode(mode: String) = prefs.edit().putString("music_folder_mode", mode).apply()

    fun getProfileImageUri(): String? = prefs.getString("profile_image_uri", null)
    fun setProfileImageUri(uri: String) = prefs.edit().putString("profile_image_uri", uri).apply()

    fun isIntroCompleted(): Boolean = prefs.getBoolean("intro_completed", false)
    fun setIntroCompleted(completed: Boolean) = prefs.edit().putBoolean("intro_completed", completed).apply()

    fun getFavoriteIds(): Set<Long> {
        val idsString = prefs.getString("favorite_ids", "") ?: ""
        if (idsString.isEmpty()) return emptySet()
        return idsString.split(",").mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun getFavoritesLastUpdated(): Long = prefs.getLong("favorites_last_updated", System.currentTimeMillis())

    fun toggleFavorite(songId: Long) {
        val currentIds = getFavoriteIds().toMutableSet()
        if (currentIds.contains(songId)) {
            currentIds.remove(songId)
        } else {
            currentIds.add(songId)
        }
        prefs.edit()
            .putString("favorite_ids", currentIds.joinToString(","))
            .putLong("favorites_last_updated", System.currentTimeMillis())
            .apply()
    }

    fun getCustomLyrics(songId: Long): String? = prefs.getString("lyrics_$songId", null)
    fun setCustomLyrics(songId: Long, lyrics: String) = prefs.edit().putString("lyrics_$songId", lyrics).apply()

    fun getRecentlyPlayedIds(): List<Long> {
        val idsString = prefs.getString("recently_played_ids", "") ?: ""
        if (idsString.isEmpty()) return emptyList()
        return idsString.split(",").mapNotNull { it.toLongOrNull() }
    }

    fun addRecentlyPlayedId(songId: Long) {
        val currentIds = getRecentlyPlayedIds().toMutableList()
        currentIds.remove(songId)
        currentIds.add(0, songId)
        val limitedIds = currentIds.take(100)
        prefs.edit().putString("recently_played_ids", limitedIds.joinToString(",")).apply()
    }

    fun getPowerMixIds(): List<Long> {
        val idsString = prefs.getString("power_mix_ids", "") ?: ""
        if (idsString.isEmpty()) return emptyList()
        return idsString.split(",").mapNotNull { it.toLongOrNull() }
    }

    fun addToPowerMix(songId: Long) {
        val currentIds = getPowerMixIds().toMutableList()
        if (!currentIds.contains(songId)) {
            currentIds.add(songId)
            prefs.edit().putString("power_mix_ids", currentIds.joinToString(",")).apply()
        }
    }
}
