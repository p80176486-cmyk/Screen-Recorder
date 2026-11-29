package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FormatUtils
import com.example.data.RecorderServiceState
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import kotlin.math.roundToInt

/**
 * Draggable in-app floating timer overlay pill shown during recording or countdown
 * when the system-wide overlay permission is not granted.
 */
@Composable
fun InAppFloatingTimerOverlay(
    serviceState: RecorderServiceState,
    countdownSecondsLeft: Int?,
    floatingTimerEnabled: Boolean,
    hasOverlayPermission: Boolean,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onStopClick: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recordingState = serviceState as? RecorderServiceState.Recording
    val isVisible = floatingTimerEnabled && (
        countdownSecondsLeft != null ||
            (recordingState != null && !recordingState.hasSystemOverlay)
        )

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var isExpanded by remember { mutableStateOf(true) }

    val infiniteTransition = rememberInfiniteTransition(label = "floating_dot")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "floating_pulse_alpha",
    )

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = StudioSurface.copy(alpha = 0.96f),
            border = BorderStroke(
                width = 1.dp,
                color = if (recordingState != null && !recordingState.isPaused) {
                    CoralRecord.copy(alpha = 0.45f)
                } else {
                    StudioBorder
                },
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetX += dragAmount.x
                        offsetY += dragAmount.y
                    }
                }
                .clip(CircleShape)
                .clickable { isExpanded = !isExpanded }
                .testTag("in_app_floating_timer_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Drag floating timer",
                    tint = InkMuted,
                    modifier = Modifier.size(16.dp),
                )

                val dotColor = when {
                    countdownSecondsLeft != null -> CobaltPrimary
                    recordingState?.isPaused == true -> AmberWarm
                    else -> CoralRecord.copy(alpha = pulseAlpha)
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )

                val timerLabel = when {
                    countdownSecondsLeft != null -> "00:0$countdownSecondsLeft"
                    recordingState != null -> FormatUtils.formatDuration(recordingState.elapsedMs)
                    else -> "00:00"
                }

                Text(
                    text = timerLabel,
                    style = MonoBadgeStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (recordingState?.isPaused == true) InkSecondary else InkPrimary,
                    modifier = Modifier.testTag("floating_timer_duration_text"),
                )

                if (isExpanded && recordingState != null) {
                    Spacer(modifier = Modifier.width(2.dp))

                    Surface(
                        shape = CircleShape,
                        color = CobaltPrimary,
                        modifier = Modifier.size(34.dp),
                    ) {
                        IconButton(
                            onClick = if (recordingState.isPaused) onResumeClick else onPauseClick,
                            modifier = Modifier.testTag("floating_timer_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (recordingState.isPaused) {
                                    Icons.Filled.PlayArrow
                                } else {
                                    Icons.Filled.Pause
                                },
                                contentDescription = if (recordingState.isPaused) {
                                    "Resume recording"
                                } else {
                                    "Pause recording"
                                },
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = CoralRecord,
                        modifier = Modifier.size(34.dp),
                    ) {
                        IconButton(
                            onClick = onStopClick,
                            modifier = Modifier.testTag("floating_timer_stop_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Stop recording",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (!hasOverlayPermission) {
                        Surface(
                            shape = CircleShape,
                            color = CobaltContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onRequestOverlayPermission)
                                .testTag("floating_timer_pin_over_apps"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = "Allow display over other apps",
                                    tint = OnCobaltContainer,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Pin",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = OnCobaltContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
