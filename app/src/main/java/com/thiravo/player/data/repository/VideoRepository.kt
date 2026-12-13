package com.thiravo.player.data.repository

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.thiravo.player.data.model.FolderItem
import com.thiravo.player.data.model.VideoItem
import com.thiravo.player.data.model.VideoTechnicalInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class VideoRepository(
    private val context: Context,
    private val progressStore: PlaybackProgressStore
) {

    suspend fun loadAllVideos(): List<VideoItem> = withContext(Dispatchers.IO) {
        val videos = mutableListOf<VideoItem>()
        val savedPositions = progressStore.getAllPositions()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Video.Media.SIZE} > ?"
        val selectionArgs = arrayOf("0")
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val fileName = cursor.getString(nameCol) ?: "Unknown Video"
                val title = fileName.substringBeforeLast('.')
                val duration = cursor.getLong(durationCol)
                val size = cursor.getLong(sizeCol)
                val width = cursor.getInt(widthCol)
                val height = cursor.getInt(heightCol)
                val dateAdded = cursor.getLong(dateCol)
                val mimeType = cursor.getString(mimeCol) ?: "video/*"
                val bucketId = if (bucketIdCol >= 0) cursor.getString(bucketIdCol) ?: "root" else "root"
                val folderName = if (bucketNameCol >= 0) {
                    cursor.getString(bucketNameCol) ?: "Internal Storage"
                } else {
                    "Internal Storage"
                }
                val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val savedPos = savedPositions[contentUri.toString()] ?: 0L

                videos.add(
                    VideoItem(
                        id = id,
                        uri = contentUri,
                        title = title,
                        fileName = fileName,
                        folderId = bucketId,
                        folderName = folderName,
                        relativePath = relPath,
                        durationMs = duration,
                        sizeBytes = size,
                        width = width,
                        height = height,
                        dateAddedSeconds = dateAdded,
                        mimeType = mimeType,
                        lastPositionMs = savedPos
                    )
                )
            }
        }

        videos
    }

    fun groupIntoFolders(
        videos: List<VideoItem>,
        mergeDuplicates: Boolean = true
    ): List<FolderItem> {
        val grouped = if (mergeDuplicates) {
            videos.groupBy { it.folderName.trim().lowercase(Locale.US) }
        } else {
            videos.groupBy { it.folderId }
        }

        return grouped
            .map { (key, items) ->
                val first = items.first()
                val folderKey = if (mergeDuplicates) "merged:$key" else key
                FolderItem(
                    id = folderKey,
                    name = first.folderName,
                    relativePath = first.relativePath,
                    videoCount = items.size,
                    totalSizeBytes = items.sumOf { it.sizeBytes },
                    latestThumbnailUri = items.maxByOrNull { it.dateAddedSeconds }?.uri ?: first.uri
                )
            }
            .sortedBy { it.name.lowercase(Locale.US) }
    }

    suspend fun resolveSingleVideo(uri: Uri): VideoItem = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment ?: "External Video"
        var sizeBytes = 0L

        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
            )?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
            )?.toIntOrNull() ?: 0
        } catch (_: Exception) {
            // Handled by FFmpeg/Media3 during playback if metadata header is non-standard
        } finally {
            runCatching { retriever.release() }
        }

        VideoItem(
            id = uri.hashCode().toLong(),
            uri = uri,
            title = displayName.substringBeforeLast('.'),
            fileName = displayName,
            folderId = "external",
            folderName = "External",
            relativePath = "",
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            dateAddedSeconds = System.currentTimeMillis() / 1000L,
            mimeType = context.contentResolver.getType(uri) ?: "video/*",
            lastPositionMs = progressStore.getPosition(uri.toString())
        )
    }

    suspend fun inspectVideoDetails(video: VideoItem): VideoTechnicalInfo = withContext(Dispatchers.IO) {
        var videoCodec = "Unknown"
        var audioCodec = "None"
        var audioLayout = "—"
        var frameRateText = "—"
        var bitrateText = "—"
        var width = video.width
        var height = video.height

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, video.uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && videoCodec == "Unknown") {
                    videoCodec = prettyMimeCodec(mime)
                    if (format.containsKey(MediaFormat.KEY_WIDTH)) {
                        width = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        height = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        val fps = runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                            .getOrElse { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                        if (fps > 0f) {
                            frameRateText = String.format(Locale.US, "%.2f fps", fps)
                        }
                    }
                } else if (mime.startsWith("audio/") && audioCodec == "None") {
                    audioCodec = prettyMimeCodec(mime)
                    val ch = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else 0
                    val sr = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else 0
                    val chLabel = when (ch) {
                        1 -> "Mono"
                        2 -> "Stereo"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> if (ch > 0) "${ch}ch" else ""
                    }
                    val srLabel = if (sr > 0) String.format(Locale.US, "%.1f kHz", sr / 1000f) else ""
                    audioLayout = listOf(chLabel, srLabel).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "—" }
                }
            }
        } catch (_: Exception) {
            // Fallback for custom containers decoded via FFmpeg
        } finally {
            runCatching { extractor.release() }
        }

        if (video.durationMs > 0L && video.sizeBytes > 0L) {
            val kbps = (video.sizeBytes * 8L) / video.durationMs
            bitrateText = if (kbps >= 1000L) {
                String.format(Locale.US, "%.1f Mbps", kbps / 1000f)
            } else {
                "$kbps kbps"
            }
        }

        val resText = if (width > 0 && height > 0) {
            "$width × $height (${video.resolutionLabel})"
        } else {
            video.resolutionLabel
        }

        VideoTechnicalInfo(
            fileName = video.fileName,
            folderPath = video.relativePath.ifBlank { video.folderName },
            resolutionText = resText,
            videoCodec = videoCodec,
            frameRateText = frameRateText,
            bitrateText = bitrateText,
            audioCodec = audioCodec,
            audioLayout = audioLayout,
            durationText = video.formattedDuration,
            fileSizeText = video.formattedSize,
            mimeType = video.mimeType
        )
    }

    private fun prettyMimeCodec(mime: String): String {
        return when (mime.lowercase(Locale.US)) {
            "video/hevc" -> "HEVC (H.265)"
            "video/avc" -> "AVC (H.264)"
            "video/av01" -> "AV1"
            "video/x-vnd.on2.vp9" -> "VP9"
            "video/dolby-vision" -> "Dolby Vision"
            "audio/ac3" -> "Dolby Digital (AC3)"
            "audio/eac3", "audio/eac3-joc" -> "Dolby Digital Plus (E-AC3)"
            "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
            "audio/true-hd" -> "Dolby TrueHD"
            "audio/flac" -> "FLAC Lossless"
            "audio/mp4a-latm" -> "AAC"
            "audio/opus" -> "Opus"
            else -> mime.substringAfter('/').uppercase(Locale.US)
        }
    }
}