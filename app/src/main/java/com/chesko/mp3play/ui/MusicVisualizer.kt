package com.chesko.mp3play.ui

import android.media.audiofx.Visualizer
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.chesko.mp3play.ui.theme.MusicAccentPurple
import kotlinx.coroutines.delay

@Composable
fun MusicVisualizer(
    audioSessionId: Int?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    if (audioSessionId == null || audioSessionId == -1 || !isPlaying) {

        SimulatedVisualizer(modifier)
        return
    }

    var magnitudes by remember { mutableStateOf(FloatArray(32) { 0.1f }) }
    
    DisposableEffect(audioSessionId) {
        val visualizer = try {
            Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1]
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {

                    }

                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft == null) return
                        val newMagnitudes = FloatArray(32)
                        for (i in 0 until 32) {
                            val real = fft[i * 2].toInt()
                            val imag = fft[i * 2 + 1].toInt()
                            val magnitude = Math.sqrt((real * real + imag * imag).toDouble()).toFloat()
                            newMagnitudes[i] = (magnitude / 128f).coerceIn(0.1f, 1f)
                        }
                        magnitudes = newMagnitudes
                    }
                }, Visualizer.getMaxCaptureRate() / 2, false, true)
                enabled = true
            }
        } catch (e: Exception) {
            null
        }

        onDispose {
            visualizer?.enabled = false
            visualizer?.release()
        }
    }

    VisualizerCanvas(magnitudes, modifier)
}

@Composable
fun SimulatedVisualizer(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "simulated_visualizer")
    val magnitudes = List(32) { i ->
        infiniteTransition.animateFloat(
            initialValue = 0.1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(500 + (i * 100) % 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mag$i"
        )
    }

    VisualizerCanvas(magnitudes.map { it.value }.toFloatArray(), modifier)
}

@Composable
fun VisualizerCanvas(magnitudes: FloatArray, modifier: Modifier = Modifier) {
    val color1 = MusicAccentPurple
    val color2 = Color(0xFF3B82F6) // Blue
    val color3 = Color(0xFF10B981) // Emerald/Green
    
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val barCount = magnitudes.size
        
        // Dynamic bar width based on screen size, but limited for aesthetics
        val barWidth = (width / (barCount * 1.8f)).coerceAtMost(8.dp.toPx())
        val spacing = 3.dp.toPx()
        
        // Calculate total width to center it perfectly
        val totalContentWidth = barCount * barWidth + (barCount - 1) * spacing
        val startX = (width - totalContentWidth) / 2

        for (i in magnitudes.indices) {
            val mag = magnitudes[i]
            val barHeight = (height * mag * 0.9f).coerceAtLeast(6.dp.toPx())
            val x = startX + i * (barWidth + spacing) + barWidth / 2
            
            // Choose color based on frequency position (index)
            val barColor = when {
                i < barCount / 3 -> color1
                i < 2 * barCount / 3 -> color2
                else -> color3
            }
            
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent, 
                        barColor.copy(alpha = 0.3f), 
                        barColor, 
                        barColor.copy(alpha = 0.3f),
                        Color.Transparent
                    )
                ),
                start = Offset(x, height / 2 - barHeight / 2),
                end = Offset(x, height / 2 + barHeight / 2),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
