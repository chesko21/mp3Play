package com.chesko.mp3play.ui

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import android.net.Uri
import android.net.TrafficStats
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
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

class MusicViewModel(
    private val application: Context,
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
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MusicViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MusicViewModel(application, repository, settingsRepository, youtubeRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    fun getApplication(): Context = application

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _currentSong = mutableStateOf<Song?>(null)
    val currentSong: State<Song?> = _currentSong

    private val _lastPlayedSong = mutableStateOf<Song?>(null)
    val lastPlayedSong: State<Song?> = _lastPlayedSong

    private val _recentlyPlayedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentlyPlayedSongs: StateFlow<List<Song>> = _recentlyPlayedSongs.asStateFlow()

    private val _powerMixSongs = MutableStateFlow<List<Song>>(emptyList())
    val powerMixSongs: StateFlow<List<Song>> = _powerMixSongs.asStateFlow()

    private val _isPlaying = mutableStateOf(false)
    val isPlaying: State<Boolean> = _isPlaying

    private val _currentPosition = mutableLongStateOf(0L)
    val currentPosition: State<Long> = _currentPosition

    private val _shuffleMode = mutableStateOf(false)
    val shuffleMode: State<Boolean> = _shuffleMode

    private val _repeatMode = mutableIntStateOf(Player.REPEAT_MODE_OFF)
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

    private val _bassBoost = mutableFloatStateOf(settingsRepository.getBassBoost())
    val bassBoost: State<Float> = _bassBoost

    private val _virtualizer = mutableFloatStateOf(settingsRepository.getVirtualizer())
    val virtualizer: State<Float> = _virtualizer

    private val _reverb = mutableFloatStateOf(settingsRepository.getReverb())
    val reverb: State<Float> = _reverb

    private val _audioQuality = mutableStateOf(settingsRepository.getAudioQuality())
    val audioQuality: State<String> = _audioQuality

    private val _isDarkMode = mutableStateOf(settingsRepository.isDarkMode())
    val isDarkMode: State<Boolean> = _isDarkMode

    private val _favoritesLastUpdated = mutableLongStateOf(settingsRepository.getFavoritesLastUpdated())
    val favoritesLastUpdated: State<Long> = _favoritesLastUpdated

    private val _musicFolderMode = mutableStateOf(settingsRepository.getMusicFolderMode())
    val musicFolderMode: State<String> = _musicFolderMode

    private val _audioSessionId = mutableStateOf<Int?>(null)
    val audioSessionId: State<Int?> = _audioSessionId

    private var allYoutubeResults = listOf<Song>()
    private val _youtubeDisplayLimit = mutableIntStateOf(15)
    val youtubeDisplayLimit: State<Int> = _youtubeDisplayLimit

    private val _youtubeSearchResults = MutableStateFlow<List<Song>>(emptyList())
    val youtubeSearchResults: StateFlow<List<Song>> = _youtubeSearchResults.asStateFlow()

    private val _trendingSongs = MutableStateFlow<List<Song>>(emptyList())
    val trendingSongs: StateFlow<List<Song>> = _trendingSongs.asStateFlow()

    private val _recentHits = MutableStateFlow<List<Song>>(emptyList())
    val recentHits: StateFlow<List<Song>> = _recentHits.asStateFlow()

    private val _newReleases = MutableStateFlow<List<Song>>(emptyList())
    val newReleases: StateFlow<List<Song>> = _newReleases.asStateFlow()

    private val _topCharts = MutableStateFlow<List<Song>>(emptyList())
    val topCharts: StateFlow<List<Song>> = _topCharts.asStateFlow()

    private val _indoHits = MutableStateFlow<List<Song>>(emptyList())
    val indoHits: StateFlow<List<Song>> = _indoHits.asStateFlow()

    private val _chillHits = MutableStateFlow<List<Song>>(emptyList())
    val chillHits: StateFlow<List<Song>> = _chillHits.asStateFlow()

    private val _isSearchingYoutube = mutableStateOf(false)
    val isSearchingYoutube: State<Boolean> = _isSearchingYoutube

    private val _isProcessingCache = mutableStateOf(false)
    val isProcessingCache: State<Boolean> = _isProcessingCache

    val _downloadingSongs = mutableStateMapOf<Long, Boolean>()
    val downloadingSongs: Map<Long, Boolean> = _downloadingSongs

    private val activeDownloads = mutableSetOf<String>()

    val _downloadProgress = mutableStateMapOf<Long, Float>()
    val downloadProgress: Map<Long, Float> = _downloadProgress

    private val _eventMessage = MutableSharedFlow<String>()
    val eventMessage = _eventMessage.asSharedFlow()

    private val _isSearchingDiscovery = mutableStateOf(false)
    val isSearchingDiscovery: State<Boolean> = _isSearchingDiscovery

    private val _sleepTimerMinutes = mutableIntStateOf(0)
    val sleepTimerMinutes: State<Int> = _sleepTimerMinutes

    private var sleepTimerJob: Job? = null

    private val _networkSpeed = mutableStateOf("0 KB/s")
    val networkSpeed: State<String> = _networkSpeed

    private var networkSpeedJob: Job? = null

    init {
        loadSongs()
        fetchTrendingSongs()
        startNetworkSpeedMonitor()
    }

    private fun startNetworkSpeedMonitor() {
        networkSpeedJob?.cancel()
        networkSpeedJob = viewModelScope.launch {
            var lastRxBytes = TrafficStats.getTotalRxBytes()
            var lastTime = System.currentTimeMillis()
            
            while (isActive) {
                delay(1000)
                val currentRxBytes = TrafficStats.getTotalRxBytes()
                val currentTime = System.currentTimeMillis()
                
                val bytesDiff = currentRxBytes - lastRxBytes
                val timeDiff = currentTime - lastTime
                
                if (timeDiff > 0 && bytesDiff > 0) {
                    val speedBytesPerSec = (bytesDiff * 1000) / timeDiff
                    _networkSpeed.value = formatSpeed(speedBytesPerSec)
                } else {
                    _networkSpeed.value = "0 KB/s"
                }
                
                lastRxBytes = currentRxBytes
                lastTime = currentTime
            }
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        return when {
            bytesPerSec >= 1024 * 1024 -> String.format("%.1f MB/s", bytesPerSec.toDouble() / (1024 * 1024))
            bytesPerSec >= 1024 -> String.format("%d KB/s", bytesPerSec / 1024)
            else -> "$bytesPerSec B/s"
        }
    }

    fun setSleepTimer(minutes: Int) {
        _sleepTimerMinutes.value = minutes
        sleepTimerJob?.cancel()
        
        if (minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes * 60 * 1000L)
                controller?.pause()
                _sleepTimerMinutes.value = 0
                _eventMessage.emit("Sleep timer finished. Music paused.")
            }
        }
    }

    fun fetchTrendingSongs() {
        viewModelScope.launch {
            _isSearchingDiscovery.value = true
            try {
                val region = java.util.Locale.getDefault().displayCountry
                _trendingSongs.value = youtubeRepository.getTrendingMusic(region)
                _recentHits.value = youtubeRepository.getRecentHits(region)
                _newReleases.value = youtubeRepository.getNewReleases(region)
                _topCharts.value = youtubeRepository.getTopCharts(region)
                _indoHits.value = youtubeRepository.getIndoHits(region)
                _chillHits.value = youtubeRepository.getChillHits()
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Failed to fetch discovery data: ${e.message}")
            } finally {
                _isSearchingDiscovery.value = false
            }
        }
    }

    fun isSongDownloaded(song: Song): Boolean {
        val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
        val file = File(appDir, "$fileName.mp3")
        return file.exists() && file.length() > 0
    }

    fun searchYoutube(query: String) {
        if (query.isBlank()) return
        
        viewModelScope.launch {
            _isSearchingYoutube.value = true
            try {
                val results = youtubeRepository.searchYoutube(query)
                allYoutubeResults = results
                _youtubeDisplayLimit.intValue = 15
                _youtubeSearchResults.value = allYoutubeResults.take(_youtubeDisplayLimit.intValue)
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Youtube search error: ${e.message}")
                _eventMessage.emit("Search failed: ${e.message}")
            } finally {
                _isSearchingYoutube.value = false
            }
        }
    }

    fun hasMoreYoutubeResults(): Boolean {
        return allYoutubeResults.size > _youtubeDisplayLimit.intValue
    }

    fun loadMoreYoutube() {
        _youtubeDisplayLimit.intValue += 15
        _youtubeSearchResults.value = allYoutubeResults.take(_youtubeDisplayLimit.intValue)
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
            
            val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            
            val itemUri = contentResolver.insert(collection, contentValues)
            itemUri?.let { uri ->
                contentResolver.openOutputStream(uri)?.use { output ->
                    srcFile.inputStream().use { input ->
                        input.copyTo(output)
                    }
                }
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0)
                    contentResolver.update(uri, contentValues, null, null)
                }
                return@withContext true
            }
            false
        } catch (e: Exception) {
            Log.e("MusicViewModel", "Failed to save to public music: ${e.message}")
            false
        }
    }

    fun loadSongs() {
        viewModelScope.launch {
            repository.getSongs().collect { songList ->
                val favoriteIds = settingsRepository.getFavoriteIds()
                val updatedSongs = songList.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                _songs.value = updatedSongs
                
                // Also update other lists with favorite status
                val favoriteUpdater = { list: List<Song> ->
                    list.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                }
                
                _trendingSongs.value = favoriteUpdater(_trendingSongs.value)
                _recentHits.value = favoriteUpdater(_recentHits.value)
                _newReleases.value = favoriteUpdater(_newReleases.value)
                _topCharts.value = favoriteUpdater(_topCharts.value)
                _indoHits.value = favoriteUpdater(_indoHits.value)
                _chillHits.value = favoriteUpdater(_chillHits.value)
                _recentlyPlayedSongs.value = favoriteUpdater(_recentlyPlayedSongs.value)
                _youtubeSearchResults.value = favoriteUpdater(_youtubeSearchResults.value)
                
                updatePlayerPlaylist()
            }
        }
    }

    private fun updatePlayerPlaylist() {
        val player = controller ?: return
        val currentMediaItems = mutableListOf<MediaItem>()
        for (i in 0 until player.mediaItemCount) {
            currentMediaItems.add(player.getMediaItemAt(i))
        }

        val newSongs = _songs.value
        if (currentMediaItems.size != newSongs.size) {
            val mediaItems = newSongs.map { song ->
                val metadata = MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setArtworkUri(song.albumArtUri)
                    .build()
                MediaItem.Builder()
                    .setMediaId(song.id.toString())
                    .setUri(song.uri)
                    .setMediaMetadata(metadata)
                    .build()
            }
            
            val isPlayingBefore = player.playWhenReady
            player.setMediaItems(mediaItems, false)
            
            // REMOVED: player.prepare() from here to prevent notification banner on startup
            
            player.playWhenReady = isPlayingBefore
        }
    }

    fun initController(context: Context) {
        if (controller != null) return
        
        val appContext = context.applicationContext
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        
        if (controllerFuture == null) {
            controllerFuture = MediaController.Builder(appContext, sessionToken)
                .setListener(object : MediaController.Listener {
                    override fun onCustomCommand(
                        controller: MediaController,
                        command: SessionCommand,
                        args: Bundle
                    ): ListenableFuture<androidx.media3.session.SessionResult> {
                        if (command.customAction == "AUDIO_SESSION_ID") {
                            val id = args.getInt("audioSessionId")
                            _audioSessionId.value = id
                        }
                        return Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS))
                    }
                })
                .buildAsync()

            controllerFuture?.addListener({
                try {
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
                            
                            // Search in local songs or recent youtube results/trending
                            val song = _songs.value.find { it.id == currentId } 
                                ?: allYoutubeResults.find { it.id == currentId }
                                ?: _trendingSongs.value.find { it.id == currentId }
                                ?: _recentHits.value.find { it.id == currentId }
                            
                            if (song != null) {
                                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                                    _currentSong.value = song
                                    addToRecentlyPlayed(song)
                                    _lastPlayedSong.value = song
                                    
                                    // If this is a YouTube song and the URI is not resolved, resolve it
                                    val currentUri = mediaItem?.localConfiguration?.uri?.toString() ?: ""
                                    if (song.albumId == -1L && (song.data.contains("youtube") || currentUri.contains("youtube.com"))) {
                                        if (!currentUri.contains("googlevideo.com") && !currentUri.startsWith("file://")) {
                                            resolveTransitionedYoutubeSong(song, player.currentMediaItemIndex)
                                        }
                                    }
                                }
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

                } catch (e: Exception) {
                    Log.e("MusicViewModel", "Failed to get MediaController: ${e.message}")
                }
            }, MoreExecutors.directExecutor())
        }
    }

    private fun updatePosition() {
        viewModelScope.launch {
            while (true) {
                controller?.let {
                    if (it.isPlaying) {
                        _currentPosition.value = it.currentPosition
                    }
                }
                delay(1000)
            }
        }
    }

    fun togglePlayPause() {
        controller?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun seekTo(position: Long) {
        controller?.seekTo(position)
        _currentPosition.value = position
    }

    fun skipNext() {
        controller?.seekToNext()
    }

    fun skipPrevious() {
        controller?.seekToPrevious()
    }

    fun toggleShuffle() {
        controller?.let {
            val nextMode = !it.shuffleModeEnabled
            it.shuffleModeEnabled = nextMode
            _shuffleMode.value = nextMode
        }
    }

    fun toggleRepeat() {
        controller?.let {
            val nextMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                else -> Player.REPEAT_MODE_OFF
            }
            it.repeatMode = nextMode
            _repeatMode.value = nextMode
        }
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

        if (song.albumId == -1L && (song.data.contains("youtube.com") || song.data.contains("youtu.be") || song.uri.toString().contains("googlevideo.com"))) {
            playYoutubeSong(song)
        } else {
            executePlay(song)
        }
    }

    private fun playYoutubeSong(song: Song) {
        val videoId = if (song.data.contains("v=")) {
            song.data.substringAfter("v=").substringBefore("&")
        } else if (song.data.contains("youtu.be/")) {
            song.data.substringAfterLast("/")
        } else {
            song.id.toString().takeIf { it.length > 5 } ?: "unknown"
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
    }

    fun playSearchList(songs: List<Song>, startIndex: Int, shuffle: Boolean = false) {
        val player = controller ?: return
        
        viewModelScope.launch {
            try {
                _isProcessingCache.value = true
                val safeIndex = startIndex.coerceIn(0, songs.size - 1)
                val targetSong = songs[safeIndex]

                val playableUri = if (targetSong.albumId == -1L && targetSong.data.contains("youtube")) {
                    val videoId = if (targetSong.data.contains("v=")) {
                        targetSong.data.substringAfter("v=").substringBefore("&")
                    } else if (targetSong.data.contains("youtu.be/")) {
                        targetSong.data.substringAfterLast("/")
                    } else {
                        targetSong.id.toString()
                    }
                    
                    val streamUrl = youtubeRepository.getDirectAudioUrl(videoId)
                    if (streamUrl != null) Uri.parse(streamUrl) else targetSong.uri
                } else {
                    targetSong.uri
                }

                player.stop()
                player.clearMediaItems()

                val mediaItems = songs.mapIndexed { index, song ->
                    val metadataBuilder = MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                    song.albumArtUri?.let { metadataBuilder.setArtworkUri(it) }

                    MediaItem.Builder()
                        .setMediaId(song.id.toString())
                        .setUri(if (index == safeIndex) playableUri else song.uri)
                        .setMediaMetadata(metadataBuilder.build())
                        .build()
                }
                
                player.setMediaItems(mediaItems)
                player.shuffleModeEnabled = shuffle
                player.seekTo(safeIndex, 0L)
                
                player.prepare()
                player.play()
                
                _currentSong.value = targetSong.copy(uri = playableUri)
                _lastPlayedSong.value = _currentSong.value
                _shuffleMode.value = shuffle
                _isPlaying.value = true
                _isProcessingCache.value = false
            } catch (e: Exception) {
                _isProcessingCache.value = false
                Log.e("MusicViewModel", "Error playing search list: ${e.message}")
                _eventMessage.emit("Playback error. Please try again.")
            }
        }
    }

    private fun resolveTransitionedYoutubeSong(song: Song, index: Int) {
        val player = controller ?: return
        
        viewModelScope.launch {
            try {
                _isProcessingCache.value = true
                val videoId = if (song.data.contains("v=")) {
                    song.data.substringAfter("v=").substringBefore("&")
                } else if (song.data.contains("youtu.be/")) {
                    song.data.substringAfterLast("/")
                } else {
                    song.id.toString()
                }

                val streamUrl = youtubeRepository.getDirectAudioUrl(videoId)
                if (streamUrl != null) {
                    val resolvedUri = Uri.parse(streamUrl)
                    val metadataBuilder = MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artist)
                    song.albumArtUri?.let { metadataBuilder.setArtworkUri(it) }

                    val newItem = MediaItem.Builder()
                        .setMediaId(song.id.toString())
                        .setUri(resolvedUri)
                        .setMediaMetadata(metadataBuilder.build())
                        .build()

                    player.replaceMediaItem(index, newItem)
                    player.prepare()
                    player.play()
                    
                    _currentSong.value = song.copy(uri = resolvedUri)
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Failed to resolve transitioned song: ${e.message}")
            } finally {
                _isProcessingCache.value = false
            }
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
            song.albumArtUri?.let { metadataBuilder.setArtworkUri(it) }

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

    fun deleteDownloadedSong(song: Song) {
        viewModelScope.launch {
            val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
            val file = File(appDir, "$fileName.mp3")
            
            if (file.exists()) {
                file.delete()
                _eventMessage.emit("Song deleted: ${song.title}")
                loadSongs() 
            }
        }
    }

    fun downloadNextInQueue(songs: List<Song>) {
        val nextToDownload = songs.find { !isSongDownloaded(it) && !activeDownloads.contains(it.id.toString()) }
        nextToDownload?.let { downloadSong(it) }
    }

    fun toggleFavorite(song: Song) {
        settingsRepository.toggleFavorite(song.id)
        _favoritesLastUpdated.value = settingsRepository.getFavoritesLastUpdated()
        
        val updateList = { list: List<Song> ->
            list.map { if (it.id == song.id) it.copy(isFavorite = !it.isFavorite) else it }
        }

        _songs.value = updateList(_songs.value)
        _trendingSongs.value = updateList(_trendingSongs.value)
        _recentHits.value = updateList(_recentHits.value)
        _newReleases.value = updateList(_newReleases.value)
        _topCharts.value = updateList(_topCharts.value)
        _indoHits.value = updateList(_indoHits.value)
        _chillHits.value = updateList(_chillHits.value)
        _recentlyPlayedSongs.value = updateList(_recentlyPlayedSongs.value)
        _powerMixSongs.value = updateList(_powerMixSongs.value)
        _youtubeSearchResults.value = updateList(_youtubeSearchResults.value)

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

    fun toggleDarkMode(enabled: Boolean = !_isDarkMode.value) {
        _isDarkMode.value = enabled
        settingsRepository.setDarkMode(enabled)
    }

    fun toggleEqualizer(enabled: Boolean = !_eqEnabled.value) {
        _eqEnabled.value = enabled
        settingsRepository.setEqualizerEnabled(enabled)
        sendEqCommand("SET_EQ_ENABLED", Bundle().apply { putBoolean("enabled", enabled) })
    }

    fun updateEqPreset(preset: String) {
        _eqPreset.value = preset
        settingsRepository.setEqualizerPreset(preset)
        sendEqCommand("SET_EQ_PRESET", Bundle().apply { putString("preset", preset) })
    }

    fun updateEqBands(bands: List<Float>) {
        _eqBands.value = bands
        settingsRepository.setEqualizerBands(bands)
        sendEqCommand("SET_EQ_BANDS", Bundle().apply { putFloatArray("bands", bands.toFloatArray()) })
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

    private fun sendEqCommand(action: String, args: Bundle) {
        controller?.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
    }

    fun setAudioQuality(quality: String) {
        _audioQuality.value = quality
        settingsRepository.setAudioQuality(quality)
    }

    fun setMusicFolderMode(mode: String) {
        _musicFolderMode.value = mode
        settingsRepository.setMusicFolderMode(mode)
    }

    fun fetchLyrics(song: Song) {
        viewModelScope.launch {
            _lyrics.value = "Searching lyrics..."
            val custom = settingsRepository.getCustomLyrics(song.id)
            if (custom != null) {
                _lyrics.value = custom
                return@launch
            }
            
            val (cleanTitle, cleanArtist) = getNormalizedMetadata(song)
            val lyrics = fetchLyricsByScraping(cleanTitle, cleanArtist)
            _lyrics.value = lyrics ?: "Lyrics not found"
        }
    }

    fun saveCustomLyrics(song: Song, lyrics: String) {
        viewModelScope.launch {
            settingsRepository.setCustomLyrics(song.id, lyrics)
            _lyrics.value = lyrics
        }
    }

    private fun getNormalizedMetadata(song: Song): Pair<String, String> {
        var title = song.title.lowercase()
        var artist = song.artist.lowercase()

        val removals = listOf(
            "(official video)", "[official video]", "(official audio)", "[official audio]",
            "(lyrics)", "[lyrics]", "(lyric video)", "(audio)", "feat.", "ft.", "&", ","
        )
        removals.forEach { title = title.replace(it, "") }

        title = title.substringBefore(" - ")

        if (song.title.contains(" - ")) {
            val parts = song.title.split(" - ")
            if (parts.size >= 2) {
                artist = parts[0].trim().lowercase()
                title = parts[1].trim().lowercase()
            }
        }

        return title.trim() to artist.trim()
    }

    private suspend fun fetchLyricsByScraping(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        try {
            val query = "$title $artist lyrics"
            val searchUrl = "https://www.google.com/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}"
            
            val doc = Jsoup.connect(searchUrl)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                .get()

            // Try to find Google's lyrics card
            val lyricsDiv = doc.select("div.hwc.PZPZWS").firstOrNull() ?: doc.select("div[data-lyricid]").firstOrNull()
            if (lyricsDiv != null) {
                return@withContext lyricsDiv.text().replace("Lyrics ", "").replace(Regex("([a-z])([A-Z])"), "$1\n$2")
            }

            // Try AZLyrics as fallback
            val azUrl = "https://www.azlyrics.com/lyrics/${artist.replace(" ", "")}/${title.replace(" ", "")}.html"
            val azDoc = Jsoup.connect(azUrl).get()
            val azLyrics = azDoc.select("div:not([class]):not([id])").firstOrNull { it.text().length > 100 }
            if (azLyrics != null) return@withContext azLyrics.text()

            null
        } catch (e: Exception) {
            Log.e("MusicViewModel", "Scraping failed: ${e.message}")
            null
        }
    }

    private suspend fun tryFetchFromUrl(url: String, selector: String): String? = withContext(Dispatchers.IO) {
        try {
            val doc = Jsoup.connect(url).get()
            val element = doc.select(selector).firstOrNull()
            element?.text()
        } catch (e: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkSpeedJob?.cancel()
        sleepTimerJob?.cancel()
        controller?.release()
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
    }

    fun stopAndClosePlayer() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        _currentSong.value = null
        _lastPlayedSong.value = null
        _isPlaying.value = false
    }

    fun playNext(song: Song) {
        controller?.let { player ->
            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setArtworkUri(song.albumArtUri)
                .build()
            val mediaItem = MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.uri)
                .setMediaMetadata(metadata)
                .build()
            player.addMediaItem(player.currentMediaItemIndex + 1, mediaItem)
            viewModelScope.launch { _eventMessage.emit("Added to play next: ${song.title}") }
        }
    }

    fun downloadSong(song: Song) {
        val videoId = if (song.data.contains("v=")) {
            song.data.substringAfter("v=").substringBefore("&")
        } else if (song.data.contains("youtu.be/")) {
            song.data.substringAfterLast("/")
        } else {
            song.id.toString()
        }

        if (_downloadingSongs.containsKey(song.id)) return

        _downloadingSongs[song.id] = true
        _downloadProgress[song.id] = 0f

        viewModelScope.launch {
            try {
                val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val appDir = File(getApplication().getExternalFilesDir(null), "mp3Play")
                if (!appDir.exists()) appDir.mkdirs()
                val destFile = File(appDir, "$fileName.mp3")

                _eventMessage.emit("Starting download: ${song.title}")

                val success = youtubeRepository.getAudioFile(getApplication(), videoId)
                if (success != null) {
                    success.copyTo(destFile, overwrite = true)
                    
                    // Add to public music folder too
                    saveToPublicMusic(destFile, fileName)
                    
                    _eventMessage.emit("Download complete: ${song.title}")
                    loadSongs()
                } else {
                    _eventMessage.emit("Download failed: ${song.title}")
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Download error: ${e.message}")
                _eventMessage.emit("Download error: ${song.title}")
            } finally {
                _downloadingSongs.remove(song.id)
                _downloadProgress.remove(song.id)
            }
        }
    }
}
