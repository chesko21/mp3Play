package com.chesko.mp3play.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.TrafficStats
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.*
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.chesko.mp3play.model.Song
import com.chesko.mp3play.repository.SongRepository
import com.chesko.mp3play.repository.YoutubeRepository
import com.chesko.mp3play.PlaybackService
import com.chesko.mp3play.repository.SettingsRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class MusicViewModel(
    application: Context,
    private val repository: SongRepository,
    private val settingsRepository: SettingsRepository,
    private val youtubeRepository: YoutubeRepository,
) : AndroidViewModel(application as Application) {

    class Factory(
        private val application: Application,
        private val repository: SongRepository,
        private val settingsRepository: SettingsRepository,
        private val youtubeRepository: YoutubeRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MusicViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MusicViewModel(application, repository, settingsRepository, youtubeRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    fun getAppContext(): Context = getApplication()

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

    private val _isPlaying = mutableStateOf(value = false)
    val isPlaying: State<Boolean> = _isPlaying

    private val _currentPosition = mutableLongStateOf(0L)
    val currentPosition: State<Long> = _currentPosition

    private val _shuffleMode = mutableStateOf(value = false)
    val shuffleMode: State<Boolean> = _shuffleMode

    private val _repeatMode = mutableIntStateOf(Player.REPEAT_MODE_OFF)
    val repeatMode: State<Int> = _repeatMode

    private val _userName = mutableStateOf(settingsRepository.getUserName())
    val userName: State<String> = _userName

    private val _userEmail = mutableStateOf(settingsRepository.getUserEmail())
    val userEmail: State<String> = _userEmail

    private val _profileImageUri = mutableStateOf(settingsRepository.getProfileImageUri())
    val profileImageUri: State<String?> = _profileImageUri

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

    private val _musicFolderMode = mutableStateOf(settingsRepository.getMusicFolderMode())
    val musicFolderMode: State<String> = _musicFolderMode

    private val _audioSessionId = mutableStateOf<Int?>(null)
    val audioSessionId: State<Int?> = _audioSessionId

    private var allYoutubeResults: List<Song> = emptyList()
    private val _youtubeDisplayLimit = mutableIntStateOf(15)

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

    private val _deepFocusSongs = MutableStateFlow<List<Song>>(emptyList())
    val deepFocusSongs: StateFlow<List<Song>> = _deepFocusSongs.asStateFlow()

    private val _recommendedSongs = MutableStateFlow<List<Song>>(emptyList())
    val recommendedSongs: StateFlow<List<Song>> = _recommendedSongs.asStateFlow()

    private val _isSearchingYoutube = mutableStateOf(false)
    val isSearchingYoutube: State<Boolean> = _isSearchingYoutube

    private val _isProcessingCache = mutableStateOf(false)
    val isProcessingCache: State<Boolean> = _isProcessingCache

    val downloadingSongs = mutableStateMapOf<Long, Boolean>()

    private val activeDownloads = mutableSetOf<String>()

    val downloadProgress = mutableStateMapOf<Long, Float>()

    private val _eventMessage = MutableSharedFlow<String>()
    val eventMessage = _eventMessage.asSharedFlow()

    private val _isSearchingDiscovery = mutableStateOf(false)
    val isSearchingDiscovery: State<Boolean> = _isSearchingDiscovery
    private val streamUrlCache = mutableMapOf<String, Pair<String, Long>>()
    private val cacheExpiration = 43200_000L

    private val _sleepTimerMinutes = mutableIntStateOf(0)
    val sleepTimerMinutes: State<Int> = _sleepTimerMinutes

    private var sleepTimerJob: Job? = null

    private val _networkSpeed = mutableStateOf("0 KB/s")
    val networkSpeed: State<String> = _networkSpeed

    private var networkSpeedJob: Job? = null

    init {
        loadSongs()
        loadRecentlyPlayed()
        fetchTrendingSongs()
        startNetworkSpeedMonitor()
    }

    private fun loadRecentlyPlayed() {
        viewModelScope.launch {
            val recentSongs = settingsRepository.getRecentlyPlayedSongs()
            if (recentSongs.isNotEmpty()) {
                _recentlyPlayedSongs.value = recentSongs
            }
            
            val queueSongs = settingsRepository.getQueueSongs()
            if (queueSongs.isNotEmpty()) {
                _recommendedSongs.value = queueSongs
            }
        }
    }

    private fun startNetworkSpeedMonitor() {
        networkSpeedJob?.cancel()
        networkSpeedJob = viewModelScope.launch {
            var lastRxBytes = TrafficStats.getTotalRxBytes()
            var lastTime = System.currentTimeMillis()
            
            while (isActive) {
                delay(1.seconds)
                val currentRxBytes = TrafficStats.getTotalRxBytes()
                val currentTime = System.currentTimeMillis()
                
                val bytesDiff = currentRxBytes - lastRxBytes
                val timeDiff = currentTime - lastTime
                
                if ((timeDiff > 0) && (bytesDiff > 0)) {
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
            bytesPerSec >= (1024 * 1024) -> String.format(Locale.US, "%.1f MB/s", bytesPerSec.toDouble() / (1024 * 1024))
            bytesPerSec >= 1024 -> String.format(Locale.US, "%d KB/s", bytesPerSec / 1024)
            else -> String.format(Locale.US, "%d B/s", bytesPerSec)
        }
    }

    fun setSleepTimer(minutes: Int) {
        _sleepTimerMinutes.intValue = minutes
        sleepTimerJob?.cancel()
        
        if (minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes.minutes)
                controller?.pause()
                _sleepTimerMinutes.intValue = 0
                _eventMessage.emit("Sleep timer finished. Music paused.")
            }
        }
    }

    private var recommendationJob: Job? = null
    fun fetchRecommendedSongs(song: Song) {
        recommendationJob?.cancel()
        recommendationJob = viewModelScope.launch {
            try {
                // Search for related music based on title and artist
                val query = "${song.title} ${song.artist} related music"
                val results = withContext(Dispatchers.IO) {
                    youtubeRepository.searchYoutube(query)
                }
                
                withContext(Dispatchers.Default) {
                    val favoriteIds = settingsRepository.getFavoriteIds()
                    _recommendedSongs.value = results.asSequence()
                        .filter { it.id != song.id }
                        .map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                        .take(20)
                        .toList()
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Failed to fetch recommended songs: ${e.message}")
            }
        }
    }

    fun fetchTrendingSongs() {
        viewModelScope.launch {
            _isSearchingDiscovery.value = true
            try {
                val region = Locale.getDefault().displayCountry
                
                val results = withContext(Dispatchers.IO) {
                    val trendingDeferred = async { youtubeRepository.getTrendingMusic(region) }
                    val recentHitsDeferred = async { youtubeRepository.getRecentHits(region) }
                    val newReleasesDeferred = async { youtubeRepository.getNewReleases(region) }
                    val topChartsDeferred = async { youtubeRepository.getTopCharts(region) }
                    val indoHitsDeferred = async { youtubeRepository.getIndoHits(region) }
                    val chillHitsDeferred = async { youtubeRepository.getChillHits() }
                    val deepFocusDeferred = async { youtubeRepository.getDeepFocus() }
                    val powerMixDeferred = async { youtubeRepository.getPowerMix() }

                    awaitAll(
                        trendingDeferred,
                        recentHitsDeferred,
                        newReleasesDeferred,
                        topChartsDeferred,
                        indoHitsDeferred,
                        chillHitsDeferred,
                        deepFocusDeferred,
                        powerMixDeferred
                    )
                }

                withContext(Dispatchers.Default) {
                    val favoriteIds = settingsRepository.getFavoriteIds()
                    val favoriteUpdater = { list: List<Song> ->
                        list.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                    }

                    _trendingSongs.value = favoriteUpdater(results[0])
                    _recentHits.value = favoriteUpdater(results[1])
                    _newReleases.value = favoriteUpdater(results[2])
                    _topCharts.value = favoriteUpdater(results[3])
                    _indoHits.value = favoriteUpdater(results[4])
                    _chillHits.value = favoriteUpdater(results[5])
                    _deepFocusSongs.value = favoriteUpdater(results[6])
                    _powerMixSongs.value = favoriteUpdater(results[7])
                    loadRecentlyPlayed()
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Failed to fetch discovery data: ${e.message}")
            } finally {
                _isSearchingDiscovery.value = false
            }
        }
    }

    fun isSongDownloaded(song: Song): Boolean {
        val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val appDir = File(getAppContext().getExternalFilesDir(null), "mp3Play")
        val file = File(appDir, "$fileName.mp3")
        return file.exists() && file.length() > 0
    }

    fun searchYoutube(query: String) {
        if (query.isBlank()) return
        
        viewModelScope.launch {
            _isSearchingYoutube.value = true
            try {
                val results = withContext(Dispatchers.IO) {
                    youtubeRepository.searchYoutube(query)
                }
                
                withContext(Dispatchers.Default) {
                    val favoriteIds = settingsRepository.getFavoriteIds()
                    allYoutubeResults = results.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                    _youtubeDisplayLimit.intValue = 15
                    _youtubeSearchResults.value = allYoutubeResults.take(_youtubeDisplayLimit.intValue)
                }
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
        val appDir = File(getAppContext().getExternalFilesDir(null), "mp3Play")
        val file = File(appDir, "$fileName.mp3")
        return file.takeIf { it.exists() }?.toUri()
    }

    private suspend fun saveToPublicMusic(srcFile: File, fileName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentResolver = getAppContext().contentResolver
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
                withContext(Dispatchers.Default) {
                    val favoriteSongs = settingsRepository.getFavoriteSongs()
                    val favoriteIds = favoriteSongs.map { it.id }.toSet()

                    val updatedSongs = songList.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                    
                    val favoriteUpdater = { list: List<Song> ->
                        list.map { it.copy(isFavorite = favoriteIds.contains(it.id)) }
                    }
                    
                    _songs.value = updatedSongs
                    _trendingSongs.value = favoriteUpdater(_trendingSongs.value)
                    _recentHits.value = favoriteUpdater(_recentHits.value)
                    _newReleases.value = favoriteUpdater(_newReleases.value)
                    _topCharts.value = favoriteUpdater(_topCharts.value)
                    _indoHits.value = favoriteUpdater(_indoHits.value)
                    _chillHits.value = favoriteUpdater(_chillHits.value)
                    _recentlyPlayedSongs.value = favoriteUpdater(_recentlyPlayedSongs.value)
                    _youtubeSearchResults.value = favoriteUpdater(_youtubeSearchResults.value)
                    
                    withContext(Dispatchers.Main) {
                        updatePlayerPlaylist()
                    }
                }
            }
        }
    }

    private fun updatePlayerPlaylist() {
        val player = controller ?: return
        val newSongs = _songs.value
        
        if (player.mediaItemCount == newSongs.size) {
            var isDifferent = false
            if (newSongs.isNotEmpty() && player.mediaItemCount > 0) {
                if (player.getMediaItemAt(0).mediaId != newSongs[0].id.toString()) {
                    isDifferent = true
                }
            }
            if (!isDifferent) return
        }

        viewModelScope.launch(Dispatchers.Default) {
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
            
            withContext(Dispatchers.Main) {
                val isPlayingBefore = player.playWhenReady
                player.setMediaItems(mediaItems, false)
                player.playWhenReady = isPlayingBefore
            }
        }
    }

    fun initController(context: Context) {
        if (controller != null) return
        
        val appContext = context.applicationContext
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        
        if (controllerFuture == null) {
            controllerFuture = MediaController.Builder(appContext, sessionToken)
                .setListener(
                    object : MediaController.Listener {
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
                    _repeatMode.intValue = player.repeatMode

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
                            if (state == Player.STATE_READY || state == Player.STATE_BUFFERING) {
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

                        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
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

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            val currentId = mediaItem?.mediaId?.toLongOrNull()
                            
                            val song = _songs.value.find { it.id == currentId } 
                                ?: allYoutubeResults.find { it.id == currentId }
                                ?: _trendingSongs.value.find { it.id == currentId }
                                ?: _recentHits.value.find { it.id == currentId }
                            
                            if (song != null) {
                                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                                    _currentSong.value = song
                                    addToRecentlyPlayed(song)
                                    _lastPlayedSong.value = song
                                    fetchRecommendedSongs(song)
                                    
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
                            _repeatMode.intValue = repeatMode
                        }
                    })
                    
                    updatePlayerPlaylist()
                    updatePosition()

                    sendEqCommand("SET_EQ_ENABLED", Bundle().apply { putBoolean("enabled", _eqEnabled.value) })
                    sendEqCommand("SET_EQ_BANDS", Bundle().apply { putFloatArray("bands", _eqBands.value.toFloatArray()) })
                    sendEqCommand("SET_BASS_BOOST", Bundle().apply { putFloat("strength", _bassBoost.floatValue) })
                    sendEqCommand("SET_VIRTUALIZER", Bundle().apply { putFloat("strength", _virtualizer.floatValue) })
                    sendEqCommand("SET_REVERB", Bundle().apply { putFloat("strength", _reverb.floatValue) })

                } catch (e: Exception) {
                    Log.e("MusicViewModel", "Failed to get MediaController: ${e.message}")
                }
            }, MoreExecutors.directExecutor())
        }
    }

    private fun updatePosition() {
        networkSpeedJob?.cancel()
        networkSpeedJob = viewModelScope.launch {
            while (isActive) {
                controller?.let { player ->
                    if (player.isPlaying) {
                        _currentPosition.longValue = player.currentPosition
                        if (player.duration > 0) {
                            _currentSong.value?.let { current ->
                                if (current.duration <= 0) {
                                    _currentSong.value = current.copy(duration = player.duration)
                                    _lastPlayedSong.value = _currentSong.value
                                }
                            }
                        }
                    }
                }
                delay(1.seconds)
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
        _currentPosition.longValue = position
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
            _repeatMode.intValue = nextMode
        }
    }

    fun playSong(song: Song) {
        if (_currentSong.value?.id == song.id) {
            if (!_isPlaying.value) {
                controller?.play()
            }
            return
        }

        val player = controller
        if (player != null) {
            var indexInPlaylist = -1
            for (i in 0 until player.mediaItemCount) {
                if (player.getMediaItemAt(i).mediaId == song.id.toString()) {
                    indexInPlaylist = i
                    break
                }
            }
            
            if (indexInPlaylist != -1) {
                if (player.currentMediaItemIndex == indexInPlaylist) {
                    if (!player.isPlaying) player.play()
                } else {
                    player.seekTo(indexInPlaylist, 0L)
                    player.prepare()
                    player.play()
                }
                _currentSong.value = song
                _lastPlayedSong.value = song
                addToRecentlyPlayed(song)
                fetchRecommendedSongs(song)
                return
            }
        }

        _currentSong.value = song
        _lastPlayedSong.value = song
        _currentPosition.longValue = 0L
        addToRecentlyPlayed(song)
        fetchRecommendedSongs(song)

        val downloadedUri = getDownloadedSongUri(song)
        if (downloadedUri != null) {
            val offlineSong = song.copy(uri = downloadedUri)
            _currentSong.value = offlineSong
            _lastPlayedSong.value = offlineSong
            executePlay(offlineSong)
            viewModelScope.launch { _eventMessage.emit("Playing Offline") }
            return
        }

        if (song.albumId == -1L && (song.data.contains("youtube.com") || song.data.contains("youtu.be") || song.uri.toString().contains("googlevideo.com"))) {
            playYoutubeSong(song)
        } else {
            executePlay(song)
        }
    }

    private fun playYoutubeSong(song: Song) {
        if (_currentSong.value?.id == song.id && _isPlaying.value) {
            return
        }

        val videoId = if (song.data.contains("v=")) {
            song.data.substringAfter("v=").substringBefore("&")
        } else if (song.data.contains("youtu.be/")) {
            song.data.substringAfterLast("/")
        } else {
            song.id.toString().takeIf { it.length > 5 } ?: "unknown"
        }

        if (activeDownloads.contains(videoId)) return
        _currentSong.value = song
        _lastPlayedSong.value = song
        _currentPosition.longValue = 0L
        
        viewModelScope.launch {
            val cacheFile = withContext(Dispatchers.IO) {
                File(getAppContext().cacheDir, "youtube_cache/$videoId.mp3")
            }
            
            if (cacheFile.exists() && cacheFile.length() > 0) {
                val cachedUri = "file://${cacheFile.absolutePath}".toUri()
                playWithUri(song, cachedUri, "Playing from Cache")
                return@launch
            }

            val cachedStream = streamUrlCache[videoId]
            if (cachedStream != null && System.currentTimeMillis() - cachedStream.second < cacheExpiration) {
                playWithUri(song, cachedStream.first.toUri(), "Streaming (Cached URL)...")
                return@launch
            }

            activeDownloads.add(videoId)

            try {
                _isProcessingCache.value = true
                _eventMessage.emit("Resolving stream...")
                
                val streamUrl = withContext(Dispatchers.IO) {
                    youtubeRepository.getDirectAudioUrl(videoId)
                }
                
                if (streamUrl != null) {
                    streamUrlCache[videoId] = Pair(streamUrl, System.currentTimeMillis())
                    playWithUri(song, streamUrl.toUri(), "Streaming Online...")

                    launch(Dispatchers.IO) {
                        try {
                            youtubeRepository.getAudioFile(getAppContext(), videoId)
                        } catch (_: Exception) {
                        }
                    }
                } else {
                    _eventMessage.emit("Stream failed, trying full cache...")
                    val audioFile = withContext(Dispatchers.IO) {
                        youtubeRepository.getAudioFile(getAppContext(), videoId)
                    }
                    if (audioFile != null) {
                        playWithUri(song, "file://${audioFile.absolutePath}".toUri(), "Ready to Play")
                    } else {
                        _eventMessage.emit("Failed to load audio.")
                    }
                }
            } catch (e: Exception) {
                _eventMessage.emit("Network error: ${e.message}")
            } finally {
                _isProcessingCache.value = false
                activeDownloads.remove(videoId)
            }
        }
    }

    private fun playWithUri(song: Song, uri: Uri, message: String) {
        val playableSong = song.copy(uri = uri)
        _currentSong.value = playableSong
        _lastPlayedSong.value = playableSong
        _currentPosition.longValue = 0L
        
        controller?.let { player ->

            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setArtworkUri(song.albumArtUri)
                .build()
            
            val mediaItem = MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(uri)
                .setMediaMetadata(metadata)
                .build()
            

            var existingIndex = -1
            for (i in 0 until player.mediaItemCount) {
                if (player.getMediaItemAt(i).mediaId == song.id.toString()) {
                    existingIndex = i
                    break
                }
            }

            if (existingIndex != -1) {
                player.replaceMediaItem(existingIndex, mediaItem)
                player.seekTo(existingIndex, 0L)
            } else {
                player.addMediaItem(mediaItem)
                player.seekTo(player.mediaItemCount - 1, 0L)
            }

            player.prepare()
            player.play()
        }
        
        viewModelScope.launch {
            _eventMessage.emit(message)
        }
    }

    fun playSearchList(songs: List<Song>, startIndex: Int, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val player = controller ?: return
        val safeIndex = startIndex.coerceIn(0, songs.size - 1)
        val targetSong = songs[safeIndex]

        if (_currentSong.value?.id == targetSong.id) {
            if (!_isPlaying.value) {
                player.play()
            }
            return
        }

        _currentSong.value = targetSong
        _lastPlayedSong.value = targetSong
        _currentPosition.longValue = 0L
        fetchRecommendedSongs(targetSong)

        viewModelScope.launch {
            try {
                _isProcessingCache.value = true
                
                val playableUri = if (targetSong.albumId == -1L && targetSong.data.contains("youtube")) {
                    val videoId = if (targetSong.data.contains("v=")) {
                        targetSong.data.substringAfter("v=").substringBefore("&")
                    } else if (targetSong.data.contains("youtu.be/")) {
                        targetSong.data.substringAfterLast("/")
                    } else {
                        targetSong.id.toString()
                    }
                    
                    val streamUrl = youtubeRepository.getDirectAudioUrl(videoId)
                    if (streamUrl != null) {
                        streamUrlCache[videoId] = Pair(streamUrl, System.currentTimeMillis())
                        streamUrl.toUri()
                    } else targetSong.uri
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

                val streamUrl = withContext(Dispatchers.IO) {
                    youtubeRepository.getDirectAudioUrl(videoId)
                }
                
                if (streamUrl != null) {
                    val resolvedUri = streamUrl.toUri()
                    
                    val newItem = withContext(Dispatchers.Default) {
                        val metadataBuilder = MediaMetadata.Builder()
                            .setTitle(song.title)
                            .setArtist(song.artist)
                        song.albumArtUri?.let { metadataBuilder.setArtworkUri(it) }

                        MediaItem.Builder()
                            .setMediaId(song.id.toString())
                            .setUri(resolvedUri)
                            .setMediaMetadata(metadataBuilder.build())
                            .build()
                    }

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
        
        settingsRepository.addRecentlyPlayed(song)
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
            val appDir = File(getAppContext().getExternalFilesDir(null), "mp3Play")
            val file = File(appDir, "$fileName.mp3")
            
            if (file.exists()) {
                file.delete()
                _eventMessage.emit("Song deleted: ${song.title}")
                loadSongs() 
            }
        }
    }

    fun toggleFavorite(song: Song) {
        settingsRepository.toggleFavorite(song)
        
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
        _deepFocusSongs.value = updateList(_deepFocusSongs.value)
        _recommendedSongs.value = updateList(_recommendedSongs.value)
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
        _bassBoost.floatValue = value
        settingsRepository.setBassBoost(value)
        sendEqCommand("SET_BASS_BOOST", Bundle().apply { putFloat("strength", value) })
    }

    fun updateVirtualizer(value: Float) {
        _virtualizer.floatValue = value
        settingsRepository.setVirtualizer(value)
        sendEqCommand("SET_VIRTUALIZER", Bundle().apply { putFloat("strength", value) })
    }

    fun updateReverb(value: Float) {
        _reverb.floatValue = value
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

    override fun onCleared() {
        super.onCleared()
        networkSpeedJob?.cancel()
        sleepTimerJob?.cancel()
        recommendationJob?.cancel()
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
        viewModelScope.launch {
            val player = controller ?: return@launch

            if (player.mediaItemCount == 0 || player.playbackState == Player.STATE_IDLE) {
                playSong(song)
                return@launch
            }

            _eventMessage.emit("Adding ${song.title} to play next...")
            
            val playableUri = if (song.albumId == -1L && (song.data.contains("youtube") || song.uri.toString().contains("googlevideo.com"))) {
                val videoId = if (song.data.contains("v=")) {
                    song.data.substringAfter("v=").substringBefore("&")
                } else if (song.data.contains("youtu.be/")) {
                    song.data.substringAfterLast("/")
                } else {
                    song.id.toString()
                }
                
                val streamUrl = withContext(Dispatchers.IO) {
                    youtubeRepository.getDirectAudioUrl(videoId)
                }
                streamUrl?.toUri() ?: song.uri
            } else {
                song.uri
            }

            val metadata = MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setArtworkUri(song.albumArtUri)
                .build()
            
            val mediaItem = MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(playableUri)
                .setMediaMetadata(metadata)
                .build()
            
            val nextIndex = player.currentMediaItemIndex + 1
            if (nextIndex <= player.mediaItemCount) {
                player.addMediaItem(nextIndex, mediaItem)
            } else {
                player.addMediaItem(mediaItem)
            }
            val currentQueue = _recommendedSongs.value.toMutableList()
            currentQueue.removeAll { it.id == song.id }
            currentQueue.add(0, song)
            val updatedQueue = currentQueue.take(50)
            _recommendedSongs.value = updatedQueue
            settingsRepository.saveQueueSongs(updatedQueue)

            _eventMessage.emit("Added to play next: ${song.title}")
        }
    }

    fun playAll(songs: List<Song>, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        playSearchList(songs, 0, shuffle)
    }

    fun downloadSong(song: Song) {
        val videoId = if (song.data.contains("v=")) {
            song.data.substringAfter("v=").substringBefore("&")
        } else if (song.data.contains("youtu.be/")) {
            song.data.substringAfterLast("/")
        } else {
            song.id.toString()
        }

        if (downloadingSongs.containsKey(song.id)) return

        downloadingSongs[song.id] = true
        downloadProgress[song.id] = 0f

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val fileName = song.title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val appDir = File(getAppContext().getExternalFilesDir(null), "mp3Play")
                if (!appDir.exists()) appDir.mkdirs()
                val destFile = File(appDir, "$fileName.mp3")

                withContext(Dispatchers.Main) {
                    _eventMessage.emit("Starting download: ${song.title}")
                }

                val success = youtubeRepository.getAudioFile(getAppContext(), videoId)
                if (success != null) {
                    success.copyTo(destFile, overwrite = true)

                    saveToPublicMusic(destFile, fileName)
                    
                    withContext(Dispatchers.Main) {
                        _eventMessage.emit("Download complete: ${song.title}")
                        loadSongs()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        _eventMessage.emit("Download failed: ${song.title}")
                    }
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Download error: ${e.message}")
                withContext(Dispatchers.Main) {
                    _eventMessage.emit("Download error: ${song.title}")
                }
            } finally {
                downloadingSongs.remove(song.id)
                downloadProgress.remove(song.id)
            }
        }
    }
}
