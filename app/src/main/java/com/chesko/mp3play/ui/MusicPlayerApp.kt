package com.chesko.mp3play.ui

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.chesko.mp3play.model.Song
import com.chesko.mp3play.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.*

enum class Screen {
    Home, Library, Profile, Settings, Lyrics, Equalizer, YoutubeSearch
}

enum class LibraryFilter {
    All, Favorites, Alphabetical
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayerApp(
    viewModel: MusicViewModel,
    initialShowPlayer: Boolean = false,
    onPlayerOpened: () -> Unit = {}
) {
    val songs by viewModel.songs.collectAsState()
    val currentSong by viewModel.currentSong
    val lastPlayedSong by viewModel.lastPlayedSong
    val isPlaying by viewModel.isPlaying
    val profileImageUri by viewModel.profileImageUri
    val isDarkMode by viewModel.isDarkMode
    val favoritesLastUpdated by viewModel.favoritesLastUpdated

    val context = LocalContext.current
    var showPlayerFull by remember { mutableStateOf(false) }

    LaunchedEffect(initialShowPlayer, currentSong) {
        if (initialShowPlayer && (currentSong != null || lastPlayedSong != null)) {
            showPlayerFull = true
            onPlayerOpened()
        }
    }

    val currentPhotoUri = rememberUpdatedState(profileImageUri)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.eventMessage.collectLatest { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    var currentScreen by remember { mutableStateOf(Screen.Home) }
    var libraryInitialFilter by remember { mutableStateOf<String?>(null) }
    var showDownloadQueue by remember { mutableStateOf(false) }
    var showEditProfile by remember { mutableStateOf(false) }
    var editType by remember { mutableStateOf("name") }
    var newName by remember { mutableStateOf(viewModel.userName.value) }
    var newEmail by remember { mutableStateOf(viewModel.userEmail.value) }

    val infiniteTransition = rememberInfiniteTransition(label = "bg")
    val bgPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(animation = tween(5000, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "bgPulse"
    )
    val bgPulse2 by infiniteTransition.animateFloat(
        initialValue = 1.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(animation = tween(4000, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "bgPulse2"
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            uri?.let {
                try {
                    val contentResolver = viewModel.getApplication().contentResolver
                    val takeFlags: Int = Intent.FLAG_GRANT_READ_URI_PERMISSION
                    contentResolver.takePersistableUriPermission(it, takeFlags)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                viewModel.updateProfileImage(it.toString())
            }
        }
    )

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                try {
                    val contentResolver = viewModel.getApplication().contentResolver
                    contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    
                    val docId = DocumentsContract.getTreeDocumentId(it)
                    viewModel.setMusicFolderMode("Folder: $docId")
                } catch (e: Exception) {
                    e.printStackTrace()
                    viewModel.setMusicFolderMode("Folder: ${it.lastPathSegment}")
                }
            }
        }
    )

    var searchQuery by remember { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        delay(300)
        debouncedSearchQuery = searchQuery
    }

    var libraryFilter by remember { mutableStateOf(LibraryFilter.All) }
    
    val filteredLibrarySongs by remember(songs, libraryFilter, debouncedSearchQuery) {
        derivedStateOf {
            val filtered = when (libraryFilter) {
                LibraryFilter.All -> songs
                LibraryFilter.Favorites -> songs.filter { it.isFavorite }
                LibraryFilter.Alphabetical -> songs.sortedBy { it.title }
            }
            if (debouncedSearchQuery.isEmpty()) {
                filtered
            } else {
                filtered.filter {
                    it.title.contains(debouncedSearchQuery, ignoreCase = true) ||
                            it.artist.contains(debouncedSearchQuery, ignoreCase = true)
                }
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isDark = isDarkMode
    val accentGlow = MusicAccentPurple

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2
            val centerY = size.height / 2

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentGlow.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(centerX * 0.2f, centerY * 0.1f),
                    radius = size.minDimension * 0.8f * bgPulse
                ),
                radius = size.minDimension * 0.8f * bgPulse,
                center = Offset(centerX * 0.2f, centerY * 0.1f)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MusicAccentBlue.copy(alpha = 0.1f), Color.Transparent),
                    center = Offset(centerX * 1.8f, centerY * 1.8f),
                    radius = size.minDimension * 0.6f * bgPulse2
                ),
                radius = size.minDimension * 0.6f * bgPulse2,
                center = Offset(centerX * 1.8f, centerY * 1.8f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.0f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.3f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                        ),
                        startY = 0f,
                        endY = Float.POSITIVE_INFINITY
                    )
                )
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column {
                    AnimatedVisibility(
                        visible = lastPlayedSong != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        lastPlayedSong?.let { song ->
                            PlayerBottomBar(
                                song = song,
                                isPlaying = isPlaying,
                                onPlayPause = { viewModel.togglePlayPause() },
                                onSkipNext = { viewModel.skipNext() },
                                onClose = { viewModel.stopAndClosePlayer() },
                                onClick = { showPlayerFull = true }
                            )
                        }
                    }

                    MusicBottomNavigation(
                        currentScreen = currentScreen,
                        onScreenSelected = { currentScreen = it }
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400))
                    },
                    label = "screen_transition"
                ) { screen ->
                    when (screen) {
                        Screen.Home -> {
                            val trendingSongs by viewModel.trendingSongs.collectAsState()
                            val recentHits by viewModel.recentHits.collectAsState()
                            val powerMixSongs by viewModel.powerMixSongs.collectAsState()
                            HomeScreen(
                                songs = songs,
                                trendingSongs = trendingSongs,
                                recentHitsFromYoutube = recentHits,
                                powerMixSongs = powerMixSongs,
                                currentSongId = currentSong?.id,
                                isDownloading = viewModel.downloadingSongs.isNotEmpty(),
                                onSongClick = { 
                                    viewModel.playSong(it)
                                    showPlayerFull = true
                                },
                                onPlayNext = { viewModel.playNext(it) },
                                userName = viewModel.userName.value,
                                profileImageUri = currentPhotoUri.value,
                                onOpenSettings = { currentScreen = Screen.Settings },
                                onProfileClick = { currentScreen = Screen.Profile },
                                onRefreshClick = { 
                                    viewModel.fetchTrendingSongs()
                                    Toast.makeText(context, "Refreshing music...", Toast.LENGTH_SHORT).show()
                                },
                                onPlaylistClick = { playlistName ->
                                val targetFilter = when (playlistName) {
                                    "Deep Focus" -> "Deep Focus"
                                    "Power Mix" -> "Power Mix"
                                    "Late Night Chill" -> "Late Night Chill"
                                    else -> null
                                }
                                if (targetFilter != null) {
                                    libraryInitialFilter = targetFilter
                                    currentScreen = Screen.Library
                                }
                            }
                        )
                        }
                        Screen.Library -> {
                            val recentlyPlayed by viewModel.recentlyPlayedSongs.collectAsState()
                            LibraryScreen(
                                viewModel = viewModel,
                                songs = songs,
                                recentlyPlayed = recentlyPlayed,
                                currentSongId = currentSong?.id,
                                onSongClick = { 
                                    viewModel.playSong(it)
                                    showPlayerFull = true
                                },
                                profileImageUri = currentPhotoUri.value,
                                onProfileClick = { currentScreen = Screen.Profile },
                                onRefreshClick = { 
                                    viewModel.fetchTrendingSongs()
                                    Toast.makeText(context, "Refreshing music...", Toast.LENGTH_SHORT).show()
                                },
                                onOpenSettings = { currentScreen = Screen.Settings },
                                initialFilter = libraryInitialFilter
                            )
                            SideEffect { libraryInitialFilter = null }
                        }
                        Screen.Profile -> ProfileScreen(
                            allSongs = songs,
                            userName = viewModel.userName.value,
                            userEmail = viewModel.userEmail.value,
                            profileImageUri = currentPhotoUri.value,
                            onSongClick = { 
                                viewModel.playSong(it)
                                showPlayerFull = true
                            },
                            onEditField = { type ->
                                if (type == "photo") {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } else {
                                    editType = type
                                    newName = viewModel.userName.value
                                    newEmail = viewModel.userEmail.value
                                    showEditProfile = true
                                }
                            }
                        )
                        Screen.Settings -> SettingsScreen(
                            viewModel = viewModel,
                            onOpenEqualizer = { currentScreen = Screen.Equalizer },
                            onPickFolder = { folderPickerLauncher.launch(null) },
                            onBack = { currentScreen = Screen.Home }
                        )
                        Screen.Lyrics -> {
                            LaunchedEffect(currentSong) {
                                currentSong?.let { viewModel.fetchLyrics(it) }
                            }
                            LyricsScreen(
                                currentSong = currentSong,
                                lyrics = viewModel.lyrics.value,
                                onBack = { currentScreen = Screen.Home },
                                onSaveLyrics = { newLyrics ->
                                    currentSong?.let { viewModel.saveCustomLyrics(it, newLyrics) }
                                }
                            )
                        }
                        Screen.Equalizer -> EqualizerScreen(
                            viewModel = viewModel,
                            onBack = { currentScreen = Screen.Settings }
                        )
                        Screen.YoutubeSearch -> YoutubeSearchScreen(
                            viewModel = viewModel,
                            onSongClick = { showPlayerFull = true }
                        )
                    }
                }
            }

            if (showDownloadQueue) {
                ModalBottomSheet(
                    onDismissRequest = { showDownloadQueue = false },
                    sheetState = rememberModalBottomSheetState(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    DownloadQueueSheet(
                        downloadingSongs = viewModel.downloadingSongs,
                        downloadProgress = viewModel.downloadProgress,
                        youtubeResults = viewModel.youtubeSearchResults.collectAsState().value
                    )
                }
            }

            if (showPlayerFull && currentSong != null) {
                val isProcessingCache by viewModel.isProcessingCache
                ModalBottomSheet(
                    onDismissRequest = { showPlayerFull = false },
                    sheetState = sheetState,
                    dragHandle = null,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    FullPlayerScreen(
                        song = currentSong!!,
                        isPlaying = isPlaying,
                        isProcessingCache = isProcessingCache,
                        currentPosition = viewModel.currentPosition.value,
                        shuffleMode = viewModel.shuffleMode.value,
                        repeatMode = viewModel.repeatMode.value,
                        onPlayPause = { viewModel.togglePlayPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onSkipPrevious = { viewModel.skipPrevious() },
                        onSeek = { viewModel.seekTo(it) },
                        onToggleShuffle = { viewModel.toggleShuffle() },
                        onToggleRepeat = { viewModel.toggleRepeat() },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onDismiss = { showPlayerFull = false },
                        onViewAlbum = { song ->
                            libraryInitialFilter = "Albums"
                            searchQuery = song.artist 
                            currentScreen = Screen.Library
                            showPlayerFull = false
                        },
                        onAddToPlaylist = { song ->
                            Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                        },
                        onToggleLyrics = {
                            viewModel.fetchLyrics(currentSong!!)
                            currentScreen = Screen.Lyrics
                            showPlayerFull = false
                        }
                    )
                }
            }

            if (showEditProfile) {
                AlertDialog(
                    onDismissRequest = { showEditProfile = false },
                    title = {
                        Text(
                            text = when (editType) {
                                "name" -> "Edit Name"
                                "email" -> "Edit Email"
                                else -> "Update Photo"
                            },
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    text = {
                        if (editType != "photo") {
                            TextField(
                                value = if (editType == "name") newName else newEmail,
                                onValueChange = { if (editType == "name") newName = it else newEmail = it },
                                label = { Text(if (editType == "name") "Name" else "Email") },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (editType == "name") viewModel.updateUserName(newName)
                            else if (editType == "email") viewModel.updateUserEmail(newEmail)
                            showEditProfile = false
                        }) {
                            Text("Save", color = MusicAccentPurple)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEditProfile = false }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        }
                    }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    }
}

@Composable
fun MusicBottomNavigation(
    currentScreen: Screen,
    onScreenSelected: (Screen) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 20.dp, top = 4.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)),
            modifier = Modifier
                .height(72.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val items = listOf(
                    Triple(Screen.Home, Icons.Rounded.Home, "Home"),
                    Triple(Screen.Library, Icons.Rounded.LibraryMusic, "Library"),
                    Triple(Screen.YoutubeSearch, Icons.Rounded.Search, "Search"),
                    Triple(Screen.Profile, Icons.Rounded.Person, "Profile")
                )

                items.forEach { (screen, icon, label) ->
                    val selected = currentScreen == screen
                    
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onScreenSelected(screen) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(24.dp),
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VibeTopBar(
    profileImageUri: String?,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onProfileClick() }
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, MusicAccentPurple.copy(alpha = 0.5f), CircleShape)
            ) {
                if (!profileImageUri.isNullOrEmpty()) {
                    AsyncImage(
                        model = profileImageUri,
                        contentDescription = "Profile",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Rounded.Person,
                        null,
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        tint = MusicAccentPurple
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "VibeMusic",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRefreshClick) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onSettingsClick) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    songs: List<Song>,
    trendingSongs: List<Song> = emptyList(),
    recentHitsFromYoutube: List<Song> = emptyList(),
    powerMixSongs: List<Song> = emptyList(),
    currentSongId: Long?,
    isDownloading: Boolean = false,
    onSongClick: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    userName: String,
    profileImageUri: String?,
    onOpenSettings: () -> Unit,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onPlaylistClick: (String) -> Unit
) {
    val context = LocalContext.current
    val recentHits = if (recentHitsFromYoutube.isNotEmpty()) recentHitsFromYoutube else remember(songs) { songs.shuffled().take(10) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            VibeTopBar(
                profileImageUri = profileImageUri,
                onProfileClick = onProfileClick,
                onRefreshClick = onRefreshClick,
                onSettingsClick = onOpenSettings
            )
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    text = "Good evening, $userName",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Ready for your nightly session?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Hits",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            RecentHitsRow(recentHits, onSongClick)
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "Your Playlists",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))
            PlaylistGrid(songs = songs, powerMixSongs = powerMixSongs, onPlaylistClick = onPlaylistClick)
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "Trending Now",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.onBackground,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        items(trendingSongs) { song ->
            TrendingSongItem(
                song = song,
                isCurrent = song.id == currentSongId,
                onClick = { onSongClick(song) },
                onPlayNext = { onPlayNext(song) },
                onAddToPlaylist = { Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show() }
            )
        }
    }
}

