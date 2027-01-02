package com.music.bitchord.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.ui.theme.BitChordTheme
import kotlinx.coroutines.delay

/**
 * The glass player that sits over the system lock screen.
 *
 * A translucent, bottom-anchored window rather than a full-screen one: the
 * lock screen's own clock, date, weather, wallpaper and the camera/fingerprint
 * buttons stay exactly where the system put them, and only the strip the card
 * needs is ours. From Android 12 the window asks the system to blur what is
 * behind it, so the glass is real blur of his own wallpaper and not a painted
 * grey box.
 */
class LockScreenPlayerActivity : ComponentActivity() {

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LockScreenPlayer.showing = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.setGravity(Gravity.BOTTOM)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The real glass: the system blurs everything behind this window.
            window.setBackgroundBlurRadius(48)
        }

        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            BitChordTheme {
                LockScreenRoot(onClose = { finish() })
            }
        }
    }

    override fun onDestroy() {
        LockScreenPlayer.showing = false
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onDestroy()
    }
}

@androidx.compose.runtime.Composable
private fun LockScreenRoot(onClose: () -> Unit) {
    val context = LocalContext.current
    val controller = rememberMediaController()
    val state = rememberPlayerState(controller)
    val song = state.song
    val isPlaying = state.isPlaying

    var variant by remember { mutableStateOf(LockScreenPlayer.variant(context)) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(controller, isPlaying) {
        while (true) {
            positionMs = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            durationMs = controller?.duration?.takeIf { it > 0L } ?: 0L
            delay(if (isPlaying) 500L else 1500L)
        }
    }

    // Nothing queued: this is not a lock screen worth holding, so step aside
    // rather than leave an empty card over his phone. The grace period covers
    // the controller taking a moment to connect to the service.
    val latestSong = rememberUpdatedState(song)
    LaunchedEffect(song?.videoId) {
        if (song == null) {
            delay(6000L)
            if (latestSong.value == null) onClose()
        }
    }

    // The window is exactly the card's height, not the whole screen: the
    // system's blur applies to whatever sits behind the window, so a
    // full-height window would blur the lock screen's clock and wallpaper too.
    Box(Modifier.fillMaxWidth().wrapContentHeight(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .navigationBarsPadding()
                // Clears One UI's camera and fingerprint buttons the way the
                // mockup did: the card's bottom edge sits about 80dp above the
                // bottom of the screen rather than on top of them.
                .padding(bottom = 56.dp)
        ) {
            NutaLockCard(
                song = song,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                variant = variant,
                onPrevious = { controller?.seekToPrevious() },
                onTogglePlay = {
                    if (controller?.isPlaying == true) controller?.pause() else controller?.play()
                },
                onNext = { controller?.seekToNext() },
                onCycleVariant = { variant = LockScreenPlayer.next(context) },
            )
        }
    }
}
