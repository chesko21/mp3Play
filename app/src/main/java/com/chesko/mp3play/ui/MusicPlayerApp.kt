package com.chesko.mp3play.ui

import android.content.Intent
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesko.mp3play.R
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.chesko.mp3play.model.Song
import com.chesko.mp3play.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds

enum class Screen {
    Home, Library, Profile, Settings, Equalizer, YoutubeSearch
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
    val isSearchingDiscovery by viewModel.isSearchingDiscovery
    val profileImageUri by viewModel.profileImageUri
    val trendingSongs by viewModel.trendingSongs.collectAsState()
    val recentHits by viewModel.recentHits.collectAsState()
    val newReleases by viewModel.newReleases.collectAsState()
    val topCharts by viewModel.topCharts.collectAsState()
    val indoHits by viewModel.indoHits.collectAsState()
    val chillHits by viewModel.chillHits.collectAsState()
    val powerMixSongs by viewModel.powerMixSongs.collectAsState()
    val deepFocusSongs by viewModel.deepFocusSongs.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayedSongs.collectAsState()
    val recommendedSongs by viewModel.recommendedSongs.collectAsState()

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
                    val contentResolver = viewModel.getAppContext().contentResolver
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
                    val contentResolver = viewModel.getAppContext().contentResolver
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
        delay(300.milliseconds)
        debouncedSearchQuery = searchQuery
    }

    var isMiniPlayerVisible by remember { mutableStateOf(true) }
    var miniPlayerAutoHidden by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying, isMiniPlayerVisible) {
        if (isPlaying && isMiniPlayerVisible) {
            delay(5000)
            miniPlayerAutoHidden = true
            isMiniPlayerVisible = false
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            floatingActionButton = {
                if (!isMiniPlayerVisible && lastPlayedSong != null) {
                    FloatingActionButton(
                        onClick = { 
                            isMiniPlayerVisible = true
                            miniPlayerAutoHidden = false
                        },
                        containerColor = MusicAccentPurple.copy(alpha = 0.7f),
                        contentColor = Color.White,
                        shape = CircleShape,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .padding(bottom = 56.dp, end = 8.dp)
                            .size(44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MusicNote, 
                            contentDescription = "Show Player",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            bottomBar = {
                Column {
                    AnimatedVisibility(
                        visible = isMiniPlayerVisible && lastPlayedSong != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        lastPlayedSong?.let { song ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = {
                                    if (it == SwipeToDismissBoxValue.StartToEnd || it == SwipeToDismissBoxValue.EndToStart) {
                                        isMiniPlayerVisible = false
                                        miniPlayerAutoHidden = false
                                        true
                                    } else false
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = { Box(Modifier.fillMaxSize()) },
                                content = {
                                    PlayerBottomBar(
                                        song = song,
                                        isPlaying = isPlaying,
                                        onPlayPause = { 
                                            viewModel.togglePlayPause()
                                            miniPlayerAutoHidden = false
                                        },
                                        onSkipNext = { 
                                            viewModel.skipNext()
                                            miniPlayerAutoHidden = false
                                        },
                                        onClose = { viewModel.stopAndClosePlayer() },
                                        onClick = { showPlayerFull = true }
                                    )
                                }
                            )
                        }
                    }

                    MusicBottomNavigation(
                        currentScreen = currentScreen,
                        onScreenSelected = { 
                            currentScreen = it
                            if (miniPlayerAutoHidden) {
                                isMiniPlayerVisible = true
                                miniPlayerAutoHidden = false
                            }
                        }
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
                            HomeScreen(
                                powerMixSongs = powerMixSongs,
                                deepFocusSongs = deepFocusSongs,
                                chillHits = chillHits,
                                trendingSongs = trendingSongs,
                                recentHits = recentHits,
                                newReleases = newReleases,
                                topCharts = topCharts,
                                indoHits = indoHits,
                                currentSongId = currentSong?.id,
                                onPlayListClick = { list, index ->
                                    viewModel.playSearchList(list, index)
                                    showPlayerFull = true
                                },
                                onPlayAll = { list ->
                                    viewModel.playAll(list, false)
                                    showPlayerFull = true
                                },
                                onMixAll = { list ->
                                    viewModel.playAll(list, true)
                                    showPlayerFull = true
                                },
                                onPlayNext = { viewModel.playNext(it) },
                                onAddToPlaylist = { 
                                    viewModel.toggleFavorite(it)
                                    Toast.makeText(context, if (it.isFavorite) "Removed from favorites" else "Added to favorites", Toast.LENGTH_SHORT).show()
                                },
                                userName = viewModel.userName.value,
                                profileImageUri = currentPhotoUri.value,
                                onOpenSettings = { currentScreen = Screen.Settings },
                                onProfileClick = { currentScreen = Screen.Profile },
                                onRefreshClick = { 
                                    viewModel.fetchTrendingSongs()
                                    Toast.makeText(context, "Refreshing Music...", Toast.LENGTH_SHORT).show()
                                },
                                onSearchClick = { currentScreen = Screen.YoutubeSearch },
                                onSeeAll = { filter ->
                                    libraryInitialFilter = filter
                                    currentScreen = Screen.Library
                                },
                                isLoading = isSearchingDiscovery
                            )
                        }
                        Screen.Library -> {
                            LibraryScreen(
                                viewModel = viewModel,
                                songs = songs,
                                recentlyPlayed = recentlyPlayed,
                                currentSongId = currentSong?.id,
                                onSongClick = { 
                                    viewModel.playSong(it)
                                    showPlayerFull = true
                                },
                                onPlayListClick = { list, index ->
                                    viewModel.playSearchList(list, index)
                                    showPlayerFull = true
                                },
                                profileImageUri = currentPhotoUri.value,
                                onProfileClick = { currentScreen = Screen.Profile },
                                onRefreshClick = { 
                                    viewModel.fetchTrendingSongs()
                                    Toast.makeText(context, "Refreshing music...", Toast.LENGTH_SHORT).show()
                                },
                                onOpenSettings = { currentScreen = Screen.Settings },
                                initialFilter = libraryInitialFilter,
                                isLoading = isSearchingDiscovery
                            )
                            SideEffect { libraryInitialFilter = null }
                        }
                        Screen.Profile -> {
                            val allKnownSongs = (songs + recentlyPlayed + powerMixSongs + trendingSongs + recentHits + newReleases + topCharts + indoHits + chillHits + deepFocusSongs + recommendedSongs).distinctBy { it.id }
                            val favoriteSongs = allKnownSongs.filter { it.isFavorite }
                            ProfileScreen(
                                localSongsCount = songs.size,
                                favoriteSongs = favoriteSongs,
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
                                },
                                onNavigateToLibrary = { filter ->
                                    libraryInitialFilter = filter
                                    currentScreen = Screen.Library
                                }
                            )
                        }
                        Screen.Settings -> SettingsScreen(
                            viewModel = viewModel,
                            onOpenEqualizer = { currentScreen = Screen.Equalizer },
                            onPickFolder = { folderPickerLauncher.launch(null) },
                            onBack = { currentScreen = Screen.Home }
                        )
                        Screen.Equalizer -> EqualizerScreen(
                            viewModel = viewModel,
                            onBack = { currentScreen = Screen.Settings }
                        )
                        Screen.YoutubeSearch -> YoutubeSearchScreen(
                            viewModel = viewModel,
                            onSongClick = { showPlayerFull = true },
                            onPlayListClick = { list, index ->
                                viewModel.playSearchList(list, index)
                            }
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
                            sleepTimerMinutes = viewModel.sleepTimerMinutes.value,
                            audioSessionId = viewModel.audioSessionId.value,
                            networkSpeed = viewModel.networkSpeed.value,
                            onPlayPause = { viewModel.togglePlayPause() },
                            onSkipNext = { viewModel.skipNext() },
                            onSkipPrevious = { viewModel.skipPrevious() },
                            onSeek = { viewModel.seekTo(it) },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onToggleRepeat = { viewModel.toggleRepeat() },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onSetSleepTimer = { viewModel.setSleepTimer(it) },
                            onDismiss = { showPlayerFull = false },
                        onAddToPlaylist = { song ->
                            viewModel.toggleFavorite(song)
                            Toast.makeText(context, if (song.isFavorite) "Removed from Playlist" else "Added to Playlist", Toast.LENGTH_SHORT).show()
                        },
                        onOpenEqualizer = {
                            showPlayerFull = false
                            currentScreen = Screen.Equalizer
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
            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp, top = 4.dp)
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
    powerMixSongs: List<Song> = emptyList(),
    deepFocusSongs: List<Song> = emptyList(),
    chillHits: List<Song> = emptyList(),
    trendingSongs: List<Song> = emptyList(),
    recentHits: List<Song> = emptyList(),
    newReleases: List<Song> = emptyList(),
    topCharts: List<Song> = emptyList(),
    indoHits: List<Song> = emptyList(),
    currentSongId: Long?,
    onPlayListClick: (List<Song>, Int) -> Unit = { _, _ -> },
    onPlayAll: (List<Song>) -> Unit = {},
    onMixAll: (List<Song>) -> Unit = {},
    onPlayNext: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    userName: String,
    profileImageUri: String?,
    onOpenSettings: () -> Unit,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSearchClick: () -> Unit = {},
    onSeeAll: (String) -> Unit = {},
    isLoading: Boolean = false
) {
    val trendingTitle = stringResource(R.string.section_trending)
    val hitsTitle = stringResource(R.string.section_hits)
    val chillTitle = stringResource(R.string.section_chill)
    val globalTitle = stringResource(R.string.section_global)
    val newTitle = stringResource(R.string.section_new)
    val chartsTitle = stringResource(R.string.section_charts)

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
            val calendar = java.util.Calendar.getInstance()
            val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
            val greeting = when (hour) {
                in 5..11 -> stringResource(R.string.good_morning)
                in 12..16 -> stringResource(R.string.good_afternoon)
                in 17..20 -> stringResource(R.string.good_evening)
                else -> stringResource(R.string.good_night)
            }
            
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(
                    text = "$greeting, $userName",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.ready_for_session),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { onSearchClick() },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item {
                DiscoveryShimmer()
            }
        } else {
            if (trendingSongs.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = trendingTitle,
                        songs = trendingSongs,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(trendingTitle) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                PlaylistGrid(
                    powerMixSongs = powerMixSongs,
                    deepFocusSongs = deepFocusSongs,
                    chillHits = chillHits,
                    onPlaylistClick = onSeeAll
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (recentHits.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = hitsTitle,
                        songs = recentHits,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(hitsTitle) }
                    )
                }
            }

            if (chillHits.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = chillTitle,
                        songs = chillHits,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(chillTitle) }
                    )
                }
            }

            if (indoHits.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = globalTitle,
                        songs = indoHits,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(globalTitle) }
                    )
                }
            }

            if (newReleases.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = newTitle,
                        songs = newReleases,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(newTitle) }
                    )
                }
            }

            if (topCharts.isNotEmpty()) {
                item {
                    MusicSectionRow(
                        title = chartsTitle,
                        songs = topCharts,
                        onPlayListClick = onPlayListClick,
                        onPlayAllClick = onPlayAll,
                        onMixClick = onMixAll,
                        onSeeAllClick = { onSeeAll(chartsTitle) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = stringResource(R.string.section_popular),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            val displayTrending = if (trendingSongs.isNotEmpty()) trendingSongs.take(10) else emptyList()
            items(displayTrending) { song ->
                TrendingSongItem(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    onClick = { 
                        val index = displayTrending.indexOf(song)
                        onPlayListClick(displayTrending, index)
                    },
                    onPlayNext = { onPlayNext(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) }
                )
            }
        }
    }
}

@Composable
fun DiscoveryShimmer() {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerTranslate"
    )

    val shimmerColors = listOf(
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        repeat(3) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .width(180.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush)
                )
                Spacer(modifier = Modifier.height(16.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    userScrollEnabled = false
                ) {
                    items(3) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(brush)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(100.dp)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(brush)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MusicSectionRow(
    title: String,
    songs: List<Song>,
    onPlayListClick: (List<Song>, Int) -> Unit = { _, _ -> },
    onPlayAllClick: (List<Song>) -> Unit = {},
    onMixClick: (List<Song>) -> Unit = {},
    onSeeAllClick: () -> Unit = {}
) {
    Column(modifier = Modifier.padding(vertical = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${songs.size} Songs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.size(2.dp).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f), CircleShape))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.see_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MusicAccentPurple,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onSeeAllClick() }
                    )
                }
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onMixClick(songs) },
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Mix",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { onPlayAllClick(songs) },
                    modifier = Modifier
                        .size(36.dp)
                        .background(MusicAccentPurple.copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play All",
                        tint = MusicAccentPurple,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(songs) { song ->
                SongCard(song) {
                    val index = songs.indexOf(song)
                    onPlayListClick(songs, index)
                }
            }
        }
    }
}

