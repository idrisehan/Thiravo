package com.thiravo.player.player.gesture

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thiravo.player.ui.theme.GlassSurfaceHigh
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SubtleGray
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActiveGestureMode {
    NONE,
    SEEK,
    BRIGHTNESS,
    VOLUME
}

@Composable
fun PlayerGestureOverlay(
    isLocked: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    onSingleTap: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    enableSwipeGestures: Boolean = true,
    enableHorizontalScrub: Boolean = true,
    doubleTapSeekMs: Long = 10_000L,
    boostSpeed: Float = 2.0f,
    zoomScale: Float = 1.0f,
    initialBrightness: Float = -1f,
    onBrightnessChange: (Float) -> Unit = {},
    onZoomChange: (Float) -> Unit = {},
    onPanChange: (Float, Float) -> Unit = { _, _ -> },
    onLongPressSpeedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    val currentZoomState by rememberUpdatedState(zoomScale)
    val onBrightnessChangeState by rememberUpdatedState(onBrightnessChange)
    val onZoomChangeState by rememberUpdatedState(onZoomChange)
    val onPanChangeState by rememberUpdatedState(onPanChange)
    val onLongPressState by rememberUpdatedState(onLongPressSpeedChange)

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var gestureMode by remember { mutableStateOf(ActiveGestureMode.NONE) }

    // Brightness state (0f..1f), initialized from saved player preference if available
    var brightnessFraction by remember {
        mutableFloatStateOf(
            if (initialBrightness in 0.01f..1.0f) {
                initialBrightness
            } else {
                readInitialBrightness(activity, context)
            }
        )
    }

    LaunchedEffect(initialBrightness) {
        if (gestureMode != ActiveGestureMode.BRIGHTNESS && initialBrightness in 0.01f..1.0f) {
            brightnessFraction = initialBrightness
        }
    }

    // Volume state (0f..1f)
    var volumeFraction by remember {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf(current.toFloat() / maxVolume.toFloat())
    }

    // Horizontal scrub state
    var seekStartPosMs by remember { mutableLongStateOf(0L) }
    var seekPreviewPosMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }

    // Double-tap visual feedback
    var doubleTapText by remember { mutableStateOf<String?>(null) }
    var doubleTapForward by remember { mutableStateOf(true) }
    var doubleTapTriggerId by remember { mutableIntStateOf(0) }

    // Long-press 2x speed boost & pinch-to-zoom feedback
    var isSpeedBoosting by remember { mutableStateOf(false) }
    var isPinching by remember { mutableStateOf(false) }

    LaunchedEffect(doubleTapTriggerId) {
        if (doubleTapTriggerId > 0) {
            delay(650L)
            doubleTapText = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            // Finger-release & multi-touch pinch-to-zoom tracker
            .pointerInput(isLocked) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }

                        if (pressedCount == 0) {
                            if (isSpeedBoosting) {
                                isSpeedBoosting = false
                                onLongPressState(false)
                            }
                            if (isPinching) {
                                isPinching = false
                            }
                            break
                        }

                        if (!isLocked && pressedCount >= 2) {
                            val zoomFactor = event.calculateZoom()
                            val panOffset = event.calculatePan()
                            if (abs(zoomFactor - 1f) > 0.005f || panOffset != androidx.compose.ui.geometry.Offset.Zero) {
                                isPinching = true
                                gestureMode = ActiveGestureMode.NONE
                                if (isSpeedBoosting) {
                                    isSpeedBoosting = false
                                    onLongPressState(false)
                                }
                                val nextZoom = (currentZoomState * zoomFactor).coerceIn(1.0f, 3.0f)
                                onZoomChangeState(nextZoom)
                                if (nextZoom > 1.01f) {
                                    onPanChangeState(panOffset.x, panOffset.y)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }
            // Single tap, double-tap seek, and long-press 2.0x speed boost
            .pointerInput(isLocked, doubleTapSeekMs) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onLongPress = {
                        if (!isLocked && !isPinching && gestureMode == ActiveGestureMode.NONE) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isSpeedBoosting = true
                            onLongPressState(true)
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) {
                            onSingleTap()
                            return@detectTapGestures
                        }
                        val width = containerSize.width.coerceAtLeast(1)
                        val skipSeconds = (doubleTapSeekMs / 1000L).coerceAtLeast(1L)
                        if (offset.x < width * 0.42f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeekBy(-doubleTapSeekMs)
                            doubleTapForward = false
                            doubleTapText = "-${skipSeconds}s"
                            doubleTapTriggerId++
                        } else if (offset.x > width * 0.58f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeekBy(doubleTapSeekMs)
                            doubleTapForward = true
                            doubleTapText = "+${skipSeconds}s"
                            doubleTapTriggerId++
                        } else {
                            onSingleTap()
                        }
                    }
                )
            }
            // Single-finger horizontal seek & vertical brightness/volume swipes
            .pointerInput(isLocked, durationMs) {
                if (isLocked) return@pointerInput
                var startX = 0f
                var cumulativeDx = 0f
                var cumulativeDy = 0f
                var lastStepBucket = -1

                detectDragGestures(
                    onDragStart = { offset ->
                        startX = offset.x
                        cumulativeDx = 0f
                        cumulativeDy = 0f
                        lastStepBucket = -1
                        gestureMode = ActiveGestureMode.NONE
                        seekStartPosMs = currentPositionMs
                        seekPreviewPosMs = currentPositionMs
                        seekDeltaMs = 0L
                        val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        volumeFraction = currentVol.toFloat() / maxVolume.toFloat()
                    },
                    onDrag = { change, dragAmount ->
                        if (isPinching || isSpeedBoosting) return@detectDragGestures
                        change.consume()
                        cumulativeDx += dragAmount.x
                        cumulativeDy += dragAmount.y

                        val width = containerSize.width.coerceAtLeast(1).toFloat()
                        val height = containerSize.height.coerceAtLeast(1).toFloat()

                        if (gestureMode == ActiveGestureMode.NONE) {
                            if (abs(cumulativeDx) > 24f || abs(cumulativeDy) > 24f) {
                                gestureMode = if (abs(cumulativeDx) > abs(cumulativeDy)) {
                                    if (enableHorizontalScrub) ActiveGestureMode.SEEK else ActiveGestureMode.NONE
                                } else if (!enableSwipeGestures) {
                                    ActiveGestureMode.NONE
                                } else if (startX < width * 0.5f) {
                                    ActiveGestureMode.BRIGHTNESS
                                } else {
                                    ActiveGestureMode.VOLUME
                                }
                            }
                        }

                        when (gestureMode) {
                            ActiveGestureMode.SEEK -> {
                                if (durationMs > 0L) {
                                    val scrubRangeMs = minOf(durationMs, 90_000L).coerceAtLeast(15_000L)
                                    val delta = ((cumulativeDx / width) * scrubRangeMs).toLong()
                                    val target = (seekStartPosMs + delta).coerceIn(0L, durationMs)
                                    seekPreviewPosMs = target
                                    seekDeltaMs = target - seekStartPosMs
                                }
                            }

                            ActiveGestureMode.BRIGHTNESS -> {
                                val deltaFraction = -dragAmount.y / (height * 0.65f)
                                brightnessFraction = (brightnessFraction + deltaFraction).coerceIn(0.01f, 1.0f)
                                val bucket = (brightnessFraction * 10).roundToInt()
                                if (bucket != lastStepBucket) {
                                    lastStepBucket = bucket
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                activity?.window?.let { window ->
                                    val params = window.attributes
                                    params.screenBrightness = brightnessFraction
                                    window.attributes = params
                                }
                                onBrightnessChangeState(brightnessFraction)
                            }

                            ActiveGestureMode.VOLUME -> {
                                val deltaFraction = -dragAmount.y / (height * 0.65f)
                                volumeFraction = (volumeFraction + deltaFraction).coerceIn(0f, 1f)
                                val bucket = (volumeFraction * 10).roundToInt()
                                if (bucket != lastStepBucket) {
                                    lastStepBucket = bucket
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                val targetIndex = (volumeFraction * maxVolume).roundToInt()
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
                            }

                            ActiveGestureMode.NONE -> Unit
                        }
                    },
                    onDragEnd = {
                        if (gestureMode == ActiveGestureMode.SEEK && durationMs > 0L) {
                            onSeekTo(seekPreviewPosMs)
                        }
                        gestureMode = ActiveGestureMode.NONE
                    },
                    onDragCancel = {
                        gestureMode = ActiveGestureMode.NONE
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Top Long-Press Speed Boost Pill
        AnimatedVisibility(
            visible = isSpeedBoosting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GlassSurfaceHigh
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${boostSpeed}x Speed",
                        color = PureWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Pinch-to-Zoom Pill
        AnimatedVisibility(
            visible = isPinching,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val zoomPct = (zoomScale * 100f).roundToInt()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GlassSurfaceHigh,

            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$zoomPct%",
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Double-Tap Seek Pill
        AnimatedVisibility(
            visible = doubleTapText != null && gestureMode == ActiveGestureMode.NONE && !isPinching,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GlassSurfaceHigh,

            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (doubleTapForward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = doubleTapText.orEmpty(),
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Active Drag HUD Pill (Seek / Brightness / Volume)
        when (gestureMode) {
            ActiveGestureMode.SEEK -> {
                val sign = if (seekDeltaMs >= 0L) "+" else "-"
                val deltaFormatted = "$sign${formatGestureTime(abs(seekDeltaMs))}"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurfaceHigh,

                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatGestureTime(seekPreviewPosMs),
                            color = PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "[$deltaFormatted]",
                            color = MutedGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            ActiveGestureMode.BRIGHTNESS -> {
                val pct = (brightnessFraction * 100).roundToInt()
                LevelIndicatorPill(
                    icon = if (pct > 45) Icons.Rounded.BrightnessHigh else Icons.Rounded.BrightnessLow,
                    label = "Brightness",
                    fraction = brightnessFraction,
                    percentText = "$pct%"
                )
            }

            ActiveGestureMode.VOLUME -> {
                val pct = (volumeFraction * 100).roundToInt()
                LevelIndicatorPill(
                    icon = if (pct == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Volume",
                    fraction = volumeFraction,
                    percentText = "$pct%"
                )
            }

            ActiveGestureMode.NONE -> Unit
        }
    }
}

@Composable
private fun LevelIndicatorPill(
    icon: ImageVector,
    label: String,
    fraction: Float,
    percentText: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GlassSurfaceHigh,

    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(4.dp)
                    .background(SubtleGray, RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .width((96f * fraction.coerceIn(0f, 1f)).dp)
                        .height(4.dp)
                        .background(PureWhite, RoundedCornerShape(2.dp))
                )
            }
            Text(
                text = percentText,
                color = PureWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(36.dp)
            )
        }
    }
}

private fun readInitialBrightness(activity: Activity?, context: Context): Float {
    val windowVal = activity?.window?.attributes?.screenBrightness ?: -1f
    if (windowVal in 0f..1f) return windowVal
    return runCatching {
        val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        (sys / 255f).coerceIn(0.05f, 1f)
    }.getOrDefault(0.5f)
}

private fun formatGestureTime(ms: Long): String {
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