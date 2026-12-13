package com.thiravo.player.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thiravo.player.data.model.FolderItem
import com.thiravo.player.data.model.VideoItem
import com.thiravo.player.data.model.VideoTechnicalInfo
import com.thiravo.player.data.repository.PlaybackProgressStore
import com.thiravo.player.data.repository.PlayerPreferencesStore
import com.thiravo.player.data.repository.ThiravoPreferences
import com.thiravo.player.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class SortOption(val label: String) {
    DATE_ADDED("Date Added"),
    NAME("Name"),
    SIZE("File Size"),
    DURATION("Duration")
}

data class LibraryUiState(
    val isLoading: Boolean = true,
    val allVideos: List<VideoItem> = emptyList(),
    val allFolders: List<FolderItem> = emptyList(),
    val preferences: ThiravoPreferences = ThiravoPreferences(),
    val openedFolder: FolderItem? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortOption: SortOption = SortOption.DATE_ADDED,
    val sortAscending: Boolean = false,
    val inspectedVideo: VideoItem? = null,
    val inspectedDetails: VideoTechnicalInfo? = null,
    val isInspecting: Boolean = false,
    val isSettingsOpen: Boolean = false
) {
    val visibleLibraryVideos: List<VideoItem>
        get() = allVideos.filter { video ->
            val passShortFilter = !preferences.hideShortClips || !video.isShortClipOrGif
            val folderKey = video.folderName.trim().lowercase(Locale.US)
            val passFolderFilter = folderKey !in preferences.excludedFolders
            passShortFilter && passFolderFilter
        }

    val displayedVideos: List<VideoItem>
        get() {
            val pool = visibleLibraryVideos
            val folderScoped = if (openedFolder != null) {
                if (openedFolder.id.startsWith("merged:")) {
                    val targetName = openedFolder.id.removePrefix("merged:")
                    pool.filter { it.folderName.trim().lowercase(Locale.US) == targetName }
                } else {
                    pool.filter { it.folderId == openedFolder.id }
                }
            } else {
                pool
            }

            val searched = if (searchQuery.isBlank()) {
                folderScoped
            } else {
                val q = searchQuery.trim().lowercase(Locale.US)
                folderScoped.filter {
                    it.displayTitle.lowercase(Locale.US).contains(q) ||
                            it.title.lowercase(Locale.US).contains(q) ||
                            it.folderName.lowercase(Locale.US).contains(q) ||
                            it.extensionLabel.lowercase(Locale.US).contains(q) ||
                            it.dynamicRangeTag.lowercase(Locale.US).contains(q)
                }
            }
            return applySort(searched)
        }

    val displayedFolders: List<FolderItem>
        get() {
            val visible = allFolders.filter { folder ->
                folder.name.trim().lowercase(Locale.US) !in preferences.excludedFolders
            }
            if (searchQuery.isBlank()) return visible
            val q = searchQuery.trim().lowercase(Locale.US)
            return visible.filter {
                it.name.lowercase(Locale.US).contains(q) || it.relativePath.lowercase(Locale.US).contains(q)
            }
        }

    val continueWatchingVideo: VideoItem?
        get() = if (preferences.showContinueWatching) {
            visibleLibraryVideos.firstOrNull { it.hasResumePoint }
        } else {
            null
        }

    private fun applySort(items: List<VideoItem>): List<VideoItem> {
        val comparator = when (sortOption) {
            SortOption.DATE_ADDED -> compareBy<VideoItem> { it.dateAddedSeconds }
            SortOption.NAME -> compareBy<VideoItem> { it.displayTitle.lowercase(Locale.US) }
            SortOption.SIZE -> compareBy<VideoItem> { it.sizeBytes }
            SortOption.DURATION -> compareBy<VideoItem> { it.durationMs }
        }
        return if (sortAscending) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }
    }
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    val progressStore = PlaybackProgressStore(application)
    val preferencesStore = PlayerPreferencesStore(application)
    val repository = VideoRepository(application, progressStore)

    private val _uiState = MutableStateFlow(
        LibraryUiState(preferences = preferencesStore.preferences.value)
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesStore.preferences.collect { prefs ->
                _uiState.update { state ->
                    val filteredVideos = if (prefs.hideShortClips) {
                        state.allVideos.filterNot { it.isShortClipOrGif }
                    } else {
                        state.allVideos
                    }
                    val recomputedFolders = repository.groupIntoFolders(
                        videos = filteredVideos,
                        mergeDuplicates = prefs.mergeDuplicateFolders
                    )
                    state.copy(
                        preferences = prefs,
                        allFolders = recomputedFolders
                    )
                }
            }
        }
        refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val videos = repository.loadAllVideos()
            val prefs = preferencesStore.preferences.value
            val filteredForFolders = if (prefs.hideShortClips) {
                videos.filterNot { it.isShortClipOrGif }
            } else {
                videos
            }
            val folders = repository.groupIntoFolders(
                videos = filteredForFolders,
                mergeDuplicates = prefs.mergeDuplicateFolders
            )
            _uiState.update { state ->
                val updatedOpenedFolder = state.openedFolder?.let { current ->
                    folders.find { it.id == current.id || it.name.equals(current.name, ignoreCase = true) }
                }
                state.copy(
                    isLoading = false,
                    allVideos = videos,
                    allFolders = folders,
                    openedFolder = updatedOpenedFolder
                )
            }
        }
    }

    fun toggleGridView() {
        val next = !_uiState.value.preferences.isGridView
        preferencesStore.setGridView(next)
    }

    fun openFolder(folder: FolderItem) {
        _uiState.update {
            it.copy(
                openedFolder = folder,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun closeFolder() {
        _uiState.update {
            it.copy(
                openedFolder = null,
                isSearchActive = false,
                searchQuery = ""
            )
        }
    }

    fun toggleSearch() {
        _uiState.update {
            val nextActive = !it.isSearchActive
            it.copy(
                isSearchActive = nextActive,
                searchQuery = if (!nextActive) "" else it.searchQuery
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectSort(option: SortOption) {
        _uiState.update { state ->
            if (state.sortOption == option) {
                state.copy(sortAscending = !state.sortAscending)
            } else {
                val defaultAsc = option == SortOption.NAME
                state.copy(sortOption = option, sortAscending = defaultAsc)
            }
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(isSettingsOpen = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(isSettingsOpen = false) }
    }

    fun clearWatchHistory() {
        progressStore.clearAll()
        refreshLibrary()
    }

    fun inspectVideo(video: VideoItem) {
        _uiState.update {
            it.copy(
                inspectedVideo = video,
                inspectedDetails = null,
                isInspecting = true
            )
        }
        viewModelScope.launch {
            val details = repository.inspectVideoDetails(video)
            _uiState.update {
                if (it.inspectedVideo?.id == video.id) {
                    it.copy(inspectedDetails = details, isInspecting = false)
                } else {
                    it
                }
            }
        }
    }

    fun dismissInspector() {
        _uiState.update {
            it.copy(
                inspectedVideo = null,
                inspectedDetails = null,
                isInspecting = false
            )
        }
    }

    fun resetVideoProgress(video: VideoItem) {
        progressStore.clearPosition(video.uri.toString())
        dismissInspector()
        refreshLibrary()
    }

    fun resolveExternalUri(uri: Uri, onResolved: (VideoItem) -> Unit) {
        viewModelScope.launch {
            val item = repository.resolveSingleVideo(uri)
            onResolved(item)
        }
    }
}