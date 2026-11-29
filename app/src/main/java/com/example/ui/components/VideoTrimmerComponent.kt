package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceSubtle
import kotlin.math.roundToInt

/**
 * Simple, tactile filmstrip video trimming timeline allowing users to drag
 * start and end handles or nudge by 1 second to select a clip range before saving.
 */
@Composable
fun VideoTimelineTrimmer(
    totalDurationMs: Long,
    startMs: Long,
    endMs: Long,
    currentPlayheadMs: Long?,
    frames: List<ImageBitmap>,
    onRangeChange: (startMs: Long, endMs: Long) -> Unit,
    onSeekPreview: (timeMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotalMs = totalDurationMs.coerceAtLeast(1000L)
    val minClipMs = minOf(1000L, safeTotalMs)
    val clampedStart = startMs.coerceIn(0L, (safeTotalMs - minClipMs).coerceAtLeast(0L))
    val clampedEnd = endMs.coerceIn((clampedStart + minClipMs).coerceAtMost(safeTotalMs), safeTotalMs)

    val latestStart by rememberUpdatedState(clampedStart)
    val latestEnd by rememberUpdatedState(clampedEnd)
    val latestTotal by rememberUpdatedState(safeTotalMs)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_timeline_trimmer"),
    ) {
        // Header Row: Start • Selected Duration • End + Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCut,
                    contentDescription = null,
                    tint = CobaltPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Trim Selection",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
            }

            if (clampedStart > 0L || clampedEnd < safeTotalMs) {
                TextButton(
                    onClick = {
                        onRangeChange(0L, safeTotalMs)
                        onSeekPreview(0L)
                    },
                    modifier = Modifier.testTag("trim_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = CobaltPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", color = CobaltPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Timestamp Readout Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeChip(label = "START", timeMs = clampedStart)
            Surface(
                shape = CircleShape,
                color = CobaltContainer,
            ) {
                Text(
                    text = "Clip ${FormatUtils.formatDuration((clampedEnd - clampedStart).coerceAtLeast(0L))}",
                    style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = OnCobaltContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            TimeChip(label = "END", timeMs = clampedEnd)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filmstrip + Draggable Trim Handles
        val handleVisualWidth = 18.dp
        val density = LocalDensity.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val handleWidthPx = with(density) { handleVisualWidth.toPx() }
            val usableTrackPx = (totalWidthPx - handleWidthPx * 2f).coerceAtLeast(1f)

            val startFraction = (clampedStart.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f)
            val endFraction = (clampedEnd.toFloat() / safeTotalMs.toFloat()).coerceIn(startFraction, 1f)

            val leftOffsetPx = startFraction * usableTrackPx
            val rightOffsetPx = handleWidthPx + endFraction * usableTrackPx

            // Filmstrip Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = handleVisualWidth)
                    .height(58.dp)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceSubtle),
            ) {
                if (frames.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        frames.forEach { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }

                // Left dimmed overlay
                if (startFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(startFraction)
                            .align(Alignment.CenterStart)
                            .background(Color.Black.copy(alpha = 0.55f)),
                    )
                }

                // Right dimmed overlay
                if (endFraction < 1f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((1f - endFraction).coerceIn(0f, 1f))
                            .align(Alignment.CenterEnd)
                            .background(Color.Black.copy(alpha = 0.55f)),
                    )
                }

                // Active playhead bar
                if (currentPlayheadMs != null) {
                    val playFrac = (currentPlayheadMs.toFloat() / safeTotalMs.toFloat()).coerceIn(0f, 1f)
                    val playX = (playFrac * usableTrackPx).roundToInt()
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(playX, 0) }
                            .width(2.5.dp)
                            .fillMaxHeight()
                            .background(CoralRecord),
                    )
                }
            }

            // Active Selection Frame Border (top & bottom bars connecting handles)
            val selectedWidthPx = (rightOffsetPx - leftOffsetPx - handleWidthPx).coerceAtLeast(0f)
            Box(
                modifier = Modifier
                    .offset { IntOffset((leftOffsetPx + handleWidthPx).roundToInt(), 5) }
                    .width(with(density) { selectedWidthPx.toDp() })
                    .height(58.dp)
                    .border(
                        width = 2.5.dp,
                        color = CobaltPrimary,
                    ),
            )

            // Left (Start) Handle
            TrimHandle(
                isStart = true,
                modifier = Modifier
                    .offset { IntOffset(leftOffsetPx.roundToInt(), 0) }
                    .width(handleVisualWidth)
                    .fillMaxHeight()
                    .pointerInput(usableTrackPx, safeTotalMs) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            val deltaMs = ((dragAmount / usableTrackPx) * latestTotal).roundToInt().toLong()
                            val maxAllowedStart = (latestEnd - minClipMs).coerceAtLeast(0L)
                            val updatedStart = (latestStart + deltaMs).coerceIn(0L, maxAllowedStart)
                            if (updatedStart != latestStart) {
                                onRangeChange(updatedStart, latestEnd)
                                onSeekPreview(updatedStart)
                            }
                        }
                    }
                    .testTag("trim_start_handle"),
            )

            // Right (End) Handle
            TrimHandle(
                isStart = false,
                modifier = Modifier
                    .offset { IntOffset(rightOffsetPx.roundToInt(), 0) }
                    .width(handleVisualWidth)
                    .fillMaxHeight()
                    .pointerInput(usableTrackPx, safeTotalMs) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            val deltaMs = ((dragAmount / usableTrackPx) * latestTotal).roundToInt().toLong()
                            val minAllowedEnd = (latestStart + minClipMs).coerceAtMost(latestTotal)
                            val updatedEnd = (latestEnd + deltaMs).coerceIn(minAllowedEnd, latestTotal)
                            if (updatedEnd != latestEnd) {
                                onRangeChange(latestStart, updatedEnd)
                                onSeekPreview(updatedEnd)
                            }
                        }
                    }
                    .testTag("trim_end_handle"),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Fine-tune +/- 1s Nudge Row for Accessible Precision
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NudgeChip(
                    label = "-1s",
                    enabled = clampedStart > 0L,
                    onClick = {
                        val next = (clampedStart - 1000L).coerceAtLeast(0L)
                        onRangeChange(next, clampedEnd)
                        onSeekPreview(next)
                    },
                )
                NudgeChip(
                    label = "+1s",
                    enabled = clampedStart + 1000L <= clampedEnd - minClipMs,
                    onClick = {
                        val next = (clampedStart + 1000L).coerceAtMost(clampedEnd - minClipMs)
                        onRangeChange(next, clampedEnd)
                        onSeekPreview(next)
                    },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NudgeChip(
                    label = "-1s",
                    enabled = clampedEnd - 1000L >= clampedStart + minClipMs,
                    onClick = {
                        val next = (clampedEnd - 1000L).coerceAtLeast(clampedStart + minClipMs)
                        onRangeChange(clampedStart, next)
                        onSeekPreview(next)
                    },
                )
                NudgeChip(
                    label = "+1s",
                    enabled = clampedEnd < safeTotalMs,
                    onClick = {
                        val next = (clampedEnd + 1000L).coerceAtMost(safeTotalMs)
                        onRangeChange(clampedStart, next)
                        onSeekPreview(next)
                    },
                )
            }
        }
    }
}

@Composable
private fun TrimHandle(
    isStart: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = if (isStart) {
        RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)
    } else {
        RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
    }
    Box(
        modifier = modifier
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(CobaltPrimary),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun TimeChip(
    label: String,
    timeMs: Long,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
            Text(
                text = FormatUtils.formatDuration(timeMs),
                style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
            )
        }
    }
}

@Composable
private fun NudgeChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) StudioSurfaceSubtle else StudioSurfaceSubtle.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Text(
            text = label,
            style = MonoBadgeStyle,
            color = if (enabled) InkPrimary else InkSecondary.copy(alpha = 0.4f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
