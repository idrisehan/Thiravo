package com.thiravo.player.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.thiravo.player.data.model.FolderItem
import com.thiravo.player.data.model.VideoItem
import com.thiravo.player.ui.components.EmptyLibraryState
import com.thiravo.player.ui.components.MinimalFolderGlyph
import com.thiravo.player.ui.components.SpecTag
import com.thiravo.player.ui.components.ThiravoBrandMark
import com.thiravo.player.ui.components.VideoArtTile
import com.thiravo.player.ui.settings.SettingsScreen
import com.thiravo.player.ui.theme.HairlineBorder
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.OledBlack
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SurfaceDark
import com.thiravo.player.ui.theme.SurfaceElevated

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onPlayVideo: (video: VideoItem, playlist: List<VideoItem>) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var showOverflowMenu by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshLibrary()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.resolveExternalUri(uri) { resolvedVideo ->
                onPlayVideo(resolvedVideo, listOf(resolvedVideo))
            }
        }
    }

    if (state.isSettingsOpen) {
        SettingsScreen(
            preferences = state.preferences,
            preferencesStore = viewModel.preferencesStore,
            allFolders = state.allFolders,
            onClearHistory = { viewModel.clearWatchHistory() },
            onBack = { viewModel.closeSettings() }
        )
        return
    }

    BackHandler(enabled = state.isSearchActive || state.openedFolder != null) {
        when {
            state.isSearchActive -> viewModel.toggleSearch()
            state.openedFolder != null -> viewModel.closeFolder()
        }
    }

    val isGlobalSearching = state.openedFolder == null && state.isSearchActive && state.searchQuery.isNotBlank()
    val showFolderHome = state.openedFolder == null && !isGlobalSearching

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
    ) {
        CompactLibraryTopBar(
            openedFolder = state.openedFolder,
            showLayoutToggle = !showFolderHome,
            isGridView = state.preferences.isGridView,
            isSearchActive = state.isSearchActive,
            searchQuery = state.searchQuery,
            sortOption = state.sortOption,
            sortAscending = state.sortAscending,
            showOverflowMenu = showOverflowMenu,
            onBackFromFolder = { viewModel.closeFolder() },
            onToggleLayout = { viewModel.toggleGridView() },
            onToggleSearch = { viewModel.toggleSearch() },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onOpenSettings = {
                showOverflowMenu = false
                viewModel.openSettings()
            },
            onToggleOverflowMenu = { showOverflowMenu = !showOverflowMenu },
            onDismissOverflowMenu = { showOverflowMenu = false },
            onSelectSort = {
                viewModel.selectSort(it)
                showOverflowMenu = false
            },
            onPickExternalFile = {
                openDocumentLauncher.launch(arrayOf("video/*", "*/*"))
            }
        )

        HorizontalDivider(thickness = 0.5.dp, color = HairlineBorder)

        if (state.isLoading && state.allVideos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else if (showFolderHome) {
            val folders = state.displayedFolders
            if (folders.isEmpty()) {
                EmptyLibraryState(
                    title = "No Video Folders Visible",
                    subtitle = "Open Settings to enable folders or open a video file."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
                ) {
                    state.continueWatchingVideo?.let { resumeItem ->
                        if (state.searchQuery.isBlank()) {
                            item(key = "compact_resume_strip") {
                                CompactResumeStrip(
                                    video = resumeItem,
                                    onPlay = { onPlayVideo(resumeItem, state.visibleLibraryVideos) },
                                    onInspect = { viewModel.inspectVideo(resumeItem) },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    itemsIndexed(folders, key = { _, folder -> folder.id }) { index, folder ->
                        CompactFolderRow(
                            folder = folder,
                            onClick = { viewModel.openFolder(folder) }
                        )
                        if (index < folders.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = HairlineBorder.copy(alpha = 0.65f),
                                modifier = Modifier.padding(start = 66.dp, end = 14.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val videos = state.displayedVideos
            if (videos.isEmpty()) {
                EmptyLibraryState(
                    title = "No Videos Found",
                    subtitle = if (state.searchQuery.isNotBlank()) {
                        "No matches for \"${state.searchQuery}\""
                    } else {
                        "This folder contains no playable video files."
                    }
                )
            } else if (state.preferences.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(videos, key = { it.id }) { video ->
                        CompactVideoGridCard(
                            video = video,
                            onClick = { onPlayVideo(video, videos) },
                            onInspect = { viewModel.inspectVideo(video) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    itemsIndexed(videos, key = { _, video -> video.id }) { index, video ->
                        CompactVideoRow(
                            video = video,
                            onClick = { onPlayVideo(video, videos) },
                            onInspect = { viewModel.inspectVideo(video) }
                        )
                        if (index < videos.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = HairlineBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(start = 70.dp, end = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    state.inspectedVideo?.let { targetVideo ->
        VideoInspectorSheet(
            video = targetVideo,
            details = state.inspectedDetails,
            isInspecting = state.isInspecting,
            onDismiss = { viewModel.dismissInspector() },
            onPlay = { video -> onPlayVideo(video, state.displayedVideos.ifEmpty { listOf(video) }) },
            onResetProgress = { video -> viewModel.resetVideoProgress(video) }
        )
    }
}

@Composable
private fun CompactLibraryTopBar(
    openedFolder: FolderItem?,
    showLayoutToggle: Boolean,
    isGridView: Boolean,
    isSearchActive: Boolean,
    searchQuery: String,
    sortOption: SortOption,
    sortAscending: Boolean,
    showOverflowMenu: Boolean,
    onBackFromFolder: () -> Unit,
    onToggleLayout: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOverflowMenu: () -> Unit,
    onDismissOverflowMenu: () -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onPickExternalFile: () -> Unit
) {
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSearchActive) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Close Search",
                    tint = PureWhite,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = PureWhite, fontSize = 14.sp),
                cursorBrush = SolidColor(PureWhite),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(searchFocusRequester),
                decorationBox = { innerTextField ->
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search videos",
                            color = MutedGray,
                            fontSize = 14.sp
                        )
                    }
                    innerTextField()
                }
            )
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = MutedGray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            if (openedFolder != null) {
                IconButton(onClick = onBackFromFolder, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = PureWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = openedFolder.name,
                        color = PureWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${openedFolder.videoCount} ${if (openedFolder.videoCount == 1) "video" else "videos"} • ${openedFolder.formattedTotalSize}",
                        color = MutedGray,
                        fontSize = 10.sp
                    )
                }
            } else {
                ThiravoBrandMark()
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "THIRAVO",
                    color = PureWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = PureWhite,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (showLayoutToggle) {
                IconButton(onClick = onToggleLayout, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Switch Layout",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (openedFolder == null) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = PureWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = onToggleOverflowMenu, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More Options",
                        tint = PureWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = onDismissOverflowMenu,
                    containerColor = SurfaceDark
                ) {
                    DropdownMenuItem(
                        text = {
                            Text("Open File", color = PureWhite, fontSize = 13.sp)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.FileOpen,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        onClick = {
                            onDismissOverflowMenu()
                            onPickExternalFile()
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = HairlineBorder)
                    SortOption.entries.forEach { option ->
                        val selected = option == sortOption
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (selected) {
                                        "Sort: ${option.label} (${if (sortAscending) "↑" else "↓"})"
                                    } else {
                                        "Sort: ${option.label}"
                                    },
                                    color = if (selected) PureWhite else MutedGray,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            trailingIcon = {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            },
                            onClick = { onSelectSort(option) }
                        )
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactResumeStrip(
    video: VideoItem,
    onPlay: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceDark)
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onInspect
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoArtTile(video = video)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE • ${video.formattedRemainingTime.uppercase()}",
                    color = MutedGray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = video.displayTitle,
                    color = PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SpecTag(
                        text = video.resolutionLabel,
                        highlighted = video.resolutionLabel == "4K" || video.resolutionLabel == "2K"
                    )
                    if (video.dynamicRangeTag.isNotBlank()) {
                        SpecTag(text = video.dynamicRangeTag)
                    }
                    SpecTag(text = video.extensionLabel)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(PureWhite, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = OledBlack,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(SurfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(video.progressFraction)
                    .height(2.dp)
                    .background(PureWhite)
            )
        }
    }
}

@Composable
private fun CompactFolderRow(
    folder: FolderItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MinimalFolderGlyph()
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                color = PureWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${folder.videoCount} ${if (folder.videoCount == 1) "video" else "videos"} • ${folder.formattedTotalSize}",
                color = MutedGray,
                fontSize = 11.sp
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MutedGray.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactVideoRow(
    video: VideoItem,
    onClick: () -> Unit,
    onInspect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onInspect
            )
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoArtTile(video = video)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.displayTitle,
                color = PureWhite,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SpecTag(
                    text = video.resolutionLabel,
                    highlighted = video.resolutionLabel == "4K" || video.resolutionLabel == "2K"
                )
                if (video.dynamicRangeTag.isNotBlank()) {
                    SpecTag(text = video.dynamicRangeTag)
                }
                SpecTag(text = video.extensionLabel)
                Text(
                    text = if (video.hasResumePoint) {
                        "${video.formattedDuration} • ${video.formattedRemainingTime}"
                    } else {
                        "${video.formattedDuration} • ${video.formattedSize}"
                    },
                    color = MutedGray,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onInspect, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Details",
                tint = MutedGray,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactVideoGridCard(
    video: VideoItem,
    onClick: () -> Unit,
    onInspect: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceDark)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onInspect
            )
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            VideoArtTile(video = video, modifier = Modifier.size(36.dp))
            IconButton(onClick = onInspect, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Details",
                    tint = MutedGray,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = video.displayTitle,
            color = PureWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SpecTag(
                text = video.resolutionLabel,
                highlighted = video.resolutionLabel == "4K" || video.resolutionLabel == "2K"
            )
            Text(
                text = video.formattedDuration,
                color = MutedGray,
                fontSize = 10.sp
            )
        }
    }
}