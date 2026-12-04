package com.whatsfork.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.whatsfork.app.MainActivity
import com.whatsfork.app.R
import com.whatsfork.app.WhatsForkApplication
import com.whatsfork.app.data.preferences.LockScreenContentMode

class WhatsForkForegroundService : Service() {

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile
    private var lastNetwork: Network? = null

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "whatsfork:bridge_wakelock")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        ensureNotificationChannels()
        startForeground(
            NOTIFICATION_CONNECTION_ID,
            buildConnectionNotification("WhatsFork background connection active")
        )
        registerNetworkObserver()
        (application as? WhatsForkApplication)?.syncRepository?.startBridge()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        networkCallback?.let { cb ->
            val cm = getSystemService(ConnectivityManager::class.java)
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        wakeLock?.let { wl ->
            runCatching { if (wl.isHeld) wl.release() }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerNetworkObserver() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        lastNetwork = cm.activeNetwork
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (lastNetwork != network) {
                    lastNetwork = network
                    (application as? WhatsForkApplication)?.bridge?.sendCommand("RECONNECT_NETWORK")
                }
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    private fun ensureNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        // Finding 8: Split low-importance silent Background Connection vs high-importance Messages
        val connChannel = NotificationChannel(
            CHANNEL_CONNECTION,
            getString(R.string.channel_connection_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = getString(R.string.channel_connection_desc)
            setShowBadge(false)
        }
        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            getString(R.string.channel_messages_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_messages_desc)
        }
        nm.createNotificationChannels(listOf(connChannel, msgChannel))
    }

    private fun buildConnectionNotification(statusText: String) =
        NotificationCompat.Builder(this, CHANNEL_CONNECTION)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    companion object {
        const val CHANNEL_CONNECTION = "whatsfork_connection"
        const val CHANNEL_MESSAGES = "whatsfork_messages"
        const val NOTIFICATION_CONNECTION_ID = 1001
        const val KEY_REMOTE_REPLY = "key_remote_reply"

        fun postMessageNotification(
            context: Context,
            senderName: String,
            messageBody: String,
            lockMode: LockScreenContentMode
        ) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val displayTitle = if (lockMode == LockScreenContentMode.HIDDEN) "WhatsFork" else senderName
            val displayBody = when (lockMode) {
                LockScreenContentMode.FULL -> messageBody
                LockScreenContentMode.SENDER_ONLY -> "New encrypted message"
                LockScreenContentMode.HIDDEN -> "New message"
            }
            val person = Person.Builder().setName(displayTitle).build()
            val remoteInput = RemoteInput.Builder(KEY_REMOTE_REPLY)
                .setLabel("Reply")
                .build()
            val replyIntent = PendingIntent.getActivity(
                context,
                1,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val replyAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Reply",
                replyIntent
            ).addRemoteInput(remoteInput).build()

            val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setStyle(
                    NotificationCompat.MessagingStyle(person)
                        .addMessage(displayBody, System.currentTimeMillis(), person)
                )
                .addAction(replyAction)
                .setAutoCancel(true)
                .build()
            nm.notify(senderName.hashCode(), notification)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            runCatching {
                context.startForegroundService(
                    Intent(context, WhatsForkForegroundService::class.java)
                )
            }
        }
    }
}
