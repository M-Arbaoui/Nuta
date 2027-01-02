package com.music.bitchord.lockscreen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Dev-only glass lock-screen player.
 *
 * Four treatments of the same horizontal card, switchable from inside the card
 * itself (tap the N mark), so each can be judged on a real lock screen rather
 * than from a mockup. The card's colours are read from the current cover art.
 */
enum class LockVariant(val label: String) {
    A("A · dark frosted"),
    B("B · clear glass"),
    C("C · light frosted"),
    D("D · clear + cover glow");

    companion object {
        fun of(name: String?): LockVariant = entries.firstOrNull { it.name == name } ?: D
    }
}

object LockScreenPlayer {
    private const val PREFS = "nuta_lock_player"
    private const val KEY_VARIANT = "variant"

    /** True while the overlay is on screen, so a track change does not stack a second one. */
    @Volatile
    var showing: Boolean = false

    fun variant(context: Context): LockVariant {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return LockVariant.of(prefs.getString(KEY_VARIANT, null))
    }

    fun setVariant(context: Context, variant: LockVariant) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_VARIANT, variant.name).apply()
    }

    fun next(context: Context): LockVariant {
        val values = LockVariant.entries
        val next = values[(variant(context).ordinal + 1) % values.size]
        setVariant(context, next)
        return next
    }

    /** Whether the system will let us draw over other apps, including the lock screen. */
    fun canOverlay(context: Context): Boolean = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    /**
     * The overlay is the route that actually survives Android 12's refusal of a
     * background activity start, so it goes first when he has allowed it. The
     * window route stays behind it: with no permission the old behaviour is
     * exactly what he had, and a failed overlay start falls through to it.
     */
    private fun startOverlay(context: Context): Boolean {
        if (!canOverlay(context)) return false
        val intent = Intent(context, LockOverlayService::class.java)
        // A plain started service: the playback service is already in the
        // foreground, so this one is allowed to start from the background.
        return runCatching { context.startService(intent) }.isSuccess
    }

    /** Brings the player up now, whatever the lock state. */
    fun show(context: Context) {
        if (startOverlay(context)) return
        val intent = Intent(context, LockScreenPlayerActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        runCatching { context.startActivity(intent) }
    }

    /**
     * What playback calls: only while the device is actually locked, so a song
     * starting in somebody's hand never throws a full-screen card over the app
     * they are looking at.
     */
    fun maybeShow(context: Context) {
        if (showing) return
        // The overlay does not need the lock check to be safe: it only appears
        // over the lock screen anyway, and it is the playback service that asks.
        if (canOverlay(context)) {
            show(context)
            return
        }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return
        if (!keyguard.isKeyguardLocked) return
        show(context)
    }
}
