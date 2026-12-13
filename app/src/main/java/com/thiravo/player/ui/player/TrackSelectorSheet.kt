package com.thiravo.player.ui.player

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.thiravo.player.player.engine.ThiravoPlayerManager
import com.thiravo.player.ui.components.MonochromeFilterPill
import com.thiravo.player.ui.components.SpecTag
import com.thiravo.player.ui.components.ThiravoScrubBar
import com.thiravo.player.ui.theme.GlassBorder
import com.thiravo.player.ui.theme.GlassSurfaceHigh
import com.thiravo.player.ui.theme.HairlineBorder
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.OledBlack
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SurfaceElevated
import java.util.Locale
import kotlin.math.roundToInt

private data class SelectableTrackItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val codecBadge: String,
    val isSelected: Boolean,
    val group: Tracks.Group?,
    val trackIndex: Int
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun TrackSelectorSheet(
    playerManager: ThiravoPlayerManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val state by playerManager.uiState.collectAsState()
    val prefs by playerManager.preferencesStore.preferences.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onDismiss)

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "External Subtitle"
            val mimeType = detectSubtitleMimeType(fileName)
            playerManager.attachExternalSubtitle(
                subtitleUri = uri,
                mimeType = mimeType,
                label = fileName
            )
            onDismiss()
        }
    }

    val audioItems = remember(state.tracks) {
        extractTrackItems(state.tracks, C.TRACK_TYPE_AUDIO, includeOffOption = true)
    }
    val subtitleItems = remember(state.tracks) {
        extractTrackItems(state.tracks, C.TRACK_TYPE_TEXT, includeOffOption = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GlassSurfaceHigh,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Header with 3 Compact Tabs + Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .background(OledBlack.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CompactGlassTab(
                            label = "Audio (${(audioItems.size - 1).coerceAtLeast(0)})",
                            icon = Icons.Rounded.Audiotrack,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        CompactGlassTab(
                            label = "Subs (${(subtitleItems.size - 1).coerceAtLeast(0)})",
                            icon = Icons.Outlined.Subtitles,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                        CompactGlassTab(
                            label = "Sync & Style",
                            icon = Icons.Rounded.FormatSize,
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MutedGray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 0.5.dp, color = HairlineBorder)
                Spacer(modifier = Modifier.height(8.dp))

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(audioItems, key = { it.id }) { item ->
                                CompactTrackRow(
                                    item = item,
                                    onClick = {
                                        applyTrackSelection(playerManager, C.TRACK_TYPE_AUDIO, item)
                                        onDismiss()
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(OledBlack.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Boost",
                                color = PureWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            ThiravoScrubBar(
                                progressFraction = ((state.volumeBoostPercent - 100) / 100f).coerceIn(0f, 1f),
                                onScrubFraction = { frac ->
                                    playerManager.setVolumeBoost(100 + (frac * 100f).roundToInt())
                                },
                                onScrubFinished = { frac ->
                                    playerManager.setVolumeBoost(100 + (frac * 100f).roundToInt())
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(
                                text = "${state.volumeBoostPercent}%",
                                color = PureWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    1 -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 135.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            items(subtitleItems, key = { it.id }) { item ->
                                CompactTrackRow(
                                    item = item,
                                    onClick = {
                                        applyTrackSelection(playerManager, C.TRACK_TYPE_TEXT, item)
                                        onDismiss()
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = { subtitlePicker.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(8.dp),
                            color = OledBlack.copy(alpha = 0.8f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Load External Subtitle (.srt, .ass, .vtt)",
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    2 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 185.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Subtitle Delay Stepper
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sync Delay", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                val sign = if (state.subtitleOffsetMs > 0L) "+" else ""
                                Text(
                                    text = "$sign${state.subtitleOffsetMs} ms",
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                StepAdjustChip("-500ms", { playerManager.adjustSubtitleOffset(-500L) }, Modifier.weight(1f))
                                StepAdjustChip("-100ms", { playerManager.adjustSubtitleOffset(-100L) }, Modifier.weight(1f))
                                Surface(
                                    onClick = { playerManager.resetSubtitleOffset() },
                                    shape = RoundedCornerShape(6.dp),
                                    color = SurfaceElevated,
                                    modifier = Modifier.height(26.dp)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "Reset",
                                            tint = PureWhite,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                StepAdjustChip("+100ms", { playerManager.adjustSubtitleOffset(100L) }, Modifier.weight(1f))
                                StepAdjustChip("+500ms", { playerManager.adjustSubtitleOffset(500L) }, Modifier.weight(1f))
                            }

                            // Text Size
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Size", color = MutedGray, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                                ThiravoScrubBar(
                                    progressFraction = ((prefs.subtitleScale - 0.75f) / 1.25f).coerceIn(0f, 1f),
                                    onScrubFraction = { playerManager.preferencesStore.setSubtitleScale(0.75f + it * 1.25f) },
                                    onScrubFinished = { playerManager.preferencesStore.setSubtitleScale(0.75f + it * 1.25f) },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${(prefs.subtitleScale * 100).roundToInt()}%",
                                    color = PureWhite,
                                    fontSize = 10.sp,
                                    modifier = Modifier.width(36.dp)
                                )
                            }

                            // Vertical Position
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Position", color = MutedGray, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                                ThiravoScrubBar(
                                    progressFraction = ((prefs.subtitleBottomPaddingDp - 8) / 112f).coerceIn(0f, 1f),
                                    onScrubFraction = {
                                        playerManager.preferencesStore.setSubtitleBottomPaddingDp(8 + (it * 112f).roundToInt())
                                    },
                                    onScrubFinished = {
                                        playerManager.preferencesStore.setSubtitleBottomPaddingDp(8 + (it * 112f).roundToInt())
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${prefs.subtitleBottomPaddingDp}dp",
                                    color = PureWhite,
                                    fontSize = 10.sp,
                                    modifier = Modifier.width(36.dp)
                                )
                            }

                            // Backdrop & Bold Toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Backing", color = MutedGray, fontSize = 11.sp)
                                ThiravoScrubBar(
                                    progressFraction = (prefs.subtitleBgOpacity / 0.9f).coerceIn(0f, 1f),
                                    onScrubFraction = { playerManager.preferencesStore.setSubtitleBgOpacity(it * 0.9f) },
                                    onScrubFinished = { playerManager.preferencesStore.setSubtitleBgOpacity(it * 0.9f) },
                                    modifier = Modifier.weight(1f)
                                )
                                MonochromeFilterPill(
                                    label = "Bold",
                                    selected = prefs.subtitleBold,
                                    onClick = { playerManager.preferencesStore.setSubtitleBold(!prefs.subtitleBold) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepAdjustChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = SurfaceElevated,
        modifier = modifier.height(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = PureWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CompactGlassTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) PureWhite else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OledBlack else MutedGray,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = if (selected) OledBlack else MutedGray,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactTrackRow(
    item: SelectableTrackItem,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (item.isSelected) SurfaceElevated else OledBlack.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = PureWhite,
                    fontSize = 12.sp,
                    fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        color = MutedGray,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.codecBadge.isNotBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                SpecTag(text = item.codecBadge)
            }
            if (item.isSelected) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = PureWhite,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

private fun extractTrackItems(
    tracks: Tracks,
    trackType: Int,
    includeOffOption: Boolean
): List<SelectableTrackItem> {
    val result = mutableListOf<SelectableTrackItem>()
    var anySelected = false
    var counter = 1

    for ((groupIndex, group) in tracks.groups.withIndex()) {
        if (group.type != trackType) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val format = group.getTrackFormat(i)
            val selected = group.isTrackSelected(i)
            if (selected) anySelected = true

            val langName = format.language
                ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.ENGLISH) }
                ?.takeIf { it.isNotBlank() && it != "und" }

            val title = when {
                !format.label.isNullOrBlank() && langName != null -> "$langName — ${format.label}"
                !format.label.isNullOrBlank() -> format.label!!
                langName != null -> langName
                else -> "Track $counter"
            }

            val subtitle = if (trackType == C.TRACK_TYPE_AUDIO) {
                buildAudioDetails(format)
            } else {
                format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US) ?: "Subtitle"
            }

            val badge = formatShortCodec(format)

            result.add(
                SelectableTrackItem(
                    id = "track_${trackType}_${groupIndex}_$i",
                    title = title,
                    subtitle = subtitle,
                    codecBadge = badge,
                    isSelected = selected,
                    group = group,
                    trackIndex = i
                )
            )
            counter++
        }
    }

    if (includeOffOption) {
        result.add(
            0,
            SelectableTrackItem(
                id = "off_$trackType",
                title = "Off",
                subtitle = if (trackType == C.TRACK_TYPE_AUDIO) "Mute audio track" else "Disable subtitles",
                codecBadge = "",
                isSelected = !anySelected,
                group = null,
                trackIndex = -1
            )
        )
    }

    return result
}

private fun applyTrackSelection(
    playerManager: ThiravoPlayerManager,
    trackType: Int,
    item: SelectableTrackItem
) {
    val player = playerManager.exoPlayer
    val builder = player.trackSelectionParameters.buildUpon()
    if (item.group == null) {
        builder
            .setTrackTypeDisabled(trackType, true)
            .clearOverridesOfType(trackType)
    } else {
        builder
            .setTrackTypeDisabled(trackType, false)
            .clearOverridesOfType(trackType)
            .addOverride(TrackSelectionOverride(item.group.mediaTrackGroup, item.trackIndex))
    }
    player.trackSelectionParameters = builder.build()
}

private fun buildAudioDetails(format: Format): String {
    val channels = when (format.channelCount) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1 Surround"
        8 -> "7.1 Surround"
        else -> if (format.channelCount > 0) "${format.channelCount} ch" else ""
    }
    val sampleRate = if (format.sampleRate > 0) {
        String.format(Locale.US, "%.1f kHz", format.sampleRate / 1000f)
    } else {
        ""
    }
    return listOf(channels, sampleRate).filter { it.isNotBlank() }.joinToString(" • ")
}

private fun formatShortCodec(format: Format): String {
    return when (format.sampleMimeType) {
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_X -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_ALAC -> "ALAC"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_OPUS -> "OPUS"
        MimeTypes.APPLICATION_SUBRIP -> "SRT"
        MimeTypes.TEXT_SSA -> "ASS"
        MimeTypes.TEXT_VTT -> "VTT"
        MimeTypes.APPLICATION_TTML -> "TTML"
        else -> format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)?.take(6) ?: ""
    }
}

private fun detectSubtitleMimeType(fileName: String): String {
    return when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
        "srt" -> MimeTypes.APPLICATION_SUBRIP
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        "vtt" -> MimeTypes.TEXT_VTT
        "ttml", "xml" -> MimeTypes.APPLICATION_TTML
        else -> MimeTypes.APPLICATION_SUBRIP
    }
}