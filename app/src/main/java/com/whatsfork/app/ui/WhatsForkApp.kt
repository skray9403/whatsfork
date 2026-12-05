package com.whatsfork.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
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
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.StatusEntity
import java.io.File
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.ui.components.RootTab
import com.whatsfork.app.ui.components.WhatsForkDockSpecs
import com.whatsfork.app.ui.components.WhatsForkFloatingDock
import com.whatsfork.app.ui.components.ZeroSumMorphingDock
import com.whatsfork.app.ui.screens.AboutRisksScreen
import com.whatsfork.app.ui.screens.AppLockGate
import com.whatsfork.app.ui.screens.AppearanceSettingsScreen
import com.whatsfork.app.ui.screens.ArchivedChatsScreen
import com.whatsfork.app.ui.screens.ChatDetailScreen
import com.whatsfork.app.ui.screens.ChatInfoScreen
import com.whatsfork.app.ui.screens.ChatsRoot
import com.whatsfork.app.ui.screens.ConnectionDiagnosticsScreen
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
import com.whatsfork.app.ui.screens.StorageSettingsScreen
import com.whatsfork.app.ui.theme.WhatsForkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface AppRoute {
    data object Chats : AppRoute
    data object Status : AppRoute
    data object Settings : AppRoute
    data class ChatDetail(val chatJid: String) : AppRoute
    data class ChatInfo(val chatJid: String) : AppRoute
    data class MediaViewer(val path: String?, val label: String) : AppRoute
    data object Search : AppRoute
    data object ContactPicker : AppRoute
    data object Archived : AppRoute
    data class StatusViewer(val status: StatusEntity) : AppRoute
    data object StatusComposer : AppRoute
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
    val archivedChats by app.syncRepository.archivedChats.collectAsState(initial = emptyList())
    val archivedCount by app.syncRepository.archivedCount.collectAsState(initial = 0)
    val statuses by app.syncRepository.statuses.collectAsState(initial = emptyList())
    val historySync by app.syncRepository.historySyncState.collectAsState()
    val connectionState by app.syncRepository.connectionState.collectAsState()
    val contacts by app.syncRepository.contacts.collectAsState()
    val typingByChat by app.syncRepository.typingByChat.collectAsState()

    var unlockedThisSession by remember { mutableStateOf(false) }
    var pairingCode by remember { mutableStateOf<String?>(null) }
    var qrPayload by remember { mutableStateOf<String?>(null) }
    var isPairingLoading by remember { mutableStateOf(false) }
    var pairingError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            app.syncRepository.startBridge()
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
            if (file == null) {
                val rawErr = result.exceptionOrNull()?.message.orEmpty()
                val friendly = when {
                    rawErr.contains("404") || rawErr.contains("410") ->
                        "Media expired on WhatsApp servers"
                    rawErr.isNotBlank() ->
                        "Couldn't download: ${rawErr.take(90)}"
                    else ->
                        "Couldn't download media"
                }
                Toast.makeText(context, friendly, Toast.LENGTH_LONG).show()
            } else {
                when (m.mediaType) {
                    "image", "sticker", null -> {
                        backStack.add(AppRoute.MediaViewer(file.absolutePath, m.mediaLabel ?: "Media"))
                    }
                    "voice", "audio" -> {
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
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveBackEdge by remember { mutableStateOf(BackEventCompat.EDGE_LEFT) }

    val currentRoute = backStack.last()
    val previousRoute = backStack.getOrNull(backStack.lastIndex - 1) ?: AppRoute.Chats
    val canGoBack = backStack.size > 1

    PredictiveBackHandler(enabled = canGoBack) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                predictiveBackProgress = backEvent.progress
                predictiveBackEdge = backEvent.swipeEdge
            }
            predictiveBackProgress = 0f
            if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    val chatsListState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            chatsListState.firstVisibleItemIndex > 0 || chatsListState.firstVisibleItemScrollOffset > 70
        }
    }

    WhatsForkTheme(
        themeMode = prefs.themeMode,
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
                    Box(modifier = Modifier.fillMaxSize()) {
                        val isRootTarget = currentRoute is AppRoute.Chats ||
                            currentRoute is AppRoute.Status ||
                            currentRoute is AppRoute.Settings
                        AnimatedContent(
                            targetState = currentRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (predictiveBackProgress > 0f) {
                                        val p = predictiveBackProgress.coerceIn(0f, 1f)
                                        val sVal = 1f - 0.08f * p
                                        scaleX = sVal
                                        scaleY = sVal
                                        val dir = if (predictiveBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                        translationX = dir * 24.dp.toPx() * p
                                        shape = RoundedCornerShape(28.dp * p)
                                        clip = true
                                    }
                                },
                            transitionSpec = {
                                val enteringRoot = targetState is AppRoute.Chats ||
                                    targetState is AppRoute.Status ||
                                    targetState is AppRoute.Settings
                                val leavingRoot = initialState is AppRoute.Chats ||
                                    initialState is AppRoute.Status ||
                                    initialState is AppRoute.Settings
                                if (enteringRoot && leavingRoot) {
                                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                } else if (!enteringRoot) {
                                    (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(200))) togetherWith
                                        (slideOutHorizontally(tween(240)) { -it / 10 } + fadeOut(tween(140)))
                                } else {
                                    (slideInHorizontally(tween(240)) { -it / 10 } + fadeIn(tween(200))) togetherWith
                                        (slideOutHorizontally(tween(240)) { it / 5 } + fadeOut(tween(140)))
                                }
                            },
                            label = "whatsforkRouteTransition"
                        ) { route ->
                        when (route) {
                            AppRoute.Chats -> {
                                val navigator = rememberListDetailPaneScaffoldNavigator<String>()
                                ListDetailPaneScaffold(
                                    directive = navigator.scaffoldDirective,
                                    value = navigator.scaffoldValue,
                                    listPane = {
                                        AnimatedPane {
                                            ChatsRoot(
                                                chats = chats,
                                                archivedCount = archivedCount,
                                                historySyncState = historySync,
                                                connectionState = connectionState,
                                                listState = chatsListState,
                                                onChatClick = { jid ->
                                                    scope.launch { app.syncRepository.markChatRead(jid) }
                                                    if (navigator.scaffoldDirective.maxHorizontalPartitions > 1) {
                                                        scope.launch {
                                                            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, jid)
                                                        }
                                                    } else {
                                                        backStack.add(AppRoute.ChatDetail(jid))
                                                    }
                                                },
                                                onSearchClick = { backStack.add(AppRoute.Search) },
                                                onArchivedClick = { backStack.add(AppRoute.Archived) },
                                                onDiagnosticsClick = {
                                                    backStack.add(AppRoute.SettingsSub(SettingsSubRoute.CONNECTION))
                                                },
                                                onStartChatClick = { backStack.add(AppRoute.ContactPicker) },
                                                onStatusClick = {
                                                    activeTab = RootTab.STATUS
                                                    backStack.add(AppRoute.Status)
                                                },
                                                onSettingsClick = {
                                                    activeTab = RootTab.SETTINGS
                                                    backStack.clear()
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
                                                onSyncContacts = { app.syncRepository.syncContactsAndEnrichChats() }
                                            )
                                        }
                                    },
                                    detailPane = {
                                        val selectedJid = navigator.currentDestination?.contentKey
                                        if (selectedJid != null) {
                                            val chat by app.syncRepository.observeChat(selectedJid).collectAsState(initial = null)
                                            val msgs by app.syncRepository.observeMessages(selectedJid).collectAsState(initial = emptyList())
                                            AnimatedPane {
                                                ChatDetailScreen(
                                                    chat = chat,
                                                    messages = msgs,
                                                    showBackPill = false,
                                                    typingState = typingByChat[selectedJid],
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
                                                    onTypingChange = { composing ->
                                                        scope.launch { app.syncRepository.sendTyping(selectedJid, composing) }
                                                    },
                                                    onRetryUndecryptable = { _ ->
                                                        app.bridge.sendCommand("RECONNECT_NETWORK")
                                                    },
                                                    onOpenMedia = handleOpenMedia,
                                                    onOpenChatInfo = { backStack.add(AppRoute.ChatInfo(selectedJid)) },
                                                    onBack = { scope.launch { navigator.navigateBack() } }
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                            is AppRoute.ChatDetail -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                val msgs by app.syncRepository.observeMessages(route.chatJid).collectAsState(initial = emptyList())
                                ChatDetailScreen(
                                    chat = chat,
                                    messages = msgs,
                                    typingState = typingByChat[route.chatJid],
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
                                    onTypingChange = { composing ->
                                        scope.launch { app.syncRepository.sendTyping(route.chatJid, composing) }
                                    },
                                    onRetryUndecryptable = { _ -> app.bridge.sendCommand("RECONNECT_NETWORK") },
                                    onOpenMedia = handleOpenMedia,
                                    onOpenChatInfo = { backStack.add(AppRoute.ChatInfo(route.chatJid)) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.ChatInfo -> {
                                val chat by app.syncRepository.observeChat(route.chatJid).collectAsState(initial = null)
                                var groupInfo by remember(route.chatJid) { mutableStateOf<WaGroupInfo?>(null) }
                                LaunchedEffect(route.chatJid) {
                                    if (route.chatJid.endsWith("@g.us")) {
                                        groupInfo = app.syncRepository.fetchGroupInfo(route.chatJid)
                                    }
                                }
                                ChatInfoScreen(
                                    chat = chat,
                                    groupInfo = groupInfo,
                                    onTogglePin = { p -> scope.launch { app.syncRepository.setChatPinned(route.chatJid, p) } },
                                    onToggleMute = { m -> scope.launch { app.syncRepository.setChatMuted(route.chatJid, m) } },
                                    onToggleArchive = { a -> scope.launch { app.syncRepository.setChatArchived(route.chatJid, a) } },
                                    onSearchInChat = { backStack.add(AppRoute.Search) },
                                    onOpenAppearance = { backStack.add(AppRoute.SettingsSub(SettingsSubRoute.APPEARANCE)) },
                                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                                )
                            }
                            is AppRoute.MediaViewer -> MediaViewerOverlay(
                                mediaPath = route.path,
                                label = route.label,
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                            )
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
                            AppRoute.Archived -> ArchivedChatsScreen(
                                archivedChats = archivedChats,
                                onChatClick = { jid -> backStack.add(AppRoute.ChatDetail(jid)) },
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                            )
                            AppRoute.Status -> StatusRoot(
                                statuses = statuses,
                                onOpenStatus = { st ->
                                    scope.launch { app.syncRepository.markStatusViewed(st.id) }
                                    backStack.add(AppRoute.StatusViewer(st))
                                }
                            )
                            is AppRoute.StatusViewer -> StatusViewerOverlay(
                                status = route.status,
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                            )
                            AppRoute.StatusComposer -> StatusComposerScreen(
                                onPostStatus = { _ ->
                                    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                                },
                                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
                            )
                            AppRoute.Settings -> SettingsRoot(
                                connectionState = connectionState,
                                onOpenSubRoute = { sub -> backStack.add(AppRoute.SettingsSub(sub)) }
                            )
                            is AppRoute.SettingsSub -> when (route.sub) {
                                SettingsSubRoute.CONNECTION -> ConnectionDiagnosticsScreen(
                                    connectionState = connectionState,
                                    aarVersion = app.bridge.aarProtocolVersion,
                                    onReconnect = { app.syncRepository.startBridge() }
                                )
                                SettingsSubRoute.NOTIFICATIONS -> NotificationSettingsScreen()
                                SettingsSubRoute.PRIVACY -> PrivacySettingsScreen(
                                    prefs = prefs,
                                    onToggleAppLock = { scope.launch { app.prefsRepository.setAppLockEnabled(it) } },
                                    onSelectLockScreenMode = { scope.launch { app.prefsRepository.setLockScreenContentMode(it) } },
                                    onUnlinkDevice = { scope.launch { app.syncRepository.unlinkDevice() } },
                                    onClearHistory = { scope.launch { app.syncRepository.clearLocalHistory() } }
                                )
                                SettingsSubRoute.STORAGE -> {
                                    var cacheBytes by remember { mutableStateOf(app.syncRepository.calculateCacheBytes()) }
                                    StorageSettingsScreen(
                                        cacheBytes = cacheBytes,
                                        onClearCache = {
                                            app.syncRepository.clearMediaCache()
                                            cacheBytes = app.syncRepository.calculateCacheBytes()
                                        }
                                    )
                                }
                                SettingsSubRoute.APPEARANCE -> AppearanceSettingsScreen(
                                    prefs = prefs,
                                    onSelectTheme = { scope.launch { app.prefsRepository.setThemeMode(it) } },
                                    onToggleReducedMotion = { scope.launch { app.prefsRepository.setReducedMotion(it) } }
                                )
                                SettingsSubRoute.ABOUT -> AboutRisksScreen()
                            }
                        }

                        }

                        val showDock = currentRoute is AppRoute.Chats ||
                            currentRoute is AppRoute.Status ||
                            currentRoute is AppRoute.Settings

                        if (showDock) {
                            WhatsForkFloatingDock(
                                activeTab = activeTab,
                                onSelectTab = { tab ->
                                    activeTab = tab
                                    backStack.clear()
                                    backStack.add(
                                        when (tab) {
                                            RootTab.CHATS -> AppRoute.Chats
                                            RootTab.STATUS -> AppRoute.Status
                                            RootTab.SETTINGS -> AppRoute.Settings
                                        }
                                    )
                                },
                                onActionClick = {
                                    when (activeTab) {
                                        RootTab.CHATS -> backStack.add(AppRoute.ContactPicker)
                                        RootTab.STATUS -> backStack.add(AppRoute.StatusComposer)
                                        RootTab.SETTINGS -> backStack.add(AppRoute.Search)
                                    }
                                },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun dockSpecFor(route: AppRoute, activeTab: RootTab) = when (route) {
    AppRoute.Chats -> WhatsForkDockSpecs.root(RootTab.CHATS)
    AppRoute.Status -> WhatsForkDockSpecs.root(RootTab.STATUS)
    AppRoute.Settings -> WhatsForkDockSpecs.root(RootTab.SETTINGS)
    is AppRoute.SettingsSub -> WhatsForkDockSpecs.subPage(route.sub.title, hasRightAction = false)
    else -> WhatsForkDockSpecs.root(activeTab)
}
