package com.saradio

import android.Manifest
import android.content.ComponentName
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : ComponentActivity() {

    private var controller: ListenableFuture<MediaController>? = null
    private var stationIndex by mutableStateOf<Int?>(null)
    private var freshLaunch = false

    // Playback works either way; a refusal only hides the notification.
    private val askForNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        freshLaunch = savedInstanceState == null
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (freshLaunch && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            stationIndex?.let { index ->
                RadioScreen(
                    stationIndex = index,
                    onPrevious = { withController { seekToPreviousMediaItem() } },
                    onNext = { withController { seekToNextMediaItem() } },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, RadioService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controller = future
        future.addListener({ if (!future.isCancelled) onConnected(future.get()) }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller?.let(MediaController::releaseFuture)
        controller = null
        super.onStop()
    }

    private fun onConnected(player: MediaController) {
        stationIndex = player.currentMediaItemIndex
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                stationIndex = player.currentMediaItemIndex
            }
        })
        // Opening the app turns the radio on. Coming back to it respects an earlier pause.
        if (freshLaunch || player.playbackState == Player.STATE_IDLE) player.play()
        freshLaunch = false
    }

    private fun withController(action: MediaController.() -> Unit) {
        controller?.takeIf { it.isDone && !it.isCancelled }?.get()?.action()
    }
}
