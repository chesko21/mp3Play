package com.chesko.mp3play.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesko.mp3play.ui.theme.MusicAccentPurple
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

data class SettingParticle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val speed: Float
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MusicViewModel,
    onOpenEqualizer: () -> Unit,
    onPickFolder: () -> Unit,
    onBack: () -> Unit
) {
    val eqEnabled by viewModel.eqEnabled
    val audioQuality by viewModel.audioQuality
    val isDarkMode by viewModel.isDarkMode
    val folderMode by viewModel.musicFolderMode
    val sleepTimerMinutes by viewModel.sleepTimerMinutes

    var showQualityDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val infiniteTransition = rememberInfiniteTransition(label = "settings")

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )


    val contentAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "contentAlpha"
    )

    val contentOffset by animateDpAsState(
        targetValue = if (isVisible) 0.dp else 30.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "contentOffset"
    )

    val particles = remember {
        List(10) {
            SettingParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = Random.nextFloat() * 2f + 1f,
                alpha = Random.nextFloat() * 0.3f + 0.1f,
                speed = Random.nextFloat() * 0.3f + 0.1f
            )
        }
    }

    var animatedParticles by remember { mutableStateOf(particles) }

    LaunchedEffect(Unit) {
        while (true) {
            animatedParticles = animatedParticles.map { particle ->
                particle.copy(
                    y = if (particle.y < -0.1f) 1.1f else particle.y - particle.speed * 0.001f,
                    alpha = particle.alpha + sin(wavePhase * PI / 180f).toFloat() * 0.1f
                )
            }
            delay(16)
        }
    }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isDarkMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                animatedParticles.forEach { particle ->
                    val x = particle.x * size.width
                    val y = particle.y * size.height

                    drawCircle(
                        color = MusicAccentPurple.copy(alpha = particle.alpha.coerceIn(0f, 0.5f)),
                        radius = particle.radius * 3,
                        center = Offset(x, y)
                    )

                    drawCircle(
                        color = Color.White.copy(alpha = particle.alpha * 0.3f),
                        radius = particle.radius,
                        center = Offset(x, y)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MusicAccentPurple.copy(alpha = 0.02f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onBack() },
                            shape = CircleShape,
                            color = Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                "Settings & Audio",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )

                            Text(
                                "Customize your experience",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                fontSize = 11.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp)
                    .offset(y = contentOffset)
                    .alpha(contentAlpha)
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(
                    title = "Audio Experience",
                    icon = Icons.Rounded.MusicNote,
                    modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
                )

                EnhancedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {

                        EnhancedSettingItem(
                            title = "Equalizer",
                            subtitle = if (eqEnabled) "Custom sound profile active" else "Flat / default profile",
                            icon = Icons.Rounded.Equalizer,
                            iconBackgroundColor = MusicAccentPurple.copy(alpha = 0.2f),
                            onClick = onOpenEqualizer
                        )

                        EnhancedDivider()

                        EnhancedSettingItem(
                            title = "Audio Quality",
                            subtitle = "$audioQuality quality streaming",
                            icon = Icons.Rounded.HighQuality,
                            iconBackgroundColor = Color(0xFF4CAF50).copy(alpha = 0.2f),
                            onClick = { showQualityDialog = true },
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when(audioQuality) {
                                        "Ultra" -> Color(0xFF4CAF50).copy(alpha = 0.2f)
                                        "High" -> MusicAccentPurple.copy(alpha = 0.2f)
                                        "Medium" -> Color(0xFFFFC107).copy(alpha = 0.2f)
                                        else -> Color.White.copy(alpha = 0.1f)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = audioQuality,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when(audioQuality) {
                                                "Ultra" -> Color(0xFF4CAF50)
                                                "High" -> MusicAccentPurple
                                                "Medium" -> if (isDarkMode) Color(0xFFFFC107) else Color(0xFFD4A017)
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                            }
                                        )
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(
                    title = "App Preferences",
                    icon = Icons.Rounded.Settings,
                    modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
                )

                EnhancedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {

                        EnhancedSettingItem(
                            title = "Sleep Timer",
                            subtitle = if (sleepTimerMinutes > 0) "Stopping in $sleepTimerMinutes minutes" else "Automatically pause playback",
                            icon = Icons.Rounded.Timer,
                            iconBackgroundColor = Color(0xFFE91E63).copy(alpha = 0.2f),
                            onClick = { showSleepTimerDialog = true },
                            trailing = {
                                if (sleepTimerMinutes > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFE91E63)
                                    ) {
                                        Text(
                                            text = sleepTimerMinutes.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        )

                        EnhancedDivider()

                        EnhancedSettingItem(
                            title = "Dark Mode",
                            subtitle = if (isDarkMode) "Enhanced visual comfort" else "Classic bright look",
                            icon = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            iconBackgroundColor = if (isDarkMode) Color(0xFF9C27B0).copy(alpha = 0.2f) else Color(0xFFFFD600).copy(alpha = 0.2f),
                            trailing = {
                                AnimatedSwitch(
                                    checked = isDarkMode,
                                    isDarkMode = isDarkMode,
                                    onCheckedChange = { viewModel.toggleDarkMode() }
                                )
                            }
                        )

                        EnhancedDivider()

                        EnhancedSettingItem(
                            title = "Music Storage",
                            subtitle = "Scanning: $folderMode",
                            icon = Icons.Rounded.Storage,
                            iconBackgroundColor = Color(0xFFFF9800).copy(alpha = 0.2f),
                            onClick = { showFolderDialog = true },
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val displayMode = if (folderMode.startsWith("Folder: ")) {
                                            folderMode.substringAfterLast(":").take(15)
                                        } else {
                                            folderMode.take(15)
                                        }
                                        Text(
                                            text = displayMode,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(
                    title = "About",
                    icon = Icons.Rounded.Info,
                    modifier = Modifier.padding(bottom = 16.dp, start = 8.dp)
                )

                EnhancedCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        EnhancedSettingItem(
                            title = "Version",
                            subtitle = "1.0.0 (Build 100)",
                            icon = Icons.Rounded.Info,
                            iconBackgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                            trailing = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF4CAF50).copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "Up to date",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4CAF50),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showSleepTimerDialog) {
        EnhancedDialog(
            onDismiss = { showSleepTimerDialog = false },
            title = "Sleep Timer",
            icon = Icons.Rounded.Timer
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(0, 5, 15, 30, 45, 60, 90).forEach { minutes ->
                    EnhancedRadioItem(
                        title = if (minutes == 0) "Off" else "$minutes Minutes",
                        description = if (minutes == 0) "Don't stop music automatically" else "Pause music after $minutes minutes",
                        selected = sleepTimerMinutes == minutes,
                        onClick = {
                            viewModel.setSleepTimer(minutes)
                            showSleepTimerDialog = false
                        }
                    )
                }
            }
        }
    }

    if (showQualityDialog) {
        EnhancedDialog(
            onDismiss = { showQualityDialog = false },
            title = "Audio Quality",
            icon = Icons.Rounded.HighQuality
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "Ultra" to "Lossless audio, highest quality",
                    "High" to "320kbps, excellent quality",
                    "Medium" to "192kbps, balanced quality",
                    "Low" to "128kbps, data saver"
                ).forEach { (quality, description) ->
                    EnhancedRadioItem(
                        title = quality,
                        description = description,
                        selected = audioQuality == quality,
                        onClick = {
                            viewModel.setAudioQuality(quality)
                            showQualityDialog = false
                        }
                    )
                }
            }
        }
    }

    if (showFolderDialog) {
        EnhancedDialog(
            onDismiss = { showFolderDialog = false },
            title = "Music Storage",
            icon = Icons.Rounded.Storage
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "Automatic" to "Scan device automatically",
                    "Select Folder" to "Choose specific folder",
                    "All Files" to "Scan all supported files"
                ).forEach { (mode, description) ->
                    EnhancedRadioItem(
                        title = mode,
                        description = description,
                        selected = folderMode == mode,
                        onClick = {
                            if (mode == "Select Folder") {
                                onPickFolder()
                            } else {
                                viewModel.setMusicFolderMode(mode)
                            }
                            showFolderDialog = false
                        }
                    )
                }
            }
        }
    }
}


