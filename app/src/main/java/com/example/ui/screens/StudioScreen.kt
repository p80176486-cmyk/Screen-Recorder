package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AudioSourceOption
import com.example.data.BitrateOption
import com.example.data.CountdownOption
import com.example.data.FrameRateOption
import com.example.data.RecorderServiceState
import com.example.data.RecorderSettings
import com.example.data.RecordingItem
import com.example.data.ResolutionPreset
import com.example.data.StorageStats
import com.example.ui.components.AudioSourcePillGrid
import com.example.ui.components.HeroCaptureConsole
import com.example.ui.components.RecordingCard
import com.example.ui.components.StorageChip
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintSoftContainer
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCanvas
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceSubtle

@Composable
fun StudioScreen(
    settings: RecorderSettings,
    serviceState: RecorderServiceState,
    countdownSecondsLeft: Int?,
    storageStats: StorageStats,
    recentRecordings: List<RecordingItem>,
    isProBoostUnlocked: Boolean,
    isRewardedReady: Boolean,
    isRewardedLoading: Boolean,
    hasOverlayPermission: Boolean,
    loadThumbnail: suspend (android.net.Uri) -> ImageBitmap?,
    onStartRecording: () -> Unit,
    onCancelCountdown: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onWatchRewardedAd: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onSelectAudioSource: (AudioSourceOption) -> Unit,
    onCycleResolution: () -> Unit,
    onCycleFrameRate: () -> Unit,
    onCycleBitrate: () -> Unit,
    onCycleCountdown: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLibrary: () -> Unit,
    onPlayRecording: (RecordingItem) -> Unit,
    onTrimRecording: (RecordingItem) -> Unit,
    onExportRecording: (RecordingItem) -> Unit,
    onShareRecording: (RecordingItem) -> Unit,
    onRenameRecording: (RecordingItem) -> Unit,
    onDeleteRecording: (RecordingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isIdle = serviceState == RecorderServiceState.Idle && countdownSecondsLeft == null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Editorial Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_launcher_art),
                            contentDescription = "Screen Recorder logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column {
                            Text(
                                text = "Screen Recorder",
                                style = MaterialTheme.typography.headlineMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "HD Screen Studio",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StorageChip(availableBytes = storageStats.availableBytes)
                        Surface(
                            shape = CircleShape,
                            color = StudioSurface,
                            border = BorderStroke(1.dp, StudioBorder),
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("studio_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Open recording settings",
                                    tint = InkPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Hero Capture Console
            item {
                HeroCaptureConsole(
                    serviceState = serviceState,
                    countdownSecondsLeft = countdownSecondsLeft,
                    settings = settings,
                    onStartClick = onStartRecording,
                    onCancelCountdown = onCancelCountdown,
                    onPauseClick = onPauseRecording,
                    onResumeClick = onResumeRecording,
                    onStopClick = onStopRecording,
                )
            }

            if (settings.floatingTimerEnabled && !hasOverlayPermission && isIdle) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onRequestOverlayPermission)
                            .testTag("studio_overlay_permission_banner"),
                        shape = RoundedCornerShape(18.dp),
                        color = CobaltContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.28f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = CobaltPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pin floating timer over other apps",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = OnCobaltContainer,
                                )
                                Text(
                                    text = "Tap to allow Display over apps so your duration pill stays visible anywhere",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnCobaltContainer.copy(alpha = 0.8f),
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = "Open overlay permission settings",
                                tint = CobaltPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Audio Source Selector
            item {
                AudioSourcePillGrid(
                    selected = settings.audioSource,
                    supportsInternalAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
                    enabled = isIdle,
                    onSelect = onSelectAudioSource,
                )
            }

            // Quick Capture Specs Strip (tap any card to cycle preset)
            item {
                QuickSpecsCard(
                    resolution = settings.resolution,
                    frameRate = settings.frameRate,
                    bitrate = settings.bitrate,
                    countdown = settings.countdown,
                    enabled = isIdle,
                    onCycleResolution = onCycleResolution,
                    onCycleFrameRate = onCycleFrameRate,
                    onCycleBitrate = onCycleBitrate,
                    onCycleCountdown = onCycleCountdown,
                )
            }

            // Rewarded Ad Opt-in Card
            item {
                StudioBoostCard(
                    isUnlocked = isProBoostUnlocked,
                    isAdReady = isRewardedReady,
                    isAdLoading = isRewardedLoading,
                    onWatchAd = onWatchRewardedAd,
                )
            }

            // Recent Captures Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Recent Captures",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                    if (recentRecordings.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenLibrary,
                            modifier = Modifier.testTag("view_all_recordings_button"),
                        ) {
                            Text(
                                text = "Gallery",
                                style = MaterialTheme.typography.labelLarge,
                                color = CobaltPrimary,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = CobaltPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (recentRecordings.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "No recordings yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap Start Screen Recording above. Your HD MP4 captures are automatically saved in Movies/ScreenRecorder.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            } else {
                items(recentRecordings.take(3), key = { it.id }) { item ->
                    RecordingCard(
                        item = item,
                        loadThumbnail = loadThumbnail,
                        onPlay = { onPlayRecording(item) },
                        onTrim = { onTrimRecording(item) },
                        onExport = { onExportRecording(item) },
                        onShare = { onShareRecording(item) },
                        onRename = { onRenameRecording(item) },
                        onDelete = { onDeleteRecording(item) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun QuickSpecsCard(
    resolution: ResolutionPreset,
    frameRate: FrameRateOption,
    bitrate: BitrateOption,
    countdown: CountdownOption,
    enabled: Boolean,
    onCycleResolution: () -> Unit,
    onCycleFrameRate: () -> Unit,
    onCycleBitrate: () -> Unit,
    onCycleCountdown: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    text = "MP4 Output Quality",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
                Text(
                    text = "Tap to switch",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickSpecTile(
                    icon = Icons.Filled.HighQuality,
                    title = "Resolution",
                    value = resolution.shortLabel,
                    enabled = enabled,
                    onClick = onCycleResolution,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_resolution_tile"),
                )
                QuickSpecTile(
                    icon = Icons.Filled.Speed,
                    title = "Frame Rate",
                    value = frameRate.shortLabel,
                    enabled = enabled,
                    onClick = onCycleFrameRate,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_fps_tile"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickSpecTile(
                    icon = Icons.Filled.Tune,
                    title = "Bitrate",
                    value = bitrate.shortLabel,
                    enabled = enabled,
                    onClick = onCycleBitrate,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_bitrate_tile"),
                )
                QuickSpecTile(
                    icon = Icons.Filled.Timer,
                    title = "Countdown",
                    value = countdown.label,
                    enabled = enabled,
                    onClick = onCycleCountdown,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_countdown_tile"),
                )
            }
        }
    }
}

@Composable
private fun QuickSpecTile(
    icon: ImageVector,
    title: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = StudioSurfaceSubtle,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CobaltContainer,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = CobaltPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary,
                )
                Text(
                    text = value,
                    style = MonoBadgeStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    ),
                    color = InkPrimary,
                )
            }
        }
    }
}

@Composable
private fun StudioBoostCard(
    isUnlocked: Boolean,
    isAdReady: Boolean,
    isAdLoading: Boolean,
    onWatchAd: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (isUnlocked) MintSoftContainer.copy(alpha = 0.65f) else StudioSurface,
        border = BorderStroke(1.dp, if (isUnlocked) MintSuccess.copy(alpha = 0.4f) else StudioBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isUnlocked) MintSuccess else CobaltContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isUnlocked) Icons.Filled.CheckCircle else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (isUnlocked) androidx.compose.ui.graphics.Color.White else CobaltPrimary,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isUnlocked) "Studio HD Boost Active" else "Unlock 20 Mbps Studio HD",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isUnlocked) OnMintContainer else InkPrimary,
                )
                Text(
                    text = if (isUnlocked) {
                        "Ultra HD bitrate & ad-free exports enabled"
                    } else {
                        "Watch a short ad for 20 Mbps bitrate & ad-free exports"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUnlocked) OnMintContainer.copy(alpha = 0.85f) else InkSecondary,
                )
            }

            if (!isUnlocked) {
                Button(
                    onClick = onWatchAd,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CobaltPrimary,
                        contentColor = androidx.compose.ui.graphics.Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("watch_rewarded_ad_button"),
                ) {
                    if (isAdLoading && !isAdReady) {
                        CircularProgressIndicator(
                            color = androidx.compose.ui.graphics.Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Loading",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAdReady) "Unlock" else "Watch Ad",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