@Composable
fun RecentHitsRow(songs: List<Song>, onSongClick: (Song) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(songs) { song ->
            Column(
                modifier = Modifier
                    .width(120.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSongClick(song) }
            ) {
                Surface(
                    modifier = Modifier.size(120.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                ) {
                    AsyncImage(
                        model = song.albumArtUri ?: song.uri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = song.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PlaylistGrid(songs: List<Song>, powerMixSongs: List<Song>, onPlaylistClick: (String) -> Unit) {
    val deepFocusCount = remember(songs) { songs.count { it.title.contains("focus", true) || it.title.contains("instrumental", true) || it.artist.contains("focus", true) } }
    val powerMixCount = powerMixSongs.size
    val lateNightCount = remember(songs) { songs.count { it.duration > 300000 } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val playlists = listOf(
            Triple("Deep Focus", "$deepFocusCount tracks", Icons.Rounded.Headset),
            Triple("Power Mix", "$powerMixCount tracks", Icons.Rounded.FlashOn),
            Triple("Late Night Chill", "$lateNightCount tracks", Icons.Rounded.NightsStay)
        )
        
        for (i in playlists.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlaylistCard(playlists[i], Modifier.weight(1f), onClick = { onPlaylistClick(playlists[i].first) })
                if (i + 1 < playlists.size) {
                    PlaylistCard(playlists[i + 1], Modifier.weight(1f), onClick = { onPlaylistClick(playlists[i + 1].first) })
                }
            }
        }
    }
}

@Composable
fun PlaylistCard(data: Triple<String, String, ImageVector>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(100.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = data.third,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = data.first,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = data.second,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
fun TrendingSongItem(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onShare: () -> Unit = {}
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.08f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                AsyncImage(
                    model = song.albumArtUri ?: song.uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = if (isCurrent) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = if (isCurrent) Modifier.basicMarquee() else Modifier
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            
            Text(
                text = formatDuration(song.duration),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                fontSize = 10.sp
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next", style = MaterialTheme.typography.bodyMedium) },
                        onClick = { showMenu = false; onPlayNext() },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp)) }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist", style = MaterialTheme.typography.bodyMedium) },
                        onClick = { showMenu = false; onAddToPlaylist() },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, modifier = Modifier.size(20.dp)) }
                    )
                    DropdownMenuItem(
                        text = { Text("Share", style = MaterialTheme.typography.bodyMedium) },
                        onClick = { 
                            showMenu = false
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Check out this song: ${song.title} by ${song.artist}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share song"))
                        },
                        leadingIcon = { Icon(Icons.Rounded.Share, null, modifier = Modifier.size(20.dp)) }
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedSongItem(song: Song, index: Int, isCurrent: Boolean, showMenu: Boolean = false, onClick: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val offsetX = remember { Animatable(50f) }

    LaunchedEffect(song.id) {
        if (index < 10) {
            delay(index * 30L)
        }
        val job1 = launch {
            alpha.animateTo(1f, animationSpec = tween(400))
        }
        val job2 = launch {
            offsetX.animateTo(0f, animationSpec = tween(400, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha.value
                this.translationX = offsetX.value
            }
    ) {
        SongItem(song, isCurrent, showMenu, onClick)
    }
}

@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    profileImageUri: String?,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    initialFilter: String? = null
) {
    val context = LocalContext.current
    val powerMixSongs by viewModel.powerMixSongs.collectAsState()
    var selectedFilter by remember { mutableStateOf(initialFilter) }
    
    val filteredSongs = remember(songs, recentlyPlayed, powerMixSongs, selectedFilter) {
        when (selectedFilter) {
            "Playlists" -> songs.filter { it.isFavorite } 
            "Artists" -> songs.sortedBy { it.artist }
            "Albums" -> songs.sortedBy { it.albumId }
            "Downloads" -> songs
            "Recently Played" -> recentlyPlayed
            "Deep Focus" -> songs.filter { it.title.contains("focus", true) || it.title.contains("instrumental", true) || it.artist.contains("focus", true) }
            "Power Mix" -> powerMixSongs
            "Late Night Chill" -> songs.filter { it.duration > 300000 } // Long songs
            else -> songs
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            VibeTopBar(
                profileImageUri = profileImageUri,
                onProfileClick = onProfileClick,
                onRefreshClick = onRefreshClick,
                onSettingsClick = onOpenSettings
            )
        }

        item {
            LibraryActionGrid(
                selectedFilter = selectedFilter,
                onActionClick = { 
                    selectedFilter = if (selectedFilter == it) null else it 
                }
            )
        }

        if (selectedFilter != null) {
            item {
                Spacer(modifier = Modifier.height(32.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedFilter!!,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(onClick = { selectedFilter = null }) {
                        Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            items(filteredSongs) { song ->
                TrendingSongItem(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    onClick = { onSongClick(song) },
                    onPlayNext = { viewModel.playNext(song) },
                    onAddToPlaylist = { Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show() }
                )
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(32.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Recently Played",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = MaterialTheme.colorScheme.onBackground,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Based on your activity",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                            fontSize = 10.sp
                        )
                    }
                    TextButton(
                        onClick = { selectedFilter = "Recently Played" },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelMedium,
                            color = MusicAccentPurple,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            items(recentlyPlayed) { song ->
                TrendingSongItem(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    onClick = { onSongClick(song) },
                    onPlayNext = { viewModel.playNext(song) },
                    onAddToPlaylist = { Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show() }
                )
            }
        }
    }
}


@Composable
fun LibraryActionGrid(
    selectedFilter: String?,
    onActionClick: (String) -> Unit
) {
    val actions = listOf(
        Triple("Playlists", Icons.Rounded.LibraryMusic, Color(0xFF3B82F6)),
        Triple("Artists", Icons.Rounded.Person, Color(0xFFFBBF24)),
        Triple("Albums", Icons.Rounded.Album, Color(0xFF10B981)),
        Triple("Downloads", Icons.Rounded.Download, Color(0xFF8B5CF6))
    )
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (i in actions.indices step 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LibraryActionCard(
                    data = actions[i],
                    isSelected = selectedFilter == actions[i].first,
                    onClick = { onActionClick(actions[i].first) },
                    modifier = Modifier.weight(1f)
                )
                if (i + 1 < actions.size) {
                    LibraryActionCard(
                        data = actions[i+1],
                        isSelected = selectedFilter == actions[i+1].first,
                        onClick = { onActionClick(actions[i+1].first) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryActionCard(
    data: Triple<String, ImageVector, Color>,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(80.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) data.third.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) data.third else MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(data.third.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(data.second, null, tint = data.third, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = data.first,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isSelected) data.third else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ArtistRow(songs: List<Song>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(songs) { song ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(80.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = song.albumArtUri ?: song.uri,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun EmptyState(query: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(100.dp).alpha(0.2f),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = if (query.isEmpty()) "Your library is quiet" else "No matches found",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (query.isEmpty()) "Add some music to get started." else "Try a different search term.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SongList(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    showMenu: Boolean = false
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        items(songs, key = { it.id }) { song ->
            SongItem(
                song = song,
                isCurrent = song.id == currentSongId,
                showMenu = showMenu,
                onClick = { onSongClick(song) }
            )
        }
    }

}

@Composable
fun SongItem(
    song: Song,
    isCurrent: Boolean,
    showMenu: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                AsyncImage(
                    model = song.albumArtUri ?: song.uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Equalizer,
                            null,
                            tint = MusicAccentPurple,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = if (isCurrent) TextOverflow.Clip else TextOverflow.Ellipsis,
                    color = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (isCurrent) Modifier.basicMarquee() else Modifier
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isCurrent) {
                Text(
                    text = formatDuration(song.duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
fun PlayerBottomBar(
    song: Song,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onClose: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 0.dp, top = 8.dp)
            .height(68.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.98f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)
            ) {
                AsyncImage(
                    model = song.albumArtUri ?: song.uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                )
            }

            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.basicMarquee()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onPlayPause, modifier = Modifier.size(40.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    song: Song,
    isPlaying: Boolean,
    isProcessingCache: Boolean = false,
    currentPosition: Long,
    shuffleMode: Boolean,
    repeatMode: Int,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: (Song) -> Unit = {},
    onDismiss: () -> Unit = {},
    onViewAlbum: (Song) -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onToggleLyrics: () -> Unit = {}
) {
    val context = LocalContext.current
    var sliderPosition by remember { mutableStateOf<Float?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    // Clean Title and Artist for display
    val displayTitle = remember(song.title) {
        song.title.replace("-", " ").replace("_", " ")
            .replace(Regex("(?i)\\(.*?\\)|\\[.*?\\]|\\b(official|video|lyrics|audio|hd|4k|music video|full audio)\\b"), "")
            .trim()
    }
    val displayArtist = remember(song.artist) {
        if (song.artist.contains("unknown", true) || song.artist.isEmpty()) "Unknown Artist" else song.artist
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Gradient Background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    text = "PLAYING FROM YOUR LIBRARY",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Rounded.MoreHoriz, null, tint = MaterialTheme.colorScheme.onBackground)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("View Album") },
                            onClick = { showMenu = false; onViewAlbum(song) },
                            leadingIcon = { Icon(Icons.Rounded.Album, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Playlist") },
                            onClick = { showMenu = false; onAddToPlaylist(song) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            onClick = {
                                showMenu = false
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "Listening to $displayTitle by $displayArtist")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                            },
                            leadingIcon = { Icon(Icons.Rounded.Share, null) }
                        )
                    }
                }
            }

            // Central Content Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center
            ) {
                // Album Art
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(12.dp, RoundedCornerShape(8.dp)),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AsyncImage(
                            model = song.albumArtUri ?: song.uri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                        )
                        if (isProcessingCache) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(48.dp))

                // Metadata & Favorite Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        Text(
                            text = displayArtist,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(song) }) {
                        Icon(
                            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp)
                    ) {

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .align(Alignment.Center)
                                .background(
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                                    CircleShape
                                )
                        )

                        val progress = if (song.duration > 0) {
                            (sliderPosition ?: currentPosition.toFloat()) / song.duration.toFloat()
                        } else 0f
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .height(4.dp)
                                .align(Alignment.CenterStart)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )

                        Slider(
                            value = sliderPosition ?: currentPosition.toFloat(),
                            onValueChange = { sliderPosition = it },
                            onValueChangeFinished = {
                                sliderPosition?.let { onSeek(it.toLong()); sliderPosition = null }
                            },
                            valueRange = 0f..song.duration.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.Transparent,
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            thumb = { Spacer(modifier = Modifier.size(0.dp)) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = (-8).dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration((sliderPosition ?: currentPosition.toFloat()).toLong()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Text(
                            text = formatDuration(song.duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            null,
                            tint = if (shuffleMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    
                    IconButton(onClick = onSkipPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(44.dp))
                    }
                    
                    Surface(
                        onClick = onPlayPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.background,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    IconButton(onClick = onSkipNext) {
                        Icon(Icons.Rounded.SkipNext, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(44.dp))
                    }
                    
                    IconButton(onClick = onToggleRepeat) {
                        Icon(
                            imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Bottom Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    try {
                        val intent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT").apply {
                            putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
                        }
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                }) {
                    Icon(Icons.Rounded.Devices, null, tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
                }
                
                IconButton(onClick = onToggleLyrics) {
                    Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, null, tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
