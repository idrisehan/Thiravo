package com.thiravo.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thiravo.player.ui.theme.MutedGray
import com.thiravo.player.ui.theme.OffWhite
import com.thiravo.player.ui.theme.OledBlack
import com.thiravo.player.ui.theme.PureWhite
import com.thiravo.player.ui.theme.SubtleGray
import com.thiravo.player.ui.theme.SurfaceDark
import com.thiravo.player.ui.theme.SurfaceElevated

@Composable
fun ThiravoBrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .background(SurfaceElevated, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Thiravo",
            tint = PureWhite,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun MinimalFolderGlyph(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .background(SurfaceDark, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = OffWhite,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
fun SpecTag(
    text: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return
    Box(
        modifier = modifier
            .background(SurfaceElevated, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = if (highlighted) PureWhite else OffWhite,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
fun MonochromeFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) PureWhite else SurfaceElevated
    ) {
        Text(
            text = label,
            color = if (selected) OledBlack else OffWhite,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun EmptyLibraryState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.VideoLibrary,
            contentDescription = null,
            tint = MutedGray,
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            color = PureWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = MutedGray,
            fontSize = 12.sp
        )
    }
}

@Composable
fun ThiravoScrubBar(
    progressFraction: Float,
    bufferedFraction: Float = 0f,
    onScrubFraction: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progressFraction) }

    val latestOnScrub by rememberUpdatedState(onScrubFraction)
    val latestOnFinished by rememberUpdatedState(onScrubFinished)

    val activeFraction = if (isDragging) dragFraction else progressFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    latestOnScrub(fraction)
                    latestOnFinished(fraction)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        latestOnScrub(dragFraction)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        latestOnScrub(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackHeight = if (isDragging) 4.5.dp.toPx() else 3.dp.toPx()
            val thumbRadius = if (isDragging) 7.5.dp.toPx() else 5.5.dp.toPx()
            val centerY = size.height / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = SubtleGray.copy(alpha = 0.7f),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            val bufWidth = size.width * bufferedFraction.coerceIn(0f, 1f)
            if (bufWidth > 0f) {
                drawRoundRect(
                    color = MutedGray.copy(alpha = 0.45f),
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(bufWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            val activeWidth = size.width * activeFraction
            if (activeWidth > 0f) {
                drawRoundRect(
                    color = PureWhite,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(activeWidth, centerY)
            )
            drawCircle(
                color = PureWhite,
                radius = thumbRadius,
                center = Offset(activeWidth, centerY)
            )
        }
    }
}