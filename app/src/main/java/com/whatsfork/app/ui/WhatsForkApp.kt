package com.whatsfork.app.ui
import com.whatsfork.app.ui.screens.isExpiredStatus
import com.whatsfork.app.ui.screens.isDisplayableStatus
import com.whatsfork.app.ui.screens.StatusArchiveScreen
import com.whatsfork.app.ui.screens.StarredMessagesScreen
import androidx.compose.runtime.produceState

import androidx.compose.foundation.background

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.whatsfork.app.ui.theme.GoogleMessagesMotion
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.whatsfork.app.WhatsForkApplication
import com.whatsfork.app.bridge.WaEvent
import com.whatsfork.app.bridge.WaGroupInfo
import com.whatsfork.app.bridge.WaGroupParticipant
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.StatusEntity
import java.io.File
import com.whatsfork.app.data.preferences.DisappearingTimer
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.ui.components.RootTab
import com.whatsfork.app.ui.components.WhatsForkFloatingDock
import com.whatsfork.app.ui.components.ChatPeekOverlay
import com.whatsfork.app.ui.screens.AboutRisksScreen
import com.whatsfork.app.ui.screens.AppLockGate
import com.whatsfork.app.ui.screens.AppearanceSettingsScreen
import com.whatsfork.app.ui.screens.ArchivedChatsScreen
import com.whatsfork.app.ui.screens.ChatDetailScreen
import com.whatsfork.app.data.preferences.ChatThemePreset
import com.whatsfork.app.ui.screens.ChatInfoScreen
import com.whatsfork.app.ui.screens.ChatMediaDocsLinksScreen
import com.whatsfork.app.ui.screens.ChatThemeScreen
import com.whatsfork.app.ui.screens.ChatsSettingsScreen
import com.whatsfork.app.ui.screens.DisappearingMessagesScreen
import com.whatsfork.app.ui.screens.ListsSettingsScreen
import com.whatsfork.app.ui.screens.ProfileSettingsScreen
import com.whatsfork.app.util.ContactPhoneFormatter
import com.whatsfork.app.ui.screens.ChatsRoot
import com.whatsfork.app.data.repository.ChannelMessageInfo
import com.whatsfork.app.ui.screens.ChannelDetailScreen
import com.whatsfork.app.ui.screens.ContactPickerScreen
import com.whatsfork.app.ui.screens.DeviceLinkingScreen
import com.whatsfork.app.ui.screens.MediaViewerOverlay
import com.whatsfork.app.ui.screens.NotificationSettingsScreen
import com.whatsfork.app.ui.screens.PrivacySettingsScreen
import com.whatsfork.app.ui.screens.RiskDisclosureScreen
import com.whatsfork.app.ui.screens.SearchScreen
import com.whatsfork.app.ui.screens.SettingsRoot
import com.whatsfork.app.ui.screens.SettingsSubRoute
import com.whatsfork.app.ui.screens.StatusComposerScreen
import com.whatsfork.app.ui.screens.StatusRoot
import com.whatsfork.app.ui.screens.StatusViewerOverlay
import com.whatsfork.app.ui.screens.StorageAndDeviceSettingsScreen
import com.whatsfork.app.ui.theme.WhatsForkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import androidx.compose.runtime.DisposableEffect

