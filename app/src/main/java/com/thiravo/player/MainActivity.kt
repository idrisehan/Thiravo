package com.thiravo.player

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thiravo.player.player.engine.ThiravoPlayerManager
import com.thiravo.player.ui.library.LibraryScreen
import com.thiravo.player.ui.library.LibraryViewModel
import com.thiravo.player.ui.player.PlayerScreen
import com.thiravo.player.ui.player.PlayerToolsSheet
import com.thiravo.player.ui.player.TrackSelectorSheet
import com.thiravo.player.ui.theme.ThiravoTheme
import com.thiravo.player.util.VideoPermissionGate

class MainActivity : ComponentActivity() {

    private var playerManagerRef: ThiravoPlayerManager? = null

    private val isPlayerOpenState = mutableStateOf(false)
    private val isInPipModeState = mutableStateOf(false)
    private val pendingExternalUriState = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractExternalUri(intent)

        setContent {
            ThiravoTheme {
                val vm: LibraryViewModel = viewModel()
                val playerManager = remember {
                    ThiravoPlayerManager(
                        context = applicationContext,
                        progressStore = vm.progressStore,
                        preferencesStore = vm.preferencesStore
                    ).also {
                        playerManagerRef = it
                    }
                }

                var showTracksSheet by remember { mutableStateOf(false) }
                var showToolsSheet by remember { mutableStateOf(false) }

                DisposableEffect(Unit) {
                    onDispose {
                        playerManager.release()
                        playerManagerRef = null
                    }
                }

                // Launch external video immediately if opened from Telegram / File Manager
                LaunchedEffect(pendingExternalUriState.value) {
                    val uri = pendingExternalUriState.value ?: return@LaunchedEffect
                    pendingExternalUriState.value = null
                    vm.resolveExternalUri(uri) { videoItem ->
                        playerManager.playPlaylist(videoItem, listOf(videoItem))
                        isPlayerOpenState.value = true
                    }
                }

                if (isPlayerOpenState.value) {
                    PlayerScreen(
                        playerManager = playerManager,
                        isInPipMode = isInPipModeState.value,
                        isOverlayPanelOpen = showTracksSheet || showToolsSheet,
                        onEnterPip = { enterThiravoPipMode() },
                        onOpenTracksSheet = {
                            showToolsSheet = false
                            showTracksSheet = true
                        },
                        onOpenToolsSheet = {
                            showTracksSheet = false
                            showToolsSheet = true
                        },
                        onBack = {
                            showTracksSheet = false
                            showToolsSheet = false
                            playerManager.exoPlayer.pause()
                            playerManager.saveCurrentProgress()
                            isPlayerOpenState.value = false
                            vm.refreshLibrary()
                        }
                    )

                    if (showTracksSheet && !isInPipModeState.value) {
                        TrackSelectorSheet(
                            playerManager = playerManager,
                            onDismiss = { showTracksSheet = false }
                        )
                    }

                    if (showToolsSheet && !isInPipModeState.value) {
                        PlayerToolsSheet(
                            playerManager = playerManager,
                            onDismiss = { showToolsSheet = false }
                        )
                    }
                } else {
                    VideoPermissionGate {
                        LibraryScreen(
                            viewModel = vm,
                            onPlayVideo = { video, playlist ->
                                playerManager.playPlaylist(video, playlist)
                                isPlayerOpenState.value = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractExternalUri(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val manager = playerManagerRef
        val state = manager?.uiState?.value
        val autoPip = manager?.preferencesStore?.preferences?.value?.autoPipEnabled != false
        if (isPlayerOpenState.value &&
            autoPip &&
            state?.isPlaying == true &&
            state.isBackgroundAudioEnabled != true
        ) {
            enterThiravoPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        val keepPlayingInBackground = playerManagerRef?.uiState?.value?.isBackgroundAudioEnabled == true
        if (!isInPipModeState.value && !keepPlayingInBackground) {
            playerManagerRef?.exoPlayer?.pause()
            playerManagerRef?.saveCurrentProgress()
        }
    }

    private fun extractExternalUri(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                pendingExternalUriState.value = uri
            }
        }
    }

    private fun enterThiravoPipMode() {
        val state = playerManagerRef?.uiState?.value
        val w = state?.videoWidth ?: 16
        val h = state?.videoHeight ?: 9
        val aspectRatio = if (w > 0 && h > 0) {
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.42f, 2.38f)
            Rational((ratio * 1000).toInt(), 1000)
        } else {
            Rational(16, 9)
        }

        val params = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)
            .build()
        runCatching {
            enterPictureInPictureMode(params)
        }
    }
}