@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = MusicAccentPurple)
        }
        Icon(
            icon,
            contentDescription = null,
            tint = MusicAccentPurple,
            modifier = Modifier.size(18.dp)
        )
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MusicAccentPurple,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun EnhancedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f)
        ),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun EnhancedSettingItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackgroundColor: Color,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = onClick != null
            ) {
                pressed = true
                onClick?.invoke()
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = iconBackgroundColor,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = when {
                        iconBackgroundColor == MusicAccentPurple.copy(alpha = 0.2f) -> MusicAccentPurple
                        iconBackgroundColor == Color(0xFF4CAF50).copy(alpha = 0.2f) -> Color(0xFF4CAF50)
                        iconBackgroundColor == Color(0xFF9C27B0).copy(alpha = 0.2f) -> Color(0xFF9C27B0)
                        iconBackgroundColor == Color(0xFFFF9800).copy(alpha = 0.2f) -> Color(0xFFFF9800)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        trailing?.invoke()
    }

    LaunchedEffect(pressed) {
        if (pressed) {
            delay(100)
            pressed = false
        }
    }
}

@Composable
fun AnimatedSwitch(
    checked: Boolean,
    isDarkMode: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    var switchScale by remember { mutableStateOf(1f) }

    Switch(
        checked = checked,
        onCheckedChange = {
            switchScale = 0.8f
            onCheckedChange(it)
        },
        modifier = Modifier.graphicsLayer {
            scaleX = switchScale
            scaleY = switchScale
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = MusicAccentPurple,
            uncheckedThumbColor = if (isDarkMode) Color.White.copy(alpha = 0.6f) else Color.Gray,
            uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            checkedBorderColor = Color.Transparent,
            uncheckedBorderColor = Color.Transparent
        )
    )

    LaunchedEffect(switchScale) {
        if (switchScale != 1f) {
            switchScale = 1f
        }
    }
}

@Composable
fun EnhancedDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f),
            thickness = 0.5.dp
        )
    }
}


@Composable
fun EnhancedDialog(
    onDismiss: () -> Unit,
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MusicAccentPurple.copy(alpha = 0.2f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MusicAccentPurple,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column {
                content()
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.padding(end = 8.dp, bottom = 8.dp)
            ) {
                Text(
                    "Done",
                    color = MusicAccentPurple,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
fun EnhancedRadioItem(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) MusicAccentPurple.copy(alpha = 0.15f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = MusicAccentPurple,
                    unselectedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
            }
        }
    }
}
