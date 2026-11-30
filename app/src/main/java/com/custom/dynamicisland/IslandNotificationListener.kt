package com.custom.dynamicisland

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.io.ByteArrayOutputStream

class IslandNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())

    private val controlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val controls = activeController?.transportControls ?: return
            when (intent?.getStringExtra("action")) {
                "PLAY_PAUSE" -> {
                    val state = activeController?.playbackState?.state
                    if (state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
                }
                "NEXT" -> controls.skipToNext()
                "PREV" -> controls.skipToPrevious()
            }
        }
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            broadcastMediaUpdate()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val componentName = ComponentName(this, IslandNotificationListener::class.java)

        val filter = IntentFilter("com.custom.dynamicisland.MEDIA_CONTROL")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(controlReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(controlReceiver, filter)
        }

        mediaSessionManager?.addOnActiveSessionsChangedListener({ controllers ->
            attachController(controllers?.firstOrNull())
        }, componentName)

        attachController(mediaSessionManager?.getActiveSessions(componentName)?.firstOrNull())
    }

    private fun attachController(controller: MediaController?) {
        activeController = controller
        handler.removeCallbacks(progressRunnable)
        if (controller != null) {
            handler.post(progressRunnable)
        } else {
            sendBroadcast(Intent("com.custom.dynamicisland.MEDIA_STOPPED").apply {
                setPackage(packageName)
            })
        }
    }

    private fun broadcastMediaUpdate() {
        val controller = activeController ?: return
        val metadata = controller.metadata ?: return
        val state = controller.playbackState

        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown Track"
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val position = state?.position ?: 0L
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)

        val intent = Intent("com.custom.dynamicisland.MEDIA_UPDATE").apply {
            setPackage(packageName)
            putExtra("title", title)
            putExtra("artist", artist)
            putExtra("duration", duration)
            putExtra("position", position)
            putExtra("isPlaying", isPlaying)
            if (art != null) {
                val scaled = Bitmap.createScaledBitmap(art, 140, 140, true)
                val stream = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, stream)
                putExtra("artBytes", stream.toByteArray())
            }
        }
        sendBroadcast(intent)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val extras = sbn?.notification?.extras ?: return
        if (extras.containsKey("android.mediaSession")) return

        val title = extras.getString("android.title") ?: return
        val text = extras.getCharSequence("android.text")?.toString() ?: ""

        val intent = Intent("com.custom.dynamicisland.NEW_NOTIFICATION").apply {
            setPackage(packageName)
            putExtra("title", title)
            putExtra("text", text)
        }
        sendBroadcast(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(progressRunnable)
        try { unregisterReceiver(controlReceiver) } catch (_: Exception) {}
    }
}
