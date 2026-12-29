package com.saradio

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

@OptIn(UnstableApi::class)
class RadioService : MediaSessionService() {

    private val scope = MainScope()
    private lateinit var sfx: ExoPlayer
    lateinit var session: MediaSession
        private set

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("radio", MODE_PRIVATE)

        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        exo.setMediaItems(
            Station.entries.map(::mediaItem),
            prefs.getInt(KEY_STATION, 0).coerceIn(Station.entries.indices),
            C.TIME_UNSET,
        )

        // Shares the focus held by exo, so it must not request its own.
        sfx = ExoPlayer.Builder(this).build().apply {
            setMediaItem(MediaItem.fromUri(resourceUri(R.raw.changeradio)))
            prepare()
        }

        val player = RadioPlayer(exo, sfx, BroadcastClock.load(prefs), scope) { index ->
            prefs.edit { putInt(KEY_STATION, index) }
        }
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session.release()
        session.player.release()
        sfx.release()
        super.onDestroy()
    }

    private fun mediaItem(station: Station) = MediaItem.Builder()
        .setMediaId(station.name)
        .setUri("asset:///" + Uri.encode(station.asset))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(station.displayName)
                .setArtist(getString(R.string.app_name))
                .setArtworkUri(resourceUri(station.logo))
                .build(),
        )
        .build()

    private fun resourceUri(id: Int): Uri = Uri.parse("android.resource://$packageName/$id")

    private companion object {
        const val KEY_STATION = "station"
    }
}
