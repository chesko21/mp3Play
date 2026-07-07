package com.chesko.mp3play.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chesko.mp3play.model.Song
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

data class ProfileParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val speed: Float,
    val rotation: Float,
    val rotationSpeed: Float
)

@Composable
fun ProfileScreen(
    allSongs: List<Song>,
    userName: String,
    userEmail: String,
    profileImageUri: String?,
    onSongClick: (Song) -> Unit,
    onEditField: (String) -> Unit
) {
    val favoriteSongs = remember(allSongs) { allSongs.filter { it.isFavorite } }
    val artistsCount = remember(allSongs) { allSongs.map { it.artist }.distinct().size }

    var isVisible by remember { mutableStateOf(false) }
    val avatarScale = 1f

    val infiniteTransition = rememberInfiniteTransition(label = "profile")


    val contentAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(1000, easing = FastOutSlowInEasing),
        label = "contentAlpha"
    )

    val contentOffset by animateDpAsState(
        targetValue = if (isVisible) 0.dp else 40.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "contentOffset"
    )

    val particles = remember {
        List(12) {
            ProfileParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = Random.nextFloat() * 2f + 1f,
                alpha = Random.nextFloat() * 0.4f + 0.1f,
                speed = Random.nextFloat() * 0.3f + 0.1f,
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = Random.nextFloat() * 2f - 1f
            )
        }
    }

    var animatedParticles by remember { mutableStateOf(particles) }

    LaunchedEffect(Unit) {
        while (true) {
            animatedParticles = animatedParticles.map { particle ->
                particle.copy(
                    y = if (particle.y < -0.1f) 1.1f else particle.y - particle.speed * 0.002f,
                    rotation = particle.rotation + particle.rotationSpeed
                )
            }
            delay(16)
        }
    }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            animatedParticles.forEach { particle ->
                val x = particle.x * size.width
                val y = particle.y * size.height

                rotate(particle.rotation, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = primaryColor.copy(alpha = particle.alpha * 0.3f),
                        topLeft = Offset(x - particle.radius, y - particle.radius * 2),
                        size = Size(particle.radius * 2, particle.radius * 4),
                        cornerRadius = CornerRadius(particle.radius, particle.radius)
                    )

                    drawCircle(
                        color = onSurfaceColor.copy(alpha = particle.alpha * 0.3f),
                        radius = particle.radius,
                        center = Offset(x, y + particle.radius)
                    )
                }
            }
        }

        val bgTransition = rememberInfiniteTransition(label = "bg")
        val bgOffset1X by bgTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(animation = tween(15000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
            label = "bgOffset1X"
        )
        val bgOffset1Y by bgTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(animation = tween(15000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
            label = "bgOffset1Y"
        )
        
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.15f), Color.Transparent),
                            center = Offset(bgOffset1X, bgOffset1Y),
                            radius = 600f
                        )
                    )
                }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentAlpha),
            contentPadding = PaddingValues(bottom = 120.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .offset(y = contentOffset),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.statusBarsPadding())
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Profil Saya",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            letterSpacing = (-0.5).sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .scale(avatarScale),
                        contentAlignment = Alignment.Center
                    ) {
                        repeat(3) { i ->
                            val ringPulse by infiniteTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.2f + (i * 0.1f),
                                animationSpec = infiniteRepeatable(
                                    animation = tween(2000 + i * 500, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "ringPulse$i"
                            )
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .scale(ringPulse)
                                    .border(1.dp, primaryColor.copy(alpha = 0.1f / (i + 1)), CircleShape)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .size(140.dp)
                                .shadow(24.dp, CircleShape, spotColor = primaryColor),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(4.dp, Brush.sweepGradient(listOf(primaryColor, Color.Transparent, primaryColor)))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { onEditField("photo") },
                                contentAlignment = Alignment.Center
                            ) {
                                if (!profileImageUri.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = profileImageUri,
                                        contentDescription = "Profile Photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Person,
                                        null,
                                        modifier = Modifier.size(64.dp),
                                        tint = primaryColor.copy(alpha = 0.6f)
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Surface(
                                        modifier = Modifier.padding(bottom = 8.dp),
                                        color = Color.Black.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            "EDIT",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onEditField("name") }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                letterSpacing = (-0.5).sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp), tint = primaryColor)
                        }

                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEditField("email") }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(40.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ProfileStatItem("${favoriteSongs.size}", "Disukai", Icons.Default.Favorite, Color(0xFFFF4081))
                            Box(modifier = Modifier.height(40.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
                            ProfileStatItem("$artistsCount", "Artis", Icons.Default.Person, Color(0xFF4CAF50))
                            Box(modifier = Modifier.height(40.dp).width(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
                            ProfileStatItem("${allSongs.size}", "Lagu", Icons.Default.MusicNote, Color(0xFFFF9800))
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lagu Favorit Baru",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Lihat Semua",
                            style = MaterialTheme.typography.labelLarge,
                            color = primaryColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { /* Navigate to favorites */ }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
            
            if (favoriteSongs.isEmpty()) {
                item {
                    FavoriteEmptyState(modifier = Modifier.fillParentMaxHeight(0.4f))
                }
            } else {
                itemsIndexed(favoriteSongs.take(5)) { index, song ->
                    ProfileAnimatedSongItem(
                        song = song,
                        index = index,
                        onClick = { onSongClick(song) }
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileStatItem(
    value: String,
    label: String,
    icon: ImageVector,
    iconColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = iconColor, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun FavoriteEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            modifier = Modifier.size(100.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Favorite,
                    null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Belum ada favorit",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Mulai cari musik dan tambahkan ke favorit Anda",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp)
        )
    }
}

@Composable
fun ProfileAnimatedSongItem(
    song: Song,
    index: Int,
    onClick: () -> Unit
) {
    var isItemVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        isItemVisible = true
    }

    AnimatedVisibility(
        visible = isItemVisible,
        enter = slideInHorizontally(initialOffsetX = { 200 }) + fadeIn(animationSpec = tween(400)),
        modifier = Modifier.fillMaxWidth()
    ) {
        ProfileSongItem(
            song = song,
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ProfileSongItem(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            ) {
                AsyncImage(
                    model = song.albumArtUri ?: song.uri,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = com.chesko.mp3play.R.drawable.ic_music_splash)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { onClick() }) {
                Icon(
                    Icons.Default.PlayArrow,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
