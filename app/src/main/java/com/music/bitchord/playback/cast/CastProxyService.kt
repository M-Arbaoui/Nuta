package com.music.bitchord.playback.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.music.bitchord.R

/**
 * Keeps the cast proxy alive, and says so.
 *
 * The receiver is not on this phone: it pulls every byte of the track from
 * [CastProxy], and it goes on pulling them while the screen is off and the
 * app is in the background. A server on a coroutine or in an activity would be
 * gone the moment the phone was pocketed, so this is a foreground service —
 * which is also the honest arrangement, since something is being served off
 * this phone's connection and a notification is exactly what should say so.
 *
 * It owns nothing: the tickets live in [CastProxy]. This starts the
 * notification, watches the network for the two things that make serving
 * pointless — the phone leaving the Wi-Fi the receiver is on, or the cast
 * session ending — and takes itself down when either happens, so no server is
 * left listening after the music has gone back to the phone.
 */
class CastProxyService : Service() {
    private var callback: ConnectivityManager.NetworkCallback? = null

    /** The network the proxy was started on, for telling a change from a no-op. */
    private var startedOn: Network? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Within a few seconds of the start request, whatever the intent is:
        // a service started with startForegroundService and never promoted
        // takes the app down with it.
        promote()

        if (intent?.action == ACTION_STOP) {
            // The listener asked for the music back, which is the one ending
            // that should resume on the phone.
            CastController.disconnect(resumeHere = true)
            stopSelf()
            return START_NOT_STICKY
        }

        watchNetwork()
        return START_NOT_STICKY
    }

    private fun watchNetwork() {
        if (callback != null) return
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        startedOn = manager.activeNetwork
        val watching = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val was = startedOn ?: return
                if (network == was) return
                // A different network means a different address: the URL the
                // receiver holds points at one this phone no longer has.
                Log.i(TAG, "network changed; ending the cast session")
                teardown()
            }

            override fun onLost(network: Network) {
                if (network != startedOn) return
                Log.i(TAG, "network lost; ending the cast session")
                teardown()
            }
        }
        if (runCatching { manager.registerDefaultNetworkCallback(watching) }.isSuccess) {
            callback = watching
        }
    }

    private fun teardown() {
        CastController.disconnect(resumeHere = false)
        stopSelf()
    }

    override fun onDestroy() {
        callback?.let { watching ->
            runCatching {
                getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(watching)
            }
        }
        callback = null
        startedOn = null
        CastProxy.end()
        super.onDestroy()
    }

    // ---- notification -------------------------------------------------------

    private fun promote() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val device = CastController.state.value.connectedName
        val stop = PendingIntent.getService(
            this,
            0,
            Intent(this, CastProxyService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_logo)
            .setContentTitle(if (device != null) "Casting to $device" else "Casting")
            .setContentText("Sending the audio from this phone")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Stop", stop)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Casting",
                // Nothing here is news: it is a state the listener set and can
                // see on the television in front of them.
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shown while the music is playing on a Cast device"
                setShowBadge(false)
            },
        )
    }

    private companion object {
        private const val TAG = "BitChordCast"
        private const val CHANNEL_ID = "cast_proxy"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_STOP = "com.music.bitchord.cast.STOP"
    }
}
