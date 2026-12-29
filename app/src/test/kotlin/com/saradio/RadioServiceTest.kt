package com.saradio

import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RadioServiceTest {
    @Test
    fun everyStationHasReadableAudioAndArtwork() {
        assumeTrue("Station audio is not in git", File("../resources/radio-stations").isDirectory)
        val controller = Robolectric.buildService(RadioService::class.java).create()
        val player = controller.get().session.player
        val source = DefaultDataSource.Factory(controller.get()).createDataSource()

        assertEquals(Station.entries.size, player.mediaItemCount)
        for (index in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(index)
            for (uri in listOf(item.localConfiguration!!.uri, item.mediaMetadata.artworkUri!!)) {
                assertTrue("$uri", source.open(DataSpec(uri)) > 0)
                source.close()
            }
        }
        controller.destroy()
    }
}
