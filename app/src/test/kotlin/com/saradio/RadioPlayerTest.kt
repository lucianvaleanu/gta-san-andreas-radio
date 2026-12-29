package com.saradio

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** No audio is decoded here: ExoPlayer applies seeks, volume and play/pause to its visible state at once. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RadioPlayerTest {
    private val scope = TestScope()
    private val clock = BroadcastClock(epochStartMs = -50_000_000, now = { scope.currentTime })
    private val exo = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build().apply {
        setMediaItems(Station.entries.map { MediaItem.fromUri(Uri.parse("asset:///" + Uri.encode(it.asset))) })
    }
    private val sfx = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
    private val radio = RadioPlayer(exo, sfx, clock, scope, Random(1))

    @After
    fun release() {
        radio.release()
        sfx.release()
    }

    private fun assertLive(station: Station) {
        assertEquals(station.ordinal, exo.currentMediaItemIndex)
        assertEquals(clock.positionMs(station).toDouble(), exo.currentPosition.toDouble(), 50.0)
    }

    @Test
    fun playStartsMidBroadcast() {
        radio.play()
        assertTrue(exo.playWhenReady)
        assertLive(Station.PLAYBACK_FM)
    }

    @Test
    fun switchPlaysSfxThenEngagesAtTheLivePosition() {
        val switchedAt = clock.positionMs(Station.K_ROSE)
        radio.seekToNextMediaItem()
        assertTrue(sfx.playWhenReady)
        assertEquals(0f, exo.volume)

        scope.advanceTimeBy(SFX_DURATION_MS - 100)
        assertTrue("SFX lasts at least one full length", sfx.playWhenReady)
        scope.advanceTimeBy(2 * SFX_DURATION_MS + 200)
        assertFalse("SFX lasts at most three lengths", sfx.playWhenReady)
        assertEquals(1f, exo.volume)
        assertEquals(Station.K_ROSE.ordinal, exo.currentMediaItemIndex)
        val skipped = exo.currentPosition - switchedAt
        assertTrue("Skipped $skipped ms", skipped in SFX_DURATION_MS - 50..3 * SFX_DURATION_MS + 50)
    }

    @Test
    fun rapidSwitchesLeaveOnlyTheLastOne() {
        repeat(4) {
            radio.seekToNextMediaItem()
            scope.advanceTimeBy(200)
        }
        assertEquals(4, radio.switchGeneration)
        assertEquals(Station.SF_UR.ordinal, exo.currentMediaItemIndex)

        // 1.3 s after the last switch the earlier three must not have ended its SFX.
        scope.advanceTimeBy(SFX_DURATION_MS - 300)
        assertTrue(sfx.playWhenReady)
        assertEquals(0f, exo.volume)
        scope.advanceTimeBy(3 * SFX_DURATION_MS)
        assertFalse(sfx.playWhenReady)
        assertEquals(1f, exo.volume)
        assertEquals(Station.SF_UR.ordinal, exo.currentMediaItemIndex)
    }

    @Test
    fun wrapsAroundInBothDirections() {
        radio.seekToPreviousMediaItem()
        assertEquals(Station.WCTR.ordinal, exo.currentMediaItemIndex)
        radio.seekToNext()
        assertEquals(Station.PLAYBACK_FM.ordinal, exo.currentMediaItemIndex)
        radio.seekToPrevious()
        assertEquals(Station.WCTR.ordinal, exo.currentMediaItemIndex)
    }

    @Test
    fun pausingDuringASwitchStopsTheSfx() {
        radio.seekToNextMediaItem()
        radio.pause()
        assertFalse(sfx.playWhenReady)
        scope.advanceTimeBy(5 * SFX_DURATION_MS)
        scope.runCurrent()
        assertFalse(exo.playWhenReady)

        radio.play()
        assertLive(Station.K_ROSE)
        assertEquals(1f, exo.volume)
    }

    @Test
    fun cannotBeScrubbed() {
        assertFalse(radio.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))
    }
}
