package com.saradio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Length of `res/raw/changeradio.mp3`; `StationTest` checks it against the file. */
const val SFX_DURATION_MS = 1_411L

private const val FADE_STEPS = 8
private const val FADE_STEP_MS = 10L

/**
 * The player exposed to the media session. [exo] holds one looping item per station, and every way of
 * changing station (swipe, notification, headset) arrives here as a seek.
 *
 * While the tuning sound plays on [sfx], [exo] already runs the target station at volume 0. The session
 * therefore stays "playing" and keeps audio focus and foreground status through the transition.
 *
 * Everything runs on the main thread, so cancelling [switchJob] is enough to retire a stale switch.
 */
@OptIn(UnstableApi::class)
class RadioPlayer(
    private val exo: ExoPlayer,
    private val sfx: ExoPlayer,
    private val clock: BroadcastClock,
    private val scope: CoroutineScope,
    private val random: Random = Random,
    private val onStationChanged: (index: Int) -> Unit = {},
) : ForwardingSimpleBasePlayer(exo) {

    var switchGeneration = 0L
        private set
    private var switchJob: Job? = null

    init {
        exo.repeatMode = Player.REPEAT_MODE_ONE
        sfx.repeatMode = Player.REPEAT_MODE_ONE
        exo.addListener(object : Player.Listener {
            // Paused by the user, a lost audio focus or an unplugged headset.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) endSwitch()
            }

            // Interrupted by a call, and resumed after it: the broadcast went on in the meantime.
            override fun onPlaybackSuppressionReasonChanged(reason: Int) {
                endSwitch()
                if (reason == Player.PLAYBACK_SUPPRESSION_REASON_NONE) seekToLive()
            }
        })
    }

    override fun getState(): State {
        val state = super.getState()
        return state.buildUpon()
            // Makes next/previous wrap around. Each station itself loops, through exo's own repeat mode.
            .setRepeatMode(Player.REPEAT_MODE_ALL)
            // "Previous" must always change station, never restart the current one.
            .setMaxSeekToPreviousPositionMs(Long.MAX_VALUE)
            .setAvailableCommands(
                state.availableCommands.buildUpon()
                    .addAll(
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                        Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    )
                    // Live radio cannot be scrubbed, and the stations are fixed.
                    .removeAll(
                        Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_BACK,
                        Player.COMMAND_SEEK_FORWARD,
                        Player.COMMAND_SET_MEDIA_ITEM,
                        Player.COMMAND_CHANGE_MEDIA_ITEMS,
                        Player.COMMAND_SET_REPEAT_MODE,
                        Player.COMMAND_SET_SHUFFLE_MODE,
                        Player.COMMAND_SET_SPEED_AND_PITCH,
                        Player.COMMAND_SET_VOLUME,
                    )
                    .build(),
            )
            .build()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        if (mediaItemIndex != C.INDEX_UNSET) switchTo(mediaItemIndex)
        return Futures.immediateVoidFuture()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady && !exo.playWhenReady) {
            seekToLive()
            exo.prepare()
        }
        return super.handleSetPlayWhenReady(playWhenReady)
    }

    private fun switchTo(index: Int) {
        endSwitch()
        val generation = ++switchGeneration
        exo.volume = 0f
        exo.seekTo(index, clock.positionMs(stationAt(index)))
        exo.prepare()
        exo.play()
        onStationChanged(index)

        // Mid-call: stay silent. The station starts live once the call ends.
        if (exo.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
            exo.volume = 1f
            return
        }

        sfx.volume = 1f
        sfx.play()
        switchJob = scope.launch {
            delay(random.nextLong(SFX_DURATION_MS, 3 * SFX_DURATION_MS + 1) - FADE_STEPS * FADE_STEP_MS)
            for (step in FADE_STEPS - 1 downTo 0) {
                sfx.volume = step / FADE_STEPS.toFloat()
                delay(FADE_STEP_MS)
            }
            if (generation != switchGeneration) return@launch
            seekToLive()
            endSwitch()
        }
    }

    /** Silences the tuning sound and hands the output back to the station. */
    private fun endSwitch() {
        switchJob?.cancel()
        switchJob = null
        sfx.pause()
        sfx.seekTo(0)
        exo.volume = 1f
    }

    private fun seekToLive() {
        val index = exo.currentMediaItemIndex
        exo.seekTo(index, clock.positionMs(stationAt(index)))
    }
}
