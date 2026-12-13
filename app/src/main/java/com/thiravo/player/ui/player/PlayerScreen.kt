package com.thiravo.player.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.thiravo.player.data.repository.PlayerOrientationMode
import com.thiravo.player.player.engine.SleepTimerOption
import com.thiravo.player.player.engine.ThiravoPlayerManager
import com.thiravo.player.player.gesture.PlayerGestureOverlay
import com.thiravo.player.ui.components.SpecTag
import com.thiravo.player.ui.components.ThiravoScrubBar
import com.thiravo.player.ui.theme.GlassBorder
import com.thiravo.player.ui.theme.GlassSurfaceHigh
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.OffWhite
import com.thiravo.player.ui.theme.OledBlack
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SubtleGray
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerManager: ThiravoPlayerManager,
    isInPipMode: Boolean,
    isOverlayPanelOpen: Boolean = false,
    onEnterPip: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onBack: () -> Unit
) {
    val state by playerManager.uiState.collectAsState()
    val prefs by playerManager.preferencesStore.preferences.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    // Automatically match landscape or portrait orientation to the playing video
    LaunchedEffect(
        prefs.orientationMode,
        state.currentVideo?.id,
        state.videoWidth,
        state.videoHeight
    ) {
        val w = if (state.videoWidth > 0) state.videoWidth else (state.currentVideo?.width ?: 0)
        val h = if (state.videoHeight > 0) state.videoHeight else (state.currentVideo?.height ?: 0)
        activity?.requestedOrientation = when (prefs.orientationMode) {
            PlayerOrientationMode.AUTO_VIDEO -> {
                if (w > 0 && h > 0 && h > w) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
            PlayerOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            PlayerOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            PlayerOrientationMode.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(prefs.autoplayNext) {
        playerManager.exoPlayer.pauseAtEndOfMediaItems = !prefs.autoplayNext
    }

    // Restore saved player brightness on open, while leaving Home screen at system brightness on exit
    LaunchedEffect(prefs.savedPlayerBrightness) {
        if (prefs.savedPlayerBrightness in 0.01f..1.0f) {
            activity?.window?.let { window ->
                val params = window.attributes
                if (params.screenBrightness != prefs.savedPlayerBrightness) {
                    params.screenBrightness = prefs.savedPlayerBrightness
                    window.attributes = params
                }
            }
        }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            playerManager.saveCurrentProgress()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.attributes = window?.attributes?.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, interactionTick, isScrubbing, isOverlayPanelOpen) {
        if (controlsVisible && state.isPlaying && !isScrubbing && !isOverlayPanelOpen) {
            delay(3500L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (isLocked) {
            controlsVisible = true
            interactionTick++
        } else {
            playerManager.saveCurrentProgress()
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        // Video Surface with Pinch-to-Zoom & Live Subtitle Appearance
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = playerManager.exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { playerView ->
                if (playerView.player !== playerManager.exoPlayer) {
                    playerView.player = playerManager.exoPlayer
                }
                playerView.resizeMode = state.resizeMode.resizeMode
                playerView.subtitleView?.let { subView ->
                    subView.setFractionalTextSize(
                        SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * prefs.subtitleScale
                    )
                    subView.setBottomPaddingFraction(
                        (prefs.subtitleBottomPaddingDp / 360f).coerceIn(0.02f, 0.35f)
                    )
                    val bgAlpha = (prefs.subtitleBgOpacity * 255f).roundToInt().coerceIn(0, 255)
                    subView.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.argb(bgAlpha, 0, 0, 0),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            if (prefs.subtitleBold) android.graphics.Typeface.DEFAULT_BOLD else null
                        )
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = state.zoomScale
                    scaleY = state.zoomScale
                    translationX = state.panOffsetX
                    translationY = state.panOffsetY
                }
        )

        // Buffering Spinner
        if (state.isBuffering && state.errorMessage == null) {
            CircularProgressIndicator(
                color = PureWhite,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.Center)
            )
        }

        // Error Banner
        state.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = GlassSurfaceHigh,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Playback Error",
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = err,
                        color = MutedGray,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Multi-Touch Gesture Overlay
        if (!isInPipMode) {
            PlayerGestureOverlay(
                isLocked = isLocked,
                currentPositionMs = state.currentPositionMs,
                durationMs = state.durationMs,
                enableSwipeGestures = prefs.enableSwipeGestures,
                enableHorizontalScrub = prefs.enableHorizontalScrub,
                doubleTapSeekMs = prefs.doubleTapSeekSeconds * 1000L,
                boostSpeed = prefs.longPressBoostSpeed,
                zoomScale = state.zoomScale,
                initialBrightness = prefs.savedPlayerBrightness,
                onBrightnessChange = { newBrightness ->
                    playerManager.preferencesStore.setSavedPlayerBrightness(newBrightness)
                },
                onZoomChange = { playerManager.setZoomScale(it) },
                onPanChange = { dx, dy -> playerManager.updatePanOffset(dx, dy) },
                onLongPressSpeedChange = { active ->
                    playerManager.setSpeedBoostActive(active, prefs.longPressBoostSpeed)
                },
                onSingleTap = {
                    controlsVisible = !controlsVisible
                    if (controlsVisible) interactionTick++
                },
                onSeekBy = { delta ->
                    playerManager.seekBy(delta)
                    interactionTick++
                },
                onSeekTo = { target ->
                    playerManager.seekTo(target)
                    interactionTick++
                }
            )
        }

        // Theater-Grade Compact Frosted HUD
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = controlsVisible && !isOverlayPanelOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(16.dp)
                    ) {
                        Surface(
                            onClick = {
                                isLocked = false
                                interactionTick++
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = GlassSurfaceHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Unlock",
                                    tint = PureWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Locked • Tap to Unlock",
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Top Gradient & Compact Title Header
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(OledBlack.copy(alpha = 0.82f), Color.Transparent)
                                    )
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        playerManager.saveCurrentProgress()
                                        onBack()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = state.currentVideo?.displayTitle ?: "Thiravo",
                                        color = PureWhite,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SpecTag(
                                            text = if (state.preferSoftwareDecoder) "SW" else "HW",
                                            highlighted = state.preferSoftwareDecoder
                                        )
                                        if (state.codecBadge.isNotBlank()) {
                                            SpecTag(text = state.codecBadge)
                                        }
                                        if (state.volumeBoostPercent > 100) {
                                            SpecTag(
                                                text = "BOOST ${state.volumeBoostPercent}%",
                                                highlighted = true
                                            )
                                        }
                                        if (state.isBackgroundAudioEnabled) {
                                            Icon(
                                                imageVector = Icons.Rounded.Headphones,
                                                contentDescription = "Background Audio Active",
                                                tint = PureWhite,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        interactionTick++
                                        onEnterPip()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "Picture in Picture",
                                        tint = PureWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        interactionTick++
                                        val isLandscape = (activity?.resources?.configuration?.orientation
                                                == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                                        activity?.requestedOrientation = if (isLandscape) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ScreenRotation,
                                        contentDescription = "Rotate Screen",
                                        tint = PureWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Active Utility Status Pills (Zoom Reset / Sleep Timer / A-B Loop)
                            if (state.zoomScale > 1.02f ||
                                state.sleepTimerOption != SleepTimerOption.OFF ||
                                state.loopStartMs != null
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (state.zoomScale > 1.02f) {
                                        StatusPillButton(
                                            icon = Icons.Rounded.ZoomOutMap,
                                            label = "Reset ${(state.zoomScale * 100).roundToInt()}%",
                                            onClick = {
                                                playerManager.resetZoom()
                                                interactionTick++
                                            }
                                        )
                                    }

                                    if (state.sleepTimerOption != SleepTimerOption.OFF) {
                                        val label = if (state.sleepTimerOption == SleepTimerOption.END_OF_VIDEO) {
                                            "Sleep: End"
                                        } else {
                                            "Sleep: ${formatPlayerTime(state.sleepRemainingMs)}"
                                        }
                                        StatusPillButton(
                                            icon = Icons.Rounded.Bedtime,
                                            label = label,
                                            onClick = {
                                                playerManager.setSleepTimer(SleepTimerOption.OFF)
                                                interactionTick++
                                            }
                                        )
                                    }

                                    if (state.loopStartMs != null) {
                                        val loopText = if (state.loopEndMs != null) {
                                            "A-B Loop"
                                        } else {
                                            "Point A Set"
                                        }
                                        StatusPillButton(
                                            icon = Icons.Rounded.Repeat,
                                            label = loopText,
                                            onClick = {
                                                playerManager.clearAbLoop()
                                                interactionTick++
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Frosted-Glass Center Transport Controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    playerManager.skipPrevious()
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    tint = PureWhite.copy(alpha = 0.9f),
                                    modifier = Modifier.size(23.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    playerManager.seekBy(-(prefs.doubleTapSeekSeconds * 1000L))
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Rewind",
                                    tint = PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(GlassSurfaceHigh)
                                    .clickable {
                                        interactionTick++
                                        playerManager.togglePlayPause()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = PureWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    playerManager.seekBy(prefs.doubleTapSeekSeconds * 1000L)
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "Forward",
                                    tint = PureWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    playerManager.skipNext()
                                },
                                enabled = state.hasNext,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    tint = if (state.hasNext) PureWhite.copy(alpha = 0.9f) else SubtleGray,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }

                        // Bottom Razor Scrub Bar & Unified Floating Glass Dock
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, OledBlack.copy(alpha = 0.88f))
                                    )
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val totalDuration = state.durationMs.coerceAtLeast(1L)
                            val liveFraction = (state.currentPositionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
                            val activeFraction = if (isScrubbing) scrubFraction else liveFraction
                            val bufferedFraction = (state.bufferedPositionMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
                            val displayPosMs = if (isScrubbing) (scrubFraction * totalDuration).toLong() else state.currentPositionMs

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatPlayerTime(displayPosMs),
                                    color = PureWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                ThiravoScrubBar(
                                    progressFraction = activeFraction,
                                    bufferedFraction = bufferedFraction,
                                    onScrubFraction = { frac ->
                                        isScrubbing = true
                                        scrubFraction = frac
                                    },
                                    onScrubFinished = { frac ->
                                        playerManager.seekTo((frac * totalDuration).toLong())
                                        isScrubbing = false
                                        interactionTick++
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)
                                )
                                Text(
                                    text = formatPlayerTime(state.durationMs),
                                    color = MutedGray,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Unified Floating Glass Control Dock
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GlassSurfaceHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FrostedDockItem(
                                        icon = Icons.Rounded.LockOpen,
                                        label = "Lock",
                                        onClick = {
                                            isLocked = true
                                            interactionTick++
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FrostedDockItem(
                                        icon = Icons.Rounded.Speed,
                                        label = "${state.playbackSpeed}x",
                                        highlighted = state.playbackSpeed != 1.0f,
                                        onClick = {
                                            interactionTick++
                                            onOpenToolsSheet()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FrostedDockItem(
                                        icon = Icons.Rounded.Subtitles,
                                        label = "Tracks",
                                        highlighted = state.subtitleOffsetMs != 0L || state.volumeBoostPercent > 100,
                                        onClick = {
                                            interactionTick++
                                            onOpenTracksSheet()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FrostedDockItem(
                                        icon = Icons.Rounded.Tune,
                                        label = "Tools",
                                        highlighted = state.sleepTimerOption != SleepTimerOption.OFF || state.loopStartMs != null,
                                        onClick = {
                                            interactionTick++
                                            onOpenToolsSheet()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    FrostedDockItem(
                                        icon = Icons.Rounded.AspectRatio,
                                        label = state.resizeMode.label,
                                        onClick = {
                                            playerManager.cycleResizeMode()
                                            interactionTick++
                                        },
                                        modifier = Modifier.weight(1f)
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

@Composable
private fun FrostedDockItem(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) PureWhite else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) OledBlack else PureWhite,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = if (highlighted) OledBlack else OffWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = GlassSurfaceHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                color = PureWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}