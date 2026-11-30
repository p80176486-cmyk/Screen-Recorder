package com.example.ui.screens

import android.os.Build
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AudioSourceOption
import com.example.data.BitrateOption
import com.example.data.CountdownOption
import com.example.data.FormatUtils
import com.example.data.FrameRateOption
import com.example.data.OrientationOption
import com.example.data.RecorderSettings
import com.example.data.ResolutionPreset
import com.example.data.StorageStats
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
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
fun SettingsScreen(
    settings: RecorderSettings,
    storageStats: StorageStats,
    isRecordingActive: Boolean,
    hasOverlayPermission: Boolean,
    onSelectResolution: (ResolutionPreset) -> Unit,
    onSelectFrameRate: (FrameRateOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onSelectAudioSource: (AudioSourceOption) -> Unit,
    onSelectCountdown: (CountdownOption) -> Unit,
    onSelectOrientation: (OrientationOption) -> Unit,
    onToggleMinimizeOnStart: (Boolean) -> Unit,
    onToggleFloatingTimer: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPrivacyPolicy by remember { mutableStateOf(false) }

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
            item {
                Column {
                    Text(
                        text = "Studio Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary,
                    )
                    Text(
                        text = if (isRecordingActive) {
                            "Stop active capture to change encoder settings"
                        } else {
                            "Configure HD MP4 output & capture behavior"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
            }

            // Video Encoder Settings
            item {
                SettingsGroupCard(title = "Video Output (H.264 MP4)") {
                    SettingPillSection(
                        icon = Icons.Filled.HighQuality,
                        title = "Resolution",
                        subtitle = "Higher resolution captures sharper UI details",
                        options = ResolutionPreset.entries,
                        selected = settings.resolution,
                        labelOf = { it.shortLabel },
                        enabled = !isRecordingActive,
                        onSelect = onSelectResolution,
                    )
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    SettingPillSection(
                        icon = Icons.Filled.Speed,
                        title = "Frame Rate",
                        subtitle = "60 fps recommended for fluid scrolling & gaming",
                        options = FrameRateOption.entries,
                        selected = settings.frameRate,
                        labelOf = { it.shortLabel },
                        enabled = !isRecordingActive,
                        onSelect = onSelectFrameRate,
                    )
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    SettingPillSection(
                        icon = Icons.Filled.Tune,
                        title = "Video Bitrate",
                        subtitle = "Controls clarity vs. exported MP4 file size",
                        options = BitrateOption.entries,
                        selected = settings.bitrate,
                        labelOf = { it.shortLabel },
                        enabled = !isRecordingActive,
                        onSelect = onSelectBitrate,
                    )
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    SettingPillSection(
                        icon = Icons.Filled.ScreenRotation,
                        title = "Orientation",
                        subtitle = "Match screen orientation or lock output ratio",
                        options = OrientationOption.entries,
                        selected = settings.orientation,
                        labelOf = { it.label },
                        enabled = !isRecordingActive,
                        onSelect = onSelectOrientation,
                    )
                }
            }

            // Audio & Timing
            item {
                SettingsGroupCard(title = "Audio & Capture Timing") {
                    val audioOptions = AudioSourceOption.entries.filter {
                        !it.requiresApi29 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    }
                    SettingPillSection(
                        icon = Icons.Filled.GraphicEq,
                        title = "Audio Source",
                        subtitle = "AAC stereo/mono audio embedded directly in MP4",
                        options = audioOptions,
                        selected = settings.audioSource,
                        labelOf = { it.shortLabel },
                        enabled = !isRecordingActive,
                        onSelect = onSelectAudioSource,
                    )
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    SettingPillSection(
                        icon = Icons.Filled.Timer,
                        title = "Countdown Delay",
                        subtitle = "Gives you time to switch apps before capture starts",
                        options = CountdownOption.entries,
                        selected = settings.countdown,
                        labelOf = { it.label },
                        enabled = !isRecordingActive,
                        onSelect = onSelectCountdown,
                    )
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Minimize app on start",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "Return to home screen right as recording begins",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        }
                        Switch(
                            checked = settings.minimizeOnStart,
                            onCheckedChange = onToggleMinimizeOnStart,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CobaltPrimary,
                            ),
                            modifier = Modifier.testTag("minimize_on_start_switch"),
                        )
                    }
                    HorizontalDivider(color = StudioBorder, modifier = Modifier.padding(vertical = 14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Floating timer overlay",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = if (hasOverlayPermission) {
                                    "Draggable duration pill floats over all apps while recording"
                                } else {
                                    "Track clip duration in-app or grant Display over apps to float everywhere"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        }
                        Switch(
                            checked = settings.floatingTimerEnabled,
                            onCheckedChange = onToggleFloatingTimer,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CobaltPrimary,
                            ),
                            modifier = Modifier.testTag("floating_timer_switch"),
                        )
                    }
                    if (settings.floatingTimerEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (hasOverlayPermission) {
                            Surface(
                                shape = CircleShape,
                                color = MintSoftContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MintSuccess,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Display over apps enabled",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OnMintContainer,
                                    )
                                }
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onRequestOverlayPermission,
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = CobaltContainer,
                                    contentColor = OnCobaltContainer,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_overlay_permission_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Allow Display Over Other Apps",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }

            // Local Storage Overview
            item {
                SettingsGroupCard(title = "Local Storage & Export") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CobaltContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = CobaltPrimary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Movies/ScreenRecorder",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "${FormatUtils.formatFileSize(storageStats.availableBytes)} available on device",
                                style = MonoBadgeStyle,
                                color = MintSuccess,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { storageStats.usedFraction },
                        color = CobaltPrimary,
                        trackColor = StudioSurfaceSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "All recordings are encoded in standard H.264/AAC .mp4 format and can also be trimmed or exported to Downloads or any custom folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
            }

            // Legal & Privacy
            item {
                SettingsGroupCard(title = "Legal & Privacy") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showPrivacyPolicy = true }
                            .padding(vertical = 4.dp)
                            .testTag("open_privacy_policy_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CobaltContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PrivacyTip,
                                    contentDescription = null,
                                    tint = CobaltPrimary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Privacy Policy",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = "Local storage, permissions & Google AdMob disclosure",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Privacy Policy",
                            tint = InkSecondary,
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
    }
}

@Composable
private fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = StudioCanvas,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_privacy_policy_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close privacy policy",
                                tint = InkPrimary,
                            )
                        }
                    }
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            loadUrl("file:///android_asset/privacy_policy.html")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = CobaltPrimary,
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun <T> SettingPillSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = InkSecondary,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = enabled) { onSelect(option) }
                        .testTag("setting_${title.lowercase().replace(" ", "_")}_${labelOf(option).lowercase()}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) CobaltContainer else StudioSurfaceSubtle,
                    border = BorderStroke(1.dp, if (isSelected) CobaltPrimary else Color.Transparent),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = OnCobaltContainer,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                        }
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) OnCobaltContainer else InkSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
