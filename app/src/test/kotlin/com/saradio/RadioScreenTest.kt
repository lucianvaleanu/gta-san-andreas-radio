package com.saradio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xhdpi")
class RadioScreenTest {
    @get:Rule
    val compose = createComposeRule()
    private var station by mutableIntStateOf(Station.MASTER_SOUNDS_983.ordinal)

    private lateinit var view: View

    private fun show() = compose.setContent {
        view = LocalView.current
        RadioScreen(
            stationIndex = station,
            onPrevious = { station = stationAt(station, -1).ordinal },
            onNext = { station = stationAt(station, 1).ordinal },
        )
    }

    private fun tap(x: Float) = compose.onRoot().performTouchInput { click(percentOffset(x, 0.3f)) }

    private fun bounds(station: Station): Rect =
        compose.onNodeWithContentDescription(station.displayName).fetchSemanticsNode().boundsInRoot

    private fun checkPeeks(name: String) {
        show()
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val center = bounds(Station.MASTER_SOUNDS_983)

        tap(0.1f)
        val left = bounds(Station.K_JAH_WEST)
        assertTrue(left.left >= root.left && left.right <= center.left)
        save("$name-previous")

        tap(0.9f)
        val right = bounds(Station.WCTR)
        assertTrue(right.left >= center.right && right.right <= root.right)
        compose.onNodeWithContentDescription(Station.K_JAH_WEST.displayName).assertDoesNotExist()
        save("$name-next")

        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithContentDescription(Station.WCTR.displayName).assertDoesNotExist()
    }

    private fun save(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val image = compose.runOnIdle {
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun peeksInPortrait() = checkPeeks("portrait")

    @Test
    @Config(qualifiers = "w851dp-h393dp-land-xhdpi")
    fun peeksInLandscape() = checkPeeks("landscape")

    @Test
    fun swipesChangeStation() {
        show()
        compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(Station.K_JAH_WEST.ordinal, station)
        compose.onRoot().performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertEquals(Station.MASTER_SOUNDS_983.ordinal, station)
    }
}
