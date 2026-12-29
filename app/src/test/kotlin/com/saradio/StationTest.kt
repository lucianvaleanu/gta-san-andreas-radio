package com.saradio

import java.io.DataInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class StationTest {
    private val resources = File("../resources")

    @Test
    fun durationsMatchTheAudioFiles() {
        val folder = File(resources, "radio-stations")
        assumeTrue("Station audio is not in git", folder.isDirectory)
        assertEquals(Station.entries.map { it.asset }, folder.list()!!.sorted())
        for (station in Station.entries) {
            val actual = mp3DurationMs(File(folder, station.asset))
            assertEquals(station.asset, station.durationMs.toDouble(), actual.toDouble(), 100.0)
        }
        assertEquals(SFX_DURATION_MS.toDouble(), mp3DurationMs(File("src/main/res/raw/changeradio.mp3")).toDouble(), 100.0)
    }

    @Test
    fun stationsWrapAround() {
        assertEquals(Station.WCTR, stationAt(0, -1))
        assertEquals(Station.PLAYBACK_FM, stationAt(Station.entries.lastIndex, 1))
    }

    @Test
    fun clockAdvancesAndWraps() {
        var now = 1_000L
        val clock = BroadcastClock(epochStartMs = 1_000, now = { now })
        val length = Station.K_ROSE.durationMs
        assertEquals(0, clock.positionMs(Station.K_ROSE))
        now += length + 5_000
        assertEquals(5_000, clock.positionMs(Station.K_ROSE))
        now = 0 // Device clock moved to before the epoch.
        assertEquals(length - 1_000, clock.positionMs(Station.K_ROSE))
    }

    /** Frame count from the Xing/Info header, for the 48 kHz MPEG-1 Layer III files used here. */
    private fun mp3DurationMs(file: File): Long = DataInputStream(file.inputStream().buffered()).use { input ->
        input.mark(10)
        val id3 = ByteArray(10).also(input::readFully)
        if (String(id3, 0, 3) == "ID3") {
            input.skipNBytes(id3.drop(6).fold(0L) { size, byte -> (size shl 7) or byte.toLong() })
        } else {
            input.reset()
        }
        input.skipNBytes(4 + 32) // Frame header, stereo side info.
        val tag = String(ByteArray(4).also(input::readFully))
        check(tag == "Xing" || tag == "Info") { "$file has no Xing header" }
        input.readInt() // Flags.
        input.readInt() * 1_152L * 1_000 / 48_000
    }
}
