package com.saradio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlin.math.abs
import kotlinx.coroutines.delay

private const val PEEK_MS = 2_000L
private val SwipeThreshold = 48.dp

private val Grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Offset of the peeked station: -1 previous, 1 next, 0 none. */
private const val NO_PEEK = 0

@Composable
fun RadioScreen(stationIndex: Int, onPrevious: () -> Unit, onNext: () -> Unit) {
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    var peek by rememberSaveable { mutableIntStateOf(NO_PEEK) }

    LaunchedEffect(stationIndex) {
        peek = NO_PEEK
    }
    LaunchedEffect(peek) {
        if (peek != NO_PEEK) {
            delay(PEEK_MS)
            peek = NO_PEEK
        }
    }

    val previousLabel = stringResource(R.string.previous_station)
    val nextLabel = stringResource(R.string.next_station)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val side = if (tap.x < size.width / 2) -1 else 1
                    peek = if (peek == side) NO_PEEK else side
                }
            }
            .pointerInput(Unit) {
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        if (abs(dragged) >= SwipeThreshold.toPx()) {
                            // Swipe left for the previous station, right for the next.
                            if (dragged < 0) previous() else next()
                        }
                    },
                ) { _, amount -> dragged += amount }
            }
            // Gestures alone would leave TalkBack users stuck on one station.
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(previousLabel) { previous(); true },
                    CustomAccessibilityAction(nextLabel) { next(); true },
                )
            }
            .safeDrawingPadding(),
    ) {
        // The peek logos only get the space beside the center logo, so the three can never overlap.
        val center = min(maxWidth * 0.5f, maxHeight * 0.65f)
        val side = min((maxWidth - center) / 2 - 16.dp, center * 0.6f)

        Crossfade(stationIndex, Modifier.align(Alignment.Center), label = "station") { index ->
            Logo(stationAt(index), center)
        }
        Peek(peek == -1, stationAt(stationIndex, -1), side, Modifier.align(Alignment.CenterStart))
        Peek(peek == 1, stationAt(stationIndex, 1), side, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun Peek(visible: Boolean, station: Station, size: Dp, modifier: Modifier) {
    AnimatedVisibility(visible, modifier.padding(horizontal = 8.dp), enter = fadeIn(), exit = fadeOut()) {
        Logo(station, size, dimmed = true)
    }
}

@Composable
private fun Logo(station: Station, size: Dp, dimmed: Boolean = false) {
    Image(
        painter = painterResource(station.logo),
        contentDescription = station.displayName,
        modifier = Modifier.size(size),
        alpha = if (dimmed) 0.45f else 1f,
        colorFilter = if (dimmed) Grayscale else null,
    )
}
