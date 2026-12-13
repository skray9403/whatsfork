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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.firstOrNull
import java.util.concurrent.TimeUnit

class WhatsForkForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile
    private var lastNetwork: Network? = null

    override fun onCreate() {
        super.onCreate()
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
        networkCallback = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireTransientWakeLock(timeoutMs: Long = 20_000L) {
        val pm = getSystemService(PowerManager::class.java) ?: return
        runCatching {
            val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "whatsfork:reconnect_burst")
            wl.setReferenceCounted(false)
            wl.acquire(timeoutMs)
        }
    }

    private fun registerNetworkObserver() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        lastNetwork = cm.activeNetwork
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (lastNetwork != network) {
                    lastNetwork = network
                    acquireTransientWakeLock()
                    serviceScope.launch {
                        runCatching {
                            (application as? WhatsForkApplication)?.bridge?.sendCommand("RECONNECT_NETWORK")
                        }
                    }
                }
            }

            override fun onLost(network: Network) {
                if (lastNetwork == network) {
                    lastNetwork = null
                }
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    private fun ensureNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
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
        const val EXTRA_CHAT_JID = "extra_chat_jid"
        const val ACTION_DIRECT_REPLY = "com.whatsfork.app.ACTION_DIRECT_REPLY"
        const val ACTION_MARK_READ = "com.whatsfork.app.ACTION_MARK_READ"
        private const val WATCHDOG_WORK_NAME = "whatsfork_sync_watchdog"

        fun scheduleWatchdog(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<SyncWatchdogWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WATCHDOG_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun cancelChatNotification(context: Context, chatJid: String) {
            runCatching {
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(notificationIdForChat(chatJid))
            }
        }

        fun notificationIdForChat(chatJid: String): Int =
            2000 + (chatJid.hashCode() and 0x7FFF)

        fun postMessageNotification(
            context: Context,
            chatJid: String,
            senderName: String,
            messageBody: String,
            lockMode: LockScreenContentMode,
            recentMessages: List<Pair<String, Long>> = emptyList()
        ) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val displayTitle = if (lockMode == LockScreenContentMode.HIDDEN) "WhatsFork" else senderName
            val notifId = notificationIdForChat(chatJid)
            val person = Person.Builder().setName(displayTitle).build()
            val remoteInput = RemoteInput.Builder(KEY_REMOTE_REPLY)
                .setLabel("Reply")
                .build()
            val replyBroadcastIntent = Intent(context, DirectReplyReceiver::class.java).apply {
                action = ACTION_DIRECT_REPLY
                putExtra(EXTRA_CHAT_JID, chatJid)
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId,
                replyBroadcastIntent,
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val replyAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Reply",
                replyPendingIntent
            ).addRemoteInput(remoteInput).build()

            val markReadIntent = Intent(context, MarkReadReceiver::class.java).apply {
                action = ACTION_MARK_READ
                putExtra(EXTRA_CHAT_JID, chatJid)
            }
            val markReadPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 100_000,
                markReadIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val markReadAction = NotificationCompat.Action.Builder(
                android.R.drawable.checkbox_on_background,
                "Mark as read",
                markReadPendingIntent
            ).build()

            val openIntent = PendingIntent.getActivity(
                context,
                notifId,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(EXTRA_CHAT_JID, chatJid)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val style = NotificationCompat.MessagingStyle(person)
            if (lockMode == LockScreenContentMode.FULL && recentMessages.isNotEmpty()) {
                recentMessages.takeLast(5).forEach { (body, ts) ->
                    style.addMessage(body.ifBlank { "New message" }, ts, person)
                }
            } else {
                val displayBody = when (lockMode) {
                    LockScreenContentMode.FULL -> messageBody.ifBlank { "New message" }
                    LockScreenContentMode.SENDER_ONLY -> "New encrypted message"
                    LockScreenContentMode.HIDDEN -> "New message"
                }
                style.addMessage(displayBody, System.currentTimeMillis(), person)
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentIntent(openIntent)
                .setStyle(style)
                .addAction(replyAction)
                .addAction(markReadAction)
                .setAutoCancel(true)
                .build()
            nm.notify(notifId, notification)
        }
    }
}

class DirectReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WhatsForkForegroundService.ACTION_DIRECT_REPLY) return
        val chatJid = intent.getStringExtra(WhatsForkForegroundService.EXTRA_CHAT_JID) ?: return
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(WhatsForkForegroundService.KEY_REMOTE_REPLY)
            ?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return

        val app = context.applicationContext as? WhatsForkApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.syncRepository.enqueueOutgoingMessage(chatJid, replyText)
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(WhatsForkForegroundService.notificationIdForChat(chatJid))
            } finally {
                pendingResult.finish()
            }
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


class MarkReadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WhatsForkForegroundService.ACTION_MARK_READ) return
        val chatJid = intent.getStringExtra(WhatsForkForegroundService.EXTRA_CHAT_JID) ?: return
        val app = context.applicationContext as? WhatsForkApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.syncRepository.markChatRead(chatJid)
                WhatsForkForegroundService.cancelChatNotification(context, chatJid)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class SyncWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WhatsForkApplication ?: return Result.success()
        val prefs = app.prefsRepository.preferences.firstOrNull()
        if (prefs?.isLinked == true) {
            runCatching {
                applicationContext.startForegroundService(
                    Intent(applicationContext, WhatsForkForegroundService::class.java)
                )
            }
            runCatching { app.syncRepository.startBridge() }
            runCatching { app.syncRepository.flushPendingOutbox() }
        }
        return Result.success()
    }
}
