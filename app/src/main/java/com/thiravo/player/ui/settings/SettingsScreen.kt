package com.thiravo.player.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thiravo.player.data.model.FolderItem
import com.thiravo.player.data.repository.PlayerOrientationMode
import com.thiravo.player.data.repository.PlayerPreferencesStore
import com.thiravo.player.data.repository.ThiravoPreferences
import com.thiravo.player.ui.components.ThiravoScrubBar
import com.thiravo.player.ui.theme.HairlineBorder
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.OledBlack
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SurfaceDark
import com.thiravo.player.ui.theme.SurfaceElevated
import com.thiravo.player.ui.theme.SwitchTrackOff
import java.util.Locale
import kotlin.math.roundToInt

private enum class ActiveSettingsPicker {
    NONE,
    ORIENTATION,
    DOUBLE_TAP_SKIP,
    LONG_PRESS_SPEED,
    SUBTITLE_APPEARANCE
}

@Composable
fun SettingsScreen(
    preferences: ThiravoPreferences,
    preferencesStore: PlayerPreferencesStore,
    allFolders: List<FolderItem>,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var activePicker by remember { mutableStateOf(ActiveSettingsPicker.NONE) }
    var historyCleared by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
    ) {
        // Minimal Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Yazho Large Bold Title
            item(key = "settings_hero_title") {
                Text(
                    text = "Settings",
                    color = PureWhite,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }

            // 1. Playback & Decoder
            item(key = "sec_playback") {
                YazhoSectionGroup(title = "PLAYBACK & DECODER") {
                    val orientationLabel = when (preferences.orientationMode) {
                        PlayerOrientationMode.AUTO_VIDEO -> "Auto (Match Video)"
                        PlayerOrientationMode.LANDSCAPE -> "Landscape"
                        PlayerOrientationMode.PORTRAIT -> "Portrait"
                        PlayerOrientationMode.SYSTEM -> "System Default"
                    }
                    YazhoNavigationRow(
                        title = "Default Video Orientation",
                        subtitle = "Screen rotation when opening videos",
                        valueText = orientationLabel,
                        onClick = { activePicker = ActiveSettingsPicker.ORIENTATION }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Prefer Software Decoder (FFmpeg)",
                        subtitle = "Use FFmpeg software decoding for 10-bit or custom files",
                        checked = preferences.preferSoftwareDecoder,
                        onCheckedChange = { preferencesStore.setPreferSoftwareDecoder(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Autoplay Next Video",
                        subtitle = "Play the next video in folder queue automatically",
                        checked = preferences.autoplayNext,
                        onCheckedChange = { preferencesStore.setAutoplayNext(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Background Audio Play",
                        subtitle = "Keep audio playing when screen locks or switching apps",
                        checked = preferences.backgroundAudioEnabled,
                        onCheckedChange = { preferencesStore.setBackgroundAudioEnabled(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Auto Picture-in-Picture",
                        subtitle = "Enter floating PiP window when pressing Home mid-video",
                        checked = preferences.autoPipEnabled,
                        onCheckedChange = { preferencesStore.setAutoPipEnabled(it) }
                    )
                }
            }

            // 2. Gestures & Subtitles
            item(key = "sec_gestures_subs") {
                YazhoSectionGroup(title = "GESTURES & SUBTITLES") {
                    YazhoSwitchRow(
                        title = "Brightness & Volume Swipes",
                        subtitle = "Vertical swipe on left/right sides adjusts levels",
                        checked = preferences.enableSwipeGestures,
                        onCheckedChange = { preferencesStore.setEnableSwipeGestures(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Horizontal Swipe-to-Seek",
                        subtitle = "Drag left or right anywhere on video to scrub",
                        checked = preferences.enableHorizontalScrub,
                        onCheckedChange = { preferencesStore.setEnableHorizontalScrub(it) }
                    )
                    YazhoRowDivider()
                    YazhoNavigationRow(
                        title = "Double-Tap Seek Step",
                        subtitle = "Jump interval on left/right double-tap",
                        valueText = "${preferences.doubleTapSeekSeconds}s",
                        onClick = { activePicker = ActiveSettingsPicker.DOUBLE_TAP_SKIP }
                    )
                    YazhoRowDivider()
                    YazhoNavigationRow(
                        title = "Long-Press Boost Speed",
                        subtitle = "Temporary playback speed while holding screen",
                        valueText = "${preferences.longPressBoostSpeed}x",
                        onClick = { activePicker = ActiveSettingsPicker.LONG_PRESS_SPEED }
                    )
                    YazhoRowDivider()
                    val subSummary = "${(preferences.subtitleScale * 100).roundToInt()}% • ${preferences.subtitleBottomPaddingDp}dp"
                    YazhoNavigationRow(
                        title = "Subtitle Appearance",
                        subtitle = "Text size, vertical margin & backdrop contrast",
                        valueText = subSummary,
                        onClick = { activePicker = ActiveSettingsPicker.SUBTITLE_APPEARANCE }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Bold Subtitle Font",
                        subtitle = "Render captions in bold weight for readability",
                        checked = preferences.subtitleBold,
                        onCheckedChange = { preferencesStore.setSubtitleBold(it) }
                    )
                }
            }

            // 3. Folder Selection
            item(key = "sec_folders") {
                YazhoSectionGroup(title = "LOCAL VIDEO FOLDERS") {
                    if (allFolders.isEmpty()) {
                        Text(
                            text = "No folders detected on device storage.",
                            color = MutedGray,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        allFolders.forEachIndexed { index, folder ->
                            val folderKey = folder.name.trim().lowercase(Locale.US)
                            val isVisible = folderKey !in preferences.excludedFolders

                            YazhoSwitchRow(
                                title = folder.name,
                                subtitle = "${folder.videoCount} ${if (folder.videoCount == 1) "video" else "videos"} • ${folder.formattedTotalSize}",
                                checked = isVisible,
                                onCheckedChange = { preferencesStore.toggleFolderVisibility(folderKey) }
                            )
                            if (index < allFolders.lastIndex) {
                                YazhoRowDivider()
                            }
                        }
                    }
                }
            }

            // 4. Library & System
            item(key = "sec_library_system") {
                YazhoSectionGroup(title = "LIBRARY & SYSTEM") {
                    YazhoSwitchRow(
                        title = "Hide Animated GIFs & Short Clips",
                        subtitle = "Exclude GIF files and clips under 5 seconds",
                        checked = preferences.hideShortClips,
                        onCheckedChange = { preferencesStore.setHideShortClips(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Merge Duplicate Folder Names",
                        subtitle = "Combine split folders (such as WhatsApp Video & Sent)",
                        checked = preferences.mergeDuplicateFolders,
                        onCheckedChange = { preferencesStore.setMergeDuplicateFolders(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "Show Continue Watching",
                        subtitle = "Display quick-resume strip at the top of home",
                        checked = preferences.showContinueWatching,
                        onCheckedChange = { preferencesStore.setShowContinueWatching(it) }
                    )
                    YazhoRowDivider()
                    YazhoSwitchRow(
                        title = "2-Column Video Grid",
                        subtitle = "Display folder videos in a 2-column compact layout",
                        checked = preferences.isGridView,
                        onCheckedChange = { preferencesStore.setGridView(it) }
                    )
                    YazhoRowDivider()
                    YazhoNavigationRow(
                        title = if (historyCleared) "Watch History Cleared" else "Clear Watch History",
                        subtitle = "Reset all saved video resume timestamps",
                        valueText = if (historyCleared) "Done" else "",
                        onClick = {
                            onClearHistory()
                            historyCleared = true
                        }
                    )
                    YazhoRowDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "Thiravo • Open Source Video Player",
                            color = PureWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "100% Offline • Zero trackers • Media3 & NextLib FFmpeg",
                            color = MutedGray,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    // Yazho-Style Clean Picker Sheets
    if (activePicker != ActiveSettingsPicker.NONE) {
        SettingsOptionPickerSheet(
            activePicker = activePicker,
            preferences = preferences,
            preferencesStore = preferencesStore,
            onDismiss = { activePicker = ActiveSettingsPicker.NONE }
        )
    }
}

@Composable
private fun YazhoSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = MutedGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun YazhoNavigationRow(
    title: String,
    subtitle: String,
    valueText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = PureWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = MutedGray,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (valueText.isNotBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = valueText,
                color = MutedGray,
                fontSize = 13.sp,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MutedGray.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun YazhoSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = PureWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = MutedGray,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OledBlack,
                checkedTrackColor = PureWhite,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = PureWhite,
                uncheckedTrackColor = SwitchTrackOff,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun YazhoRowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = HairlineBorder,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsOptionPickerSheet(
    activePicker: ActiveSettingsPicker,
    preferences: ThiravoPreferences,
    preferencesStore: PlayerPreferencesStore,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        contentColor = PureWhite,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(34.dp)
                    .height(4.dp)
                    .background(SwitchTrackOff, RoundedCornerShape(2.dp))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activePicker) {
                ActiveSettingsPicker.ORIENTATION -> {
                    Text(
                        text = "Default Video Orientation",
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    val options = listOf(
                        PlayerOrientationMode.AUTO_VIDEO to "Auto (Match Video)",
                        PlayerOrientationMode.LANDSCAPE to "Landscape",
                        PlayerOrientationMode.PORTRAIT to "Portrait",
                        PlayerOrientationMode.SYSTEM to "System Default"
                    )
                    options.forEach { (mode, label) ->
                        PickerChoiceRow(
                            label = label,
                            selected = preferences.orientationMode == mode,
                            onClick = {
                                preferencesStore.setOrientationMode(mode)
                                onDismiss()
                            }
                        )
                    }
                }

                ActiveSettingsPicker.DOUBLE_TAP_SKIP -> {
                    Text(
                        text = "Double-Tap Seek Step",
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    listOf(5, 10, 15, 30).forEach { seconds ->
                        PickerChoiceRow(
                            label = "$seconds seconds",
                            selected = preferences.doubleTapSeekSeconds == seconds,
                            onClick = {
                                preferencesStore.setDoubleTapSeekSeconds(seconds)
                                onDismiss()
                            }
                        )
                    }
                }

                ActiveSettingsPicker.LONG_PRESS_SPEED -> {
                    Text(
                        text = "Long-Press Boost Speed",
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    listOf(1.5f, 2.0f, 2.5f, 3.0f).forEach { speed ->
                        PickerChoiceRow(
                            label = "${speed}x",
                            selected = preferences.longPressBoostSpeed == speed,
                            onClick = {
                                preferencesStore.setLongPressBoostSpeed(speed)
                                onDismiss()
                            }
                        )
                    }
                }

                ActiveSettingsPicker.SUBTITLE_APPEARANCE -> {
                    Text(
                        text = "Subtitle Appearance",
                        color = PureWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(OledBlack, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Text Size", color = PureWhite, fontSize = 13.sp)
                            Text(
                                "${(preferences.subtitleScale * 100).roundToInt()}%",
                                color = MutedGray,
                                fontSize = 12.sp
                            )
                        }
                        ThiravoScrubBar(
                            progressFraction = ((preferences.subtitleScale - 0.75f) / 1.25f).coerceIn(0f, 1f),
                            onScrubFraction = { preferencesStore.setSubtitleScale(0.75f + it * 1.25f) },
                            onScrubFinished = { preferencesStore.setSubtitleScale(0.75f + it * 1.25f) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Bottom Margin", color = PureWhite, fontSize = 13.sp)
                            Text(
                                "${preferences.subtitleBottomPaddingDp} dp",
                                color = MutedGray,
                                fontSize = 12.sp
                            )
                        }
                        ThiravoScrubBar(
                            progressFraction = ((preferences.subtitleBottomPaddingDp - 8) / 112f).coerceIn(0f, 1f),
                            onScrubFraction = {
                                preferencesStore.setSubtitleBottomPaddingDp(8 + (it * 112f).roundToInt())
                            },
                            onScrubFinished = {
                                preferencesStore.setSubtitleBottomPaddingDp(8 + (it * 112f).roundToInt())
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Backdrop Contrast", color = PureWhite, fontSize = 13.sp)
                            Text(
                                "${(preferences.subtitleBgOpacity * 100).roundToInt()}%",
                                color = MutedGray,
                                fontSize = 12.sp
                            )
                        }
                        ThiravoScrubBar(
                            progressFraction = (preferences.subtitleBgOpacity / 0.9f).coerceIn(0f, 1f),
                            onScrubFraction = { preferencesStore.setSubtitleBgOpacity(it * 0.9f) },
                            onScrubFinished = { preferencesStore.setSubtitleBgOpacity(it * 0.9f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                ActiveSettingsPicker.NONE -> Unit
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PickerChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SurfaceElevated else OledBlack)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = PureWhite,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = PureWhite,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}