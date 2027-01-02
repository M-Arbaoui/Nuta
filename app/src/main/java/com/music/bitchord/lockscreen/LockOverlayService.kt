package com.music.bitchord.lockscreen

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.music.bitchord.ui.theme.BitChordTheme

/**
 * The same glass card, drawn as a system overlay instead of an activity.
 *
 * Android 12 refuses a background activity start from the playback service, so
 * the activity route never reached the lock screen on his phone. An overlay
 * window carries the permission's own exemption: once he has allowed it, the
 * card can be added from here even while the screen is locked and the app is in
 * the background. Nothing else changes: same card, same four variants, same tap
 * the N to switch.
 */
class LockOverlayService : Service(),
    LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private var view: ComposeView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        // Refused, revoked, or never granted: leave without a trace. No dialog,
        // no crash, no card.
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (windowManager == null) {
            stopSelf()
            return
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                // Same real blur behind the glass as the window route had.
                blurBehindRadius = 48
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            }
        }

        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@LockOverlayService)
            setViewTreeSavedStateRegistryOwner(this@LockOverlayService)
            setViewTreeViewModelStoreOwner(this@LockOverlayService)
            setContent {
                BitChordTheme {
                    LockScreenRoot(onClose = { stopSelf() })
                }
            }
        }

        val added = runCatching { windowManager.addView(compose, params) }.isSuccess
        if (!added) {
            stopSelf()
            return
        }
        view = compose
        LockScreenPlayer.showing = true
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        LockScreenPlayer.showing = false
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        view?.let { compose ->
            runCatching {
                (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(compose)
            }
        }
        view = null
        store.clear()
        super.onDestroy()
    }
}
