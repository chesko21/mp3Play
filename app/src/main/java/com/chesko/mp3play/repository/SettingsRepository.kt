package com.chesko.mp3play.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import com.chesko.mp3play.model.Song
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("music_settings", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getUserName(): String = prefs.getString("user_name", "Chesko") ?: "Chesko"
    fun setUserName(name: String) = prefs.edit { putString("user_name", name) }

    fun getUserEmail(): String = prefs.getString("user_email", "cheskomusic@gmail.com") ?: "cheskomusic@gmail.com"
    fun setUserEmail(email: String) = prefs.edit { putString("user_email", email) }

    fun getEqualizerEnabled(): Boolean = prefs.getBoolean("eq_enabled", true)
    fun setEqualizerEnabled(enabled: Boolean) = prefs.edit { putBoolean("eq_enabled", enabled) }

    fun getEqualizerPreset(): String = prefs.getString("eq_preset", "Normal") ?: "Normal"
    fun setEqualizerPreset(preset: String) = prefs.edit { putString("eq_preset", preset) }

    fun getEqualizerBands(): List<Float> {
        val bandsString = prefs.getString("eq_bands", "0.5,0.5,0.5,0.5,0.5") ?: "0.5,0.5,0.5,0.5,0.5"
        return bandsString.split(",").mapNotNull { it.toFloatOrNull() }
    }
    fun setEqualizerBands(bands: List<Float>) = prefs.edit { putString("eq_bands", bands.joinToString(",")) }

    fun getBassBoost(): Float = prefs.getFloat("eq_bass", 0.5f)
    fun setBassBoost(value: Float) = prefs.edit { putFloat("eq_bass", value) }

    fun getVirtualizer(): Float = prefs.getFloat("eq_virtualizer", 0.3f)
    fun setVirtualizer(value: Float) = prefs.edit { putFloat("eq_virtualizer", value) }

    fun getReverb(): Float = prefs.getFloat("eq_reverb", 0.2f)
    fun setReverb(value: Float) = prefs.edit { putFloat("eq_reverb", value) }

    fun getAudioQuality(): String = prefs.getString("audio_quality", "High") ?: "High"
    fun setAudioQuality(quality: String) = prefs.edit { putString("audio_quality", quality) }

    fun isDarkMode(): Boolean = prefs.getBoolean("dark_mode", true)
    fun setDarkMode(enabled: Boolean) = prefs.edit { putBoolean("dark_mode", enabled) }

    fun getMusicFolderMode(): String = prefs.getString("music_folder_mode", "Automatic") ?: "Automatic"
    fun setMusicFolderMode(mode: String) = prefs.edit { putString("music_folder_mode", mode) }

    fun getProfileImageUri(): String? = prefs.getString("profile_image_uri", null)
    fun setProfileImageUri(uri: String) = prefs.edit { putString("profile_image_uri", uri) }

    fun isIntroCompleted(): Boolean = prefs.getBoolean("intro_completed", false)
    fun setIntroCompleted(completed: Boolean) = prefs.edit { putBoolean("intro_completed", completed) }

    private data class SongEntity(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String,
        val data: String,
        val duration: Long,
        val albumId: Long,
        val uri: String,
        val albumArtUri: String?
    )

    private fun Song.toEntity() = SongEntity(id, title, artist, album, data, duration, albumId, uri.toString(), albumArtUri?.toString())
    private fun SongEntity.toSong() = Song(id, title, artist, album, data, duration, albumId, uri.toUri(), albumArtUri?.toUri(), false)

    fun getFavoriteSongs(): List<Song> {
        val json = prefs.getString("favorite_songs_metadata", "[]") ?: "[]"
        val type = object : TypeToken<List<SongEntity>>() {}.type
        val entities: List<SongEntity> = gson.fromJson(json, type)
        return entities.map { it.toSong().copy(isFavorite = true) }
    }

    fun getFavoriteIds(): Set<Long> = getFavoriteSongs().map { it.id }.toSet()

    fun toggleFavorite(song: Song) {
        val favorites = getFavoriteSongs().toMutableList()
        val existing = favorites.find { it.id == song.id }
        if (existing != null) {
            favorites.removeAll { it.id == song.id }
        } else {
            favorites.add(0, song.copy(isFavorite = true))
        }
        val entities = favorites.map { it.toEntity() }
        prefs.edit {
            putString("favorite_songs_metadata", gson.toJson(entities))
            putLong("favorites_last_updated", System.currentTimeMillis())
        }
    }

    fun getRecentlyPlayedSongs(): List<Song> {
        val json = prefs.getString("recently_played_songs_metadata", "[]") ?: "[]"
        val type = object : TypeToken<List<SongEntity>>() {}.type
        val entities: List<SongEntity> = gson.fromJson(json, type)
        val favoriteIds = getFavoriteIds()
        return entities.map { it.toSong().copy(isFavorite = favoriteIds.contains(it.id)) }
    }

    fun addRecentlyPlayed(song: Song) {
        val recent = getRecentlyPlayedSongs().toMutableList()
        recent.removeAll { it.id == song.id }
        recent.add(0, song)
        val limited = recent.take(100)
        val entities = limited.map { it.toEntity() }
        prefs.edit { putString("recently_played_songs_metadata", gson.toJson(entities)) }
    }

    fun getRecentlyPlayedIds(): List<Long> = getRecentlyPlayedSongs().map { it.id }

    fun getQueueSongs(): List<Song> {
        val json = prefs.getString("queue_songs_metadata", "[]") ?: "[]"
        val type = object : TypeToken<List<SongEntity>>() {}.type
        val entities: List<SongEntity> = gson.fromJson(json, type)
        val favoriteIds = getFavoriteIds()
        return entities.map { it.toSong().copy(isFavorite = favoriteIds.contains(it.id)) }
    }

    fun saveQueueSongs(songs: List<Song>) {
        val entities = songs.map { it.toEntity() }
        prefs.edit { putString("queue_songs_metadata", gson.toJson(entities)) }
    }
}
