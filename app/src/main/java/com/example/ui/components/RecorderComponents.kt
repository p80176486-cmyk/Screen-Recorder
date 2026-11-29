package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioSourceOption
import com.example.data.FormatUtils
import com.example.data.RecorderServiceState
import com.example.data.RecorderSettings
import com.example.data.RecordingItem
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.CoralRecordPressed
import com.example.ui.theme.CoralSoftContainer
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintSoftContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.MonoTimerLarge
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.OnCoralContainer
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceSubtle

@Composable
fun HeroCaptureConsole(
    serviceState: RecorderServiceState,
    countdownSecondsLeft: Int?,
    settings: RecorderSettings,
    onStartClick: () -> Unit,
    onCancelCountdown: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRecording = serviceState is RecorderServiceState.Recording
    val isPaused = (serviceState as? RecorderServiceState.Recording)?.isPaused == true
    val isSaving = serviceState is RecorderServiceState.Saving
    val isCountdown = countdownSecondsLeft != null

    val infiniteTransition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            isRecording && !isPaused -> CoralRecord.copy(alpha = 0.4f)
            isCountdown -> CobaltPrimary.copy(alpha = 0.4f)
            else -> StudioBorder
        },
        label = "console_border",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, cardBorderColor),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = when {
                            isRecording && !isPaused -> listOf(
                                CoralSoftContainer.copy(alpha = 0.45f),
                                StudioSurface,
                            )
                            isCountdown -> listOf(
                                CobaltContainer.copy(alpha = 0.45f),
                                StudioSurface,
                            )
                            else -> listOf(
                                Color(0xFFF3F6FF),
                                StudioSurface,
                            )
                        }
                    )
                )
                .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Status Pill
                val statusLabel = when {
                    isCountdown -> "STARTING IN ${countdownSecondsLeft}S"
                    isSaving -> "FINALIZING HD MP4"
                    isRecording && isPaused -> "PAUSED"
                    isRecording -> "RECORDING LIVE"
                    else -> "READY TO CAPTURE"
                }
                val pillBg = when {
                    isRecording && !isPaused -> CoralSoftContainer
                    isCountdown || isSaving -> CobaltContainer
                    isRecording && isPaused -> StudioSurfaceSubtle
                    else -> MintSoftContainer
                }
                val pillFg = when {
                    isRecording && !isPaused -> OnCoralContainer
                    isCountdown || isSaving -> OnCobaltContainer
                    isRecording && isPaused -> InkSecondary
                    else -> OnMintContainer
                }

                Surface(
                    shape = CircleShape,
                    color = pillBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isRecording && !isPaused) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CoralRecord.copy(alpha = pulseAlpha)),
                            )
                        } else if (!isRecording && !isCountdown && !isSaving) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MintSuccess,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = statusLabel,
                            style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = pillFg,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Central Timer / Countdown Display
                when {
                    isCountdown -> {
                        Text(
                            text = countdownSecondsLeft.toString(),
                            style = MonoTimerLarge.copy(fontSize = 56.sp),
                            color = CobaltPrimary,
                            modifier = Modifier.testTag("countdown_number"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Preparing full-screen HD capture...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                    isSaving -> {
                        CircularProgressIndicator(
                            color = CobaltPrimary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Saving MP4 to local storage...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                    isRecording -> {
                        val rec = serviceState as RecorderServiceState.Recording
                        Text(
                            text = FormatUtils.formatDuration(rec.elapsedMs),
                            style = MonoTimerLarge,
                            color = if (rec.isPaused) InkSecondary else InkPrimary,
                            modifier = Modifier.testTag("recording_timer"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiveWaveformBar(
                            isActive = !rec.isPaused,
                            phase = wavePhase,
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .height(26.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${rec.width}×${rec.height} • ${rec.fps} fps • ${rec.audioSource.shortLabel}",
                            style = MonoBadgeStyle,
                            color = InkMuted,
                        )
                    }
                    else -> {
                        Text(
                            text = "00:00",
                            style = MonoTimerLarge,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${settings.resolution.shortLabel} • ${settings.frameRate.shortLabel} • ${settings.bitrate.shortLabel} MP4",
                            style = MonoBadgeStyle,
                            color = InkSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Action Controls
                when {
                    isCountdown -> {
                        OutlinedButton(
                            onClick = onCancelCountdown,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, StudioBorder),
                            modifier = Modifier
                                .height(52.dp)
                                .fillMaxWidth(0.65f)
                                .testTag("cancel_countdown_button"),
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                            )
                        }
                    }
                    isRecording -> {
                        val rec = serviceState as RecorderServiceState.Recording
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FilledTonalButton(
                                onClick = if (rec.isPaused) onResumeClick else onPauseClick,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = StudioSurfaceSubtle,
                                    contentColor = InkPrimary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("pause_resume_button"),
                            ) {
                                Icon(
                                    imageVector = if (rec.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (rec.isPaused) "Resume recording" else "Pause recording",
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (rec.isPaused) "Resume" else "Pause",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }

                            Button(
                                onClick = onStopClick,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CoralRecord,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("stop_recording_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop recording",
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Stop & Save",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                    else -> {
                        Button(
                            onClick = onStartClick,
                            enabled = !isSaving,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralRecord,
                                contentColor = Color.White,
                                disabledContainerColor = CoralRecordPressed.copy(alpha = 0.4f),
                            ),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("start_recording_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FiberManualRecord,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Start Screen Recording",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun LiveWaveformBar(
    isActive: Boolean,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barCount = 24
        val gap = 4.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val factor = if (isActive) {
                val wave = kotlin.math.sin(phase + i * 0.45f)
                (0.35f + 0.65f * ((wave + 1f) / 2f)).coerceIn(0.2f, 1f)
            } else {
                0.2f
            }
            val barH = (size.height * factor).coerceAtLeast(4f)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (isActive) CoralRecord.copy(alpha = 0.78f) else InkMuted.copy(alpha = 0.35f),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun AudioSourcePillGrid(
    selected: AudioSourceOption,
    supportsInternalAudio: Boolean,
    enabled: Boolean,
    onSelect: (AudioSourceOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Audio Capture",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
                Text(
                    text = selected.label,
                    style = MonoBadgeStyle,
                    color = CobaltPrimary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            val options = AudioSourceOption.entries.filter {
                !it.requiresApi29 || supportsInternalAudio
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { option ->
                    val isSelected = option == selected
                    val icon: ImageVector = when (option) {
                        AudioSourceOption.NONE -> Icons.Filled.MicOff
                        AudioSourceOption.MICROPHONE -> Icons.Filled.Mic
                        AudioSourceOption.INTERNAL -> Icons.Filled.VolumeUp
                        AudioSourceOption.MIC_AND_INTERNAL -> Icons.Filled.GraphicEq
                    }
                    AudioPillItem(
                        label = option.shortLabel,
                        icon = icon,
                        selected = isSelected,
                        enabled = enabled,
                        onClick = { onSelect(option) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_option_${option.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) CobaltContainer else StudioSurfaceSubtle
    val borderColor = if (selected) CobaltPrimary else Color.Transparent
    val contentColor = if (selected) OnCobaltContainer else InkSecondary

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecordingCard(
    item: RecordingItem,
    loadThumbnail: suspend (android.net.Uri) -> ImageBitmap?,
    onPlay: () -> Unit,
    onTrim: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, key1 = item.uri) {
        value = loadThumbnail(item.uri)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect?.invoke()
                    } else {
                        onPlay()
                    }
                },
                onLongClick = onLongClick,
            )
            .testTag("recording_card_${item.id}"),
        shape = RoundedCornerShape(22.dp),
        color = if (isSelected) CobaltContainer.copy(alpha = 0.22f) else StudioSurface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) CobaltPrimary else StudioBorder,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Thumbnail Preview Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(StudioSurfaceSubtle),
            ) {
                val thumb = thumbnail
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = "Preview of ${item.displayName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                // Subtle bottom scrim for readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
                                startY = 120f,
                            )
                        ),
                )

                // Play affordance badge in center
                if (!isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.92f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play video",
                                tint = InkPrimary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }

                // Resolution badge top-left
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = FormatUtils.formatResolutionBadge(item.width, item.height),
                        style = MonoBadgeStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                // Selection indicator top-right
                if (isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) CobaltPrimary else Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Duration badge bottom-right
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MonoBadgeStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName.removeSuffix(".mp4"),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${FormatUtils.formatFileSize(item.sizeBytes)} • ${FormatUtils.formatDate(item.dateAddedSeconds)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isSelectionMode) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("more_actions_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More actions",
                                tint = InkSecondary,
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = StudioSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Trim & Save") },
                                leadingIcon = { Icon(Icons.Filled.ContentCut, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onTrim()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share MP4") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRename()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }

            if (!isSelectionMode) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onPlay,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = StudioSurfaceSubtle,
                            contentColor = InkPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("view_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "View recording",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("View", style = MaterialTheme.typography.labelLarge)
                    }

                    FilledTonalButton(
                        onClick = onExport,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CobaltContainer,
                            contentColor = OnCobaltContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("export_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = "Export HD MP4",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = onTrim,
                        modifier = Modifier.testTag("trim_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCut,
                            contentDescription = "Trim MP4",
                            tint = CobaltPrimary,
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete recording",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryGridTile(
    item: RecordingItem,
    loadThumbnail: suspend (android.net.Uri) -> ImageBitmap?,
    onPlay: () -> Unit,
    onTrim: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, key1 = item.uri) {
        value = loadThumbnail(item.uri)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect?.invoke()
                    } else {
                        onPlay()
                    }
                },
                onLongClick = onLongClick,
            )
            .testTag("gallery_tile_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) CobaltContainer.copy(alpha = 0.25f) else StudioSurface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) CobaltPrimary else StudioBorder,
        ),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            // Visual Thumbnail Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurfaceSubtle),
            ) {
                val thumb = thumbnail
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = "Thumbnail for ${item.displayName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f)),
                                startY = 80f,
                            )
                        ),
                )

                // Center Play Indicator
                if (!isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.90f),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "View recording",
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Resolution Badge Top-Left
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.66f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = FormatUtils.formatResolutionBadge(item.width, item.height),
                        style = MonoBadgeStyle.copy(fontSize = 10.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }

                // Selection Indicator Top-Right
                if (isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) CobaltPrimary else Color.Black.copy(alpha = 0.50f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Duration Badge Bottom-Right
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = FormatUtils.formatDuration(item.durationMs),
                        style = MonoBadgeStyle.copy(fontSize = 10.sp),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = item.displayName.removeSuffix(".mp4"),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${FormatUtils.formatFileSize(item.sizeBytes)} • ${FormatUtils.formatDate(item.dateAddedSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!isSelectionMode) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FilledTonalButton(
                        onClick = onPlay,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CobaltContainer,
                            contentColor = OnCobaltContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_view_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "View",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("gallery_delete_button_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete ${item.displayName}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("gallery_more_button_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More options for ${item.displayName}",
                                tint = InkSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = StudioSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Trim & Save") },
                                leadingIcon = { Icon(Icons.Filled.ContentCut, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onTrim()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export HD MP4") },
                                leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onExport()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share MP4") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRename()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageChip(
    availableBytes: Long,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MintSuccess),
            )
            Text(
                text = "${FormatUtils.formatFileSize(availableBytes)} free",
                style = MonoBadgeStyle,
                color = InkSecondary,
            )
        }
    }
}
