package com.chesko.mp3play.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesko.mp3play.ui.theme.MusicAccentPurple
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(viewModel: MusicViewModel, onBack: () -> Unit) {
    val eqEnabled by viewModel.eqEnabled
    val selectedPreset by viewModel.eqPreset
    val bandValues by viewModel.eqBands
    val bassBoost by viewModel.bassBoost
    val virtualizer by viewModel.virtualizer
    val reverb by viewModel.reverb

    var isVisible by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }
    val presetSheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    val presets = listOf(
        "Normal", "Pop", "Rock", "Jazz", "Dance", "Classical", "Hip Hop",
        "Folk", "Deep", "Latin", "Electronic", "Piano", "Lounge", "Vocal",
        "Acoustic", "Bass Booster", "Bass Reducer", "Treble Booster",
        "Treble Reducer", "R&B", "Metal", "Blues", "Country", "Custom"
    )

    val presetValues = remember {
        mapOf(
            "Normal" to listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
            "Pop" to listOf(0.4f, 0.6f, 0.8f, 0.6f, 0.4f),
            "Rock" to listOf(0.7f, 0.6f, 0.4f, 0.6f, 0.8f),
            "Jazz" to listOf(0.6f, 0.5f, 0.4f, 0.6f, 0.7f),
            "Dance" to listOf(0.8f, 0.5f, 0.7f, 0.8f, 0.6f),
            "Classical" to listOf(0.6f, 0.6f, 0.5f, 0.6f, 0.7f),
            "Hip Hop" to listOf(0.8f, 0.7f, 0.5f, 0.6f, 0.7f),
            "Folk" to listOf(0.4f, 0.5f, 0.5f, 0.4f, 0.5f),
            "Deep" to listOf(0.8f, 0.6f, 0.5f, 0.4f, 0.3f),
            "Latin" to listOf(0.6f, 0.5f, 0.5f, 0.6f, 0.7f),
            "Electronic" to listOf(0.7f, 0.6f, 0.7f, 0.8f, 0.7f),
            "Piano" to listOf(0.5f, 0.6f, 0.6f, 0.5f, 0.5f),
            "Lounge" to listOf(0.4f, 0.4f, 0.5f, 0.5f, 0.4f),
            "Vocal" to listOf(0.3f, 0.5f, 0.7f, 0.6f, 0.4f),
            "Acoustic" to listOf(0.6f, 0.6f, 0.5f, 0.7f, 0.6f),
            "Bass Booster" to listOf(0.8f, 0.7f, 0.5f, 0.5f, 0.5f),
            "Bass Reducer" to listOf(0.3f, 0.4f, 0.5f, 0.5f, 0.5f),
            "Treble Booster" to listOf(0.5f, 0.5f, 0.5f, 0.7f, 0.8f),
            "Treble Reducer" to listOf(0.5f, 0.5f, 0.5f, 0.4f, 0.3f),
            "R&B" to listOf(0.7f, 0.8f, 0.6f, 0.5f, 0.6f),
            "Metal" to listOf(0.7f, 0.5f, 0.8f, 0.7f, 0.7f),
            "Blues" to listOf(0.4f, 0.6f, 0.7f, 0.5f, 0.6f),
            "Country" to listOf(0.5f, 0.6f, 0.5f, 0.6f, 0.7f)
        )
    }

    LaunchedEffect(selectedPreset) {
        if (selectedPreset != "Custom") {
            presetValues[selectedPreset]?.let {
                viewModel.updateEqBands(it)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "eq_bg")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val contentAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(1000, easing = EaseInOutCubic),
        label = "alpha"
    )

    LaunchedEffect(Unit) { isVisible = true }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.8f, size.height * 0.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.08f * glowPulse), Color.Transparent),
                    center = center,
                    radius = 400f
                ),
                radius = 400f,
                center = center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState())
                .alpha(contentAlpha)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Audio Engine",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        "Professional sound control",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (eqEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                null,
                                tint = if (eqEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Master Equalizer",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (eqEnabled) "Status: Running" else "Status: Inactive",
                                color = if (eqEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                fontSize = 11.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                    Switch(
                        checked = eqEnabled,
                        onCheckedChange = { viewModel.toggleEqualizer() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPresetSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "CURRENT PRESET",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.sp
                        )
                        Text(
                            selectedPreset,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Tune, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f))
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Frequency Spectrum",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        letterSpacing = 0.5.sp
                    )
                    
                    if (selectedPreset == "Custom" && eqEnabled) {
                        Text(
                            "Reset",
                            modifier = Modifier.clickable { viewModel.updateEqBands(listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)) },
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    val bands = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    bands.forEachIndexed { index, band ->
                        FrequencyBandSlider(
                            label = band,
                            value = bandValues[index],
                            onValueChange = { newValue ->
                                if (eqEnabled) {
                                    val newBands = bandValues.toMutableList()
                                    newBands[index] = newValue
                                    viewModel.updateEqBands(newBands)
                                    if (selectedPreset != "Custom") viewModel.updateEqPreset("Custom")
                                }
                            },
                            enabled = eqEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                "Enhancements",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ControlKnob(
                    label = "Bass",
                    value = bassBoost,
                    onValueChange = { viewModel.updateBassBoost(it) },
                    enabled = eqEnabled,
                    glowAlpha = glowPulse
                )
                ControlKnob(
                    label = "Spatial",
                    value = virtualizer,
                    onValueChange = { viewModel.updateVirtualizer(it) },
                    enabled = eqEnabled,
                    glowAlpha = glowPulse
                )
                ControlKnob(
                    label = "Room",
                    value = reverb,
                    onValueChange = { viewModel.updateReverb(it) },
                    enabled = eqEnabled,
                    glowAlpha = glowPulse
                )
            }

            Spacer(modifier = Modifier.height(48.dp))
        }

        if (showPresetSheet) {
            ModalBottomSheet(
                onDismissRequest = { showPresetSheet = false },
                sheetState = presetSheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        "Select Sound Profile",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(bottom = 20.dp)
                    )
                    
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            Surface(
                                onClick = {
                                    viewModel.updateEqPreset(preset)
                                    scope.launch { presetSheetState.hide() }.invokeOnCompletion { showPresetSheet = false }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                            ) {
                                Text(
                                    text = preset,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
    ) {
        content()
    }
}

@Composable
fun FrequencyBandSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    val animatedValue by animateFloatAsState(
        targetValue = if (enabled) value else 0.5f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "slider"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .width(40.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = { isDragging = false },
                        onDrag = { change, _ ->
                            val newValue = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                            onValueChange(newValue)
                        }
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        onValueChange((1f - (offset.y / size.height)).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            val maxHeight = constraints.maxHeight.toFloat()
            val density = LocalDensity.current
            
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight(animatedValue)
                    .width(4.dp)
                    .clip(CircleShape)
                    .background(
                        if (enabled) Brush.verticalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)))
                        else SolidColor(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    )
            )

            val thumbY = with(density) { 
                val thumbSizePx = 24.dp.toPx()
                val availableHeight = maxHeight - thumbSizePx
                (availableHeight * (1f - animatedValue)).toDp()
            }
            
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = thumbY)
                    .size(20.dp)
                    .shadow(
                        elevation = if (enabled) 6.dp else 0.dp,
                        shape = CircleShape,
                        spotColor = MaterialTheme.colorScheme.primary
                    )
                    .clip(CircleShape)
                    .background(if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.2f))
                    .border(3.dp, if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (enabled && isDragging) {
                    Box(modifier = Modifier.size(5.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                }
            }
        }

        Text(
            text = label,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun ControlKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
    glowAlpha: Float
) {
    var knobValue by remember { mutableFloatStateOf(value) }
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f))
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), CircleShape)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { _, pan ->
                        knobValue = (knobValue - pan.y * 0.005f).coerceIn(0f, 1f)
                        onValueChange(knobValue)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (enabled) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .blur(14.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f * glowAlpha), CircleShape)
                )
            }

            val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
            val primaryColorLocal = MaterialTheme.colorScheme.primary

            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val radius = size.minDimension / 2

                drawArc(
                    color = onSurfaceVariantColor.copy(alpha = 0.05f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                if (enabled) {
                    drawArc(
                        color = primaryColorLocal,
                        startAngle = 135f,
                        sweepAngle = 270f * knobValue,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                val angle = 135f + (270f * knobValue)
                val rad = Math.toRadians(angle.toDouble())
                val dotX = center.x + cos(rad).toFloat() * (radius - 6.dp.toPx())
                val dotY = center.y + sin(rad).toFloat() * (radius - 6.dp.toPx())
                
                drawCircle(
                    color = if (enabled) Color.White else Color.White.copy(alpha = 0.3f),
                    radius = 3.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
            }
            
            Text(
                "${(knobValue * 100).toInt()}%",
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
        
        Text(
            label.uppercase(),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}
