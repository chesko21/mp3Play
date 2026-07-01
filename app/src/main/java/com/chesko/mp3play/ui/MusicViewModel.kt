package com.chesko.mp3play.ui

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import android.net.Uri
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.chesko.mp3play.PlaybackService
import com.chesko.mp3play.model.Song
import com.chesko.mp3play.repository.SongRepository
import com.chesko.mp3play.repository.SettingsRepository
import com.chesko.mp3play.repository.YoutubeRepository
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

class MusicViewModel(
    private val application: android.app.Application,
    private val repository: SongRepository,
    private val settingsRepository: SettingsRepository,
    private val youtubeRepository: YoutubeRepository
) : ViewModel() {
    
    class Factory(
        private val application: android.app.Application,
        private val repository: SongRepository,
        private val settingsRepository: SettingsRepository,
        private val youtubeRepository: YoutubeRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MusicViewModel::class.java)) {
                return MusicViewModel(application, repository, settingsRepository, youtubeRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    fun getApplication() = application

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs = _songs.asStateFlow()

    private val _currentSong = mutableStateOf<Song?>(null)
    val currentSong: State<Song?> = _currentSong

    private val _lastPlayedSong = mutableStateOf<Song?>(null)
    val lastPlayedSong: State<Song?> = _lastPlayedSong

    private val _recentlyPlayedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayedSongs = _recentlyPlayedSongs.asStateFlow()

    private val _powerMixSongs = MutableStateFlow<List<Song>>(emptyList())
    val powerMixSongs = _powerMixSongs.asStateFlow()

    private val _isPlaying = mutableStateOf(false)
    val isPlaying: State<Boolean> = _isPlaying

    private val _currentPosition = mutableStateOf(0L)
    val currentPosition: State<Long> = _currentPosition

    private val _shuffleMode = mutableStateOf(false)
    val shuffleMode: State<Boolean> = _shuffleMode

    private val _repeatMode = mutableStateOf(Player.REPEAT_MODE_OFF)
    val repeatMode: State<Int> = _repeatMode

    private val _userName = mutableStateOf(settingsRepository.getUserName())
    val userName: State<String> = _userName

    private val _userEmail = mutableStateOf(settingsRepository.getUserEmail())
    val userEmail: State<String> = _userEmail

    private val _profileImageUri = mutableStateOf(settingsRepository.getProfileImageUri())
    val profileImageUri: State<String?> = _profileImageUri

    private val _lyrics = mutableStateOf<String?>(null)
    val lyrics: State<String?> = _lyrics

    private val _eqEnabled = mutableStateOf(settingsRepository.getEqualizerEnabled())
    val eqEnabled: State<Boolean> = _eqEnabled

    private val _eqPreset = mutableStateOf(settingsRepository.getEqualizerPreset())
    val eqPreset: State<String> = _eqPreset

    private val _eqBands = mutableStateOf(settingsRepository.getEqualizerBands())
    val eqBands: State<List<Float>> = _eqBands

    private val _bassBoost = mutableStateOf(settingsRepository.getBassBoost())
    val bassBoost: State<Float> = _bassBoost

    private val _virtualizer = mutableStateOf(settingsRepository.getVirtualizer())
    val virtualizer: State<Float> = _virtualizer

    private val _reverb = mutableStateOf(settingsRepository.getReverb())
    val reverb: State<Float> = _reverb

    private val _audioQuality = mutableStateOf(settingsRepository.getAudioQuality())
    val audioQuality: State<String> = _audioQuality

    private val _isDarkMode = mutableStateOf(settingsRepository.isDarkMode())
    val isDarkMode: State<Boolean> = _isDarkMode

    private val _favoritesLastUpdated = mutableStateOf(settingsRepository.getFavoritesLastUpdated())
    val favoritesLastUpdated: State<Long> = _favoritesLastUpdated

    private val _musicFolderMode = mutableStateOf(settingsRepository.getMusicFolderMode())
    val musicFolderMode: State<String> = _musicFolderMode

    private var allYoutubeResults = listOf<Song>()
    private val _youtubeDisplayLimit = mutableStateOf(10)
    val youtubeDisplayLimit: State<Int> = _youtubeDisplayLimit

    private val _youtubeSearchResults = MutableStateFlow<List<Song>>(emptyList())
    val youtubeSearchResults = _youtubeSearchResults.asStateFlow()

    private val _trendingSongs = MutableStateFlow<List<Song>>(emptyList())
    val trendingSongs = _trendingSongs.asStateFlow()

    private val _recentHits = MutableStateFlow<List<Song>>(emptyList())
    val recentHits = _recentHits.asStateFlow()

    private val _isSearchingYoutube = mutableStateOf(false)
    val isSearchingYoutube: State<Boolean> = _isSearchingYoutube

    private val _isProcessingCache = mutableStateOf(false)
    val isProcessingCache: State<Boolean> = _isProcessingCache

    private val _downloadingSongs = mutableStateMapOf<Long, Boolean>()
    val downloadingSongs: Map<Long, Boolean> = _downloadingSongs

    private val activeDownloads = mutableSetOf<String>()

    private val _downloadProgress = mutableStateMapOf<Long, Float>()
    val downloadProgress: Map<Long, Float> = _downloadProgress

    private val _eventMessage = MutableSharedFlow<String>()
    val eventMessage = _eventMessage.asSharedFlow()

    init {
        loadSongs()
        fetchTrendingSongs()
    }

    fun fetchTrendingSongs() {
        viewModelScope.launch {
            try {
                val trending = youtubeRepository.getTrendingMusic()
                _trendingSongs.value = trending
                
                val hits = youtubeRepository.getRecentHits()
                _recentHits.value = hits
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Failed to fetch trending/hits: ${e.message}")
            }
        }
    }

    fun isSongDownloaded(song: Song): Boolean {
        val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
        val file = File(appDir, "$fileName.mp3")
        return file.exists() && file.length() > 0
    }

    fun getDownloadedSongUri(song: Song): Uri? {
        val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
        val file = File(appDir, "$fileName.mp3")
        return if (file.exists()) Uri.fromFile(file) else null
    }

    private suspend fun saveToPublicMusic(srcFile: File, fileName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentResolver = getApplication().contentResolver
            val contentValues = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, "$fileName.mp3")
                put(android.provider.MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/mp3Play")
                    put(android.provider.MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val collection = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val uri = contentResolver.insert(collection, contentValues) ?: return@withContext false

            contentResolver.openOutputStream(uri)?.use { outputStream ->
                srcFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)
            }
            true
        } catch (e: Exception) {
            Log.e("MusicViewModel", "Failed to copy to public Music: ${e.message}")
            false
        }
    }

    fun searchYoutube(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearchingYoutube.value = true
            _youtubeDisplayLimit.value = 100
            _youtubeSearchResults.value = emptyList()

            val results = youtubeRepository.searchYoutube(query)
            allYoutubeResults = results
            _youtubeSearchResults.value = results.take(_youtubeDisplayLimit.value)
            _isSearchingYoutube.value = false
        }
    }

    fun loadMoreYoutube() {
        if (_youtubeDisplayLimit.value < allYoutubeResults.size) {
            _youtubeDisplayLimit.value += 100
            _youtubeSearchResults.value = allYoutubeResults.take(_youtubeDisplayLimit.value)
        }
    }

    fun hasMoreYoutubeResults(): Boolean {
        return _youtubeDisplayLimit.value < allYoutubeResults.size
    }

    fun downloadSong(song: Song, customName: String? = null) {
        viewModelScope.launch {
            val videoId = if (song.data.contains("v=")) {
                song.data.substringAfter("v=").substringBefore("&")
            } else {
                song.data.substringAfterLast("/")
            }

            if (activeDownloads.contains(videoId)) return@launch
            activeDownloads.add(videoId)

            try {
                _downloadingSongs[song.id] = true
                _downloadProgress[song.id] = 0f
                val fileName = customName ?: song.title
                _eventMessage.emit("Downloading: $fileName...")

                val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
                if (!appDir.exists()) appDir.mkdirs()

                val safeTitle = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val destFile = File(appDir, "$safeTitle.mp3")

                val success = withContext(Dispatchers.IO) {
                    try {
                        val videoUrl = "https://www.youtube.com/watch?v=$videoId"
                        val request = com.yausername.youtubedl_android.YoutubeDLRequest(videoUrl)
                        
                        request.addOption("-f", "bestaudio/best")
                        request.addOption("-o", destFile.absolutePath)
                        request.addOption("--extract-audio")
                        request.addOption("--audio-format", "mp3")
                        request.addOption("--audio-quality", "0")
                        request.addOption("--no-mtime")
                        request.addOption("--extractor-args", "youtube:player_client=default,-android_sdkless")

                        com.yausername.youtubedl_android.YoutubeDL.getInstance().execute(request) { progress, eta, line ->
                            if (progress > 0) {
                                _downloadProgress[song.id] = progress / 100f
                            }
                            if (line.isNotEmpty()) Log.v("YoutubeDL", line)
                        }
                        destFile.exists() && destFile.length() > 0
                    } catch (e: Exception) {
                        Log.e("YoutubeViewModel", "Download error: ${e.message}")
                        false
                    }
                }

                if (success) {
                    _eventMessage.emit("Download complete: ${destFile.name}")

                    saveToPublicMusic(destFile, safeTitle)

                    android.media.MediaScannerConnection.scanFile(
                        getApplication(),
                        arrayOf(destFile.absolutePath),
                        arrayOf("audio/mpeg")
                    ) { path, uri ->
                        Log.d("MusicViewModel", "Scanned $path:")
                        Log.d("MusicViewModel", "-> uri=$uri")
                        viewModelScope.launch {
                            delay(500)
                            loadSongs()
                        }
                    }
                } else {
                    _eventMessage.emit("Download failed.")
                }
            } catch (e: Exception) {
                _eventMessage.emit("Error: ${e.message}")
            } finally {
                _downloadingSongs.remove(song.id)
                _downloadProgress.remove(song.id)
                activeDownloads.remove(videoId)
            }
        }
    }

    fun deleteDownloadedSong(song: Song) {
        viewModelScope.launch {
            try {
                val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
                val file = File(appDir, "$fileName.mp3")

                var deletedCount = 0

                if (file.exists()) {
                    if (file.delete()) deletedCount++
                }

                val contentResolver = getApplication().contentResolver
                val collection = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                val selection = "${android.provider.MediaStore.Audio.Media.DISPLAY_NAME} = ?"
                val selectionArgs = arrayOf("$fileName.mp3")
                
                val deletedMediaStore = contentResolver.delete(collection, selection, selectionArgs)
                if (deletedMediaStore > 0) deletedCount++

                if (deletedCount > 0) {
                    _eventMessage.emit("File deleted: ${song.title}")
                    loadSongs()
                } else {
                    _eventMessage.emit("File not found.")
                }
            } catch (e: Exception) {
                _eventMessage.emit("Error deleting file: ${e.message}")
            }
        }
    }

    fun loadSongs() {
        viewModelScope.launch {
            val fetchedSongs = repository.fetchSongs()
            val favoriteIds = settingsRepository.getFavoriteIds()
            val mappedSongs = fetchedSongs.map { song ->
                song.copy(isFavorite = favoriteIds.contains(song.id))
            }
            _songs.value = mappedSongs
            
            val recentIds = settingsRepository.getRecentlyPlayedIds()
            _recentlyPlayedSongs.value = recentIds.mapNotNull { id -> 
                mappedSongs.find { it.id == id } 
            }

            val powerMixIds = settingsRepository.getPowerMixIds()
            _powerMixSongs.value = powerMixIds.mapNotNull { id ->
                mappedSongs.find { it.id == id } ?: trendingSongs.value.find { it.id == id } ?: recentHits.value.find { it.id == id }
            }
            
            updatePlayerPlaylist()
        }
    }

    fun playNext(song: Song) {
        viewModelScope.launch {
            // Add to Power Mix (the queue)
            settingsRepository.addToPowerMix(song.id)
            val currentPowerMix = _powerMixSongs.value.toMutableList()
            if (!currentPowerMix.any { it.id == song.id }) {
                currentPowerMix.add(song)
                _powerMixSongs.value = currentPowerMix
            }

            // Media3 logic for Play Next
            controller?.let { player ->
                val metadataBuilder = MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                song.albumArtUri?.let { metadataBuilder.setArtworkUri(it) }

                val mediaItem = MediaItem.Builder()
                    .setMediaId(song.id.toString())
                    .setUri(song.uri)
                    .setMediaMetadata(metadataBuilder.build())
                    .build()

                val nextIndex = if (player.mediaItemCount > 0) player.currentMediaItemIndex + 1 else 0
                player.addMediaItem(nextIndex, mediaItem)
                _eventMessage.emit("Added to Power Mix (Queue)")
            }
        }
    }

    private fun updatePlayerPlaylist() {
        val player = controller ?: return
        if (_songs.value.isNotEmpty()) {
            val mediaItems = _songs.value.map { song ->
                val metadataBuilder = MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle("My Music")
                if (song.albumArtUri != null) {
                    metadataBuilder.setArtworkUri(song.albumArtUri)
                } else {
                    val fallbackUri = Uri.parse("android.resource://${application.packageName}/drawable/ic_music_splash")
                    metadataBuilder.setArtworkUri(fallbackUri)
                }

                MediaItem.Builder()
                    .setMediaId(song.id.toString())
                    .setUri(song.uri)
                    .setMediaMetadata(metadataBuilder.build())
                    .build()
            }
            
            val isPlayingBefore = player.playWhenReady
            val currentMediaItem = player.currentMediaItem
            
            player.setMediaItems(mediaItems, false)
            
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            
            player.playWhenReady = isPlayingBefore
        }
    }

    fun initController(context: Context) {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            val player = controllerFuture?.get() ?: return@addListener
            controller = player
            
            _isPlaying.value = player.isPlaying
            _shuffleMode.value = player.shuffleModeEnabled
            _repeatMode.value = player.repeatMode
            
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    viewModelScope.launch {
                        _eventMessage.emit("Playback error. Reconnecting...")
                    }
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        val duration = player.duration
                        if (duration > 0) {
                            _currentSong.value?.let { current ->
                                if (current.duration <= 0) {
                                    _currentSong.value = current.copy(duration = duration)
                                    _lastPlayedSong.value = _currentSong.value
                                }
                            }
                        }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    _lyrics.value = null 
                    val currentId = mediaItem?.mediaId?.toLongOrNull()
                    val song = _songs.value.find { it.id == currentId }
                    
                    if (song != null) {
                        _currentSong.value = song
                        addToRecentlyPlayed(song)
                    }

                    if (song != null && reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT && reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                         _lastPlayedSong.value = song
                    }
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    _shuffleMode.value = shuffleModeEnabled
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    _repeatMode.value = repeatMode
                }
            })
            
            updatePlayerPlaylist()
            updatePosition()

            sendEqCommand("SET_EQ_ENABLED", Bundle().apply { putBoolean("enabled", _eqEnabled.value) })
            sendEqCommand("SET_EQ_BANDS", Bundle().apply { putFloatArray("bands", _eqBands.value.toFloatArray()) })
            sendEqCommand("SET_BASS_BOOST", Bundle().apply { putFloat("strength", _bassBoost.value) })
            sendEqCommand("SET_VIRTUALIZER", Bundle().apply { putFloat("strength", _virtualizer.value) })
            sendEqCommand("SET_REVERB", Bundle().apply { putFloat("strength", _reverb.value) })
        }, MoreExecutors.directExecutor())
    }

    private fun updatePosition() {
        viewModelScope.launch {
            while (true) {
                if (_isPlaying.value) {
                    _currentPosition.value = controller?.currentPosition ?: 0L
                }
                delay(200)
            }
        }
    }

    fun stopAndClosePlayer() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        _currentSong.value = null
        _lastPlayedSong.value = null
        _isPlaying.value = false
        _lyrics.value = null
    }

    fun playSong(song: Song) {
        if (_currentSong.value?.id == song.id) {
            if (!_isPlaying.value) {
                controller?.play()
            }
            return
        }

        _lyrics.value = null
        _lastPlayedSong.value = song
        _currentSong.value = song
        addToRecentlyPlayed(song)

        val downloadedUri = getDownloadedSongUri(song)
        if (downloadedUri != null) {
            val offlineSong = song.copy(uri = downloadedUri)
            _currentPosition.value = 0L
            _currentSong.value = offlineSong
            _lastPlayedSong.value = offlineSong
            executePlay(offlineSong)
            viewModelScope.launch { _eventMessage.emit("Ready To Playing") }
            return
        }

        if (song.albumId == -1L && (song.data.contains("youtube.com") || song.data.contains("youtu.be"))) {
            val videoId = if (song.data.contains("v=")) {
                song.data.substringAfter("v=").substringBefore("&")
            } else {
                song.data.substringAfterLast("/")
            }

            if (activeDownloads.contains(videoId)) return
            
            val cacheFile = File(getApplication().cacheDir, "youtube_cache/$videoId.mp3")
            if (cacheFile.exists() && cacheFile.length() > 0) {
                val cachedUri = Uri.parse("file://${cacheFile.absolutePath}")
                val cachedSong = song.copy(uri = cachedUri)
                _currentPosition.value = 0L
                _currentSong.value = cachedSong
                _lastPlayedSong.value = cachedSong
                executePlay(cachedSong)
                viewModelScope.launch { _eventMessage.emit("Playing from Cache") }
                return
            }

            activeDownloads.add(videoId)

            controller?.let {
                it.stop()
                it.clearMediaItems()
            }
            viewModelScope.launch {
                try {
                    _isProcessingCache.value = true
                    _currentPosition.value = 0L
                    val streamUrl = youtubeRepository.getDirectAudioUrl(videoId)
                    
                    if (streamUrl != null) {
                        val streamUri = Uri.parse(streamUrl)
                        val streamSong = song.copy(uri = streamUri)
                        _currentSong.value = streamSong
                        _lastPlayedSong.value = streamSong
                        executePlay(streamSong)
                        _eventMessage.emit("Streaming Online...")

                        launch(Dispatchers.IO) {
                            youtubeRepository.getAudioFile(getApplication(), videoId)
                        }
                    } else {
                        _eventMessage.emit("Stream failed, trying to cache...")
                        val audioFile = youtubeRepository.getAudioFile(getApplication(), videoId)
                        if (audioFile != null) {
                            val cachedUri = Uri.parse("file://${audioFile.absolutePath}")
                            val cachedSong = song.copy(uri = cachedUri)
                            _currentSong.value = cachedSong
                            _lastPlayedSong.value = cachedSong
                            executePlay(cachedSong)
                            _eventMessage.emit("Ready to Playing")
                        } else {
                            _eventMessage.emit("Failed to load audio.")
                        }
                    }
                } catch (e: Exception) {
                    _eventMessage.emit("Network error.")
                } finally {
                    _isProcessingCache.value = false
                    activeDownloads.remove(videoId)
                }
            }
        } else {
            executePlay(song)
        }
    }

    private fun addToRecentlyPlayed(song: Song) {
        if (song.id == -1L) return
        
        settingsRepository.addRecentlyPlayedId(song.id)
        val currentRecent = _recentlyPlayedSongs.value.toMutableList()
        currentRecent.removeAll { it.id == song.id }
        currentRecent.add(0, song)
        _recentlyPlayedSongs.value = currentRecent.take(20)
    }

    private fun executePlay(song: Song) {
        controller?.let { player ->
            val index = _songs.value.indexOfFirst { it.id == song.id }
            if (index != -1) {
                if (player.mediaItemCount != _songs.value.size) {
                    player.stop()
                    player.clearMediaItems()
                    updatePlayerPlaylist()
                }
                player.seekTo(index, 0L)
                player.prepare()
                player.play()
            } else {
                playExternalSong(song)
            }
        }
    }

    private fun playExternalSong(song: Song) {
        controller?.let { player ->
            player.stop()
            player.clearMediaItems()
            
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
            if (song.albumArtUri != null) {
                metadataBuilder.setArtworkUri(song.albumArtUri)
            }

            val mediaItem = MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.uri)
                .setMediaMetadata(metadataBuilder.build())
                .build()

            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        }
    }

    fun togglePlayPause() {
        controller?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun skipNext() = controller?.seekToNext()
    fun skipPrevious() = controller?.seekToPrevious()
    fun seekTo(position: Long) = controller?.seekTo(position)

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun toggleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun toggleFavorite(song: Song) {
        settingsRepository.toggleFavorite(song.id)
        _favoritesLastUpdated.value = settingsRepository.getFavoritesLastUpdated()
        val updatedSongs = _songs.value.map {
            if (it.id == song.id) it.copy(isFavorite = !it.isFavorite) else it
        }
        _songs.value = updatedSongs

        if (_currentSong.value?.id == song.id) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = !(_currentSong.value?.isFavorite ?: false))
        }
        if (_lastPlayedSong.value?.id == song.id) {
            _lastPlayedSong.value = _lastPlayedSong.value?.copy(isFavorite = !(_lastPlayedSong.value?.isFavorite ?: false))
        }
    }

    fun updateUserName(name: String) {
        _userName.value = name
        settingsRepository.setUserName(name)
    }

    fun updateUserEmail(email: String) {
        _userEmail.value = email
        settingsRepository.setUserEmail(email)
    }

    fun updateProfileImage(uri: String) {
        _profileImageUri.value = uri
        settingsRepository.setProfileImageUri(uri)
    }

    fun toggleEqualizer() {
        _eqEnabled.value = !_eqEnabled.value
        settingsRepository.setEqualizerEnabled(_eqEnabled.value)
        sendEqCommand("SET_EQ_ENABLED", Bundle().apply { putBoolean("enabled", _eqEnabled.value) })
    }

    fun updateEqPreset(preset: String) {
        _eqPreset.value = preset
        settingsRepository.setEqualizerPreset(preset)
    }

    private fun sendEqCommand(action: String, args: Bundle) {
        controller?.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
    }

    fun updateEqBands(bands: List<Float>) {
        _eqBands.value = bands
        settingsRepository.setEqualizerBands(bands)
        sendEqCommand("SET_EQ_BANDS", Bundle().apply { putFloatArray("bands", bands.toFloatArray()) })
    }

    fun updateEqBand(index: Int, value: Float) {
        val currentBands = _eqBands.value.toMutableList()
        if (index in currentBands.indices) {
            currentBands[index] = value
            updateEqBands(currentBands)
        }
    }

    fun updateBassBoost(value: Float) {
        _bassBoost.value = value
        settingsRepository.setBassBoost(value)
        sendEqCommand("SET_BASS_BOOST", Bundle().apply { putFloat("strength", value) })
    }

    fun updateVirtualizer(value: Float) {
        _virtualizer.value = value
        settingsRepository.setVirtualizer(value)
        sendEqCommand("SET_VIRTUALIZER", Bundle().apply { putFloat("strength", value) })
    }

    fun updateReverb(value: Float) {
        _reverb.value = value
        settingsRepository.setReverb(value)
        sendEqCommand("SET_REVERB", Bundle().apply { putFloat("strength", value) })
    }

    fun setAudioQuality(quality: String) {
        _audioQuality.value = quality
        settingsRepository.setAudioQuality(quality)
    }

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
        settingsRepository.setDarkMode(_isDarkMode.value)
    }

    fun setMusicFolderMode(mode: String) {
        stopAndClosePlayer()
        _musicFolderMode.value = mode
        settingsRepository.setMusicFolderMode(mode)
        loadSongs()
    }

    fun fetchLyrics(song: Song) {
        viewModelScope.launch {
            val savedLyrics = settingsRepository.getCustomLyrics(song.id)
            if (savedLyrics != null) {
                _lyrics.value = savedLyrics
                return@launch
            }

            val (cleanArtist, cleanTitle) = getNormalizedMetadata(song)
            _lyrics.value = "Searching for lyrics on Google..."

            val scrapedLyrics = fetchLyricsByScraping(cleanArtist, cleanTitle)
            if (scrapedLyrics != null) {
                _lyrics.value = scrapedLyrics
            } else {
                _lyrics.value = "Lirik tidak di temukan untuk lagu ini."
            }
        }
    }

    fun saveCustomLyrics(song: Song, newLyrics: String) {
        settingsRepository.setCustomLyrics(song.id, newLyrics)
        if (_currentSong.value?.id == song.id) {
            _lyrics.value = newLyrics
        }
    }

    private fun getNormalizedMetadata(song: Song): Pair<String, String> {
        var artist = song.artist.trim()
        var title = song.title.trim()
        
        val noiseRegex = Regex("(?i)\\(.*?\\)|\\[.*?\\]|\\b(official|video|lyrics|audio|hd|4k|music video|full audio|remix|cover|karaoke|live|prod by|feat|ft)\\b|[^\\w\\s\\-\\']", RegexOption.IGNORE_CASE)
        
        title = title.replace(noiseRegex, " ").replace(Regex("\\s+"), " ").trim()
        artist = artist.replace(noiseRegex, " ").replace(Regex("\\s+"), " ").trim()
        
        if (artist.lowercase().contains("unknown") || artist.lowercase().contains("youtube") || artist.isEmpty()) {
            val separators = listOf(" - ", " – ", " — ", " : ", " | ")
            var found = false
            for (sep in separators) {
                if (title.contains(sep)) {
                    val parts = title.split(sep)
                    if (parts.size >= 2) {
                        artist = parts[0].trim()
                        title = parts.subList(1, parts.size).joinToString(" ").trim()
                        found = true
                        break
                    }
                }
            }
            if (!found && title.contains("-")) {
                 val parts = title.split("-")
                 artist = parts[0].trim()
                 title = parts.subList(1, parts.size).joinToString(" ").trim()
            }
        }
        
        if (artist.isEmpty() || artist.lowercase().contains("youtube")) {
            artist = ""
        }

        return artist to title
    }

    private suspend fun fetchLyricsByScraping(artist: String, title: String): String? = withContext(Dispatchers.IO) {
        try {
            val mxQuery = "$artist $title musixmatch".trim().replace(" ", "+")
            val mxUrl = "https://www.google.com/search?q=$mxQuery"
            val userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/119.0.0.0 Safari/537.36"
            
            val doc: Document = Jsoup.connect(mxUrl)
                .userAgent(userAgent)
                .timeout(10000)
                .get()
            
            val links = doc.select("a[href]")
            for (link in links) {
                val url = link.attr("abs:href")
                if (url.contains("musixmatch.com/lyrics/")) {
                    val scraped = tryFetchFromUrl(url, userAgent)
                    if (scraped != null) return@withContext scraped
                }
            }

            val query = "$artist $title lyrics".trim().replace(" ", "+")
            val searchUrl = "https://www.google.com/search?q=$query"
            val generalDoc: Document = Jsoup.connect(searchUrl).userAgent(userAgent).timeout(10000).get()
            
            val googleLyrics = generalDoc.select("div[data-lyricid]").firstOrNull() ?:
                             generalDoc.select("div.BNeawe.tAd7D.AP7Wnd").firstOrNull { it.text().lines().size > 5 } ?:
                             generalDoc.select("div.ob061r").firstOrNull() ?:
                             generalDoc.select("div.ujud9").firstOrNull()
            
            if (googleLyrics != null) {
                val lyricsText = googleLyrics.wholeText().trim()
                if (lyricsText.lines().size > 3) {
                    return@withContext lyricsText.substringBefore("Source:").trim()
                }
            }

            for (link in generalDoc.select("a[href]")) {
                val url = link.attr("abs:href")
                if (url.contains("genius.com/") || url.contains("azlyrics.com/lyrics/")) {
                    val scraped = tryFetchFromUrl(url, userAgent)
                    if (scraped != null) return@withContext scraped
                }
            }

            null
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun tryFetchFromUrl(url: String, userAgent: String): String? = withContext(Dispatchers.IO) {
        try {
            if (url.contains("azlyrics.com/lyrics/")) {
                val lyricsDoc = Jsoup.connect(url).userAgent(userAgent).timeout(5000).get()
                val lyrics = lyricsDoc.select("div:not([class]):not([id])").firstOrNull { 
                    it.parent()?.className() == "col-xs-12 col-lg-8 text-center" 
                }?.wholeText()?.trim()
                if (!lyrics.isNullOrEmpty()) return@withContext lyrics
            }
            if (url.contains("genius.com/") && url.contains("-lyrics")) {
                val lyricsDoc = Jsoup.connect(url).userAgent(userAgent).timeout(5000).get()
                val lyrics = lyricsDoc.select("div[class^=Lyrics__Container], .lyrics").joinToString("\n") { it.wholeText() }
                if (lyrics.isNotEmpty()) return@withContext lyrics
            }
            if (url.contains("musixmatch.com/lyrics/")) {
                val lyricsDoc = Jsoup.connect(url).userAgent(userAgent).timeout(5000).get()
                val lyrics = lyricsDoc.select("span.lyrics__content__ok").text()
                if (lyrics.isNotEmpty()) return@withContext lyrics
            }
            if (url.contains("songlyrics.com/") || url.contains("lyrics.com/")) {
                val lyricsDoc = Jsoup.connect(url).userAgent(userAgent).timeout(5000).get()
                val lyrics = lyricsDoc.select("#songLyricsDiv, .lyric-body").text()
                if (lyrics.length > 50) return@withContext lyrics
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        controller?.release()
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
