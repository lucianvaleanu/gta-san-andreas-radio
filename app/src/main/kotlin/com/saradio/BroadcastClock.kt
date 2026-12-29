package com.saradio

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlin.random.Random

/**
 * Every station has been looping since [epochStartMs]. Nothing has to run for a station to advance:
 * its position is derived from the wall clock whenever it is needed.
 */
class BroadcastClock(
    private val epochStartMs: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    // floorMod: the position stays valid even if the user sets the clock to before the epoch.
    fun positionMs(station: Station): Long = Math.floorMod(now() - epochStartMs, station.durationMs)

    companion object {
        private const val KEY_EPOCH = "epochStartMs"
        private const val DAY_MS = 86_400_000L

        /**
         * On first launch the epoch is placed at a random moment 30 to 365 days ago. Station durations
         * differ, so that alone puts each station at its own offset.
         */
        fun load(prefs: SharedPreferences): BroadcastClock {
            if (!prefs.contains(KEY_EPOCH)) {
                val age = Random.nextLong(30 * DAY_MS, 365 * DAY_MS)
                prefs.edit { putLong(KEY_EPOCH, System.currentTimeMillis() - age) }
            }
            return BroadcastClock(prefs.getLong(KEY_EPOCH, 0))
        }
    }
}
