package com.chesko.mp3play.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chesko.mp3play.R
import com.chesko.mp3play.model.Song
import com.chesko.mp3play.ui.theme.MusicAccentPurple

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YoutubeSearchScreen(
    viewModel: MusicViewModel,
    onSongClick: (Song) -> Unit,
    onPlayListClick: (List<Song>, Int) -> Unit = { _, _ -> }
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val youtubeResults by viewModel.youtubeSearchResults.collectAsState()
    val isSearching by viewModel.isSearchingYoutube
    val downloadingSongs = viewModel.downloadingSongs
    val downloadProgress = viewModel.downloadProgress
    val currentSong by viewModel.currentSong
    
    var songToDelete by remember { mutableStateOf<Song?>(null) }
    
    if (songToDelete != null) {
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            title = { Text("Hapus Lagu") },
            text = { Text("Apakah Anda yakin ingin menghapus '${songToDelete?.title}' dari memori?") },
            confirmButton = {
                TextButton(onClick = {
                    songToDelete?.let { viewModel.deleteDownloadedSong(it) }
                    songToDelete = null
                }) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { songToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .statusBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        ) {
                            val interactionSource = remember { MutableInteractionSource() }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxSize(),
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 16.sp
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { viewModel.searchYoutube(searchQuery) }),
                                interactionSource = interactionSource,
                                decorationBox = { innerTextField ->
                                    TextFieldDefaults.DecorationBox(
                                        value = searchQuery,
                                        innerTextField = innerTextField,
                                        enabled = true,
                                        singleLine = true,
                                        visualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
                                        interactionSource = interactionSource,
                                        placeholder = {
                                            Text(
                                                stringResource(R.string.search_hint),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(26.dp),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                                    )
                                }
                            )
                        }
                    }
            }

            if (isSearching) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(6) {
                        ShimmerSearchItem()
                    }
                }
            } else if (youtubeResults.isEmpty()) {
                EmptyStateSearch(searchQuery)
            } else {
                val topArtist = remember(youtubeResults) { youtubeResults.find { it.albumId == -2L } }
                
                val searchResults = youtubeResults.filter { it.albumId != -2L }
                
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (topArtist != null) {
                        item {
                            Text(
                                text = stringResource(R.string.top_result),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TopArtistCard(
                                artist = topArtist,
                                searchResults = searchResults,
                                onSongClick = onSongClick,
                                onPlayListClick = onPlayListClick
                            )
                        }
                    }

                    items(searchResults) { song ->
                        val isDownloaded = viewModel.isSongDownloaded(song)
                        val isCurrent = currentSong?.id == song.id
                        
                        YoutubeResultItem(
                            song = song,
                            isDownloading = downloadingSongs.containsKey(song.id),
                            downloadProgress = downloadProgress[song.id] ?: 0f,
                            isDownloaded = isDownloaded,
                            isCurrent = isCurrent,
                            onDownload = {
                                viewModel.downloadSong(song)
                            },
                            onPlay = {
                                val index = searchResults.indexOf(song)
                                if (index != -1) {
                                    onPlayListClick(searchResults, index)
                                    onSongClick(song)
                                }
                            },
                            onDelete = {
                                songToDelete = song
                            },
                            onPlayNext = { viewModel.playNext(song) },
                            onAddToPlaylist = { 
                                viewModel.toggleFavorite(song)
                                android.widget.Toast.makeText(context, if (song.isFavorite) "Removed from favorites" else "Added to favorites", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    if (viewModel.hasMoreYoutubeResults()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Button(
                                    onClick = { viewModel.loadMoreYoutube() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MusicAccentPurple.copy(alpha = 0.1f),
                                        contentColor = MusicAccentPurple
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.search_more), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShimmerSearchItem() {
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(brush)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.4f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(brush)
            )
        }
    }
}

@Composable
fun EmptyStateSearch(query: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier.size(100.dp).alpha(0.2f),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = if (query.isEmpty()) stringResource(R.string.search_youtube) else stringResource(R.string.no_videos_found),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Text(
            text = if (query.isEmpty()) stringResource(R.string.find_music_videos) else stringResource(R.string.try_different_search),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun TopArtistCard(
    artist: Song,
    searchResults: List<Song>,
    onSongClick: (Song) -> Unit,
    onPlayListClick: (List<Song>, Int) -> Unit = { _, _ -> }
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
            ) {
                AsyncImage(
                    model = artist.albumArtUri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = R.drawable.ic_music_splash)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = "Artis • YouTube Music",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { 
                            if (searchResults.isNotEmpty()) {
                                onPlayListClick(searchResults, 0)
                                onSongClick(searchResults.first())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Acak", fontSize = 12.sp)
                    }
                    
                    OutlinedButton(
                        onClick = { 
                            if (searchResults.isNotEmpty()) {
                                onPlayListClick(searchResults, 0)
                                onSongClick(searchResults.first())
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play All", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun YoutubeResultItem(
    song: Song,
    isDownloading: Boolean,
    downloadProgress: Float,
    isDownloaded: Boolean,
    isCurrent: Boolean = false,
    onDownload: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val isArtist = song.albumId == -2L
    val context = androidx.compose.ui.platform.LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        color = if (isCurrent) MusicAccentPurple.copy(alpha = 0.1f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (isArtist) 56.dp else 52.dp)
                    .clip(if (isArtist) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(4.dp))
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
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isArtist) "Artis" else "Lagu • ${song.artist}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isArtist) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = if (isDownloaded) onDelete else onDownload) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                if (isDownloaded) Icons.Rounded.Delete else Icons.Default.Download,
                                null,
                                tint = if (isDownloaded) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp)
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
                                        if (isCurrent) Icons.Default.Done else Icons.Default.PlayArrow, 
                                        null, 
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isCurrent) MusicAccentPurple else MaterialTheme.colorScheme.onSurface
                                    ) 
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.add_to_playlist), style = MaterialTheme.typography.bodyMedium) },
                                onClick = { showMenu = false; onAddToPlaylist() },
                                leadingIcon = { 
                                    Icon(
                                        if (song.isFavorite) Icons.Default.Done else Icons.Default.PlaylistAdd,
                                        null, 
                                        modifier = Modifier.size(20.dp),
                                        tint = if (song.isFavorite) MusicAccentPurple else MaterialTheme.colorScheme.onSurface
                                    ) 
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share), style = MaterialTheme.typography.bodyMedium) },
                                onClick = { 
                                    showMenu = false
                                    val shareUrl = if (song.data.contains("youtube.com") || song.data.contains("youtu.be")) {
                                        song.data
                                    } else {
                                        "https://www.youtube.com/watch?v=${song.id}"
                                    }
                                    
                                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_TEXT, "Check out this song: ${song.title} by ${song.artist}\n$shareUrl")
                                    }
                                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Share song"))
                                },
                                leadingIcon = { Icon(Icons.Default.Share, null, modifier = Modifier.size(20.dp)) }
                            )
                        }
                    }
                }
            }
        }
    }
}
