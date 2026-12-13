package com.thiravo.player.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.thiravo.player.player.engine.SleepTimerOption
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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerToolsSheet(
    playerManager: ThiravoPlayerManager,
    onDismiss: () -> Unit
) {
    val state by playerManager.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Playback, 1 = Timers & Loop, 2 = Queue

    BackHandler(onBack = onDismiss)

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
                .widthIn(max = 410.dp)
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
                        ToolsGlassTab(
                            label = "Playback",
                            icon = Icons.Rounded.Speed,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsGlassTab(
                            label = "Timers & Loop",
                            icon = Icons.Rounded.Bedtime,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f)
                        )
                        ToolsGlassTab(
                            label = "Queue (${state.playlist.size})",
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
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
                        // Playback Speed, HW/SW Decoder, Frame Step & Repeat One
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 195.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Speed", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                ThiravoScrubBar(
                                    progressFraction = ((state.playbackSpeed - 0.25f) / 2.75f).coerceIn(0f, 1f),
                                    onScrubFraction = { frac ->
                                        val stepped = ((0.25f + frac * 2.75f) * 20f).roundToInt() / 20f
                                        playerManager.setPlaybackSpeed(stepped)
                                    },
                                    onScrubFinished = { frac ->
                                        val stepped = ((0.25f + frac * 2.75f) * 20f).roundToInt() / 20f
                                        playerManager.setPlaybackSpeed(stepped)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = String.format(Locale.US, "%.2fx", state.playbackSpeed),
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                                    MonochromeFilterPill(
                                        label = "${preset}x",
                                        selected = state.playbackSpeed == preset,
                                        onClick = { playerManager.setPlaybackSpeed(preset) }
                                    )
                                }
                            }

                            // Quick Action Pills: Decoder (HW/SW), Frame Step, Repeat One
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolActionTile(
                                    icon = Icons.Rounded.DeveloperBoard,
                                    label = if (state.preferSoftwareDecoder) "SW (FFmpeg)" else "HW+ Decoder",
                                    active = state.preferSoftwareDecoder,
                                    onClick = { playerManager.toggleSoftwareDecoder() },
                                    modifier = Modifier.weight(1f)
                                )

                                ToolActionTile(
                                    icon = Icons.Rounded.RepeatOne,
                                    label = if (state.repeatOneEnabled) "Repeat: On" else "Repeat: Off",
                                    active = state.repeatOneEnabled,
                                    onClick = { playerManager.toggleRepeatOne() },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolActionTile(
                                    icon = Icons.Rounded.SkipPrevious,
                                    label = "-1 Frame",
                                    active = false,
                                    onClick = { playerManager.stepFrame(forward = false) },
                                    modifier = Modifier.weight(1f)
                                )
                                ToolActionTile(
                                    icon = Icons.Rounded.SkipNext,
                                    label = "+1 Frame",
                                    active = false,
                                    onClick = { playerManager.stepFrame(forward = true) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    1 -> {
                        // Sleep Timer, A-B Loop & Background Audio
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 195.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sleep Timer", color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                val statusText = when {
                                    state.sleepTimerOption == SleepTimerOption.OFF -> "Off"
                                    state.sleepTimerOption == SleepTimerOption.END_OF_VIDEO -> "End of video"
                                    else -> formatShortCountdown(state.sleepRemainingMs)
                                }
                                Text(statusText, color = PureWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                SleepTimerOption.entries.forEach { option ->
                                    MonochromeFilterPill(
                                        label = option.label,
                                        selected = state.sleepTimerOption == option,
                                        onClick = { playerManager.setSleepTimer(option) }
                                    )
                                }
                            }

                            val startMs = state.loopStartMs
                            val endMs = state.loopEndMs
                            val loopLabel = when {
                                startMs == null -> "A-B Loop: Off (Set A)"
                                endMs == null -> "A: ${formatShortCountdown(startMs)} (Set B)"
                                else -> "Loop ${formatShortCountdown(startMs)}→${formatShortCountdown(endMs)}"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolActionTile(
                                    icon = Icons.Rounded.Repeat,
                                    label = loopLabel,
                                    active = startMs != null,
                                    onClick = { playerManager.toggleAbLoop() },
                                    modifier = Modifier.weight(1f)
                                )

                                ToolActionTile(
                                    icon = Icons.Rounded.Headphones,
                                    label = if (state.isBackgroundAudioEnabled) "Bg Audio: On" else "Bg Audio: Off",
                                    active = state.isBackgroundAudioEnabled,
                                    onClick = { playerManager.toggleBackgroundAudio() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    2 -> {
                        // Interactive Playlist Queue
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 185.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            itemsIndexed(state.playlist, key = { index, item -> "${item.id}_$index" }) { index, item ->
                                val isCurrent = index == state.currentIndex
                                Surface(
                                    onClick = {
                                        playerManager.playAtIndex(index)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isCurrent) SurfaceElevated else OledBlack.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Playing",
                                                tint = PureWhite,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = item.displayTitle,
                                            color = PureWhite,
                                            fontSize = 12.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        SpecTag(text = item.resolutionLabel)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = item.formattedDuration,
                                            color = MutedGray,
                                            fontSize = 10.sp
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
}

@Composable
private fun ToolActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) PureWhite else OledBlack.copy(alpha = 0.78f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) OledBlack else PureWhite,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (active) OledBlack else PureWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolsGlassTab(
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

private fun formatShortCountdown(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}