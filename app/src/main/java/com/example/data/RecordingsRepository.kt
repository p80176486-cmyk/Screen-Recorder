package com.example.data

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer

class RecordingsRepository(private val context: Context) {

    companion object {
        const val FOLDER_NAME = "ScreenRecorder"
        private const val LEGACY_FOLDER_RECSTUDIO = "RecStudio"
        private const val LEGACY_FOLDER_FRAMEFLOW = "FrameFlow"
    }

    private val thumbnailCache = object : LruCache<String, ImageBitmap>(40) {}

    suspend fun loadRecordings(): List<RecordingItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<RecordingItem>()
        val seenNames = mutableSetOf<String>()

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "(${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?) AND ${MediaStore.Video.Media.MIME_TYPE} = ?"
            selectionArgs = arrayOf("%$FOLDER_NAME%", "%$LEGACY_FOLDER_RECSTUDIO%", "%$LEGACY_FOLDER_FRAMEFLOW%", "video/mp4")
        } else {
            @Suppress("DEPRECATION")
            selection = "(${MediaStore.Video.Media.DATA} LIKE ? OR ${MediaStore.Video.Media.DATA} LIKE ? OR ${MediaStore.Video.Media.DATA} LIKE ?) AND ${MediaStore.Video.Media.MIME_TYPE} = ?"
            selectionArgs = arrayOf("%/$FOLDER_NAME/%", "%/$LEGACY_FOLDER_RECSTUDIO/%", "%/$LEGACY_FOLDER_FRAMEFLOW/%", "video/mp4")
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "Recording.mp4"
                    var duration = cursor.getLong(durCol)
                    val size = cursor.getLong(sizeCol)
                    var width = cursor.getInt(widthCol)
                    var height = cursor.getInt(heightCol)
                    val dateAdded = cursor.getLong(dateCol)
                    val path = if (pathCol >= 0) cursor.getString(pathCol) ?: "Movies/$FOLDER_NAME" else "Movies/$FOLDER_NAME"
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

                    if (size > 0L) {
                        if (duration <= 0L || width <= 0 || height <= 0) {
                            val meta = extractMetadata(uri)
                            if (duration <= 0L) duration = meta.first
                            if (width <= 0) width = meta.second
                            if (height <= 0) height = meta.third
                        }
                        seenNames.add(name)
                        items.add(
                            RecordingItem(
                                id = id,
                                uri = uri,
                                displayName = name,
                                durationMs = duration,
                                sizeBytes = size,
                                width = width,
                                height = height,
                                dateAddedSeconds = dateAdded,
                                relativePath = path.trimEnd('/'),
                                isMediaStoreOwned = true,
                            )
                        )
                    }
                }
            }
        }

        // Fallback directory check for legacy devices or unindexed local captures
        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER_NAME)
        if (fallbackDir.exists()) {
            fallbackDir.listFiles { file ->
                file.isFile && file.extension.equals("mp4", ignoreCase = true) && file.length() > 0L
            }?.sortedByDescending { it.lastModified() }?.forEach { file ->
                if (!seenNames.contains(file.name)) {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                    val meta = extractMetadata(uri)
                    items.add(
                        RecordingItem(
                            id = file.absolutePath.hashCode().toLong(),
                            uri = uri,
                            displayName = file.name,
                            durationMs = meta.first,
                            sizeBytes = file.length(),
                            width = meta.second,
                            height = meta.third,
                            dateAddedSeconds = file.lastModified() / 1000L,
                            relativePath = "App Movies/$FOLDER_NAME",
                            isMediaStoreOwned = false,
                        )
                    )
                }
            }
        }

        items.sortedByDescending { it.dateAddedSeconds }
    }

    private fun extractMetadata(uri: Uri): Triple<Long, Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            Triple(dur, w, h)
        } catch (_: Exception) {
            Triple(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadThumbnail(uri: Uri): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = uri.toString()
        thumbnailCache.get(key)?.let { return@withContext it }

        var bitmap: Bitmap? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bitmap = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(480, 480), null)
            }.getOrNull()
        }

        if (bitmap == null) {
            val retriever = MediaMetadataRetriever()
            bitmap = try {
                retriever.setDataSource(context, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        500_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        480,
                        480,
                    ) ?: retriever.getScaledFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        480,
                        480,
                    )
                } else {
                    retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        bitmap?.asImageBitmap()?.also { img ->
            thumbnailCache.put(key, img)
        }
    }

    suspend fun saveTempMp4ToStorage(
        tempFile: File,
        fileName: String,
        width: Int,
        height: Int,
        durationMs: Long,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            if (!tempFile.exists() || tempFile.length() == 0L) {
                error("Recorded file is empty.")
            }
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$FOLDER_NAME")
                    put(MediaStore.Video.Media.WIDTH, width)
                    put(MediaStore.Video.Media.HEIGHT, height)
                    put(MediaStore.Video.Media.DURATION, durationMs)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Unable to create MediaStore video entry.")
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(tempFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Failed to open output stream for MP4.")
                    val publishValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, publishValues, null, null)
                    tempFile.delete()
                    itemUri
                } catch (t: Throwable) {
                    resolver.delete(itemUri, null, null)
                    throw t
                }
            } else {
                @Suppress("DEPRECATION")
                val publicMovies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val targetDir = File(publicMovies, FOLDER_NAME)
                val destFile = if (targetDir.exists() || targetDir.mkdirs()) {
                    File(targetDir, fileName)
                } else {
                    val appDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER_NAME)
                    appDir.mkdirs()
                    File(appDir, fileName)
                }
                FileInputStream(tempFile).use { input ->
                    FileOutputStream(destFile).use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                tempFile.delete()
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf("video/mp4"),
                    null,
                )
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
            }
        }
    }

    suspend fun exportMp4ToUri(
        sourceUri: Uri,
        destUri: Uri,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            if (trimStartMs != null && trimEndMs != null && trimEndMs > trimStartMs) {
                val tempTrimmed = File(context.cacheDir, "export_trim_${System.currentTimeMillis()}.mp4")
                try {
                    trimMp4(sourceUri, tempTrimmed, trimStartMs, trimEndMs)
                    val bytesCopied = resolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(tempTrimmed).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Cannot open export destination.")
                    bytesCopied
                } finally {
                    tempTrimmed.delete()
                }
            } else {
                resolver.openInputStream(sourceUri)?.use { input ->
                    resolver.openOutputStream(destUri)?.use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    } ?: error("Cannot open export destination.")
                } ?: error("Cannot read source recording.")
            }
        }
    }

    suspend fun exportCopyToDownloads(
        sourceUri: Uri,
        fileName: String,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = if (fileName.endsWith(".mp4", ignoreCase = true)) fileName else "$fileName.mp4"
            val resolver = context.contentResolver
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER_NAME")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create export file in Downloads.")
                try {
                    exportMp4ToUri(sourceUri, destUri, trimStartMs, trimEndMs).getOrThrow()
                    resolver.update(
                        destUri,
                        ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                        null,
                        null,
                    )
                    destUri
                } catch (t: Throwable) {
                    resolver.delete(destUri, null, null)
                    throw t
                }
            } else {
                val appDownloads = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FOLDER_NAME)
                appDownloads.mkdirs()
                val destFile = File(appDownloads, safeName)
                val destUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
                exportMp4ToUri(sourceUri, destUri, trimStartMs, trimEndMs).getOrThrow()
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf("video/mp4"),
                    null,
                )
                destUri
            }
        }
    }

    suspend fun extractTimelineFrames(
        uri: Uri,
        frameCount: Int = 8,
    ): List<ImageBitmap> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<ImageBitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(500L) ?: 1000L
            val count = frameCount.coerceIn(2, 12)
            for (i in 0 until count) {
                val timeUs = ((durationMs * i) / (count - 1).coerceAtLeast(1)) * 1000L
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        160,
                        160,
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                bmp?.asImageBitmap()?.let { frames.add(it) }
            }
        } catch (_: Exception) {
            // Return whatever frames were decoded cleanly
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun saveTrimmedCopyToLibrary(
        item: RecordingItem,
        newFileName: String,
        startMs: Long,
        endMs: Long,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = newFileName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            require(clean.isNotEmpty()) { "Filename cannot be empty" }
            val safeName = if (clean.endsWith(".mp4", ignoreCase = true)) clean else "$clean.mp4"
            val tempTrimmed = File(context.cacheDir, "lib_trim_${System.currentTimeMillis()}.mp4")
            try {
                trimMp4(item.uri, tempTrimmed, startMs, endMs)
                saveTempMp4ToStorage(
                    tempFile = tempTrimmed,
                    fileName = safeName,
                    width = item.width,
                    height = item.height,
                    durationMs = (endMs - startMs).coerceAtLeast(1L),
                ).getOrThrow()
            } finally {
                if (tempTrimmed.exists()) tempTrimmed.delete()
            }
        }
    }

    private fun trimMp4(
        sourceUri: Uri,
        outFile: File,
        startMs: Long,
        endMs: Long,
    ) {
        val extractor = MediaExtractor()
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackCount = extractor.trackCount
            val indexMap = HashMap<Int, Int>(trackCount)
            var maxBufferSize = 512 * 1024

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    indexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (size > maxBufferSize) maxBufferSize = size
                    }
                }
            }

            if (indexMap.isEmpty()) error("No valid video/audio tracks found to export.")

            val startUs = startMs * 1000L
            val endUs = endMs * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            var basePtsUs = -1L

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) {
                    break
                }
                if (sampleTimeUs >= startUs) {
                    if (basePtsUs < 0L) basePtsUs = sampleTimeUs
                    bufferInfo.presentationTimeUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
                    val sampleFlags = extractor.sampleFlags
                    var codecFlags = 0
                    if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        codecFlags = codecFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                    }
                    bufferInfo.flags = codecFlags
                    val trackIndex = extractor.sampleTrackIndex
                    indexMap[trackIndex]?.let { dstTrack ->
                        muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                    }
                }
                extractor.advance()
            }
            muxer.stop()
        } finally {
            runCatching { muxer.release() }
            runCatching { extractor.release() }
        }
    }

    suspend fun renameRecording(item: RecordingItem, newTitle: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = newTitle.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            require(cleanName.isNotEmpty()) { "Filename cannot be empty" }
            val finalName = if (cleanName.endsWith(".mp4", ignoreCase = true)) cleanName else "$cleanName.mp4"

            if (item.isMediaStoreOwned) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, finalName)
                }
                val updated = context.contentResolver.update(item.uri, values, null, null)
                if (updated <= 0) error("Rename was not permitted by system storage.")
            } else {
                val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER_NAME)
                val oldFile = File(fallbackDir, item.displayName)
                val newFile = File(fallbackDir, finalName)
                if (!oldFile.renameTo(newFile)) error("Failed to rename local file.")
            }
            Unit
        }
    }

    suspend fun deleteRecording(item: RecordingItem): DeleteOutcome = withContext(Dispatchers.IO) {
        if (!item.isMediaStoreOwned) {
            val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER_NAME)
            val file = File(fallbackDir, item.displayName)
            return@withContext if (file.delete()) DeleteOutcome.Deleted else DeleteOutcome.Failed("Could not delete file.")
        }

        try {
            val rows = context.contentResolver.delete(item.uri, null, null)
            if (rows > 0) {
                DeleteOutcome.Deleted
            } else {
                DeleteOutcome.Failed("Recording could not be deleted.")
            }
        } catch (securityException: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(item.uri))
                DeleteOutcome.NeedsUserConfirmation(pi.intentSender)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                securityException is RecoverableSecurityException
            ) {
                DeleteOutcome.NeedsUserConfirmation(securityException.userAction.actionIntent.intentSender)
            } else {
                DeleteOutcome.Failed(securityException.message ?: "Permission denied")
            }
        } catch (e: Exception) {
            DeleteOutcome.Failed(e.message ?: "Failed to delete recording")
        }
    }

    suspend fun deleteRecordings(items: List<RecordingItem>): DeleteOutcome = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext DeleteOutcome.Deleted
        if (items.size == 1) return@withContext deleteRecording(items.first())

        val mediaStoreUris = mutableListOf<Uri>()
        var deletedLocal = 0
        for (item in items) {
            if (!item.isMediaStoreOwned) {
                val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), FOLDER_NAME)
                val file = File(fallbackDir, item.displayName)
                if (file.delete()) deletedLocal++
            } else {
                try {
                    val rows = context.contentResolver.delete(item.uri, null, null)
                    if (rows > 0) deletedLocal++ else mediaStoreUris.add(item.uri)
                } catch (_: SecurityException) {
                    mediaStoreUris.add(item.uri)
                }
            }
        }

        if (mediaStoreUris.isEmpty()) {
            return@withContext if (deletedLocal > 0) DeleteOutcome.Deleted else DeleteOutcome.Failed("Could not delete selected files.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pi = MediaStore.createDeleteRequest(context.contentResolver, mediaStoreUris)
            DeleteOutcome.NeedsUserConfirmation(pi.intentSender)
        } else {
            deleteRecording(items.first { it.uri == mediaStoreUris.first() })
        }
    }

    fun getStorageStats(): StorageStats {
        return try {
            val path = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            val stat = StatFs(path.absolutePath)
            StorageStats(
                availableBytes = stat.availableBytes,
                totalBytes = stat.totalBytes,
            )
        } catch (_: Exception) {
            StorageStats(0L, 0L)
        }
    }
}
