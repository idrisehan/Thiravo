package com.thiravo.player.data.model

import android.net.Uri
import java.util.Locale

data class FolderItem(
    val id: String,
    val name: String,
    val relativePath: String,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val latestThumbnailUri: Uri?
) {
    val formattedTotalSize: String
        get() {
            if (totalSizeBytes <= 0L) return "0 MB"
            val mb = 1024.0 * 1024.0
            val gb = mb * 1024.0
            return if (totalSizeBytes >= gb) {
                String.format(Locale.US, "%.2f GB", totalSizeBytes / gb)
            } else {
                String.format(Locale.US, "%.1f MB", totalSizeBytes / mb)
            }
        }
}