sealed interface AppRoute {
    data object Chats : AppRoute
    data object Status : AppRoute
    data object Settings : AppRoute
    data class ChatDetail(val chatJid: String) : AppRoute
    data class ChatInfo(val chatJid: String) : AppRoute
    data class ChatMediaDocsLinks(val chatJid: String) : AppRoute
    data class ChatTheme(val chatJid: String?) : AppRoute
    data class DisappearingMessages(val chatJid: String) : AppRoute
    data class MediaViewer(val path: String?, val label: String, val chatJid: String? = null) : AppRoute
    data object Search : AppRoute
    data object ContactPicker : AppRoute
    data object Archived : AppRoute
    data class StatusViewer(val status: StatusEntity) : AppRoute
    data object StatusComposer : AppRoute
    data class ChannelDetail(val channelJid: String) : AppRoute
    data class SettingsSub(val sub: SettingsSubRoute) : AppRoute
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun WhatsForkApp(
    app: WhatsForkApplication,
    onBiometricUnlockRequest: (() -> Unit) -> Unit
) {
    val prefs by app.prefsRepository.preferences.collectAsState(initial = UserPreferences())
    val chats by app.syncRepository.activeChats.collectAsState(initial = emptyList())
    val archivedCount by app.syncRepository.archivedCount.collectAsState(initial = 0)
    val historySync by app.syncRepository.historySyncState.collectAsState()
    val connectionState by app.syncRepository.connectionState.collectAsState()
    val contacts by app.syncRepository.contacts.collectAsState()
    val avatarPaths by app.syncRepository.avatarPaths.collectAsState()
    val chatDrafts by app.syncRepository.chatDrafts.collectAsState()

    var unlockedThisSession by remember { mutableStateOf(false) }
    var pairingCode by remember { mutableStateOf<String?>(null) }
    var qrPayload by remember { mutableStateOf<String?>(null) }
    var isPairingLoading by remember { mutableStateOf(false) }
    var pairingError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            app.syncRepository.startBridge()
            app.syncRepository.migrateBroadcastStatusesFromRoom()
            app.syncRepository.syncContactsAndEnrichChats()
        }
        app.bridge.events.collect { ev ->
            when (ev) {
                is WaEvent.PairingCode -> {
                    pairingCode = ev.code
                    pairingError = null
                    isPairingLoading = false
                }
                is WaEvent.QrCode -> {
                    qrPayload = ev.code
                    pairingError = null
                }
                is WaEvent.Stopped -> {
                    pairingError = ev.reason
                    isPairingLoading = false
                }
                else -> Unit
            }
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Chats) }

    val handleOpenMedia: (MessageEntity) -> Unit = { m ->
        scope.launch {
            val existingFile = m.mediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
            val result: Result<File> = if (existingFile != null) {
                Result.success(existingFile)
            } else {
                app.syncRepository.downloadMedia(m)
            }
            val file = result.getOrNull()
            if (file != null && existingFile == null && prefs.shouldExportToGallery(m.chatJid)) {
                withContext(Dispatchers.IO) {
                    app.syncRepository.saveMediaToDeviceGallery(file, m.mimeType)
                }
            }
            if (file == null) {
                val rawErr = result.exceptionOrNull()?.message.orEmpty()
                if (rawErr.contains("already in progress", ignoreCase = true)) {
                    return@launch
                }
                val friendly = when {
                    rawErr.contains("404") ||
                        rawErr.contains("410") ||
                        rawErr.contains("CDN rejected", ignoreCase = true) ||
                        rawErr.contains("MediaFailure", ignoreCase = true) ||
                        rawErr.contains("expired", ignoreCase = true) ->
                        "Media expired on WhatsApp servers"
                    else ->
                        "Couldn't download media"
                }
                Toast.makeText(context, friendly, Toast.LENGTH_LONG).show()
            } else {
                val extLower = file.extension.lowercase()
                val mimeLower = m.mimeType.orEmpty().lowercase()
                val isInAppVisual = m.mediaType in setOf("image", "sticker", "video", null) ||
                    mimeLower.startsWith("image/") ||
                    mimeLower.startsWith("video/") ||
                    extLower in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp", "mp4", "mkv", "3gp", "webm", "mov", "m4v")
                when {
                    isInAppVisual -> {
                        backStack.add(AppRoute.MediaViewer(file.absolutePath, m.mediaLabel ?: m.fileName ?: "Media", chatJid = m.chatJid))
                    }
                    m.mediaType == "voice" || m.mediaType == "audio" -> {
                        Toast.makeText(context, "Voice note downloaded — tap to play", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        val ext = file.extension.lowercase()
                        val mime = m.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                            ?: if (ext == "pdf") "application/pdf" else "*/*"
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, mime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, m.fileName ?: "Open file"))
                        }.onFailure { err ->
                            val msg = if (err is ActivityNotFoundException) {
                                "No app installed to open ${m.fileName ?: "this file"}"
                            } else {
                                "Couldn't open file: ${err.message ?: "unknown error"}"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }
    var activeTab by remember { mutableStateOf(RootTab.CHATS) }
    val homePagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveBackEdge by remember { mutableStateOf(BackEventCompat.EDGE_LEFT) }
    var committedPredictiveBack by remember { mutableStateOf(false) }

    val currentRoute = backStack.last()
    val previousRoute = backStack.getOrNull(backStack.lastIndex - 1) ?: AppRoute.Chats

    LaunchedEffect(homePagerState.currentPage, currentRoute) {
        if (currentRoute is AppRoute.Chats) {
            activeTab = if (homePagerState.currentPage == 1) RootTab.STATUS else RootTab.CHATS
        }
    }

    val canGoBack = backStack.size > 1 ||
        currentRoute is AppRoute.Settings ||
        (currentRoute is AppRoute.Chats && homePagerState.currentPage == 1)

    PredictiveBackHandler(enabled = canGoBack) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                predictiveBackProgress = backEvent.progress
                predictiveBackEdge = backEvent.swipeEdge
            }
            committedPredictiveBack = predictiveBackProgress > 0.05f
            predictiveBackProgress = 0f
            when {
                backStack.size > 1 -> backStack.removeAt(backStack.lastIndex)
                currentRoute is AppRoute.Settings -> {
                    activeTab = RootTab.CHATS
                    backStack.clear()
                    backStack.add(AppRoute.Chats)
                }
                currentRoute is AppRoute.Chats && homePagerState.currentPage == 1 -> {
                    scope.launch { homePagerState.animateScrollToPage(0) }
                }
            }
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    val chatsListState = rememberLazyListState()
    var peekingChat by remember { mutableStateOf<ChatEntity?>(null) }
    val unreadChatsCount = remember(chats) { chats.count { it.unreadCount > 0 } }

    WhatsForkTheme(
        themeMode = prefs.themeMode,
        dynamicColor = prefs.dynamicColor,
        amoledBlack = prefs.amoledBlack,
        expressiveGradients = prefs.expressiveGradients,
        useSystemFont = prefs.useSystemFont,
        reducedMotionOverride = prefs.reducedMotion
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            when {
                prefs.appLockEnabled && !unlockedThisSession -> {
                    AppLockGate(
                        onUnlockClick = { onBiometricUnlockRequest { unlockedThisSession = true } }
                    )
                }
                !prefs.riskAcknowledged -> {
                    RiskDisclosureScreen(
                        onContinue = { scope.launch { app.prefsRepository.setRiskAcknowledged(true) } }
                    )
                }
                !prefs.isLinked -> {
                    DeviceLinkingScreen(
                        loggedOutBannerVisible = prefs.loggedOutBannerVisible,
                        pairingCode = pairingCode,
                        qrPayload = qrPayload,
                        aarAvailable = app.bridge.aarAvailable,
                        isPairingLoading = isPairingLoading,
                        pairingError = pairingError,
                        onRequestPairingCode = { phone ->
                            scope.launch {
                                isPairingLoading = true
                                pairingError = null
                                val result = withContext(Dispatchers.IO) {
                                    app.bridge.sendCommand("START_LOGIN_CODE", mapOf("phoneNumber" to phone))
                                }
                                result.onSuccess { raw ->
                                    val code = runCatching { JSONObject(raw).optString("code") }.getOrNull()
                                    if (!code.isNullOrBlank()) pairingCode = code
                                }.onFailure { err ->
                                    pairingError = err.message ?: "Failed to generate pairing code"
                                }
                                isPairingLoading = false
                            }
                        },
                        onRequestQr = {
                            scope.launch {
                                pairingError = null
                                val result = withContext(Dispatchers.IO) {
                                    app.bridge.sendCommand("START_LOGIN_QR")
                                }
                                result.onFailure { err ->
                                    pairingError = err.message ?: "Failed to start QR pairing"
                                }
                            }
                        },
                        onClearLocalHistory = { scope.launch { app.syncRepository.clearLocalHistory() } },
                        onDismissLoggedOutBanner = {
                            scope.launch { app.prefsRepository.setLinked(false, showLoggedOutBanner = false) }
                        }
                    )
                }
                else -> {
                    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Peek the real previous screen underneath during Predictive Back so the shrinking card never floats over a void
                        if (predictiveBackProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                if (previousRoute is AppRoute.Chats && currentRoute !is AppRoute.Chats) {
                                    ChatsRoot(
                                        chats = chats,
                                        historySyncState = historySync,
                                        connectionState = connectionState,
                                        listState = chatsListState,
                                        onChatClick = {},
                                        onSearchClick = {},
                                        onDiagnosticsClick = {},
                                        onSettingsClick = {},
                                        prefs = prefs,
                                        contacts = contacts,
                                        avatarPaths = avatarPaths,
                                        onRequestAvatar = {}
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            MaterialTheme.colorScheme.scrim.copy(
                                                alpha = 0.26f * (1f - predictiveBackProgress.coerceIn(0f, 1f))
                                            )
                                        )
                                )
                            }
                        }
                        val navTransitionState = Pair(currentRoute, backStack.size)
                        AnimatedContent(
                            targetState = navTransitionState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (predictiveBackProgress > 0f) {
                                        val p = predictiveBackProgress.coerceIn(0f, 1f)
                                        val sVal = 1f - 0.10f * p
                                        scaleX = sVal
                                        scaleY = sVal
                                        val dir = if (predictiveBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                        translationX = dir * 28.dp.toPx() * p
                                        shape = RoundedCornerShape(28.dp * p)
                                        shadowElevation = 14.dp.toPx() * p
                                        clip = true
                                    }
                                },
                            transitionSpec = {
                                val (targetRoute, targetDepth) = targetState
                                val (initialRoute, initialDepth) = initialState
                                val isPop = targetDepth < initialDepth ||
                                    (targetRoute is AppRoute.Chats && initialRoute !is AppRoute.Chats)
                                val wasPredictive = committedPredictiveBack
                                if (wasPredictive) {
                                    committedPredictiveBack = false
                                    (fadeIn(GoogleMessagesMotion.fadeEnterSpec(90)) togetherWith
                                        (scaleOut(GoogleMessagesMotion.snappySpring(), targetScale = 0.92f) +
                                            fadeOut(GoogleMessagesMotion.fadeExitSpec(90)))).apply {
                                        targetContentZIndex = -1f
                                    }
                                } else if (isPop) {
                                    // Featherlight Shared Axis X pop: crisp short glide + fast crossfade
                                    ((slideInHorizontally(GoogleMessagesMotion.spatialSpring()) { -(it * 0.12f).toInt() } +
                                        fadeIn(GoogleMessagesMotion.fadeEnterSpec(95))) togetherWith
                                        (slideOutHorizontally(GoogleMessagesMotion.snappySpring()) { (it * 0.22f).toInt() } +
                                            fadeOut(GoogleMessagesMotion.fadeExitSpec(95)))).apply {
                                        targetContentZIndex = -1f
                                    }
                                } else {
                                    // Featherlight Shared Axis X push: instant glide + crisp fade
                                    ((slideInHorizontally(GoogleMessagesMotion.spatialSpring()) { (it * 0.20f).toInt() } +
                                        fadeIn(GoogleMessagesMotion.fadeEnterSpec(105))) togetherWith
                                        (slideOutHorizontally(GoogleMessagesMotion.spatialSpring()) { -(it * 0.08f).toInt() } +
                                            fadeOut(GoogleMessagesMotion.fadeExitSpec(85)))).apply {
                                        targetContentZIndex = 1f
                                    }
                                }
                            },
                            label = "whatsforkRouteTransition"
                        ) { (route, _) ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                        when (route) {
                            AppRoute.Chats -> {
                                var isLoadingChannels by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.fillMaxSize()) {
                                LaunchedEffect(homePagerState.currentPage) {
                                    if (homePagerState.currentPage == 1 && app.syncRepository.channels.value.isEmpty()) {
                                        isLoadingChannels = true
                                        app.syncRepository.refreshChannels()
                                        isLoadingChannels = false
                                    }
                                }
                                HorizontalPager(
                                    state = homePagerState,
                                    modifier = Modifier.fillMaxSize()
                                ) { page ->
                                    if (page == 0) {
                                val navigator = rememberListDetailPaneScaffoldNavigator<String>()
                                ListDetailPaneScaffold(
                                    directive = navigator.scaffoldDirective,
                                    value = navigator.scaffoldValue,
                                    listPane = {
                                        AnimatedPane {
                                            ChatsRoot(
                                                chats = chats,
                                                historySyncState = historySync,
                                                connectionState = connectionState,
                                                listState = chatsListState,
                                                onChatClick = { jid ->
                                                    val openAction = {
                                                        scope.launch { app.syncRepository.markChatRead(jid) }
                                                        if (navigator.scaffoldDirective.maxHorizontalPartitions > 1) {
                                                            scope.launch {
                                                                navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, jid)
                                                            }
                                                        } else {
                                                            backStack.add(AppRoute.ChatDetail(jid))
                                                        }
                                                    }
                                                    if (jid in prefs.lockedChatJids) {
                                                        onBiometricUnlockRequest { openAction() }
                                                    } else {
                                                        openAction()
                                                    }
                                                },
                                                onPeekChat = { chat ->
                                                    if (chat.jid in prefs.lockedChatJids) {
                                                        onBiometricUnlockRequest { peekingChat = chat }
                                                    } else {
                                                        peekingChat = chat
                                                    }
                                                },
                                                onSearchClick = { backStack.add(AppRoute.Search) },
                                                onDiagnosticsClick = {
                                                    backStack.add(AppRoute.SettingsSub(SettingsSubRoute.STORAGE))
                                                },
                                                onSettingsClick = {
                                                    backStack.add(AppRoute.Settings)
                                                },
                                                onPinChats = { jids, pin ->
                                                    scope.launch { jids.forEach { app.syncRepository.setChatPinned(it, pin) } }
                                                },
                                                onMuteChats = { jids, mute ->
                                                    scope.launch { jids.forEach { app.syncRepository.setChatMuted(it, mute) } }
                                                },
                                                onArchiveChats = { jids ->
                                                    scope.launch { jids.forEach { app.syncRepository.setChatArchived(it, true) } }
                                                },
                                                onDeleteChats = { jids ->
                                                    scope.launch { app.syncRepository.deleteChats(jids) }
                                                },
                                                prefs = prefs,
                                                contacts = contacts,
                                                avatarPaths = avatarPaths,
                                                chatDrafts = chatDrafts,
                                                onRequestAvatar = { jid -> app.syncRepository.ensureAvatarLoaded(jid, preview = true) }
                                            )
                                        }
                                    },
                                    detailPane = {
                                        val selectedJid = navigator.currentDestination?.contentKey
                                        if (selectedJid != null) {
                                            val chat by app.syncRepository.observeChat(selectedJid).collectAsState(initial = null)
                                            val msgs by app.syncRepository.observeMessages(selectedJid).collectAsState(initial = emptyList())
                                            val typingByChat by app.syncRepository.typingByChat.collectAsState()
                                            val presenceByChat by app.syncRepository.presenceByChat.collectAsState()
                                            var groupParts by remember(selectedJid) { mutableStateOf<List<WaGroupParticipant>>(emptyList()) }
                                            LaunchedEffect(selectedJid, chat?.isGroup) {
                                                if (chat?.isGroup == true) {
                                                    groupParts = app.syncRepository.fetchGroupInfo(selectedJid)?.participants.orEmpty()
                                                }
                                            }
                                            AnimatedPane {
                                                ChatDetailScreen(
                                                    chat = chat,
                                                    messages = msgs,
                                                    showBackPill = false,
                                                    avatarPath = avatarPaths[selectedJid],
                                                    onRequestAvatar = { app.syncRepository.ensureAvatarLoaded(selectedJid, preview = true) },
                                                    avatarPaths = avatarPaths,
                                                    onRequestSenderAvatar = { senderJid -> app.syncRepository.ensureAvatarLoaded(senderJid, preview = true) },
                                                    wallpaperUri = prefs.effectiveWallpaperForChat(selectedJid),
                                                    typingState = typingByChat[selectedJid],
                                                    presence = presenceByChat[selectedJid],
                                                    onSendMessage = { text, replyTo ->
                                                        scope.launch {
                                                            app.syncRepository.enqueueOutgoingMessage(
                                                                chatJid = selectedJid,
                                                                text = text,
                                                                replyToMsgId = replyTo?.serverMsgId ?: replyTo?.clientMsgId,
                                                                replyToSender = replyTo?.senderJid,
                                                                replyToText = replyTo?.body
                                                            )
                                                        }
                                                    },
                                                    onEditMessage = { id, newText ->
                                                        scope.launch { app.syncRepository.editMessage(selectedJid, id, newText) }
                                                    },
                                                    onSendMedia = { uri, kind ->
                                                        scope.launch { app.syncRepository.enqueueOutgoingMedia(selectedJid, uri, kind) }
                                                    },
                                                    onSendVoiceNote = { file, dur, mime ->
                                                        scope.launch { app.syncRepository.enqueueOutgoingVoiceNote(selectedJid, file, dur, mime) }
                                                    },
                                                    onSendPoll = { q, opts, multi ->
                                                        scope.launch { app.syncRepository.enqueueOutgoingPoll(selectedJid, q, opts, multi) }
                                                    },
                                                    onRetryFailed = { m ->
                                                        scope.launch { app.syncRepository.retryFailedMessage(m) }
                                                    },
                                                    onDeleteMessage = { id ->
                                                        scope.launch { app.syncRepository.deleteMessage(id, revokeForEveryone = false) }
                                                    },
                                                    onRevokeMessage = { id ->
                                                        scope.launch { app.syncRepository.deleteMessage(id, revokeForEveryone = true) }
                                                    },
                                                    onReactMessage = { id, emoji ->
                                                        scope.launch { app.syncRepository.reactToMessage(selectedJid, id, emoji) }
                                                    },
                                                    starredMessageIds = prefs.starredMessageIds,
                                                    onStarMessage = { m, starred ->
                                                        scope.launch {
                                                            val res = app.syncRepository.starMessage(m, starred)
                                                            val msg = if (res.isSuccess) {
                                                                if (starred) "Message starred" else "Message unstarred"
                                                            } else {
                                                                "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                            }
                                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    onVotePoll = { m, selected ->
                                                        scope.launch {
                                                            val res = app.syncRepository.votePoll(m, selected)
                                                            val msg = if (res.isSuccess) "Vote submitted" else "Vote failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    availableForwardChats = chats,
                                                    onForwardMessage = { m, targets ->
                                                        scope.launch {
                                                            val count = app.syncRepository.forwardMessage(m, targets)
                                                            if (count > 0) {
                                                                Toast.makeText(
                                                                    context,
                                                                    if (count == 1) "Forwarded to 1 chat" else "Forwarded to $count chats",
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        }
                                                    },
                                                    linkPreviewsEnabled = !prefs.disableLinkPreviews,
                                                    groupParticipants = groupParts,
                                                    onTypingChange = { composing ->
                                                        scope.launch { app.syncRepository.sendTyping(selectedJid, composing) }
                                                    },
                                                    onRetryUndecryptable = { _ ->
                                                        app.bridge.sendCommand("RECONNECT_NETWORK")
                                                    },
                                                    onOpenMedia = handleOpenMedia,
                                                    onOpenChatInfo = { backStack.add(AppRoute.ChatInfo(selectedJid)) },
                                                    receiptTimestampsProvider = { m -> app.syncRepository.receiptTimestampsFor(m) },
                                                    onBack = { scope.launch { navigator.navigateBack() } }
                                                )
                                            }
                                        }
                                    }
                                )
                                    } else {
                                        val statuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
                                        val channels by app.syncRepository.channels.collectAsState()
                                        StatusRoot(
                                            statuses = statuses,
                                            channels = channels,
                                            avatarPaths = avatarPaths,
                                            isLoadingChannels = isLoadingChannels,
                                            onRequestAvatar = { key -> app.syncRepository.ensureAvatarLoaded(key, preview = true) },
                                            onOpenStatus = { st ->
                                                scope.launch { app.syncRepository.markStatusViewed(st.id) }
                                                backStack.add(AppRoute.StatusViewer(st))
                                            },
                                            onCreateStatus = { backStack.add(AppRoute.StatusComposer) },
                                            onRefreshChannels = {
                                                scope.launch {
                                                    isLoadingChannels = true
                                                    val res = app.syncRepository.refreshChannels()
                                                    isLoadingChannels = false
                                                    if (res.isFailure) {
                                                        Toast.makeText(
                                                            context,
                                                            "Couldn't load channels: ${res.exceptionOrNull()?.message ?: "error"}",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            },
                                            onJoinChannel = { code ->
                                                scope.launch {
                                                    val res = app.syncRepository.joinChannelByInvite(code)
                                                    res.onSuccess { ch ->
                                                        Toast.makeText(context, "Followed ${ch.name}", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, "Failed: ${err.message ?: "error"}", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            onOpenChannel = { ch ->
                                                backStack.add(AppRoute.ChannelDetail(ch.jid))
                                            }
                                        )
                                    }
                                }
                                var dockVisible by remember { mutableStateOf(true) }
                                var prevScrollIndex by remember { mutableStateOf(0) }
                                var prevScrollOffset by remember { mutableStateOf(0) }
                                LaunchedEffect(chatsListState.firstVisibleItemIndex, chatsListState.firstVisibleItemScrollOffset, activeTab) {
                                    if (activeTab != RootTab.CHATS) {
                                        dockVisible = true
                                        return@LaunchedEffect
                                    }
                                    val idx = chatsListState.firstVisibleItemIndex
                                    val off = chatsListState.firstVisibleItemScrollOffset
                                    if (idx == 0 && off < 40) {
                                        dockVisible = true
                                    } else if (idx > prevScrollIndex || (idx == prevScrollIndex && off > prevScrollOffset + 12)) {
                                        dockVisible = false
                                    } else if (idx < prevScrollIndex || (idx == prevScrollIndex && off < prevScrollOffset - 12)) {
                                        dockVisible = true
                                    }
                                    prevScrollIndex = idx
                                    prevScrollOffset = off
                                }
                                WhatsForkFloatingDock(
                                    activeTab = activeTab,
                                    onSelectTab = { tab ->
                                        activeTab = tab
                                        dockVisible = true
                                        scope.launch {
                                            homePagerState.animateScrollToPage(
                                                page = if (tab == RootTab.STATUS) 1 else 0,
                                                animationSpec = GoogleMessagesMotion.snappySpring()
                                            )
                                        }
                                    },
                                    onActionClick = {
                                        when (activeTab) {
                                            RootTab.STATUS -> backStack.add(AppRoute.StatusComposer)
                                            else -> backStack.add(AppRoute.ContactPicker)
                                        }
                                    },
                                    unreadChatsCount = unreadChatsCount,
                                    visible = dockVisible,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                                }
                            }
                            is AppRoute.ChatDetail -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                val msgs by app.syncRepository.observeMessages(route.chatJid).collectAsState(initial = emptyList())
                                val typingByChat by app.syncRepository.typingByChat.collectAsState()
                                val presenceByChat by app.syncRepository.presenceByChat.collectAsState()
                                DisposableEffect(route.chatJid) {
                                    app.syncRepository.setActiveChat(route.chatJid)
                                    onDispose { app.syncRepository.setActiveChat(null) }
                                }
                                LaunchedEffect(route.chatJid) {
                                    app.syncRepository.subscribePresence(route.chatJid)
                                }
                                var groupParts by remember(route.chatJid) { mutableStateOf<List<WaGroupParticipant>>(emptyList()) }
                                LaunchedEffect(route.chatJid, chat?.isGroup) {
                                    if (chat?.isGroup == true) {
                                        groupParts = app.syncRepository.fetchGroupInfo(route.chatJid)?.participants.orEmpty()
                                    }
                                }
                                val initialUnread = remember(route.chatJid) { chat?.unreadCount ?: 0 }
                                ChatDetailScreen(
                                    chat = chat,
                                    messages = msgs,
                                    initialDraft = app.syncRepository.getDraft(route.chatJid),
                                    onDraftChanged = { app.syncRepository.saveDraft(route.chatJid, it) },
                                    initialUnreadCount = initialUnread,
                                    avatarPath = avatarPaths[route.chatJid],
                                    onRequestAvatar = { app.syncRepository.ensureAvatarLoaded(route.chatJid, preview = true) },
                                    avatarPaths = avatarPaths,
                                    onRequestSenderAvatar = { senderJid -> app.syncRepository.ensureAvatarLoaded(senderJid, preview = true) },
                                    typingState = typingByChat[route.chatJid],
                                    presence = presenceByChat[route.chatJid],
                                    onSendMessage = { text, replyTo ->
                                        scope.launch {
                                            app.syncRepository.enqueueOutgoingMessage(
                                                chatJid = route.chatJid,
                                                text = text,
                                                replyToMsgId = replyTo?.serverMsgId ?: replyTo?.clientMsgId,
                                                replyToSender = replyTo?.senderJid,
                                                replyToText = replyTo?.body
                                            )
                                        }
                                    },
                                    onEditMessage = { id, newText ->
                                        scope.launch { app.syncRepository.editMessage(route.chatJid, id, newText) }
                                    },
                                    onSendMedia = { uri, kind ->
                                        scope.launch { app.syncRepository.enqueueOutgoingMedia(route.chatJid, uri, kind) }
                                    },
                                    onSendMediaWithCaption = { uri, kind, caption, hd ->
                                        scope.launch { app.syncRepository.enqueueOutgoingMedia(route.chatJid, uri, kind, caption, hd) }
                                    },
                                    onAutoDownloadMedia = { m ->
                                        scope.launch { app.syncRepository.autoDownloadMediaOnce(m) }
                                    },
                                    composerPillModifier = Modifier.sharedBounds(
                                        rememberSharedContentState(key = "dock_to_composer_pill"),
                                        animatedVisibilityScope = this@AnimatedContent
                                    ),
                                    composerFabModifier = Modifier.sharedBounds(
                                        rememberSharedContentState(key = "dock_to_composer_fab"),
                                        animatedVisibilityScope = this@AnimatedContent
                                    ),
                                    onSendVoiceNote = { file, dur, mime ->
                                        scope.launch { app.syncRepository.enqueueOutgoingVoiceNote(route.chatJid, file, dur, mime) }
                                    },
                                    onSendPoll = { q, opts, multi ->
                                        scope.launch { app.syncRepository.enqueueOutgoingPoll(route.chatJid, q, opts, multi) }
                                    },
                                    onRetryFailed = { m ->
                                        scope.launch { app.syncRepository.retryFailedMessage(m) }
                                    },
                                    onDeleteMessage = { id ->
                                        scope.launch { app.syncRepository.deleteMessage(id, revokeForEveryone = false) }
                                    },
                                    onRevokeMessage = { id ->
                                        scope.launch { app.syncRepository.deleteMessage(id, revokeForEveryone = true) }
                                    },
                                    onReactMessage = { id, emoji ->
                                        scope.launch { app.syncRepository.reactToMessage(route.chatJid, id, emoji) }
                                    },
                                    starredMessageIds = prefs.starredMessageIds,
                                    onStarMessage = { m, starred ->
                                        scope.launch {
                                            val res = app.syncRepository.starMessage(m, starred)
                                            val msg = if (res.isSuccess) {
                                                if (starred) "Message starred" else "Message unstarred"
                                            } else {
                                                "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onVotePoll = { m, selected ->
                                        scope.launch {
                                            val res = app.syncRepository.votePoll(m, selected)
                                            val msg = if (res.isSuccess) "Vote submitted" else "Vote failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    availableForwardChats = chats,
                                    onForwardMessage = { m, targets ->
                                        scope.launch {
                                            val count = app.syncRepository.forwardMessage(m, targets)
                                            if (count > 0) {
                                                Toast.makeText(
                                                    context,
                                                    if (count == 1) "Forwarded to 1 chat" else "Forwarded to $count chats",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    linkPreviewsEnabled = !prefs.disableLinkPreviews,
                                    groupParticipants = groupParts,
                                    onLoadOlderMessages = {
                                        scope.launch {
                                            val res = app.syncRepository.fetchChatHistory(route.chatJid, 50)
                                            val toastMsg = if (res.isSuccess) {
                                                "Syncing older messages… Keep primary WhatsApp open briefly"
                                            } else {
                                                res.exceptionOrNull()?.message ?: "Couldn't request history"
                                            }
                                            Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    onTypingChange = { composing ->
                                        scope.launch { app.syncRepository.sendTyping(route.chatJid, composing) }
                                    },
                                    onRetryUndecryptable = { _ -> app.bridge.sendCommand("RECONNECT_NETWORK") },
                                    onOpenMedia = handleOpenMedia,
                                    onOpenChatInfo = { backStack.add(AppRoute.ChatInfo(route.chatJid)) },
                                    onOpenMediaDocsLinks = { backStack.add(AppRoute.ChatMediaDocsLinks(route.chatJid)) },
                                    wallpaperUri = prefs.effectiveWallpaperForChat(route.chatJid),
                                    receiptTimestampsProvider = { m -> app.syncRepository.receiptTimestampsFor(m) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.ChatInfo -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                var groupInfo by remember(route.chatJid) { mutableStateOf<WaGroupInfo?>(null) }
                                var storageBytes by remember(route.chatJid) { mutableStateOf(0L) }
                                LaunchedEffect(route.chatJid) {
                                    storageBytes = app.syncRepository.calculateChatStorageBytes(route.chatJid)
                                    if (route.chatJid.endsWith("@g.us")) {
                                        groupInfo = app.syncRepository.fetchGroupInfo(route.chatJid)
                                    }
                                }
                                val blockedJids by app.syncRepository.blockedJids.collectAsState()
                                ChatInfoScreen(
                                    chat = chat,
                                    avatarPath = avatarPaths[route.chatJid],
                                    onRequestAvatar = { app.syncRepository.ensureAvatarLoaded(route.chatJid, preview = false) },
                                    onOpenAvatarViewer = { path -> backStack.add(AppRoute.MediaViewer(path, chat?.displayName ?: "Profile photo")) },
                                    groupInfo = groupInfo,
                                    chatStorageBytes = storageBytes,
                                    disappearingTimer = prefs.effectiveDisappearingTimer(route.chatJid),
                                    mediaVisibility = prefs.effectiveMediaVisibility(route.chatJid),
                                    isLocked = route.chatJid in prefs.lockedChatJids,
                                    isFavourite = route.chatJid in prefs.favouriteChatJids,
                                    isStatusMuted = route.chatJid in prefs.mutedStatusJids,
                                    onTogglePin = { p -> scope.launch { app.syncRepository.setChatPinned(route.chatJid, p) } },
                                    onToggleMute = { m -> scope.launch { app.syncRepository.setChatMuted(route.chatJid, m) } },
                                    onToggleArchive = { a -> scope.launch { app.syncRepository.setChatArchived(route.chatJid, a) } },
                                    onSearchInChat = { backStack.add(AppRoute.ChatMediaDocsLinks(route.chatJid)) },
                                    onOpenMediaDocsLinks = { backStack.add(AppRoute.ChatMediaDocsLinks(route.chatJid)) },
                                    onOpenChatTheme = { backStack.add(AppRoute.ChatTheme(route.chatJid)) },
                                    onOpenDisappearing = { backStack.add(AppRoute.DisappearingMessages(route.chatJid)) },
                                    onSelectMediaVisibility = { opt ->
                                        scope.launch { app.prefsRepository.setChatMediaVisibility(route.chatJid, opt) }
                                    },
                                    isBlocked = route.chatJid in blockedJids,
                                    onToggleBlock = { block ->
                                        scope.launch {
                                            val res = if (block) app.syncRepository.blockContact(route.chatJid) else app.syncRepository.unblockContact(route.chatJid)
                                            val msg = if (res.isSuccess) {
                                                if (block) "Contact blocked" else "Contact unblocked"
                                            } else {
                                                "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onToggleChatLock = { locked ->
                                        scope.launch {
                                            app.prefsRepository.setChatLocked(route.chatJid, locked)
                                            app.syncRepository.setChatLockedRemote(route.chatJid, locked)
                                        }
                                    },
                                    onToggleFavourite = { fav ->
                                        scope.launch { app.prefsRepository.setChatFavourite(route.chatJid, fav) }
                                    },
                                    onToggleStatusMute = { muted ->
                                        scope.launch {
                                            app.prefsRepository.setStatusMuted(route.chatJid, muted)
                                            app.syncRepository.setStatusMutedRemote(route.chatJid, muted)
                                        }
                                    },
                                    onClearChat = {
                                        scope.launch {
                                            val res = app.syncRepository.clearChat(route.chatJid)
                                            val msg = if (res.isSuccess) "Chat cleared" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onEditGroupSubject = { subject ->
                                        scope.launch {
                                            val res = app.syncRepository.setGroupSubject(route.chatJid, subject)
                                            val msg = if (res.isSuccess) "Group name updated" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (res.isSuccess) {
                                                groupInfo = app.syncRepository.fetchGroupInfo(route.chatJid)
                                            }
                                        }
                                    },
                                    onEditGroupDescription = { desc ->
                                        scope.launch {
                                            val res = app.syncRepository.setGroupDescription(route.chatJid, desc)
                                            val msg = if (res.isSuccess) "Group description updated" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (res.isSuccess) {
                                                groupInfo = app.syncRepository.fetchGroupInfo(route.chatJid)
                                            }
                                        }
                                    },
                                    onCopyGroupInviteLink = {
                                        scope.launch {
                                            val res = app.syncRepository.getGroupInviteLink(route.chatJid)
                                            res.onSuccess { link ->
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Group invite link", link))
                                                Toast.makeText(context, "Invite link copied", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Failed: ${err.message ?: "error"}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onLeaveGroup = {
                                        scope.launch {
                                            val res = app.syncRepository.leaveGroup(route.chatJid)
                                            val msg = if (res.isSuccess) "Left group" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (res.isSuccess && backStack.size > 1) {
                                                backStack.removeAt(backStack.lastIndex)
                                            }
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.ChatMediaDocsLinks -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                val msgs by app.syncRepository.observeMessages(route.chatJid).collectAsState(initial = emptyList())
                                val title = chat?.let {
                                    ContactPhoneFormatter.formatChatTitle(it.displayName, it.jid, it.phoneNumber)
                                } ?: "Chat"
                                ChatMediaDocsLinksScreen(
                                    chatTitle = title,
                                    messages = msgs,
                                    onOpenMedia = handleOpenMedia,
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.ChatTheme -> {
                                val jid = route.chatJid
                                ChatThemeScreen(
                                    title = if (jid == null) "Default chat theme" else "Chat theme",
                                    initialTheme = if (jid == null) {
                                        ChatThemePreset.fromId(prefs.defaultChatThemeId)
                                    } else {
                                        prefs.effectiveThemeForChat(jid)
                                    },
                                    initialWallpaperUri = if (jid == null) {
                                        prefs.defaultWallpaperUri
                                    } else {
                                        prefs.effectiveWallpaperForChat(jid)
                                    },
                                    onApply = { preset, wallUri ->
                                        scope.launch {
                                            if (jid == null) {
                                                app.prefsRepository.setDefaultChatTheme(preset.id, wallUri)
                                            } else {
                                                app.prefsRepository.setChatTheme(jid, preset.id, wallUri)
                                            }
                                        }
                                    },
                                    onResetToDefault = {
                                        scope.launch {
                                            if (jid == null) {
                                                app.prefsRepository.setDefaultChatTheme(ChatThemePreset.DEFAULT.id, null)
                                            } else {
                                                app.prefsRepository.setChatTheme(jid, null, null)
                                            }
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.DisappearingMessages -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                val title = chat?.let {
                                    ContactPhoneFormatter.formatChatTitle(it.displayName, it.jid, it.phoneNumber)
                                } ?: "Contact"
                                DisappearingMessagesScreen(
                                    chatTitle = title,
                                    currentTimer = prefs.effectiveDisappearingTimer(route.chatJid),
                                    onSelectTimer = { timer ->
                                        scope.launch {
                                            app.prefsRepository.setDisappearingTimer(route.chatJid, timer)
                                            if (route.chatJid.endsWith("@g.us")) {
                                                val secs = when (timer) {
                                                    DisappearingTimer.OFF -> 0
                                                    DisappearingTimer.HOURS_24 -> 86_400
                                                    DisappearingTimer.DAYS_7 -> 604_800
                                                    DisappearingTimer.DAYS_90 -> 7_776_000
                                                }
                                                val res = app.syncRepository.setGroupDisappearingTimer(route.chatJid, secs)
                                                if (res.isFailure) {
                                                    Toast.makeText(
                                                        context,
                                                        "Saved locally; group sync failed: ${res.exceptionOrNull()?.message ?: "error"}",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.MediaViewer -> {
                                val galleryMsgs by remember(route.chatJid) {
                                    if (!route.chatJid.isNullOrBlank()) {
                                        app.syncRepository.observeMessages(route.chatJid)
                                    } else {
                                        kotlinx.coroutines.flow.flowOf(emptyList())
                                    }
                                }.collectAsState(initial = emptyList())
                                val galleryItems = remember(galleryMsgs, route.path, route.label) {
                                    val visual = galleryMsgs
                                        .sortedBy { it.timestampMs }
                                        .mapNotNull { m ->
                                            val p = m.mediaPath?.takeIf { it.isNotBlank() && File(it).exists() } ?: return@mapNotNull null
                                            val ext = File(p).extension.lowercase()
                                            val isVis = m.mediaType in setOf("image", "sticker", "video") ||
                                                ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp", "mp4", "mkv", "3gp", "webm", "mov", "m4v")
                                            if (isVis) p to (m.mediaLabel ?: m.fileName ?: "Media") else null
                                        }
                                    if (visual.any { it.first == route.path }) visual
                                    else if (!route.path.isNullOrBlank()) listOf(route.path to route.label)
                                    else emptyList()
                                }
                                MediaViewerOverlay(
                                    mediaPath = route.path,
                                    label = route.label,
                                    galleryItems = galleryItems,
                                    onSaveToGallery = { path ->
                                        val file = File(path)
                                        val ext = file.extension.lowercase()
                                        val isVid = ext in setOf("mp4", "mkv", "3gp", "webm", "mov", "m4v")
                                        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                                            ?: if (isVid) "video/mp4" else "image/jpeg"
                                        runCatching {
                                            app.syncRepository.saveMediaToDeviceGallery(file, mime)
                                            Toast.makeText(context, "Saved to Gallery", Toast.LENGTH_SHORT).show()
                                        }.onFailure {
                                            Toast.makeText(context, "Couldn't save media", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onShareMedia = { path ->
                                        runCatching {
                                            val file = File(path)
                                            val ext = file.extension.lowercase()
                                            val isVid = ext in setOf("mp4", "mkv", "3gp", "webm", "mov", "m4v")
                                            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                                                ?: if (isVid) "video/mp4" else "image/jpeg"
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = mime
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share media"))
                                        }.onFailure {
                                            Toast.makeText(context, "Couldn't share media", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            AppRoute.Search -> {
                                var searchQuery by remember { mutableStateOf("") }
                                val results by app.syncRepository.searchChats(searchQuery).collectAsState(initial = chats)
                                val msgResults by app.syncRepository.searchMessages(searchQuery).collectAsState(initial = emptyList())
                                SearchScreen(
                                    chats = results,
                                    matchedMessages = msgResults,
                                    onQueryChange = { searchQuery = it },
                                    onChatClick = { jid -> backStack.add(AppRoute.ChatDetail(jid)) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            AppRoute.ContactPicker -> {
                                LaunchedEffect(Unit) {
                                    app.syncRepository.refreshContacts()
                                }
                                ContactPickerScreen(
                                    chats = chats,
                                    contacts = contacts,
                                    onSelectChat = { jid ->
                                        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                        backStack.add(AppRoute.ChatDetail(jid))
                                    },
                                    onStartChatByPhone = { phone ->
                                        scope.launch {
                                            val jid = app.syncRepository.startNewChat(phone)
                                            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                            backStack.add(AppRoute.ChatDetail(jid))
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            AppRoute.Archived -> {
                                val archivedChats by app.syncRepository.archivedChats.collectAsState(initial = emptyList())
                                ArchivedChatsScreen(
                                    archivedChats = archivedChats,
                                    onChatClick = { jid -> backStack.add(AppRoute.ChatDetail(jid)) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            AppRoute.Status -> {
                                val statuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
                                val channels by app.syncRepository.channels.collectAsState()
                                var isLoadingChannels by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) {
                                    isLoadingChannels = true
                                    app.syncRepository.refreshChannels()
                                    isLoadingChannels = false
                                }
                                StatusRoot(
                                    statuses = statuses,
                                    channels = channels,
                                    avatarPaths = avatarPaths,
                                    isLoadingChannels = isLoadingChannels,
                                    onRequestAvatar = { key -> app.syncRepository.ensureAvatarLoaded(key, preview = true) },
                                    onOpenStatus = { st ->
                                        scope.launch { app.syncRepository.markStatusViewed(st.id) }
                                        backStack.add(AppRoute.StatusViewer(st))
                                    },
                                    onCreateStatus = { backStack.add(AppRoute.StatusComposer) },
                                    onRefreshChannels = {
                                        scope.launch {
                                            isLoadingChannels = true
                                            val res = app.syncRepository.refreshChannels()
                                            isLoadingChannels = false
                                            if (res.isFailure) {
                                                Toast.makeText(
                                                    context,
                                                    "Couldn't load channels: ${res.exceptionOrNull()?.message ?: "error"}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    onJoinChannel = { code ->
                                        scope.launch {
                                            val res = app.syncRepository.joinChannelByInvite(code)
                                            res.onSuccess { ch ->
                                                Toast.makeText(context, "Followed ${ch.name}", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Failed: ${err.message ?: "error"}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onOpenChannel = { ch ->
                                        backStack.add(AppRoute.ChannelDetail(ch.jid))
                                    }
                                )
                            }
                            is AppRoute.StatusViewer -> {
                                val statuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
                                val authorKey = when {
                                    route.status.isMine -> "me"
                                    route.status.authorName.isNotBlank() && !route.status.authorName.startsWith("+") ->
                                        "name:${route.status.authorName.trim().lowercase(java.util.Locale.US)}"
                                    else -> "jid:${route.status.authorJid.substringBefore('@')}"
                                }
                                val viewerNowMs = remember(route.status.id) { System.currentTimeMillis() }
                                val isViewingArchived = route.status.isExpiredStatus(viewerNowMs)
                                val authorBundle = remember(statuses, authorKey, isViewingArchived) {
                                    statuses.filter { st ->
                                        st.isDisplayableStatus() &&
                                            st.isExpiredStatus(viewerNowMs) == isViewingArchived &&
                                            run {
                                                val k = when {
                                                    st.isMine -> "me"
                                                    st.authorName.isNotBlank() && !st.authorName.startsWith("+") ->
                                                        "name:${st.authorName.trim().lowercase(java.util.Locale.US)}"
                                                    else -> "jid:${st.authorJid.substringBefore('@')}"
                                                }
                                                k == authorKey
                                            }
                                    }.sortedBy { it.timestampMs }.ifEmpty { listOf(route.status) }
                                }
                                StatusViewerOverlay(
                                    status = route.status,
                                    bundledStatuses = authorBundle,
                                    resolveLocalPath = { sid -> app.syncRepository.statusImageFile(sid)?.absolutePath },
                                    imagePath = app.syncRepository.statusImageFile(route.status.id)?.absolutePath,
                                    isAuthorMuted = route.status.authorJid in prefs.mutedStatusJids,
                                    onToggleMuteAuthor = if (!route.status.isMine) {
                                        { muted ->
                                            scope.launch {
                                                app.prefsRepository.setStatusMuted(route.status.authorJid, muted)
                                                app.syncRepository.setStatusMutedRemote(route.status.authorJid, muted)
                                                Toast.makeText(
                                                    context,
                                                    if (muted) "Muted ${route.status.authorName}'s updates"
                                                    else "Unmuted ${route.status.authorName}'s updates",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    } else null,
                                    onMarkViewed = { sid ->
                                        scope.launch { app.syncRepository.markStatusViewed(sid) }
                                    },
                                    onEnsureMedia = { sid ->
                                        app.syncRepository.ensureStatusMediaDownloaded(sid)?.absolutePath
                                    },
                                onSaveToGallery = { path ->
                                    val file = File(path)
                                    val ext = file.extension.lowercase()
                                    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                                        ?: if (ext == "mp4") "video/mp4" else "image/jpeg"
                                    runCatching {
                                        app.syncRepository.saveMediaToDeviceGallery(file, mime)
                                        Toast.makeText(context, "Saved to Gallery", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "Couldn't save status media", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onOpenExternalVideo = { path ->
                                    runCatching {
                                        val file = File(path)
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, "video/*")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Play status video"))
                                    }.onFailure {
                                        Toast.makeText(context, "No video player found", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                    onDelete = if (route.status.isMine) {
                                        { sid ->
                                            scope.launch {
                                                val res = app.syncRepository.revokeStatus(sid)
                                                val msg = if (res.isSuccess) "Status deleted" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                        }
                                    } else null,
                                    onReplyStatus = if (!route.status.isMine) {
                                        { st, replyText ->
                                            scope.launch {
                                                val preview = st.previewText.ifBlank { "Status update" }
                                                app.syncRepository.enqueueOutgoingMessage(
                                                    chatJid = st.authorJid,
                                                    text = replyText,
                                                    replyToMsgId = st.id,
                                                    replyToSender = st.authorJid,
                                                    replyToText = "Status: $preview"
                                                )
                                                Toast.makeText(context, "Reply sent to ${st.authorName}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } else null,
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            AppRoute.StatusComposer -> StatusComposerScreen(
                                onPostTextStatus = { text ->
                                    scope.launch {
                                        val res = app.syncRepository.postTextStatus(text)
                                        val msg = if (res.isSuccess) "Status posted" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                },
                                onPostImageStatus = { uri, caption ->
                                    scope.launch {
                                        Toast.makeText(context, "Uploading photo status…", Toast.LENGTH_SHORT).show()
                                        val res = app.syncRepository.postImageStatus(uri, caption)
                                        val msg = if (res.isSuccess) "Photo status posted" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                },
                                onPostVideoStatus = { uri, caption ->
                                    scope.launch {
                                        Toast.makeText(context, "Uploading video status…", Toast.LENGTH_SHORT).show()
                                        val res = app.syncRepository.postVideoStatus(uri, caption)
                                        val msg = if (res.isSuccess) "Video status posted" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                },
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                            )
                            is AppRoute.ChannelDetail -> {
                                val channels by app.syncRepository.channels.collectAsState()
                                val channel = channels.firstOrNull { it.jid == route.channelJid }
                                var channelMessages by remember(route.channelJid) { mutableStateOf<List<ChannelMessageInfo>>(emptyList()) }
                                var isLoadingMsgs by remember(route.channelJid) { mutableStateOf(true) }
                                LaunchedEffect(route.channelJid) {
                                    isLoadingMsgs = true
                                    channelMessages = app.syncRepository.fetchChannelMessages(route.channelJid).getOrDefault(emptyList())
                                    isLoadingMsgs = false
                                }
                                if (channel != null) {
                                    ChannelDetailScreen(
                                        channel = channel,
                                        messages = channelMessages,
                                        isLoading = isLoadingMsgs,
                                        onRefresh = {
                                            scope.launch {
                                                isLoadingMsgs = true
                                                channelMessages = app.syncRepository.fetchChannelMessages(route.channelJid).getOrDefault(channelMessages)
                                                isLoadingMsgs = false
                                            }
                                        },
                                        onToggleMute = { muted ->
                                            scope.launch {
                                                val res = app.syncRepository.muteChannel(route.channelJid, muted)
                                                val msg = if (res.isSuccess) {
                                                    if (muted) "Channel muted" else "Channel unmuted"
                                                } else {
                                                    "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                }
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onUnfollow = {
                                            scope.launch {
                                                val res = app.syncRepository.leaveChannel(route.channelJid)
                                                val msg = if (res.isSuccess) "Unfollowed channel" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                if (res.isSuccess && backStack.size > 1) {
                                                    backStack.removeAt(backStack.lastIndex)
                                                }
                                            }
                                        },
                                        onReactPost = { serverId, emoji ->
                                            scope.launch {
                                                val res = app.syncRepository.reactChannelPost(route.channelJid, serverId, emoji)
                                                val msg = if (res.isSuccess) "Reacted $emoji" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                    )
                                } else {
                                    LaunchedEffect(Unit) {
                                        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                    }
                                }
                            }
                            AppRoute.Settings -> {
                                val allStatuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
                                val archivedStatusCount = remember(allStatuses) {
                                    val now = System.currentTimeMillis()
                                    allStatuses.count { it.isDisplayableStatus() && it.isExpiredStatus(now) }
                                }
                                SettingsRoot(
                                prefs = prefs,
                                avatarPath = avatarPaths["me"],
                                connectionState = connectionState,
                                archivedCount = archivedCount,
                                starredCount = prefs.starredMessageIds.size,
                                archivedStatusCount = archivedStatusCount,
                                onRequestOwnAvatar = { app.syncRepository.ensureAvatarLoaded("me", preview = false) },
                                onOpenSubRoute = { sub -> backStack.add(AppRoute.SettingsSub(sub)) },
                                onOpenArchived = { backStack.add(AppRoute.Archived) },
                                onMarkAllRead = {
                                    scope.launch {
                                        chats.filter { it.unreadCount > 0 }.forEach {
                                            app.syncRepository.markChatRead(it.jid)
                                        }
                                    }
                                },
                                onSyncContacts = { app.syncRepository.syncContactsAndEnrichChats() },
                                onBack = {
                                    activeTab = RootTab.CHATS
                                    if (backStack.size > 1) {
                                        backStack.removeAt(backStack.lastIndex)
                                    } else {
                                        backStack.clear()
                                        backStack.add(AppRoute.Chats)
                                    }
                                }
                            )
                            }
                            is AppRoute.SettingsSub -> when (route.sub) {
                                SettingsSubRoute.PROFILE -> ProfileSettingsScreen(
                                    prefs = prefs,
                                    avatarPath = avatarPaths["me"],
                                    onRequestOwnAvatar = { app.syncRepository.ensureAvatarLoaded("me", preview = false) },
                                    onChangePhoto = { uri ->
                                        scope.launch {
                                            val res = app.syncRepository.setOwnProfilePicture(uri)
                                            val msg = if (res.isSuccess) "Profile photo updated" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onRemovePhoto = {
                                        scope.launch {
                                            val res = app.syncRepository.removeOwnProfilePicture()
                                            val msg = if (res.isSuccess) "Profile photo removed" else "Failed: ${res.exceptionOrNull()?.message ?: "error"}"
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onSaveProfile = { n, a ->
                                        scope.launch {
                                            app.prefsRepository.setProfile(n, a)
                                            app.syncRepository.updateProfileRemote(n, a)
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                                SettingsSubRoute.CHATS -> ChatsSettingsScreen(
                                    prefs = prefs,
                                    onToggleEnterIsSend = { scope.launch { app.prefsRepository.setEnterIsSend(it) } },
                                    onToggleMediaVisibility = { scope.launch { app.prefsRepository.setMediaVisibilityDefault(it) } },
                                    onSelectFontSize = { scope.launch { app.prefsRepository.setChatFontSize(it) } },
                                    onToggleKeepArchived = { scope.launch { app.prefsRepository.setKeepChatsArchived(it) } },
                                    onOpenDefaultChatTheme = { backStack.add(AppRoute.ChatTheme(null)) },
                                    onOpenLists = { backStack.add(AppRoute.SettingsSub(SettingsSubRoute.LISTS)) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                                SettingsSubRoute.LISTS -> ListsSettingsScreen(
                                    prefs = prefs,
                                    chats = chats,
                                    onSaveCustomList = { name, jids ->
                                        scope.launch {
                                            app.prefsRepository.upsertCustomList(name, jids)
                                            app.syncRepository.syncCustomListRemote(name, jids)
                                        }
                                    },
                                    onDeleteCustomList = { name ->
                                        scope.launch {
                                            app.prefsRepository.deleteCustomList(name)
                                            app.syncRepository.deleteCustomListRemote(name)
                                        }
                                    },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                                SettingsSubRoute.NOTIFICATIONS -> NotificationSettingsScreen(
                                    prefs = prefs,
                                    onToggleConversationTones = { scope.launch { app.prefsRepository.setConversationTones(it) } },
                                    onToggleHighPriority = { scope.launch { app.prefsRepository.setHighPriorityNotifications(it) } },
                                    onToggleReactionNotifications = { scope.launch { app.prefsRepository.setReactionNotifications(it) } },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                                SettingsSubRoute.PRIVACY -> {
                                    val blockedJids by app.syncRepository.blockedJids.collectAsState()
                                    LaunchedEffect(Unit) { app.syncRepository.refreshBlocklist() }
                                    PrivacySettingsScreen(
                                        prefs = prefs,
                                        blockedJids = blockedJids,
                                        onToggleReadReceipts = { scope.launch { app.prefsRepository.setSendReadReceipts(it) } },
                                        onToggleTypingIndicator = { scope.launch { app.prefsRepository.setSendTypingIndicator(it) } },
                                        onToggleOnlinePresence = { enabled ->
                                            scope.launch {
                                                app.prefsRepository.setShowOnlinePresence(enabled)
                                                app.syncRepository.setOnlinePresence(enabled)
                                            }
                                        },
                                        onToggleDisableLinkPreviews = { disabled ->
                                            scope.launch {
                                                app.prefsRepository.setDisableLinkPreviews(disabled)
                                                app.syncRepository.setLinkPreviewsDisabled(disabled)
                                            }
                                        },
                                        onUnblockContact = { jid ->
                                            scope.launch {
                                                val res = app.syncRepository.unblockContact(jid)
                                                val msg = if (res.isSuccess) "Contact unblocked" else "Failed to unblock"
                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onToggleAppLock = { scope.launch { app.prefsRepository.setAppLockEnabled(it) } },
                                        onSelectLockScreenMode = { scope.launch { app.prefsRepository.setLockScreenContentMode(it) } },
                                        onUnlinkDevice = { scope.launch { app.syncRepository.unlinkDevice() } },
                                        onClearHistory = { scope.launch { app.syncRepository.clearLocalHistory() } },
                                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                    )
                                }
                                SettingsSubRoute.STORAGE -> {
                                    var cacheBytes by remember { mutableStateOf(app.syncRepository.calculateCacheBytes()) }
                                    StorageAndDeviceSettingsScreen(
                                        connectionState = connectionState,
                                        aarVersion = app.bridge.aarProtocolVersion,
                                        cacheBytes = cacheBytes,
                                        onReconnect = { app.syncRepository.startBridge() },
                                        onClearCache = {
                                            app.syncRepository.clearMediaCache()
                                            cacheBytes = app.syncRepository.calculateCacheBytes()
                                        },
                                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                    )
                                }
                                SettingsSubRoute.APPEARANCE -> AppearanceSettingsScreen(
                                    prefs = prefs,
                                    onSelectTheme = { scope.launch { app.prefsRepository.setThemeMode(it) } },
                                    onToggleDynamicColor = { scope.launch { app.prefsRepository.setDynamicColor(it) } },
                                    onToggleAmoledBlack = { scope.launch { app.prefsRepository.setAmoledBlack(it) } },
                                    onToggleExpressiveGradients = { scope.launch { app.prefsRepository.setExpressiveGradients(it) } },
                                    onToggleUseSystemFont = { scope.launch { app.prefsRepository.setUseSystemFont(it) } },
                                    onToggleReducedMotion = { scope.launch { app.prefsRepository.setReducedMotion(it) } },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                                SettingsSubRoute.STARRED -> {
                                    val starredMessages by produceState(
                                        initialValue = emptyList<com.whatsfork.app.data.db.MessageEntity>(),
                                        key1 = prefs.starredMessageIds
                                    ) {
                                        value = app.syncRepository.getStarredMessages(prefs.starredMessageIds)
                                    }
                                    StarredMessagesScreen(
                                        starredMessages = starredMessages,
                                        chats = chats,
                                        onOpenChat = { jid ->
                                            backStack.add(AppRoute.ChatDetail(jid))
                                        },
                                        onUnstar = { msg ->
                                            scope.launch {
                                                app.syncRepository.starMessage(msg, false)
                                                Toast.makeText(context, "Message unstarred", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                    )
                                }
                                SettingsSubRoute.STATUS_ARCHIVE -> {
                                    val allStatuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
                                    val archivedStatuses = remember(allStatuses) {
                                        val now = System.currentTimeMillis()
                                        allStatuses
                                            .filter { it.isDisplayableStatus() && it.isExpiredStatus(now) }
                                            .sortedByDescending { it.timestampMs }
                                    }
                                    StatusArchiveScreen(
                                        archivedStatuses = archivedStatuses,
                                        resolveLocalPath = { sid -> app.syncRepository.statusImageFile(sid)?.absolutePath },
                                        onOpenStatus = { st -> backStack.add(AppRoute.StatusViewer(st)) },
                                        onSaveToGallery = { path ->
                                            val file = File(path)
                                            val ext = file.extension.lowercase()
                                            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                                                ?: if (ext == "mp4") "video/mp4" else "image/jpeg"
                                            runCatching {
                                                app.syncRepository.saveMediaToDeviceGallery(file, mime)
                                                Toast.makeText(context, "Saved to Gallery", Toast.LENGTH_SHORT).show()
                                            }.onFailure {
                                                Toast.makeText(context, "Couldn't save status media", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onDeleteStatus = { sid ->
                                            scope.launch {
                                                app.syncRepository.deleteArchivedStatusLocal(sid)
                                                Toast.makeText(context, "Archived status removed", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onClearAll = {
                                            scope.launch {
                                                archivedStatuses.forEach { st ->
                                                    app.syncRepository.deleteArchivedStatusLocal(st.id)
                                                }
                                                Toast.makeText(context, "Status archive cleared", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                    )
                                }
                                SettingsSubRoute.ABOUT -> AboutRisksScreen(
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                        }

                        }
                        }

                        if (currentRoute is AppRoute.Status) {
                            WhatsForkFloatingDock(
                                activeTab = activeTab,
                                onSelectTab = { tab ->
                                    activeTab = tab
                                    backStack.clear()
                                    backStack.add(AppRoute.Chats)
                                    scope.launch {
                                        homePagerState.animateScrollToPage(if (tab == RootTab.STATUS) 1 else 0)
                                    }
                                },
                                onActionClick = {
                                    when (activeTab) {
                                        RootTab.STATUS -> backStack.add(AppRoute.StatusComposer)
                                        else -> backStack.add(AppRoute.ContactPicker)
                                    }
                                },
                                unreadChatsCount = unreadChatsCount,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        val activePeek = peekingChat
                        val peekMessages by remember(activePeek?.jid) {
                            if (activePeek != null) app.syncRepository.observeMessages(activePeek.jid)
                            else kotlinx.coroutines.flow.flowOf(emptyList())
                        }.collectAsState(initial = emptyList())
                        val livePeekChat = activePeek?.let { pk -> chats.firstOrNull { it.jid == pk.jid } ?: pk }
                        ChatPeekOverlay(
                            chat = livePeekChat,
                            messages = peekMessages,
                            avatarPath = livePeekChat?.let { avatarPaths[it.jid] },
                            isFavourite = livePeekChat?.jid?.let { it in prefs.favouriteChatJids } == true,
                            onDismiss = { peekingChat = null },
                            onOpenChat = { jid ->
                                scope.launch { app.syncRepository.markChatRead(jid) }
                                backStack.add(AppRoute.ChatDetail(jid))
                            },
                            onOpenChatInfo = { jid -> backStack.add(AppRoute.ChatInfo(jid)) },
                            onTogglePin = { jid, pin ->
                                scope.launch { app.syncRepository.setChatPinned(jid, pin) }
                            },
                            onToggleMarkRead = { jid, read ->
                                scope.launch {
                                    if (read) app.syncRepository.markChatRead(jid)
                                    else app.syncRepository.markChatUnread(jid)
                                }
                            },
                            onToggleMute = { jid, mute ->
                                scope.launch { app.syncRepository.setChatMuted(jid, mute) }
                            },
                            onToggleFavourite = { jid, fav ->
                                scope.launch { app.prefsRepository.setChatFavourite(jid, fav) }
                            },
                            onArchive = { jid ->
                                scope.launch { app.syncRepository.setChatArchived(jid, true) }
                            },
                            onDelete = { jid ->
                                scope.launch { app.syncRepository.deleteChats(setOf(jid)) }
                            }
                        )
                    }
                    }
                }
            }
        }
    }
}
