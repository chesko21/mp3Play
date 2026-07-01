package com.chesko.mp3play.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesko.mp3play.R
import com.chesko.mp3play.ui.theme.MusicAccentPurple
import kotlinx.coroutines.delay
import kotlin.math.*
import kotlin.random.Random

data class Particle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val speedX: Float,
    val speedY: Float,
    val trail: MutableList<Offset> = mutableListOf(),
    val oscillationSpeed: Float = Random.nextFloat() * 2f + 1f,
    val oscillationAmplitude: Float = Random.nextFloat() * 0.3f + 0.1f,
    var time: Float = Random.nextFloat() * 360f
)

@Composable
fun CustomSplashScreen(onSplashScreenFinished: () -> Unit) {
    var startAnimation by remember { mutableStateOf(false) }
    var showContent by remember { mutableStateOf(false) }

    val contentAlpha by animateFloatAsState(
        targetValue = if (showContent) 1f else 0f,
        animationSpec = tween(durationMillis = 1200, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)),
        label = "contentAlpha"
    )

    val offsetYAnim by animateDpAsState(
        targetValue = if (showContent) 0.dp else 80.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "offset"
    )

    val scaleAnim by animateFloatAsState(
        targetValue = if (showContent) 1f else 0.2f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "main")

    val waveformPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform"
    )

    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ringPulse"
    )

    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val glowIntensity by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val secondaryRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secondaryRotation"
    )

    val particles = remember {
        List(25) {
            Particle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = Random.nextFloat() * 2.5f + 0.8f,
                alpha = Random.nextFloat() * 0.5f + 0.15f,
                speedX = (Random.nextFloat() - 0.5f) * 0.15f,
                speedY = (Random.nextFloat() - 0.5f) * 0.15f
            )
        }
    }

    var animatedParticles by remember { mutableStateOf(particles) }

    LaunchedEffect(Unit) {
        while (true) {
            animatedParticles = animatedParticles.map { particle ->
                particle.trail.add(Offset(particle.x, particle.y))
                if (particle.trail.size > 8) {
                    particle.trail.removeAt(0)
                }

                val newTime = particle.time + particle.oscillationSpeed
                val oscillationX = sin(Math.toRadians(newTime.toDouble())).toFloat() * particle.oscillationAmplitude

                particle.copy(
                    x = (particle.x + particle.speedX * 0.006f + oscillationX * 0.003f).let {
                        if (it > 1.15f) -0.15f else if (it < -0.15f) 1.15f else it
                    },
                    y = (particle.y + particle.speedY * 0.006f).let {
                        if (it > 1.15f) -0.15f else if (it < -0.15f) 1.15f else it
                    },
                    time = newTime
                )
            }
            delay(16)
        }
    }

    LaunchedEffect(key1 = true) {
        startAnimation = true
        delay(500)
        showContent = true
        delay(3000)
        onSplashScreenFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF060612),
                        Color(0xFF0A0A20),
                        Color(0xFF151536),
                        Color(0xFF0E0E28),
                        Color(0xFF060612)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2
            val centerY = size.height / 2

            drawCircle(
                color = MusicAccentPurple.copy(alpha = glowIntensity * 0.03f),
                radius = size.minDimension / 2,
                center = Offset(centerX, centerY)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MusicAccentPurple.copy(alpha = glowIntensity * 0.08f),
                        MusicAccentPurple.copy(alpha = 0f)
                    ),
                    center = Offset(centerX, centerY),
                    radius = size.minDimension / 2.5f
                ),
                radius = size.minDimension / 2.5f,
                center = Offset(centerX, centerY)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            animatedParticles.forEach { particle ->
                particle.trail.forEachIndexed { index, trailPos ->
                    val trailAlpha = particle.alpha * (index.toFloat() / particle.trail.size) * 0.25f
                    val trailRadius = particle.radius * (index.toFloat() / particle.trail.size) * 4f
                    drawCircle(
                        color = MusicAccentPurple.copy(alpha = trailAlpha),
                        radius = trailRadius,
                        center = Offset(trailPos.x * size.width, trailPos.y * size.height)
                    )
                }

                drawCircle(
                    color = Color.White.copy(alpha = particle.alpha * 0.7f),
                    radius = particle.radius * 0.6f,
                    center = Offset(particle.x * size.width, particle.y * size.height)
                )

                drawCircle(
                    color = MusicAccentPurple.copy(alpha = particle.alpha * 0.5f),
                    radius = particle.radius,
                    center = Offset(particle.x * size.width, particle.y * size.height)
                )

                drawCircle(
                    color = MusicAccentPurple.copy(alpha = particle.alpha * 0.12f),
                    radius = particle.radius * 7,
                    center = Offset(particle.x * size.width, particle.y * size.height)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(y = offsetYAnim)
                    .scale(scaleAnim),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(220.dp)
                        .rotate(secondaryRotation)
                ) {
                    val dotCount = 16
                    val radius = size.width / 2 - 8f

                    for (i in 0 until dotCount) {
                        val angle = (i.toFloat() / dotCount) * 360f
                        val radAngle = Math.toRadians(angle.toDouble())
                        val x = center.x + cos(radAngle).toFloat() * radius
                        val y = center.y + sin(radAngle).toFloat() * radius

                        drawCircle(
                            color = MusicAccentPurple.copy(alpha = 0.05f),
                            radius = 2f,
                            center = Offset(x, y)
                        )
                    }

                    drawCircle(
                        color = MusicAccentPurple.copy(alpha = 0.06f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 0.5f)
                    )
                }

                Canvas(
                    modifier = Modifier
                        .size(200.dp)
                        .rotate(rotation)
                ) {
                    val dotCount = 12
                    val radius = size.width / 2

                    for (i in 0 until dotCount) {
                        val angle = (i.toFloat() / dotCount) * 360f
                        val radAngle = Math.toRadians(angle.toDouble())
                        val x = center.x + cos(radAngle).toFloat() * (radius - 10f)
                        val y = center.y + sin(radAngle).toFloat() * (radius - 10f)

                        val dotAlpha = if (i % 3 == 0) glowIntensity else glowIntensity * 0.3f
                        val dotRadius = if (i % 3 == 0) 4.5f else 2f

                        drawCircle(
                            color = MusicAccentPurple.copy(alpha = dotAlpha),
                            radius = dotRadius,
                            center = Offset(x, y)
                        )

                        if (i % 3 == 0) {
                            drawCircle(
                                color = Color.White.copy(alpha = dotAlpha * 0.4f),
                                radius = dotRadius * 1.8f,
                                center = Offset(x, y)
                            )
                        }

                        if (i < dotCount - 1) {
                            val nextAngle = ((i + 1).toFloat() / dotCount) * 360f
                            val nextRadAngle = Math.toRadians(nextAngle.toDouble())
                            val nextX = center.x + cos(nextRadAngle).toFloat() * (radius - 10f)
                            val nextY = center.y + sin(nextRadAngle).toFloat() * (radius - 10f)

                            drawLine(
                                color = MusicAccentPurple.copy(alpha = 0.08f),
                                start = Offset(x, y),
                                end = Offset(nextX, nextY),
                                strokeWidth = 0.5f
                            )
                        }
                    }
                }

                for (i in 2 downTo 0) {
                    Box(
                        modifier = Modifier
                            .size((110 + i * 25).dp)
                            .scale(ringPulse * (1f + i * 0.25f))
                            .alpha(glowIntensity * (0.1f / (i + 1)))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        MusicAccentPurple.copy(alpha = 0.3f),
                                        MusicAccentPurple.copy(alpha = 0f)
                                    )
                                ),
                                RoundedCornerShape(50)
                            )
                    )
                }

                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF252550),
                                    Color(0xFF1A1A40),
                                    Color(0xFF0A0A1E)
                                ),
                                center = Offset(80f, 60f),
                                radius = 200f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.05f),
                                        Color.Transparent
                                    ),
                                    start = Offset(0f, 0f),
                                    end = Offset(140f, 140f)
                                )
                            )
                    )

                    Icon(
                        painter = painterResource(id = R.drawable.ic_music_splash),
                        contentDescription = "App Logo",
                        modifier = Modifier
                            .size(95.dp)
                            .rotate(sin(rotation * PI / 180f).toFloat() * 3f),
                        tint = Color.Unspecified
                    )

                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        MusicAccentPurple.copy(alpha = glowIntensity * 0.2f),
                                        Color.Transparent
                                    ),
                                    center = Offset(70f, 70f),
                                    radius = 100f
                                )
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(60.dp))

            Column(
                modifier = Modifier
                    .offset(y = offsetYAnim)
                    .alpha(contentAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "VIBE",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 6.sp,
                        style = TextStyle(
                            shadow = Shadow(
                                color = MusicAccentPurple.copy(alpha = 0.5f),
                                offset = Offset(0f, 0f),
                                blurRadius = 20f
                            )
                        )
                    )
                    Text(
                        text = "MUSIC",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Black,
                        color = MusicAccentPurple,
                        letterSpacing = 6.sp,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color.White.copy(alpha = 0.3f),
                                offset = Offset(0f, 0f),
                                blurRadius = 20f
                            )
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Canvas(
                    modifier = Modifier
                        .width(120.dp)
                        .height(2.dp)
                ) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MusicAccentPurple.copy(alpha = 0.5f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(0f, center.y),
                        end = Offset(size.width, center.y),
                        strokeWidth = 1f
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "FEEL THE RHYTHM",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White.copy(alpha = 0.4f),
                    letterSpacing = 6.sp
                )
            }
        }

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp)
                .fillMaxWidth()
                .height(40.dp)
                .alpha(contentAlpha * 0.7f)
        ) {
            val barWidth = size.width / 56
            val centerY = size.height / 2

            for (i in 0..55) {
                val phase = waveformPhase + (i * 12f)
                val amplitude = sin(Math.toRadians(phase.toDouble())).toFloat() * 20f
                val absAmp = abs(amplitude)

                val gradientColors = listOf(
                    MusicAccentPurple.copy(alpha = 0.15f + (absAmp / 20f) * 0.6f),
                    Color.White.copy(alpha = 0.1f + (absAmp / 20f) * 0.3f)
                )

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = gradientColors,
                        startY = centerY - amplitude,
                        endY = centerY + amplitude
                    ),
                    topLeft = Offset(i * barWidth + barWidth * 0.15f, centerY - amplitude),
                    size = Size(barWidth * 0.7f, (amplitude * 2).coerceAtLeast(4f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f)
                )

                drawRoundRect(
                    color = MusicAccentPurple.copy(alpha = 0.08f + (absAmp / 20f) * 0.2f),
                    topLeft = Offset(i * barWidth + barWidth * 0.15f, centerY + 3f),
                    size = Size(barWidth * 0.7f, amplitude.coerceAtLeast(2.5f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f, 2.5f)
                )

                if (absAmp > 16f) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.6f),
                        radius = 2.5f,
                        center = Offset(i * barWidth + barWidth * 0.5f, centerY - amplitude)
                    )

                    drawCircle(
                        color = MusicAccentPurple.copy(alpha = 0.4f),
                        radius = 5f,
                        center = Offset(i * barWidth + barWidth * 0.5f, centerY - amplitude)
                    )
                }
            }

            val glowY = centerY + sin(Math.toRadians(waveformPhase.toDouble())).toFloat() * 25f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MusicAccentPurple.copy(alpha = 0.15f),
                        Color.Transparent
                    )
                ),
                radius = 40f,
                center = Offset(size.width / 2, glowY)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 50.dp)
                .alpha(contentAlpha)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CHESKO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.15f),
                    letterSpacing = 10.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF060612).copy(alpha = 0.7f),
                            Color(0xFF060612).copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF060612).copy(alpha = 0.3f),
                            Color(0xFF060612).copy(alpha = 0.7f)
                        )
                    )
                )
        )
    }
}