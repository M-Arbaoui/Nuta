package com.music.bitchord.lockscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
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
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import kotlinx.coroutines.delay

@Composable
internal fun LockScreenRoot(onClose: () -> Unit) {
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
