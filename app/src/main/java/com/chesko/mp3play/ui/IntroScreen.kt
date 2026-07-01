package com.chesko.mp3play.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesko.mp3play.R
import com.chesko.mp3play.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

data class MusicNote(
    val x: Float,
    val y: Float,
    val size: Float,
    val alpha: Float,
    val speed: Float,
    val rotation: Float,
    val rotationSpeed: Float
)

@Composable
fun IntroScreen(onGetStarted: () -> Unit) {
    var isVisible by remember { mutableStateOf(false) }
    var buttonScale by remember { mutableFloatStateOf(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "intro")

    val logoFloat by infiniteTransition.animateFloat(
        initialValue = -15f,
        targetValue = 15f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoFloat"
    )

    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRotation"
    )

    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val musicNotes = remember {
        List(20) {
            MusicNote(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                size = Random.nextFloat() * 10f + 5f,
                alpha = Random.nextFloat() * 0.25f + 0.1f,
                speed = Random.nextFloat() * 0.4f + 0.2f,
                rotation = Random.nextFloat() * 360f,
                rotationSpeed = Random.nextFloat() * 2f - 1f
            )
        }
    }
    
    var animatedNotes by remember { mutableStateOf(musicNotes) }

    val contentAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 1500, easing = EaseInOutQuart),
        label = "contentAlpha"
    )
    
    val contentOffset by animateDpAsState(
        targetValue = if (isVisible) 0.dp else 60.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "contentOffset"
    )
    
    val logoScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.4f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "logoScale"
    )

    val buttonPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buttonPulse"
    )

    LaunchedEffect(Unit) {
        while (true) {
            animatedNotes = animatedNotes.map { note ->
                note.copy(
                    y = if (note.y < -0.1f) 1.1f else note.y - note.speed * 0.002f,
                    rotation = note.rotation + note.rotationSpeed
                )
            }
            delay(16)
        }
    }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    val isDark = isSystemInDarkTheme()
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Dynamic Background Waves
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            for (layer in 0..3) {
                val waveHeight = 80f * (layer + 1)
                val waveAlpha = 0.04f * (layer + 1)
                val phaseOffset = layer * 90f
                
                val path = Path().apply {
                    moveTo(0f, height * 0.6f)
                    
                    for (x in 0..width.toInt() step 4) {
                        val normalizedX = x / width
                        val waveY = sin(
                            Math.toRadians((normalizedX * 360f + wavePhase + phaseOffset).toDouble())
                        ).toFloat() * waveHeight
                        
                        lineTo(x.toFloat(), height * 0.6f + waveY)
                    }
                    
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (!isDark) waveAlpha * 0.4f else waveAlpha),
                            Color.Transparent
                        ),
                        startY = height * 0.4f,
                        endY = height
                    )
                )
            }
        }

        // Floating Music Particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            animatedNotes.forEach { note ->
                val x = note.x * size.width
                val y = note.y * size.height
                
                rotate(note.rotation, pivot = Offset(x, y)) {
                    drawCircle(
                        color = primaryColor.copy(alpha = if (!isDark) note.alpha * 1.4f else note.alpha),
                        radius = note.size,
                        center = Offset(x, y)
                    )
                    
                    drawLine(
                        color = primaryColor.copy(alpha = if (!isDark) note.alpha * 1.2f else note.alpha * 0.8f),
                        start = Offset(x + note.size, y),
                        end = Offset(x + note.size, y - note.size * 2.5f),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Hero Section (Logo)
            Box(
                modifier = Modifier
                    .offset(y = logoFloat.dp)
                    .scale(logoScale)
                    .graphicsLayer {
                        shadowElevation = 30f
                        shape = CircleShape
                        clip = false
                    },
                contentAlignment = Alignment.Center
            ) {
                // Animated Rings
                for (i in 1..3) {
                    Canvas(
                        modifier = Modifier
                            .size((200 + i * 40).dp)
                            .rotate(if (i % 2 == 0) ringRotation else -ringRotation)
                            .alpha(0.2f / i)
                    ) {
                        drawCircle(
                            color = primaryColor,
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            )
                        )
                    }
                }

                // Ambient Glow
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .scale(glowPulse)
                        .blur(40.dp)
                        .background(primaryColor.copy(alpha = 0.25f), CircleShape)
                )

                // Main Logo Container
                Surface(
                    modifier = Modifier.size(160.dp),
                    shape = RoundedCornerShape(48.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.1f),
                    border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(primaryColor, Color.Transparent)))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.4f),
                                        Color.Transparent
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_music_splash),
                            contentDescription = "VibeMusic Logo",
                            modifier = Modifier
                                .size(90.dp)
                                .graphicsLayer {
                                    rotationZ = sin(ringRotation * PI / 180f).toFloat() * 3f
                                },
                            tint = Color.Unspecified
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(70.dp))

            // Text Content Section
            Column(
                modifier = Modifier
                    .offset(y = contentOffset)
                    .alpha(contentAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Vibe Your Soul",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp
                    ),
                    color = onSurfaceColor
                )
                
                Text(
                    text = "Experience Music Like Never Before",
                    style = MaterialTheme.typography.titleMedium,
                    color = primaryColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(onSurfaceColor.copy(alpha = 0.04f))
                        .border(1.dp, onSurfaceColor.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = "Join millions of music lovers. High-quality streaming, offline listening, and personalized playlists tailored just for you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurfaceColor.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(60.dp))

            // Feature Highlights
            Row(
                modifier = Modifier
                    .alpha(contentAlpha)
                    .padding(bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                FeatureItem("Hi-Fi", Icons.Rounded.Headset)
                FeatureItem("Offline", Icons.Rounded.WifiOff)
                FeatureItem("Global", Icons.Rounded.Language)
            }

            // Action Button Section
            Box(
                modifier = Modifier
                    .offset(y = contentOffset)
                    .alpha(contentAlpha)
                    .fillMaxWidth()
            ) {
                // Button Shadow/Glow
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .scale(buttonPulse * 1.1f)
                        .blur(20.dp)
                        .background(primaryColor.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                )
                
                Button(
                    onClick = {
                        buttonScale = 0.94f
                        onGetStarted()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .scale(buttonScale),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 12.dp,
                        pressedElevation = 4.dp
                    )
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Get Started",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        
                        Spacer(modifier = Modifier.width(12.dp))

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "By continuing, you agree to our Terms & Privacy Policy",
                fontSize = 12.sp,
                color = onSurfaceColor.copy(alpha = 0.35f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(contentAlpha)
                    .padding(horizontal = 40.dp),
                letterSpacing = 0.2.sp
            )
        }
    }
}

@Composable
fun FeatureItem(label: String, icon: ImageVector) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            letterSpacing = 0.5.sp
        )
    }
}
