package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FormatUtils
import com.example.data.RecordingItem
import com.example.data.RecordingSortOrder
import com.example.ui.components.GalleryGridTile
import com.example.ui.components.RecordingCard
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoBadgeStyle
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCanvas
import com.example.ui.theme.StudioSurface

@Composable
fun LibraryScreen(
    recordings: List<RecordingItem>,
    isLoading: Boolean,
    searchQuery: String,
    sortOrder: RecordingSortOrder,
    loadThumbnail: suspend (android.net.Uri) -> ImageBitmap?,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (RecordingSortOrder) -> Unit,
    onRefresh: () -> Unit,
    onStartRecordingClick: () -> Unit,
    onPlayRecording: (RecordingItem) -> Unit,
    onTrimRecording: (RecordingItem) -> Unit,
    onExportRecording: (RecordingItem) -> Unit,
    onShareRecording: (RecordingItem) -> Unit,
    onRenameRecording: (RecordingItem) -> Unit,
    onDeleteRecording: (RecordingItem) -> Unit,
    onDeleteMultiple: (List<RecordingItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalSizeBytes = recordings.sumOf { it.sizeBytes }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    // Keep selectedIds valid as recordings list updates
    LaunchedEffect(recordings) {
        val currentIds = recordings.map { it.id }.toSet()
        val pruned = selectedIds.intersect(currentIds)
        if (pruned != selectedIds) {
            selectedIds = pruned
        }
        if (recordings.isEmpty() && isSelectionMode) {
            isSelectionMode = false
            selectedIds = emptySet()
        }
    }

    val exitSelectionMode = {
        isSelectionMode = false
        selectedIds = emptySet()
    }

    val toggleSelect: (Long) -> Unit = { id ->
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    if (isSelectionMode) {
        BackHandler { exitSelectionMode() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gallery",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary,
                    )
                    Text(
                        text = if (recordings.isEmpty()) {
                            "Saved in Movies/ScreenRecorder"
                        } else {
                            "${recordings.size} saved video${if (recordings.size == 1) "" else "s"} • ${FormatUtils.formatFileSize(totalSizeBytes)}"
                        },
                        style = MonoBadgeStyle,
                        color = InkSecondary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        IconButton(
                            onClick = { isGridView = !isGridView },
                            modifier = Modifier.testTag("toggle_gallery_view_button"),
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                                contentDescription = if (isGridView) "Switch to list view" else "Switch to gallery grid",
                                tint = InkPrimary,
                            )
                        }
                    }

                    if (recordings.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelectionMode) CobaltContainer else StudioSurface,
                            border = BorderStroke(1.dp, if (isSelectionMode) CobaltPrimary else StudioBorder),
                        ) {
                            IconButton(
                                onClick = {
                                    if (isSelectionMode) {
                                        exitSelectionMode()
                                    } else {
                                        isSelectionMode = true
                                    }
                                },
                                modifier = Modifier.testTag("gallery_select_mode_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = if (isSelectionMode) "Exit selection mode" else "Select multiple recordings",
                                    tint = if (isSelectionMode) OnCobaltContainer else InkPrimary,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioBorder),
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("refresh_library_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh gallery",
                                tint = InkPrimary,
                            )
                        }
                    }
                }
            }

            // Multi-Select Contextual Action Bar
            AnimatedVisibility(visible = isSelectionMode) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CobaltContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, CobaltPrimary.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = OnCobaltContainer,
                            modifier = Modifier.weight(1f),
                        )

                        val allSelected = recordings.isNotEmpty() && selectedIds.size == recordings.size
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    recordings.map { it.id }.toSet()
                                }
                            },
                            modifier = Modifier.testTag("gallery_select_all_button"),
                        ) {
                            Text(
                                text = if (allSelected) "None" else "Select All",
                                color = CobaltPrimary,
                            )
                        }

                        Button(
                            onClick = { showBatchDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DangerRed,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("gallery_delete_selected_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete")
                        }

                        IconButton(
                            onClick = exitSelectionMode,
                            modifier = Modifier.testTag("gallery_cancel_selection_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cancel selection",
                                tint = OnCobaltContainer,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search MP4 recordings...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkMuted,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = InkSecondary,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = InkSecondary,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = StudioSurface,
                    unfocusedContainerColor = StudioSurface,
                    focusedBorderColor = CobaltPrimary,
                    unfocusedBorderColor = StudioBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Sort Chips & Storage Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecordingSortOrder.entries.forEach { order ->
                    val selected = order == sortOrder
                    FilterChip(
                        selected = selected,
                        onClick = { onSortOrderChange(order) },
                        label = {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltContainer,
                            selectedLabelColor = OnCobaltContainer,
                            containerColor = StudioSurface,
                            labelColor = InkSecondary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = StudioBorder,
                            selectedBorderColor = CobaltPrimary,
                        ),
                        modifier = Modifier.testTag("sort_chip_${order.name.lowercase()}"),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    shape = CircleShape,
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = CobaltPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Movies",
                            style = MonoBadgeStyle,
                            color = InkSecondary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading && recordings.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = CobaltPrimary)
                    }
                }
                recordings.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyLibraryState(
                            hasSearchQuery = searchQuery.isNotBlank(),
                            onClearSearch = { onSearchQueryChange("") },
                            onStartRecordingClick = onStartRecordingClick,
                        )
                    }
                }
                isGridView -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 165.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(recordings, key = { it.id }) { item ->
                            GalleryGridTile(
                                item = item,
                                loadThumbnail = loadThumbnail,
                                onPlay = { onPlayRecording(item) },
                                onTrim = { onTrimRecording(item) },
                                onExport = { onExportRecording(item) },
                                onShare = { onShareRecording(item) },
                                onRename = { onRenameRecording(item) },
                                onDelete = { onDeleteRecording(item) },
                                isSelectionMode = isSelectionMode,
                                isSelected = item.id in selectedIds,
                                onToggleSelect = { toggleSelect(item.id) },
                                onLongClick = {
                                    if (!isSelectionMode) {
                                        isSelectionMode = true
                                        selectedIds = setOf(item.id)
                                    } else {
                                        toggleSelect(item.id)
                                    }
                                },
                            )
                        }
                    }
                }
                else -> {
                    BoxWithConstraints(modifier = Modifier.weight(1f)) {
                        val useTwoColumns = maxWidth >= 620.dp
                        if (useTwoColumns) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(recordings, key = { it.id }) { item ->
                                    RecordingCard(
                                        item = item,
                                        loadThumbnail = loadThumbnail,
                                        onPlay = { onPlayRecording(item) },
                                        onTrim = { onTrimRecording(item) },
                                        onExport = { onExportRecording(item) },
                                        onShare = { onShareRecording(item) },
                                        onRename = { onRenameRecording(item) },
                                        onDelete = { onDeleteRecording(item) },
                                        isSelectionMode = isSelectionMode,
                                        isSelected = item.id in selectedIds,
                                        onToggleSelect = { toggleSelect(item.id) },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedIds = setOf(item.id)
                                            } else {
                                                toggleSelect(item.id)
                                            }
                                        },
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(recordings, key = { it.id }) { item ->
                                    RecordingCard(
                                        item = item,
                                        loadThumbnail = loadThumbnail,
                                        onPlay = { onPlayRecording(item) },
                                        onTrim = { onTrimRecording(item) },
                                        onExport = { onExportRecording(item) },
                                        onShare = { onShareRecording(item) },
                                        onRename = { onRenameRecording(item) },
                                        onDelete = { onDeleteRecording(item) },
                                        isSelectionMode = isSelectionMode,
                                        isSelected = item.id in selectedIds,
                                        onToggleSelect = { toggleSelect(item.id) },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                isSelectionMode = true
                                                selectedIds = setOf(item.id)
                                            } else {
                                                toggleSelect(item.id)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBatchDeleteConfirm) {
        val selectedItems = recordings.filter { it.id in selectedIds }
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            containerColor = StudioSurface,
            title = {
                Text(
                    text = "Delete ${selectedItems.size} Recording${if (selectedItems.size == 1) "" else "s"}?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Remove ${selectedItems.size} selected MP4 file(s) permanently from local storage?",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBatchDeleteConfirm = false
                        onDeleteMultiple(selectedItems)
                        exitSelectionMode()
                    },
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
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EmptyLibraryState(
    hasSearchQuery: Boolean,
    onClearSearch: () -> Unit,
    onStartRecordingClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        shape = RoundedCornerShape(28.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_recordings),
                contentDescription = "Empty screen recordings illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = if (hasSearchQuery) "No matching captures" else "Your gallery is empty",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasSearchQuery) {
                    "Try a different filename or clear your search filter."
                } else {
                    "Record your screen in Full HD MP4 and browse, play, trim, or manage your saved clips here."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = if (hasSearchQuery) onClearSearch else onStartRecordingClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasSearchQuery) CobaltPrimary else CoralRecord,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_library_cta"),
            ) {
                if (!hasSearchQuery) {
                    Icon(
                        imageVector = Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (hasSearchQuery) "Clear Search" else "Go to Studio",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
