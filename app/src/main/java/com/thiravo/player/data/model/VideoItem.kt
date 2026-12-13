package com.thiravo.player.data.model

import android.net.Uri
import java.util.Locale

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val fileName: String,
    val folderId: String,
    val folderName: String,
    val relativePath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSeconds: Long,
    val mimeType: String,
    val lastPositionMs: Long = 0L
) {
    val displayTitle: String
        get() {
            val withoutBrackets = title.replace(Regex("\\[[^\\]]*\\]"), " ")
            val spaced = withoutBrackets.replace('.', ' ').replace('_', ' ').trim()
            val techTokenRegex = Regex(
                "\\b(2160p|1080p|720p|480p|4K|2K|WEB-DL|WEBRip|BluRay|BDRip|HDRip|DVDRip|HDTV|x264|x265|H264|H265|HEVC|AVC|AV1|VP9|AMZN|NF|DSNP|HULU|HDR10\\+|HDR10|HDR|DV|Dolby|EAC3|E-AC3|DDP5\\.1|DDP|AC3|AAC|DTS|TrueHD|FLAC|10bit|8bit|PROPER|REPACK)\\b.*",
                RegexOption.IGNORE_CASE
            )
            val stripped = spaced.replace(techTokenRegex, "").replace(Regex("\\s+"), " ").trim()
            val withFormattedYear = stripped.replace(Regex("\\s+((19|20)\\d{2})$"), " ($1)")
            return withFormattedYear.ifBlank { title }
        }

    val resolutionLabel: String
        get() {
            val maxDim = maxOf(width, height)
            return when {
                maxDim >= 3840 -> "4K"
                maxDim >= 2560 -> "2K"
                maxDim >= 1920 -> "1080p"
                maxDim >= 1280 -> "720p"
                maxDim >= 854 -> "480p"
                maxDim > 0 -> "${minOf(width, height)}p"
                else -> "SD"
            }
        }

    val dynamicRangeTag: String
        get() {
            val upper = fileName.uppercase(Locale.US)
            return when {
                upper.contains("DV") && upper.contains("HDR") -> "DV • HDR"
                upper.contains(".DV.") || upper.contains("DOLBY.VISION") || upper.contains("DOLBY VISION") -> "DV"
                upper.contains("HDR10+") || upper.contains("HDR10PLUS") -> "HDR10+"
                upper.contains("HDR10") || upper.contains(".HDR.") -> "HDR"
                else -> ""
            }
        }

    val extensionLabel: String
        get() = fileName.substringAfterLast('.', "").uppercase(Locale.US)

    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return "00:00"
            val totalSeconds = durationMs / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

    val formattedRemainingTime: String
        get() {
            if (durationMs <= 0L || lastPositionMs <= 0L) return formattedDuration
            val remSec = ((durationMs - lastPositionMs).coerceAtLeast(0L)) / 1000L
            val hours = remSec / 3600L
            val minutes = (remSec % 3600L) / 60L
            return when {
                hours > 0L -> "${hours}h ${minutes}m left"
                minutes > 0L -> "${minutes}m left"
                else -> "${remSec}s left"
            }
        }

    val formattedSize: String
        get() {
            if (sizeBytes <= 0L) return "0 MB"
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0
            return when {
                sizeBytes >= gb -> String.format(Locale.US, "%.2f GB", sizeBytes / gb)
                sizeBytes >= mb -> String.format(Locale.US, "%.1f MB", sizeBytes / mb)
                else -> String.format(Locale.US, "%.0f KB", sizeBytes / kb)
            }
        }

    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val hasResumePoint: Boolean
        get() = lastPositionMs > 2000L && progressFraction < 0.95f

    val isHighDefinition: Boolean
        get() = maxOf(width, height) >= 1280

    val isShortClipOrGif: Boolean
        get() = (durationMs in 1L..5_000L) ||
                mimeType.equals("image/gif", ignoreCase = true) ||
                fileName.endsWith(".gif", ignoreCase = true) ||
                folderName.contains("Animated Gifs", ignoreCase = true)
}

data class VideoTechnicalInfo(
    val fileName: String,
    val folderPath: String,
    val resolutionText: String,
    val videoCodec: String,
    val frameRateText: String,
    val bitrateText: String,
    val audioCodec: String,
    val audioLayout: String,
    val durationText: String,
    val fileSizeText: String,
    val mimeType: String
)