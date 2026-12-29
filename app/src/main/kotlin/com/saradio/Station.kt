package com.saradio

import androidx.annotation.DrawableRes

/** [durationMs] is precomputed from the MP3's Xing header; `StationTest` checks it against the file. */
enum class Station(
    val displayName: String,
    val asset: String,
    @DrawableRes val logo: Int,
    val durationMs: Long,
) {
    PLAYBACK_FM("Playback FM", "01 - Playback FM.mp3", R.drawable.logo_playback_fm, 2_866_473),
    K_ROSE("K-Rose", "02 - K-Rose.mp3", R.drawable.logo_k_rose, 2_938_413),
    K_DST("K-DST", "03 - K-DST.mp3", R.drawable.logo_k_dst, 4_138_513),
    BOUNCE_FM("Bounce FM", "04 - Bounce FM.mp3", R.drawable.logo_bounce_fm, 4_081_993),
    SF_UR("SF-UR", "05 - SF-UR.mp3", R.drawable.logo_sf_ur, 4_084_813),
    RADIO_LOS_SANTOS("Radio Los Santos", "06 - Radio Los Santos.mp3", R.drawable.logo_radio_los_santos, 3_820_473),
    RADIO_X("Radio X", "07 - Radio X.mp3", R.drawable.logo_radio_x, 3_468_313),
    CSR_1039("CSR 103.9", "08 - CSR 103.9.mp3", R.drawable.logo_csr_1039, 2_870_173),
    K_JAH_WEST("K-JAH West", "09 - K-JAH West.mp3", R.drawable.logo_k_jah_west, 3_653_793),
    MASTER_SOUNDS_983("Master Sounds 98.3", "10 - Master Sounds 98.3.mp3", R.drawable.logo_master_sounds_983, 3_786_293),
    WCTR("WCTR", "11 - WCTR.mp3", R.drawable.logo_wctr, 7_545_213),
}

/** Station [offset] places from [index], wrapping around at both ends. */
fun stationAt(index: Int, offset: Int = 0): Station =
    Station.entries[Math.floorMod(index + offset, Station.entries.size)]
