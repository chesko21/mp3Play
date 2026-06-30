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
                        Screen.Home -> HomeScreen(
                            songs = songs,
                            currentSongId = currentSong?.id,
                            isDownloading = viewModel.downloadingSongs.isNotEmpty(),
                            onSongClick = { 
                                viewModel.playSong(it)
                                showPlayerFull = true
                            },
                            userName = viewModel.userName.value,
                            profileImageUri = currentPhotoUri.value,
                            onOpenSettings = { currentScreen = Screen.Settings },
                            onProfileClick = { currentScreen = Screen.Profile },
                            onSearchClick = { currentScreen = Screen.YoutubeSearch },
                            onPlaylistClick = { playlistName ->
                                scope.launch {
                                    snackbarHostState.showSnackbar("Opening $playlistName")
                                }
                            }
                        )
                        Screen.Library -> {
                            val recentlyPlayed by viewModel.recentlyPlayedSongs.collectAsState()
                            LibraryScreen(
                                songs = songs,
                                recentlyPlayed = recentlyPlayed,
                                currentSongId = currentSong?.id,
                                onSongClick = { 
                                    viewModel.playSong(it)
                                    showPlayerFull = true
                                },
                                profileImageUri = currentPhotoUri.value,
                                onProfileClick = { currentScreen = Screen.Profile },
                                onSearchClick = { currentScreen = Screen.YoutubeSearch },
                                onOpenSettings = { currentScreen = Screen.Settings }
                            )
                        }
                        Screen.Profile -> ProfileScreen(
                            songs = songs.filter { it.isFavorite },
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
                            viewModel = viewModel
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
    onSearchClick: () -> Unit,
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
            IconButton(onClick = onSearchClick) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Search",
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
    currentSongId: Long?,
    isDownloading: Boolean = false,
    onSongClick: (Song) -> Unit,
    userName: String,
    profileImageUri: String?,
    onOpenSettings: () -> Unit,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onPlaylistClick: (String) -> Unit
) {
    val recentHits = remember(songs) { songs.shuffled().take(10) }
    val trendingSongs = remember(songs) { songs.take(20) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            VibeTopBar(
                profileImageUri = profileImageUri,
                onProfileClick = onProfileClick,
                onSearchClick = onSearchClick,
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
            PlaylistGrid(onPlaylistClick = onPlaylistClick)
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "Trending Now",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 24.dp),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        items(trendingSongs) { song ->
            TrendingSongItem(
                song = song,
                isCurrent = song.id == currentSongId,
                onClick = { onSongClick(song) }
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
                        model = song.albumArtUri,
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
fun PlaylistGrid(onPlaylistClick: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val playlists = listOf(
            Triple("Liked Songs", "1,245 tracks", Icons.Rounded.Favorite),
            Triple("Deep Focus", "42 tracks", Icons.Rounded.Headset),
            Triple("Power Mix", "18 tracks", Icons.Rounded.FlashOn),
            Triple("Late Night Chill", "56 tracks", Icons.Rounded.NightsStay)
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
                tint = if (data.first == "Liked Songs") MusicAccentPurple else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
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
fun TrendingSongItem(song: Song, isCurrent: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .clickable(onClick = onClick),
        color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.1f) else Color.Transparent,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                AsyncImage(
                    model = song.albumArtUri,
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
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatDuration(song.duration),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                Icons.Rounded.MoreVert,
                null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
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
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    profileImageUri: String?,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf<String?>(null) }
    
    val filteredSongs = remember(songs, recentlyPlayed, selectedFilter) {
        when (selectedFilter) {
            "Playlists" -> songs.filter { it.isFavorite } 
            "Artists" -> songs.sortedBy { it.artist }
            "Albums" -> songs.sortedBy { it.albumId }
            "Downloads" -> songs
            "Recently Played" -> recentlyPlayed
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
                onSearchClick = onSearchClick,
                onSettingsClick = onOpenSettings
            )
        }

        item {
            LikedSongsHeader(songs.filter { it.isFavorite }.size)
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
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
                    onClick = { onSongClick(song) }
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
                    Text(
                        text = "Recently Played",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                        modifier = Modifier.clickable { 
                            selectedFilter = "Recently Played"
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            items(recentlyPlayed) { song ->
                TrendingSongItem(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    onClick = { onSongClick(song) }
                )
            }
        }
    }
}

@Composable
fun LikedSongsHeader(count: Int) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(180.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(MusicAccentPurple, MusicAccentPurple.copy(alpha = 0.3f))
                    )
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.1f),
                modifier = Modifier
                    .size(140.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 20.dp, y = (-20).dp)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "Liked Songs",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = Color.White
                )
                Text(
                    text = "$count songs • Updated 2 hours ago",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f)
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
                        model = song.albumArtUri,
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
                    model = song.albumArtUri,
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
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
                    model = song.albumArtUri,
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
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
    onToggleLyrics: () -> Unit = {}
) {
    var sliderPosition by remember { mutableStateOf<Float?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(28.dp))
                }
                Text(
                    "Now Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Medium
                )
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Rounded.MoreHoriz, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(24.dp))
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("View Album", color = MaterialTheme.colorScheme.onSurface) },
                            onClick = { showMenu = false },
                            leadingIcon = { Icon(Icons.Rounded.Album, null, tint = MaterialTheme.colorScheme.onSurface) }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Playlist", color = MaterialTheme.colorScheme.onSurface) },
                            onClick = { showMenu = false },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = MaterialTheme.colorScheme.onSurface) }
                        )
                        DropdownMenuItem(
                            text = { Text("Share", color = MaterialTheme.colorScheme.onSurface) },
                            onClick = { showMenu = false },
                            leadingIcon = { Icon(Icons.Rounded.Share, null, tint = MaterialTheme.colorScheme.onSurface) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.05f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .shadow(20.dp)
            ) {
                AsyncImage(
                    model = song.albumArtUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                )
                if (isProcessingCache) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.1f))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 28.dp, vertical = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(song) }) {
                            Icon(
                                if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                null,
                                tint = if (song.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Slider(
                        value = sliderPosition ?: currentPosition.toFloat(),
                        onValueChange = { sliderPosition = it },
                        onValueChangeFinished = {
                            sliderPosition?.let { onSeek(it.toLong()); sliderPosition = null }
                        },
                        valueRange = 0f..song.duration.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        ),
                        modifier = Modifier.height(4.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatDuration((sliderPosition ?: currentPosition.toFloat()).toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                        Text(formatDuration(song.duration), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleShuffle) {
                            Icon(Icons.Rounded.Shuffle, null, tint = if (shuffleMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onSkipPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
                        }
                        
                        Surface(
                            onClick = onPlayPause,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        IconButton(onClick = onSkipNext) {
                            Icon(Icons.Rounded.SkipNext, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
                        }
                        IconButton(onClick = onToggleRepeat) {
                            Icon(
                                if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                null,
                                tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { }) {
                            Icon(Icons.Rounded.Devices, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onToggleLyrics() }) {
                            Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
