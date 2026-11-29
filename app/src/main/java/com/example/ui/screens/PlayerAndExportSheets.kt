package com.example.ui.screens

import android.media.MediaPlayer
import android.os.Build
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FormatUtils
import com.example.data.RecordingItem
import com.example.ui.components.VideoTimelineTrimmer
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCanvas
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceSubtle
import kotlinx.coroutines.delay

@Composable
fun VideoPlayerDialog(
    item: RecordingItem,
    onDismiss: () -> Unit,
    onTrim: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var isPrepared by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var durationMs by remember { mutableIntStateOf(item.durationMs.toInt().coerceAtLeast(1)) }
    var positionMs by remember { mutableIntStateOf(0) }
    var videoAspect by remember {
        mutableFloatStateOf(
            if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height.toFloat() else 9f / 16f
        )
    }
    var isScrubbing by remember { mutableStateOf(false) }

    val mediaPlayer = remember(item.uri) { MediaPlayer() }

    DisposableEffect(item.uri) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaying, isPrepared, isScrubbing) {
        while (isPrepared && isPlaying && !isScrubbing) {
            positionMs = runCatching { mediaPlayer.currentPosition }.getOrDefault(positionMs)
            delay(100L)
        }
    }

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
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("player_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close player",
                                tint = InkPrimary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayName.removeSuffix(".mp4"),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${FormatUtils.formatResolutionBadge(item.width, item.height)} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                            style = MonoBadgeStyle,
                            color = InkSecondary,
                        )
                    }
                    IconButton(
                        onClick = onTrim,
                        modifier = Modifier.testTag("player_trim_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCut,
                            contentDescription = "Trim MP4",
                            tint = CobaltPrimary,
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share MP4",
                            tint = InkPrimary,
                        )
                    }
                    FilledTonalButton(
                        onClick = onExport,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CobaltContainer,
                            contentColor = OnCobaltContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Video Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF0E1420)),
                    contentAlignment = Alignment.Center,
                ) {
                    val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
                    val fitModifier = if (videoAspect > containerRatio) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(videoAspect)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .aspectRatio(videoAspect, matchHeightConstraintsFirst = true)
                    }

                    AndroidView(
                        modifier = fitModifier,
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        runCatching {
                                            mediaPlayer.reset()
                                            mediaPlayer.setDataSource(context, item.uri)
                                            mediaPlayer.setDisplay(holder)
                                            mediaPlayer.setOnPreparedListener { mp ->
                                                isPrepared = true
                                                durationMs = mp.duration.coerceAtLeast(1)
                                                if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                                    videoAspect = mp.videoWidth.toFloat() / mp.videoHeight.toFloat()
                                                }
                                                mp.start()
                                                isPlaying = true
                                            }
                                            mediaPlayer.setOnCompletionListener {
                                                isPlaying = false
                                                positionMs = durationMs
                                            }
                                            mediaPlayer.prepareAsync()
                                        }
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int,
                                    ) = Unit

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        runCatching {
                                            if (mediaPlayer.isPlaying) mediaPlayer.pause()
                                            isPlaying = false
                                        }
                                    }
                                })
                            }
                        },
                    )

                    if (!isPrepared) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Stitch Playback Dock
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { value ->
                                isScrubbing = true
                                positionMs = value.toInt()
                            },
                            onValueChangeFinished = {
                                runCatching {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        mediaPlayer.seekTo(positionMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                                    } else {
                                        mediaPlayer.seekTo(positionMs)
                                    }
                                }
                                isScrubbing = false
                            },
                            valueRange = 0f..durationMs.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = CobaltPrimary,
                                activeTrackColor = CobaltPrimary,
                                inactiveTrackColor = StudioSurfaceSubtle,
                            ),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(positionMs.toLong()),
                                style = MonoBadgeStyle,
                                color = InkSecondary,
                            )
                            Text(
                                text = FormatUtils.formatDuration(durationMs.toLong()),
                                style = MonoBadgeStyle,
                                color = InkSecondary,
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = {
                                    val nextMuted = !isMuted
                                    isMuted = nextMuted
                                    val vol = if (nextMuted) 0f else 1f
                                    runCatching { mediaPlayer.setVolume(vol, vol) }
                                },
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = InkPrimary,
                                )
                            }

                            Button(
                                onClick = {
                                    if (!isPrepared) return@Button
                                    if (isPlaying) {
                                        runCatching { mediaPlayer.pause() }
                                        isPlaying = false
                                    } else {
                                        if (positionMs >= durationMs - 150) {
                                            runCatching { mediaPlayer.seekTo(0) }
                                            positionMs = 0
                                        }
                                        runCatching { mediaPlayer.start() }
                                        isPlaying = true
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CobaltPrimary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("player_play_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(28.dp),
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = StudioSurfaceSubtle,
                            ) {
                                TextButton(
                                    onClick = {
                                        val nextSpeed = when (playbackSpeed) {
                                            1f -> 1.5f
                                            1.5f -> 2f
                                            2f -> 0.5f
                                            else -> 1f
                                        }
                                        playbackSpeed = nextSpeed
                                        runCatching {
                                            val params = mediaPlayer.playbackParams
                                            params.speed = nextSpeed
                                            mediaPlayer.playbackParams = params
                                            if (!isPlaying) mediaPlayer.pause()
                                        }
                                    },
                                ) {
                                    Text(
                                        text = "${playbackSpeed}x",
                                        style = MonoBadgeStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = CobaltPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrimVideoDialog(
    item: RecordingItem,
    isSaving: Boolean,
    loadTimelineFrames: suspend (android.net.Uri) -> List<ImageBitmap>,
    onDismiss: () -> Unit,
    onSaveToLibrary: (fileName: String, startMs: Long, endMs: Long) -> Unit,
    onExportToDownloads: (startMs: Long, endMs: Long) -> Unit,
) {
    val context = LocalContext.current
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var totalDurationMs by remember { mutableLongStateOf(item.durationMs.coerceAtLeast(1000L)) }
    var startMs by remember(item.id) { mutableLongStateOf(0L) }
    var endMs by remember(item.id) { mutableLongStateOf(item.durationMs.coerceAtLeast(1000L)) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var fileName by remember(item.id) {
        mutableStateOf("${item.displayName.removeSuffix(".mp4")}_clip")
    }
    var videoAspect by remember {
        mutableFloatStateOf(
            if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height.toFloat() else 9f / 16f
        )
    }

    val frames by produceState<List<ImageBitmap>>(initialValue = emptyList(), key1 = item.uri) {
        value = loadTimelineFrames(item.uri)
    }

    val mediaPlayer = remember(item.uri) { MediaPlayer() }

    DisposableEffect(item.uri) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaying, isPrepared, startMs, endMs) {
        while (isPrepared && isPlaying) {
            val pos = runCatching { mediaPlayer.currentPosition.toLong() }.getOrDefault(playheadMs)
            playheadMs = pos
            if (pos >= endMs) {
                runCatching {
                    mediaPlayer.pause()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        mediaPlayer.seekTo(startMs, MediaPlayer.SEEK_CLOSEST)
                    } else {
                        mediaPlayer.seekTo(startMs.toInt())
                    }
                }
                playheadMs = startMs
                isPlaying = false
            }
            delay(80L)
        }
    }

    val seekToMs: (Long) -> Unit = { targetMs ->
        playheadMs = targetMs
        if (isPrepared) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    mediaPlayer.seekTo(targetMs, MediaPlayer.SEEK_CLOSEST)
                } else {
                    mediaPlayer.seekTo(targetMs.toInt())
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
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
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        IconButton(
                            onClick = { if (!isSaving) onDismiss() },
                            modifier = Modifier.testTag("trim_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close trimmer",
                                tint = InkPrimary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trim Video",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                        )
                        Text(
                            text = "${FormatUtils.formatResolutionBadge(item.width, item.height)} • ${FormatUtils.formatDuration(totalDurationMs)}",
                            style = MonoBadgeStyle,
                            color = InkSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Preview Canvas
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0E1420)),
                    contentAlignment = Alignment.Center,
                ) {
                    val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
                    val fitModifier = if (videoAspect > containerRatio) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(videoAspect)
                    } else {
                        Modifier
                            .fillMaxSize()
                            .aspectRatio(videoAspect, matchHeightConstraintsFirst = true)
                    }

                    AndroidView(
                        modifier = fitModifier,
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        runCatching {
                                            mediaPlayer.reset()
                                            mediaPlayer.setDataSource(context, item.uri)
                                            mediaPlayer.setDisplay(holder)
                                            mediaPlayer.setOnPreparedListener { mp ->
                                                isPrepared = true
                                                val dur = mp.duration.toLong().coerceAtLeast(1000L)
                                                totalDurationMs = dur
                                                if (endMs > dur || endMs == 1000L && dur > 1000L) {
                                                    endMs = dur
                                                }
                                                if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                                    videoAspect = mp.videoWidth.toFloat() / mp.videoHeight.toFloat()
                                                }
                                                mp.seekTo(startMs.toInt())
                                            }
                                            mediaPlayer.prepareAsync()
                                        }
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int,
                                    ) = Unit

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        runCatching {
                                            if (mediaPlayer.isPlaying) mediaPlayer.pause()
                                            isPlaying = false
                                        }
                                    }
                                })
                            }
                        },
                    )

                    if (!isPrepared) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        Surface(
                            onClick = {
                                if (isPlaying) {
                                    runCatching { mediaPlayer.pause() }
                                    isPlaying = false
                                } else {
                                    if (playheadMs < startMs || playheadMs >= endMs - 100L) {
                                        seekToMs(startMs)
                                    }
                                    runCatching { mediaPlayer.start() }
                                    isPlaying = true
                                }
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("trim_preview_play_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause preview" else "Play trimmed preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Trimmer + Filename + Save Dock
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        VideoTimelineTrimmer(
                            totalDurationMs = totalDurationMs,
                            startMs = startMs,
                            endMs = endMs,
                            currentPlayheadMs = playheadMs,
                            frames = frames,
                            onRangeChange = { newStart, newEnd ->
                                startMs = newStart
                                endMs = newEnd
                            },
                            onSeekPreview = { ms ->
                                if (isPlaying) {
                                    runCatching { mediaPlayer.pause() }
                                    isPlaying = false
                                }
                                seekToMs(ms)
                            },
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = fileName,
                            onValueChange = { fileName = it },
                            singleLine = true,
                            label = { Text("Clip Filename") },
                            suffix = { Text(".mp4", style = MonoBadgeStyle) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trim_filename_input"),
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onExportToDownloads(startMs, endMs) },
                                enabled = !isSaving && endMs > startMs,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, StudioBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("trim_export_downloads_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileDownload,
                                    contentDescription = null,
                                    tint = InkPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Downloads", color = InkPrimary)
                            }

                            Button(
                                onClick = { onSaveToLibrary(fileName, startMs, endMs) },
                                enabled = !isSaving && fileName.isNotBlank() && endMs > startMs,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CobaltPrimary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(50.dp)
                                    .testTag("trim_save_library_button"),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Saving...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCut,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Trimmed")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportMp4BottomSheet(
    item: RecordingItem,
    isExporting: Boolean,
    loadTimelineFrames: suspend (android.net.Uri) -> List<ImageBitmap>,
    onDismiss: () -> Unit,
    onQuickExportDownloads: (trimStartMs: Long?, trimEndMs: Long?) -> Unit,
    onPickCustomFolder: (trimStartMs: Long?, trimEndMs: Long?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val totalMs = item.durationMs.coerceAtLeast(1000L)
    val canTrim = item.durationMs >= 2000L
    var startMs by remember(item.id) { mutableLongStateOf(0L) }
    var endMs by remember(item.id) { mutableLongStateOf(totalMs) }

    val frames by produceState<List<ImageBitmap>>(initialValue = emptyList(), key1 = item.uri) {
        value = if (canTrim) loadTimelineFrames(item.uri) else emptyList()
    }

    val isTrimmed = canTrim && (startMs > 150L || endMs < totalMs - 150L)
    val trimStart = if (isTrimmed) startMs else null
    val trimEnd = if (isTrimmed) endMs else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Export HD MP4",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${item.displayName.removeSuffix(".mp4")} • ${item.width}×${item.height} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                style = MonoBadgeStyle,
                color = InkSecondary,
            )

            if (canTrim) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioSurfaceSubtle,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.padding(14.dp)) {
                        VideoTimelineTrimmer(
                            totalDurationMs = totalMs,
                            startMs = startMs,
                            endMs = endMs,
                            currentPlayheadMs = null,
                            frames = frames,
                            onRangeChange = { s, e ->
                                startMs = s
                                endMs = e
                            },
                            onSeekPreview = {},
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { onQuickExportDownloads(trimStart, trimEnd) },
                enabled = !isExporting,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CobaltPrimary,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("export_downloads_button"),
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Exporting HD MP4...")
                } else {
                    Icon(Icons.Filled.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTrimmed) "Export Trimmed Clip to Downloads" else "Export to Downloads/ScreenRecorder",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = { onPickCustomFolder(trimStart, trimEnd) },
                enabled = !isExporting,
                shape = CircleShape,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_custom_folder_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = InkPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Save MP4 to Custom Folder...",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                )
            }
        }
    }
}

@Composable
fun RenameRecordingDialog(
    item: RecordingItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameInput by remember(item.id) {
        mutableStateOf(item.displayName.removeSuffix(".mp4"))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Rename Recording", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                singleLine = true,
                label = { Text("MP4 Filename") },
                suffix = { Text(".mp4", style = MonoBadgeStyle) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput) },
                enabled = nameInput.isNotBlank(),
                shape = CircleShape,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun DeleteConfirmDialog(
    item: RecordingItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Delete Recording?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = "Remove \"${item.displayName}\" permanently from local storage?",
                style = MaterialTheme.typography.bodyLarge,
                color = InkSecondary,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DangerRed,
                    contentColor = Color.White,
                ),
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