@Composable
fun SongCard(song: Song, onSongClick: (Song) -> Unit) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onSongClick(song) }
    ) {
        Surface(
            modifier = Modifier.size(140.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
        ) {
            AsyncImage(
                model = song.albumArtUri ?: song.uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = painterResource(id = R.drawable.ic_music_splash)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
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

@Composable
fun PlaylistGrid(powerMixSongs: List<Song>, deepFocusSongs: List<Song>, chillHits: List<Song>, onPlaylistClick: (String) -> Unit) {
    val deepFocusCount = deepFocusSongs.size
    val powerMixCount = powerMixSongs.size
    val lateNightCount = chillHits.size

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
    onAddToPlaylist: () -> Unit = {}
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
                    error = painterResource(id = R.drawable.ic_music_splash)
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
                text = if (song.duration > 0) formatDuration(song.duration) else "Streaming",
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
                        text = { Text(stringResource(R.string.play_next), style = MaterialTheme.typography.bodyMedium) },
                        onClick = { showMenu = false; onPlayNext() },
                        leadingIcon = { 
                            Icon(
                                if (isCurrent) Icons.Rounded.Done else Icons.Rounded.PlayArrow, 
                                null, 
                                modifier = Modifier.size(20.dp),
                                tint = if (isCurrent) MusicAccentPurple else LocalContentColor.current
                            ) 
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.add_to_playlist), style = MaterialTheme.typography.bodyMedium) },
                        onClick = { showMenu = false; onAddToPlaylist() },
                        leadingIcon = { 
                            Icon(
                                if (song.isFavorite) Icons.Rounded.Checklist else Icons.AutoMirrored.Rounded.PlaylistAdd, 
                                null, 
                                modifier = Modifier.size(20.dp),
                                tint = if (song.isFavorite) MusicAccentPurple else LocalContentColor.current
                            ) 
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share), style = MaterialTheme.typography.bodyMedium) },
                        onClick = { 
                            showMenu = false
                            val shareUrl = if (song.data.contains("youtube.com") || song.data.contains("youtu.be")) {
                                song.data
                            } else if (song.id > 1000000) { // Likely a youtube ID
                                "https://www.youtube.com/watch?v=${song.id}"
                            } else {
                                ""
                            }
                            
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                val text = if (shareUrl.isNotEmpty()) {
                                    "Check out this song: ${song.title} by ${song.artist}\n$shareUrl"
                                } else {
                                    "Check out this song: ${song.title} by ${song.artist}"
                                }
                                putExtra(Intent.EXTRA_TEXT, text)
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
fun LibraryScreen(
    viewModel: MusicViewModel,
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    onPlayListClick: (List<Song>, Int) -> Unit = { _, _ -> },
    profileImageUri: String?,
    onProfileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenSettings: () -> Unit,
    initialFilter: String? = null,
    isLoading: Boolean = false
) {
    val context = LocalContext.current
    val powerMixSongs by viewModel.powerMixSongs.collectAsState()
    val trendingSongs by viewModel.trendingSongs.collectAsState()
    val recentHits by viewModel.recentHits.collectAsState()
    val newReleases by viewModel.newReleases.collectAsState()
    val topCharts by viewModel.topCharts.collectAsState()
    val indoHits by viewModel.indoHits.collectAsState()
    val chillHits by viewModel.chillHits.collectAsState()
    val deepFocusSongs by viewModel.deepFocusSongs.collectAsState()
    val recommendedSongs by viewModel.recommendedSongs.collectAsState()

    val hitsTitleRes = stringResource(R.string.section_hits)
    val chillTitleRes = stringResource(R.string.section_chill)
    val globalTitleRes = stringResource(R.string.section_global)
    val newTitleRes = stringResource(R.string.section_new)
    val chartsTitleRes = stringResource(R.string.section_charts)
    val trendingTitleRes = stringResource(R.string.section_trending)

    var selectedFilter by remember { mutableStateOf(initialFilter) }
    
    val filteredSongs = remember(songs, recentlyPlayed, powerMixSongs, trendingSongs, recentHits, newReleases, topCharts, indoHits, chillHits, deepFocusSongs, recommendedSongs, selectedFilter) {
        when (selectedFilter) {
            "Favorites", "Playlists" -> {
                val allKnownSongs = (songs + recentlyPlayed + powerMixSongs + trendingSongs + recentHits + newReleases + topCharts + indoHits + chillHits + deepFocusSongs + recommendedSongs).distinctBy { it.id }
                allKnownSongs.filter { it.isFavorite }
            }
            "Play Next" -> recommendedSongs
            "Downloads" -> songs
            "Recently Played" -> recentlyPlayed
            "Deep Focus" -> deepFocusSongs
            "Power Mix" -> powerMixSongs
            "Late Night Chill", "Chill Vibes", chillTitleRes -> chillHits
            "Trending", "Trending Community", trendingTitleRes -> trendingSongs
            "Recently Hits", "All Time Hits", hitsTitleRes -> recentHits
            "New Releases", newTitleRes -> newReleases
            "Top Charts", chartsTitleRes -> topCharts
            "Indo Hits", "Global Hits", globalTitleRes -> indoHits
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

        if (isLoading) {
            item {
                DiscoveryShimmer()
            }
        } else {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedFilter!!,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${filteredSongs.size} Songs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                            )
                        }
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onPlayListClick(filteredSongs, 0); viewModel.toggleShuffle() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onPlayListClick(filteredSongs, 0) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MusicAccentPurple.copy(alpha = 0.15f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    null,
                                    tint = MusicAccentPurple,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(onClick = { selectedFilter = null }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    null,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                
                items(filteredSongs) { song ->
                    TrendingSongItem(
                        song = song,
                        isCurrent = song.id == currentSongId,
                        onClick = { 
                            val index = filteredSongs.indexOf(song)
                            onPlayListClick(filteredSongs, index)
                        },
                        onPlayNext = { viewModel.playNext(song) },
                        onAddToPlaylist = { 
                            viewModel.toggleFavorite(song)
                            Toast.makeText(context, if (song.isFavorite) "Removed from Liked Songs" else "Added to Liked Songs", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            } else if (recentlyPlayed.isNotEmpty()) {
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
                        onAddToPlaylist = { 
                            viewModel.toggleFavorite(song)
                            Toast.makeText(context, if (song.isFavorite) "Removed from Playlist" else "Added to Playlist", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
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
        Triple("Play Next", Icons.AutoMirrored.Rounded.QueueMusic, Color(0xFFFBBF24)),
        Triple("Recently Played", Icons.Rounded.History, Color(0xFF3B82F6)),
        Triple("Playlists", Icons.Rounded.LibraryMusic, Color(0xFF10B981)),
        Triple("Downloads", Icons.Rounded.Download, Color(0xFF8B5CF6)),
        Triple("Favorites", Icons.Rounded.Favorite, Color(0xFFEF4444))
    )
    
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(actions) { action ->
            LibraryActionCard(
                data = action,
                isSelected = selectedFilter == action.first,
                onClick = { onActionClick(action.first) }
            )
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
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) data.third.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) data.third.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                data.second, 
                null, 
                tint = if (isSelected) data.third else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), 
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = data.first,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isSelected) data.third else MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                    error = painterResource(id = R.drawable.ic_music_splash)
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
    sleepTimerMinutes: Int = 0,
    audioSessionId: Int? = null,
    networkSpeed: String = "0 KB/s",
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: (Song) -> Unit = {},
    onSetSleepTimer: (Int) -> Unit = {},
    onDismiss: () -> Unit = {},
    onAddToPlaylist: (Song) -> Unit = {},
    onOpenEqualizer: () -> Unit = {}
) {
    val context = LocalContext.current
    var sliderPosition by remember { mutableStateOf<Float?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { 
                Text(
                    stringResource(R.string.sleep_timer),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                ) 
            },
            text = {
                val options = listOf(0, 5, 15, 30, 45, 60)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.chunked(2).forEach { rowOptions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowOptions.forEach { minutes ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { 
                                            onSetSleepTimer(minutes)
                                            showSleepTimerDialog = false
                                        },
                                    color = if (sleepTimerMinutes == minutes) 
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) 
                                            else Color.Transparent,
                                    border = if (sleepTimerMinutes == minutes) 
                                             BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                             else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = sleepTimerMinutes == minutes,
                                            onClick = { 
                                                onSetSleepTimer(minutes)
                                                showSleepTimerDialog = false
                                            },
                                            modifier = Modifier.scale(0.8f)
                                        )
                                        Text(
                                            text = if (minutes == 0) stringResource(R.string.timer_off) 
                                                   else stringResource(R.string.minutes_label, minutes),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = MaterialTheme.colorScheme.primary)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp)
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.playing_from_library),
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                    )
                    Text(
                        text = networkSpeed,
                        style = MaterialTheme.typography.labelSmall,
                        color = MusicAccentPurple.copy(alpha = 0.8f)
                    )
                }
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
                            text = { Text(stringResource(R.string.add_to_playlist)) },
                            onClick = { showMenu = false; onAddToPlaylist(song) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Equalizer") },
                            onClick = { showMenu = false; onOpenEqualizer() },
                            leadingIcon = { Icon(Icons.Rounded.GraphicEq, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share)) },
                            onClick = {
                                showMenu = false
                                val shareUrl = if (song.data.contains("youtube.com") || song.data.contains("youtu.be")) {
                                    song.data
                                } else if (song.id > 1000000) {
                                    "https://www.youtube.com/watch?v=${song.id}"
                                } else {
                                    ""
                                }

                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    val text = if (shareUrl.isNotEmpty()) {
                                        "Listening to ${song.title} by ${song.artist}\n$shareUrl"
                                    } else {
                                        "Listening to ${song.title} by ${song.artist}"
                                    }
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                            },
                            leadingIcon = { Icon(Icons.Rounded.Share, null) }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentAlignment = Alignment.Center
                ) {

                    MusicVisualizer(
                        audioSessionId = audioSessionId,
                        isPlaying = isPlaying,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.6f)
                    )

                    Surface(
                        modifier = Modifier
                            .size(200.dp)
                            .shadow(24.dp, RoundedCornerShape(20.dp), spotColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AsyncImage(
                                model = song.albumArtUri ?: song.uri,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.7f),
                                contentScale = ContentScale.Crop,
                                error = painterResource(id = R.drawable.ic_music_splash)
                            )
                            if (isProcessingCache) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        Text(
                            text = song.artist,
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

                Spacer(modifier = Modifier.height(16.dp))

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
                    } catch (_: Exception) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
                    }
                }) {
                    Icon(Icons.Rounded.Devices, null, tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), modifier = Modifier.size(24.dp))
                }

                IconButton(onClick = { showSleepTimerDialog = true }) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Timer, 
                            null, 
                            tint = if (sleepTimerMinutes > 0) MaterialTheme.colorScheme.primary 
                                   else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), 
                            modifier = Modifier.size(24.dp)
                        )
                        if (sleepTimerMinutes > 0) {
                            Text(
                                text = sleepTimerMinutes.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.offset(y = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
