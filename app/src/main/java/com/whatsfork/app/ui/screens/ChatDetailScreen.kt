package com.whatsfork.app.ui.screens

import androidx.compose.material.icons.rounded.Add

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.ime
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.RadioButton
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.whatsfork.app.data.preferences.DisappearingTimer
import com.whatsfork.app.data.preferences.MediaVisibilityOption
import com.whatsfork.app.util.ContactPhoneFormatter
import com.whatsfork.app.util.FastTimeFormatter
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.whatsfork.app.bridge.WaGroupInfo
import com.whatsfork.app.bridge.WaGroupParticipant
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.data.repository.PresenceInfo
import com.whatsfork.app.data.repository.ReceiptTimestamps
import com.whatsfork.app.media.VoiceNotePlayer
import com.whatsfork.app.media.VoiceNoteRecorder
import com.whatsfork.app.ui.components.CascadingMessageContextMenu
import com.whatsfork.app.ui.components.bouncyPress
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.InAppMediaPickerSheet
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.platform.LocalUriHandler
import com.whatsfork.app.ui.components.extractFirstUrl
import com.whatsfork.app.ui.theme.GoogleMessagesMotion
import com.whatsfork.app.ui.components.WhatsForkMessageBubble
import com.whatsfork.app.ui.components.formatBubbleTime
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.ui.theme.googleMessagesAvatarColors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.SmallFloatingActionButton
import com.whatsfork.app.ui.theme.LocalReducedMotion
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.runtime.key
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Share

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity?,
    messages: List<MessageEntity>,
    onSendMessage: (String, MessageEntity?) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onSendMedia: (Uri, String) -> Unit,
    onSendMediaWithCaption: (Uri, String, String, Boolean) -> Unit = { uri, kind, _, _ -> onSendMedia(uri, kind) },
    onAutoDownloadMedia: (MessageEntity) -> Unit = {},
    onSendVoiceNote: (File, Int, String) -> Unit,
    onSendPoll: (String, List<String>, Boolean) -> Unit = { _, _, _ -> },
    onRetryFailed: (MessageEntity) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onRevokeMessage: (String) -> Unit,
    onReactMessage: (String, String) -> Unit,
    starredMessageIds: Set<String> = emptySet(),
    onStarMessage: (MessageEntity, Boolean) -> Unit = { _, _ -> },
    onVotePoll: (MessageEntity, List<String>) -> Unit = { _, _ -> },
    availableForwardChats: List<ChatEntity> = emptyList(),
    onForwardMessage: (MessageEntity, List<String>) -> Unit = { _, _ -> },
    linkPreviewsEnabled: Boolean = true,
    groupParticipants: List<WaGroupParticipant> = emptyList(),
    onLoadOlderMessages: (() -> Unit)? = null,
    receiptTimestampsProvider: (MessageEntity) -> ReceiptTimestamps? = { null },
    onTypingChange: (Boolean) -> Unit,
    onRetryUndecryptable: (MessageEntity) -> Unit,
    onOpenMedia: (MessageEntity) -> Unit,
    onOpenChatInfo: () -> Unit,
    onOpenMediaDocsLinks: () -> Unit = {},
    onBack: () -> Unit,
    avatarPath: String? = null,
    onRequestAvatar: () -> Unit = {},
    avatarPaths: Map<String, String> = emptyMap(),
    onRequestSenderAvatar: (String) -> Unit = {},
    wallpaperUri: String? = null,
    typingState: String? = null,
    presence: PresenceInfo? = null,
    showBackPill: Boolean = true,
    initialDraft: String = "",
    onDraftChanged: (String) -> Unit = {},
    initialUnreadCount: Int = 0,
    composerPillModifier: Modifier = Modifier,
    composerFabModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(chat?.jid) { onRequestAvatar() }
    var draftText by remember(chat?.jid) { mutableStateOf(initialDraft) }
    LaunchedEffect(chat?.jid, draftText) {
        onDraftChanged(draftText)
    }
    val unreadDividerCount = remember(chat?.jid) { initialUnreadCount }
    var isInChatSearchOpen by remember { mutableStateOf(false) }
    var inChatSearchQuery by remember { mutableStateOf("") }
    var activeSearchMatchPos by remember { mutableIntStateOf(0) }
    var highlightedReplyMsgId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlightedReplyMsgId) {
        if (highlightedReplyMsgId != null) {
            kotlinx.coroutines.delay(1600L)
            highlightedReplyMsgId = null
        }
    }
    BackHandler(enabled = isInChatSearchOpen) {
        isInChatSearchOpen = false
        inChatSearchQuery = ""
        activeSearchMatchPos = 0
    }
    var replyingToMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var editingMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedContextMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var multiSelectedMsgIds by remember { mutableStateOf(setOf<String>()) }
    var forwardingMsgs by remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    var isRecordingLocked by remember { mutableStateOf(false) }
    var recordingAmplitudes by remember { mutableStateOf<List<Float>>(emptyList()) }
    val messageListState = rememberLazyListState()
    val showScrollToBottom by remember {
        derivedStateOf { messageListState.firstVisibleItemIndex > 2 }
    }
    BackHandler(enabled = multiSelectedMsgIds.isNotEmpty()) {
        multiSelectedMsgIds = emptySet()
    }
    var failedSheetMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var activeInlineTray by remember { mutableIntStateOf(0) } // 0=none, 1=attach, 2=emoji
    val trayDensity = LocalDensity.current
    val currentImeBottomPx = WindowInsets.ime.getBottom(trayDensity)
    var trackedTrayHeightDp by remember { mutableStateOf(268.dp) }
    LaunchedEffect(currentImeBottomPx) {
        if (currentImeBottomPx > 0) {
            val measured = with(trayDensity) { currentImeBottomPx.toDp() }.coerceIn(220.dp, 360.dp)
            trackedTrayHeightDp = measured
        }
    }
    var showInAppMediaPicker by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    val composerFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val sharedRevealScope = rememberCoroutineScope()
    val timestampRevealOffset = remember { Animatable(0f) }
    var votingPollMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var infoSheetMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var voiceProgress by remember { mutableFloatStateOf(0f) }
    var voicePlaybackSpeed by remember { mutableFloatStateOf(1f) }

    val context = LocalContext.current
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember { VoiceNotePlayer() }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(draftText) {
        if (draftText.isNotBlank() && editingMsg == null) {
            onTypingChange(true)
            delay(3_000L)
            onTypingChange(false)
        } else {
            onTypingChange(false)
        }
    }

    val messageLookup = remember(messages) {
        buildMap {
            messages.forEach { m ->
                put(m.clientMsgId, m)
                m.serverMsgId?.let { put(it, m) }
            }
        }
    }

    LaunchedEffect(playingMsgId) {
        if (playingMsgId == null) {
            voiceProgress = 0f
            return@LaunchedEffect
        }
        while (playingMsgId != null) {
            voiceProgress = voicePlayer.progressFraction()
            delay(100L)
        }
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) {
            recordingSeconds = 0
            isRecordingLocked = false
            recordingAmplitudes = emptyList()
            return@LaunchedEffect
        }
        recordingSeconds = 0
        recordingAmplitudes = emptyList()
        var ticks = 0
        while (isRecording) {
            val amp = recorder.currentAmplitudeFraction()
            recordingAmplitudes = (recordingAmplitudes + amp).takeLast(20)
            delay(100L)
            ticks += 1
            if (ticks % 10 == 0) recordingSeconds += 1
        }
    }

    val visualMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendMedia(uri, "auto")
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSendMedia(uri, "document")
        }
    }

    val startVoiceRecording: () -> Unit = {
        val started = recorder.start(File(context.cacheDir, "decrypted_media"))
        if (started) {
            isRecording = true
        } else {
            Toast.makeText(context, "Could not start microphone recording", Toast.LENGTH_SHORT).show()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            Toast.makeText(context, "Microphone permission is required for voice notes", Toast.LENGTH_SHORT).show()
        }
    }



    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer)

                .imePadding()
        ) {
            val headerSubtitle = when {
                typingState?.contains("recording") == true -> "recording audio…"
                typingState != null -> "typing…"
                presence?.available == true -> "online"
                presence?.lastSeenMs != null -> {
                    val fmt = FastTimeFormatter.formatTime12h(presence.lastSeenMs)
                    "last seen $fmt"
                }
                else -> null
            }

            // 1:1 2026 Google Messages Top App Bar on `surfaceContainer`
            if (multiSelectedMsgIds.isNotEmpty()) {
                val selectedMessages = remember(messages, multiSelectedMsgIds) {
                    messages.filter { it.clientMsgId in multiSelectedMsgIds }
                }
                FloatingPillHeader(
                    title = "${selectedMessages.size} selected",
                    leadingIcon = Icons.Rounded.Close,
                    leadingDescription = "Clear selection",
                    onLeadingClick = { multiSelectedMsgIds = emptySet() },
                    trailingContent = {
                        IconButton(
                            onClick = {
                                val combined = selectedMessages.mapNotNull { it.body.takeIf(String::isNotBlank) }.joinToString("\n")
                                if (combined.isNotBlank()) {
                                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                                        ?.setPrimaryClip(ClipData.newPlainText("messages", combined))
                                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                }
                                multiSelectedMsgIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy selected", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                selectedMessages.forEach { m ->
                                    val key = m.serverMsgId ?: m.clientMsgId
                                    onStarMessage(m, key !in starredMessageIds)
                                }
                                multiSelectedMsgIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = "Star selected", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (availableForwardChats.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val eligible = selectedMessages.filter { !it.isDeleted && !it.isUndecryptable }
                                    multiSelectedMsgIds = emptySet()
                                    if (eligible.isNotEmpty()) forwardingMsgs = eligible
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Forward selected", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(
                            onClick = {
                                selectedMessages.forEach { onDeleteMessage(it.clientMsgId) }
                                multiSelectedMsgIds = emptySet()
                            }
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            } else FloatingPillHeader(
                title = chat?.let { ContactPhoneFormatter.formatChatTitle(it.displayName, it.jid, it.phoneNumber) } ?: "Chat",
                subtitle = headerSubtitle,
                avatarKey = chat?.jid ?: "chat",
                avatarPath = avatarPath,
                isGroupAvatar = chat?.isGroup == true,
                subtitleAccent = typingState != null || presence?.available == true,
                onTitleClick = onOpenChatInfo,
                leadingIcon = if (showBackPill) Icons.AutoMirrored.Rounded.ArrowBack else null,
                onLeadingClick = if (showBackPill) onBack else null,
                trailingContent = {
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            shape = RoundedCornerShape(24.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 2.dp,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                text = { Text("Search") },
                                onClick = {
                                    showOverflowMenu = false
                                    isInChatSearchOpen = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                text = { Text("Details") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenChatInfo()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                text = { Text("Media, docs & links") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMediaDocsLinks()
                                }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            if (onLoadOlderMessages != null) {
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    text = { Text("Sync older messages") },
                                    onClick = {
                                        showOverflowMenu = false
                                        onLoadOlderMessages()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Poll,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                text = { Text("Create poll") },
                                onClick = {
                                    showOverflowMenu = false
                                    showPollDialog = true
                                }
                            )
                        }
                    }
                }
            )

            // 1:1 Rounded-top `surfaceContainerLowest` conversation sheet (with optional chat wallpaper)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(
                    topStart = WhatsForkRadii.SheetTop,
                    topEnd = WhatsForkRadii.SheetTop
                ),
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!wallpaperUri.isNullOrBlank()) {
                        val darkWall = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                        AsyncImage(
                            model = Uri.parse(wallpaperUri),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = if (darkWall) 0.42f else 0.16f))
                        )
                    }
                    val sheetSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    val hasWallpaper = !wallpaperUri.isNullOrBlank()
                    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f

                    Box(modifier = Modifier.fillMaxSize()) {
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 24.dp, end = 24.dp, bottom = 96.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "WhatsApp chat with ${chat?.displayName ?: "contact"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Messages are end-to-end encrypted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val newestFirst = remember(messages) { messages.sortedByDescending { it.timestampMs } }
                        val latestOutgoingIdx = remember(newestFirst) {
                            newestFirst.indexOfFirst { it.fromMe && !it.isUnsupportedCall }
                        }
                        val searchMatches = remember(newestFirst, inChatSearchQuery) {
                            val q = inChatSearchQuery.trim()
                            if (q.isEmpty()) emptyList()
                            else newestFirst.mapIndexedNotNull { idx, m ->
                                if (!m.isDeleted && m.body.contains(q, ignoreCase = true)) idx else null
                            }
                        }
                        val activeMatchIndex = searchMatches.getOrNull(
                            activeSearchMatchPos.coerceIn(0, (searchMatches.size - 1).coerceAtLeast(0))
                        )
                        LaunchedEffect(inChatSearchQuery, searchMatches.size) {
                            activeSearchMatchPos = 0
                            searchMatches.firstOrNull()?.let { targetIdx ->
                                val offset = if (!typingState.isNullOrBlank()) 1 else 0
                                messageListState.animateScrollToItem(targetIdx + offset)
                            }
                        }
                        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        val trayExtra = if (activeInlineTray != 0) trackedTrayHeightDp + 10.dp else 0.dp
                        val composerExtraBottom = (if (replyingToMsg != null || editingMsg != null) 146.dp else 94.dp) + trayExtra
                        LazyColumn(
                            state = messageListState,
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true,
                            contentPadding = PaddingValues(top = 12.dp, bottom = navBarBottom + composerExtraBottom)
                        ) {
                            if (!typingState.isNullOrBlank()) {
                                item(key = "incoming_typing_bubble") {
                                    IncomingTypingBubble(
                                        isRecording = typingState.contains("record", ignoreCase = true)
                                    )
                                }
                            }
                            itemsIndexed(
                                items = newestFirst,
                                key = { _, m -> m.clientMsgId },
                                contentType = { _, m ->
                                    when {
                                        m.isUnsupportedCall -> "call"
                                        m.mediaType != null -> "media_${m.mediaType}"
                                        else -> "text"
                                    }
                                }
                            ) { index, msg ->
                                // Auto-download visible photos at most once per session (keyed ONLY by clientMsgId so expired media never flickers)
                                LaunchedEffect(msg.clientMsgId) {
                                    if (
                                        (msg.mediaType == "image" || msg.mediaType == "sticker") &&
                                        msg.mediaPath == null &&
                                        msg.mediaDecryptProgress == null &&
                                        !msg.rawProtoBase64.isNullOrBlank()
                                    ) {
                                        onAutoDownloadMedia(msg)
                                    }
                                }

                                val isGroupChat = chat?.isGroup == true
                                val newer = newestFirst.getOrNull(index - 1)
                                val older = newestFirst.getOrNull(index + 1)
                                val sameSenderNewer = newer != null &&
                                    newer.fromMe == msg.fromMe &&
                                    (msg.fromMe || !isGroupChat || newer.senderJid == msg.senderJid)
                                val sameSenderOlder = older != null &&
                                    older.fromMe == msg.fromMe &&
                                    (msg.fromMe || !isGroupChat || older.senderJid == msg.senderJid)
                                val clusteredBottom = sameSenderNewer &&
                                    !newer!!.isUnsupportedCall &&
                                    isSameDay(msg.timestampMs, newer.timestampMs)
                                val clusteredTop = sameSenderOlder &&
                                    !older!!.isUnsupportedCall &&
                                    isSameDay(msg.timestampMs, older.timestampMs)

                                val showDateHeader = older == null || !isSameDay(msg.timestampMs, older.timestampMs)
                                val isInLatestOutgoingCluster = msg.fromMe &&
                                    latestOutgoingIdx >= 0 &&
                                    index <= latestOutgoingIdx + 2 &&
                                    (index == latestOutgoingIdx || (newer != null && newer.fromMe))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (activeMatchIndex == index || highlightedReplyMsgId == msg.clientMsgId) {
                                                Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .animateItem(placementSpec = GoogleMessagesMotion.snappySpring())
                                ) {
                                    if (unreadDividerCount > 0 && index == unreadDividerCount - 1) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = if (unreadDividerCount == 1) "1 unread message" else "$unreadDividerCount unread messages",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (showDateHeader) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 14.dp, bottom = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f)
                                            ) {
                                                Text(
                                                    text = formatDayTimeDivider(msg.timestampMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (older == null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 10.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = "WhatsApp chat with ${chat?.displayName ?: "contact"}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    val swipeScope = rememberCoroutineScope()
                                    val swipeHaptic = LocalHapticFeedback.current
                                    val density = LocalDensity.current
                                    val maxDragPx = with(density) { 72.dp.toPx() }
                                    val triggerPx = with(density) { 52.dp.toPx() }
                                    val maxRevealPx = with(density) { 74.dp.toPx() }
                                    val swipeOffset = remember(msg.clientMsgId) { Animatable(0f) }
                                    var triggeredHaptic by remember(msg.clientMsgId) { mutableStateOf(false) }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(msg.clientMsgId) {
                                                detectHorizontalDragGestures(
                                                    onDragEnd = {
                                                        val shouldReply = swipeOffset.value >= triggerPx
                                                        triggeredHaptic = false
                                                        swipeScope.launch { swipeOffset.animateTo(0f, GoogleMessagesMotion.snappySpring()) }
                                                        sharedRevealScope.launch { timestampRevealOffset.animateTo(0f, GoogleMessagesMotion.snappySpring()) }
                                                        if (shouldReply && !msg.isDeleted) {
                                                            editingMsg = null
                                                            replyingToMsg = msg
                                                            runCatching { composerFocusRequester.requestFocus() }
                                                            keyboardController?.show()
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        triggeredHaptic = false
                                                        swipeScope.launch { swipeOffset.animateTo(0f, GoogleMessagesMotion.snappySpring()) }
                                                        sharedRevealScope.launch { timestampRevealOffset.animateTo(0f, GoogleMessagesMotion.snappySpring()) }
                                                    },
                                                    onHorizontalDrag = { _, dragAmount ->
                                                        if (dragAmount < 0f && swipeOffset.value <= 1f || timestampRevealOffset.value < -1f) {
                                                            // Swipe-left reveals per-message timestamps across all visible rows
                                                            val nextReveal = (timestampRevealOffset.value + dragAmount).coerceIn(-maxRevealPx, 0f)
                                                            sharedRevealScope.launch {
                                                                timestampRevealOffset.snapTo(nextReveal)
                                                            }
                                                        } else if (!msg.isDeleted) {
                                                            // Swipe-right to reply
                                                            val next = (swipeOffset.value + dragAmount).coerceIn(0f, maxDragPx)
                                                            if (next >= triggerPx && !triggeredHaptic) {
                                                                triggeredHaptic = true
                                                                swipeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                            swipeScope.launch {
                                                                swipeOffset.snapTo(next)
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                    ) {
                                        val progress = (swipeOffset.value / triggerPx).coerceIn(0f, 1f)
                                        if (progress > 0.05f) {
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(start = 14.dp)
                                                    .size(34.dp)
                                                    .graphicsLayer {
                                                        alpha = progress
                                                        scaleX = 0.65f + 0.35f * progress
                                                        scaleY = 0.65f + 0.35f * progress
                                                    },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                                                        contentDescription = "Swipe to reply",
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Swipe-left revealed timestamp on right edge (matches 1000128047.mp4)
                                        val revealFraction = (-timestampRevealOffset.value / maxRevealPx).coerceIn(0f, 1f)
                                        if (revealFraction > 0.05f) {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .padding(end = 12.dp)
                                                    .graphicsLayer {
                                                        alpha = revealFraction
                                                        translationX = (1f - revealFraction) * 24f
                                                    },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = formatBubbleTime(msg.timestampMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    val safeLeftShift = if (msg.fromMe) timestampRevealOffset.value else 0f
                                                    translationX = swipeOffset.value + safeLeftShift
                                                }
                                        ) {
                                            WhatsForkMessageBubble(
                                                message = msg,
                                                isClusteredTop = clusteredTop && !showDateHeader,
                                                isClusteredBottom = clusteredBottom,
                                                isPlayingVoice = playingMsgId == msg.clientMsgId,
                                                voiceProgress = if (playingMsgId == msg.clientMsgId) voiceProgress else 0f,
                                                voicePlaybackSpeed = voicePlaybackSpeed,
                                                onCycleVoiceSpeed = {
                                                    val next = when {
                                                        voicePlaybackSpeed < 1.25f -> 1.5f
                                                        voicePlaybackSpeed < 1.75f -> 2f
                                                        else -> 1f
                                                    }
                                                    voicePlaybackSpeed = next
                                                    voicePlayer.setSpeed(next)
                                                },
                                                onSeekVoice = { fraction ->
                                                    if (playingMsgId == msg.clientMsgId) {
                                                        voicePlayer.seekToFraction(fraction)
                                                        voiceProgress = fraction
                                                    }
                                                },
                                                quotedMessage = msg.replyToMsgId?.let { messageLookup[it] },
                                                onQuotedReplyTap = msg.replyToMsgId?.let { targetId ->
                                                    val targetIdx = newestFirst.indexOfFirst {
                                                        it.clientMsgId == targetId || it.serverMsgId == targetId
                                                    }
                                                    if (targetIdx >= 0) {
                                                        {
                                                            val offset = if (!typingState.isNullOrBlank()) 1 else 0
                                                            highlightedReplyMsgId = newestFirst[targetIdx].clientMsgId
                                                            sharedRevealScope.launch {
                                                                messageListState.animateScrollToItem(targetIdx + offset)
                                                            }
                                                        }
                                                    } else null
                                                },
                                                showSenderName = isGroupChat,
                                                senderAvatarPath = if (isGroupChat && !msg.fromMe) avatarPaths[msg.senderJid] else null,
                                                onRequestSenderAvatar = if (isGroupChat && !msg.fromMe && msg.senderJid.isNotBlank()) {
                                                    { onRequestSenderAvatar(msg.senderJid) }
                                                } else null,
                                                isLatestOutgoing = isInLatestOutgoingCluster,
                                                isStarred = (msg.serverMsgId ?: msg.clientMsgId) in starredMessageIds,
                                                isMultiSelected = msg.clientMsgId in multiSelectedMsgIds,
                                                linkPreviewsEnabled = linkPreviewsEnabled,
                                                onDoubleTapReact = if (multiSelectedMsgIds.isEmpty() && !msg.isUndecryptable) {
                                                    { onReactMessage(msg.clientMsgId, "❤️") }
                                                } else {
                                                    null
                                                },
                                                onBubbleTapOrLongPress = {
                                                    if (multiSelectedMsgIds.isNotEmpty()) {
                                                        multiSelectedMsgIds = if (msg.clientMsgId in multiSelectedMsgIds) {
                                                            multiSelectedMsgIds - msg.clientMsgId
                                                        } else {
                                                            multiSelectedMsgIds + msg.clientMsgId
                                                        }
                                                    } else {
                                                        selectedContextMsg = msg
                                                    }
                                                },
                                                onFailedTap = { failedSheetMsg = msg },
                                                onUndecryptableTap = { onRetryUndecryptable(msg) },
                                                onMediaTap = {
                                                    val isVoice = msg.mediaType == "voice" || msg.mediaType == "audio"
                                                    if (isVoice && msg.mediaPath != null) {
                                                        if (playingMsgId == msg.clientMsgId) {
                                                            voicePlayer.stop()
                                                            playingMsgId = null
                                                        } else {
                                                            playingMsgId = msg.clientMsgId
                                                            voicePlayer.toggle(msg.mediaPath, voicePlaybackSpeed) {
                                                                playingMsgId = null
                                                                voiceProgress = 0f
                                                            }
                                                        }
                                                    } else {
                                                        onOpenMedia(msg)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // In-chat search bar overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isInChatSearchOpen,
                        enter = fadeIn() + scaleIn(initialScale = 0.96f),
                        exit = fadeOut() + scaleOut(targetScale = 0.96f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        val newestFirstForSearch = remember(messages) { messages.sortedByDescending { it.timestampMs } }
                        val matchIndices = remember(newestFirstForSearch, inChatSearchQuery) {
                            val q = inChatSearchQuery.trim()
                            if (q.isEmpty()) emptyList()
                            else newestFirstForSearch.mapIndexedNotNull { idx, m ->
                                if (!m.isDeleted && m.body.contains(q, ignoreCase = true)) idx else null
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 3.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (inChatSearchQuery.isEmpty()) {
                                        Text(
                                            text = "Search in chat…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = inChatSearchQuery,
                                        onValueChange = { inChatSearchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (inChatSearchQuery.isNotBlank()) {
                                    Text(
                                        text = if (matchIndices.isEmpty()) "0/0" else "${activeSearchMatchPos + 1}/${matchIndices.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = {
                                            if (matchIndices.isNotEmpty()) {
                                                val next = (activeSearchMatchPos + 1) % matchIndices.size
                                                activeSearchMatchPos = next
                                                val offset = if (!typingState.isNullOrBlank()) 1 else 0
                                                sharedRevealScope.launch {
                                                    messageListState.animateScrollToItem(matchIndices[next] + offset)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Older match", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (matchIndices.isNotEmpty()) {
                                                val prev = if (activeSearchMatchPos <= 0) matchIndices.lastIndex else activeSearchMatchPos - 1
                                                activeSearchMatchPos = prev
                                                val offset = if (!typingState.isNullOrBlank()) 1 else 0
                                                sharedRevealScope.launch {
                                                    messageListState.animateScrollToItem(matchIndices[prev] + offset)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Newer match", modifier = Modifier.size(20.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        isInChatSearchOpen = false
                                        inChatSearchQuery = ""
                                        activeSearchMatchPos = 0
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close search", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Spring-animated scroll-to-bottom floating pill
                    val scrollPillBottom = (if (replyingToMsg != null || editingMsg != null) 142.dp else 92.dp) +
                        (if (activeInlineTray != 0) trackedTrayHeightDp + 10.dp else 0.dp)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollToBottom && messages.isNotEmpty(),
                        enter = scaleIn(animationSpec = GoogleMessagesMotion.snappySpring()) + fadeIn(),
                        exit = scaleOut(animationSpec = GoogleMessagesMotion.snappySpring()) + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 16.dp, bottom = scrollPillBottom)
                    ) {
                        SmallFloatingActionButton(
                            onClick = { sharedRevealScope.launch { messageListState.animateScrollToItem(0) } },
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Scroll to latest messages"
                            )
                        }
                    }

                    // Floating Composer with seamless sheet-matched fade (zero dark cutoff bar)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                if (hasWallpaper) {
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            1.0f to Color.Transparent
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.35f to sheetSurfaceColor.copy(alpha = 0.78f),
                                            0.65f to sheetSurfaceColor,
                                            1.0f to sheetSurfaceColor
                                        )
                                    )
                                }
                            )
                            .navigationBarsPadding()
                            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(GoogleMessagesMotion.snappySpring())
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (isRecording) {
                                Surface(
                                    modifier = composerPillModifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                recorder.stopAndDiscard()
                                                isRecording = false
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Discard voice note",
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                        Text(
                                            text = "%d:%02d".format(recordingSeconds / 60, recordingSeconds % 60),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(24.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            val bars = if (recordingAmplitudes.isEmpty()) List(14) { 0.15f } else recordingAmplitudes.takeLast(16)
                                            bars.forEach { level ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height((6f + level * 18f).dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                                                )
                                            }
                                        }
                                        IconButton(onClick = { isRecordingLocked = !isRecordingLocked }) {
                                            Icon(
                                                imageVector = if (isRecordingLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                                contentDescription = if (isRecordingLocked) "Recording locked hands-free" else "Lock hands-free recording",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    modifier = composerFabModifier.size(52.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 0.dp,
                                    onClick = {
                                        val rec = recorder.stop()
                                        isRecording = false
                                        if (rec != null) {
                                            onSendVoiceNote(rec.file, rec.durationSec, rec.mimeType)
                                        }
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send voice note",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            } else {
                                // Unified expanding floating pill (seamlessly embeds reply/edit card + photo thumbnail)
                                Surface(
                                    modifier = composerPillModifier
                                        .weight(1f)
                                        .animateContentSize(
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                                        ),
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shadowElevation = 0.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        val isGroup = chat?.isGroup == true
                                        val mentionQuery = remember(draftText, isGroup, groupParticipants) {
                                            if (!isGroup || groupParticipants.isEmpty()) null
                                            else {
                                                val match = Regex("""(?:^|\s)@([A-Za-z0-9._\-]{0,24})$""").find(draftText)
                                                match?.groupValues?.getOrNull(1)
                                            }
                                        }
                                        val mentionMatches = remember(mentionQuery, groupParticipants) {
                                            val q = mentionQuery ?: return@remember emptyList()
                                            groupParticipants.filter { p ->
                                                val label = ContactPhoneFormatter.formatChatTitle(p.phone, p.jid, p.phone)
                                                q.isEmpty() || label.contains(q, ignoreCase = true) || p.jid.contains(q, ignoreCase = true)
                                            }.take(5)
                                        }
                                        if (mentionMatches.isNotEmpty()) {
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLowest
                                            ) {
                                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                                    mentionMatches.forEach { participant ->
                                                        val label = ContactPhoneFormatter.formatChatTitle(
                                                            participant.phone,
                                                            participant.jid,
                                                            participant.phone
                                                        )
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable {
                                                                    val atIdx = draftText.lastIndexOf('@')
                                                                    if (atIdx >= 0) {
                                                                        draftText = draftText.substring(0, atIdx) + "@$label "
                                                                    }
                                                                }
                                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "@$label",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Medium,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        val activeBannerTitle = when {
                                            editingMsg != null -> "Edit message"
                                            replyingToMsg != null -> if (replyingToMsg?.fromMe == true) {
                                                "You"
                                            } else {
                                                ContactPhoneFormatter.formatChatTitle(
                                                    replyingToMsg?.senderName.orEmpty(),
                                                    replyingToMsg?.senderJid ?: chat?.jid.orEmpty(),
                                                    chat?.phoneNumber.orEmpty()
                                                )
                                            }
                                            else -> null
                                        }
                                        val activeBannerBody = editingMsg?.body ?: replyingToMsg?.let { r ->
                                            when {
                                                r.mediaType == "image" -> r.body.takeIf { it.isNotBlank() && it != "[Photo]" } ?: "Image"
                                                r.mediaType == "video" -> r.body.takeIf { it.isNotBlank() && it != "[Video]" } ?: "Video"
                                                else -> r.body
                                            }
                                        }
                                        val replyThumbFile = replyingToMsg?.takeIf {
                                            it.mediaType == "image" || it.mediaType == "sticker"
                                        }?.mediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

                                        if (activeBannerTitle != null) {
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLowest
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(
                                                            start = if (replyThumbFile != null) 8.dp else 14.dp,
                                                            end = 6.dp,
                                                            top = 8.dp,
                                                            bottom = 8.dp
                                                        ),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (replyThumbFile != null) {
                                                        AsyncImage(
                                                            model = replyThumbFile,
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = activeBannerTitle,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = activeBannerBody.orEmpty(),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            replyingToMsg = null
                                                            if (editingMsg != null) {
                                                                editingMsg = null
                                                                draftText = ""
                                                            }
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Cancel",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val plusRotation by animateFloatAsState(
                                                targetValue = if (activeInlineTray != 0) 45f else 0f,
                                                animationSpec = GoogleMessagesMotion.snappySpring(),
                                                label = "plusMorphRotation"
                                            )
                                            val plusBg by animateColorAsState(
                                                targetValue = if (activeInlineTray != 0) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    Color.Transparent
                                                },
                                                label = "plusMorphBg"
                                            )
                                            val plusFg by animateColorAsState(
                                                targetValue = if (activeInlineTray != 0) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                label = "plusMorphFg"
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (activeInlineTray != 0) {
                                                        activeInlineTray = 0
                                                    } else {
                                                        keyboardController?.hide()
                                                        activeInlineTray = 1
                                                    }
                                                }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(plusBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = if (activeInlineTray != 0) {
                                                            Icons.Rounded.Add
                                                        } else {
                                                            Icons.Outlined.AddCircleOutline
                                                        },
                                                        contentDescription = "Attachments",
                                                        tint = plusFg,
                                                        modifier = Modifier.rotate(plusRotation)
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (draftText.isEmpty()) {
                                                    Text(
                                                        text = "Message",
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                BasicTextField(
                                                    value = draftText,
                                                    onValueChange = { draftText = it },
                                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    ),
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                    maxLines = 5,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .focusRequester(composerFocusRequester)
                                                        .onFocusChanged { st ->
                                                            if (st.isFocused && activeInlineTray != 0) {
                                                                activeInlineTray = 0
                                                            }
                                                        }
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    activeInlineTray = 0
                                                    showInAppMediaPicker = true
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Image,
                                                    contentDescription = "Gallery",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                val hasText = draftText.isNotBlank()
                                val actionBg by animateColorAsState(
                                    targetValue = if (hasText) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "composerActionBg"
                                )
                                val actionFg by animateColorAsState(
                                    targetValue = if (hasText) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "composerActionFg"
                                )
                                val sendIconRotation by animateFloatAsState(
                                    targetValue = if (hasText) 0f else -24f,
                                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "composerSendRotation"
                                )

                                // 52dp circular Voice Waveform <-> Send button with spring morph
                                Surface(
                                    modifier = composerFabModifier
                                        .size(52.dp)
                                        .bouncyPress(0.90f),
                                    shape = CircleShape,
                                    color = actionBg,
                                    shadowElevation = 0.dp,
                                    onClick = {
                                        if (hasText) {
                                            val trimmed = draftText.trim()
                                            if (trimmed.isNotEmpty()) {
                                                val editing = editingMsg
                                                if (editing != null) {
                                                    onEditMessage(editing.clientMsgId, trimmed)
                                                    editingMsg = null
                                                } else {
                                                    onSendMessage(trimmed, replyingToMsg)
                                                    replyingToMsg = null
                                                }
                                                onTypingChange(false)
                                                draftText = ""
                                            }
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                startVoiceRecording()
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    }
                                ) {
                                    val morphSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                                    val morphEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                                    Box(contentAlignment = Alignment.Center) {
                                        AnimatedContent(
                                            targetState = hasText,
                                            transitionSpec = {
                                                (scaleIn(
                                                    initialScale = 0.65f,
                                                    animationSpec = morphSpatial
                                                ) + fadeIn(morphEffects)) togetherWith
                                                    (scaleOut(
                                                        targetScale = 0.65f,
                                                        animationSpec = morphSpatial
                                                    ) + fadeOut(morphEffects))
                                            },
                                            label = "composerVoiceSendMorph"
                                        ) { sending ->
                                            Icon(
                                                imageVector = if (sending) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.GraphicEq,
                                                contentDescription = if (sending) "Send message" else "Record voice note",
                                                tint = actionFg,
                                                modifier = Modifier.graphicsLayer {
                                                    rotationZ = if (sending) sendIconRotation else 0f
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Smoothly animated inline IME-height Attachment & Emoji tray
                        AnimatedVisibility(
                            visible = activeInlineTray != 0,
                            enter = expandVertically(GoogleMessagesMotion.enterSpec(240)) +
                                fadeIn(GoogleMessagesMotion.fadeEnterSpec(180)),
                            exit = shrinkVertically(GoogleMessagesMotion.exitSpec(180)) +
                                fadeOut(GoogleMessagesMotion.fadeExitSpec(130))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(10.dp))
                                AnimatedContent(
                                    targetState = activeInlineTray,
                                    transitionSpec = {
                                        fadeIn(GoogleMessagesMotion.fadeEnterSpec(160)) togetherWith
                                            fadeOut(GoogleMessagesMotion.fadeExitSpec(120))
                                    },
                                    label = "inlineTrayMode"
                                ) { trayMode ->
                                    if (trayMode == 2) {
                                        InlineEmojiTray(
                                            onPickEmoji = { emoji -> draftText += emoji },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(trackedTrayHeightDp)
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(trackedTrayHeightDp),
                                            shape = RoundedCornerShape(24.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 16.dp, vertical = 20.dp),
                                                verticalArrangement = Arrangement.SpaceEvenly
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    InlineTrayAction(
                                                        label = "Gallery",
                                                        icon = Icons.Rounded.PhotoLibrary,
                                                        bg = MaterialTheme.colorScheme.primaryContainer,
                                                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        onClick = {
                                                            activeInlineTray = 0
                                                            visualMediaPicker.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                                            )
                                                        }
                                                    )
                                                    InlineTrayAction(
                                                        label = "Camera",
                                                        icon = Icons.Rounded.CameraAlt,
                                                        bg = MaterialTheme.colorScheme.secondaryContainer,
                                                        fg = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        onClick = {
                                                            activeInlineTray = 0
                                                            showInAppMediaPicker = true
                                                        }
                                                    )
                                                    InlineTrayAction(
                                                        label = "Files",
                                                        icon = Icons.Rounded.Description,
                                                        bg = MaterialTheme.colorScheme.tertiaryContainer,
                                                        fg = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        onClick = {
                                                            activeInlineTray = 0
                                                            documentPicker.launch(arrayOf("*/*"))
                                                        }
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    InlineTrayAction(
                                                        label = "Emoji",
                                                        icon = Icons.Outlined.SentimentSatisfied,
                                                        bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        fg = MaterialTheme.colorScheme.onSurface,
                                                        onClick = {
                                                            keyboardController?.hide()
                                                            activeInlineTray = 2
                                                        }
                                                    )
                                                    InlineTrayAction(
                                                        label = "Poll",
                                                        icon = Icons.Rounded.Poll,
                                                        bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        fg = MaterialTheme.colorScheme.onSurface,
                                                        onClick = {
                                                            activeInlineTray = 0
                                                            showPollDialog = true
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                    }
                }
            }
        }

        if (showInAppMediaPicker) {
            val recipientLabel = chat?.let {
                ContactPhoneFormatter.formatChatTitle(it.displayName, it.jid, it.phoneNumber)
            } ?: "Chat"
            InAppMediaPickerSheet(
                recipientName = recipientLabel,
                onDismiss = { showInAppMediaPicker = false },
                onSendMediaItems = { items, caption, hd ->
                    items.forEachIndexed { idx, item ->
                        onSendMediaWithCaption(
                            item.uri,
                            if (item.isVideo) "video" else "image",
                            if (idx == 0) caption else "",
                            hd
                        )
                    }
                }
            )
        }

        // M3 Expressive darkened-scrim long-press overlay with floating reaction bar + sharp bubble + M3E action card
        selectedContextMsg?.let { msg ->
            val msgStarKey = msg.serverMsgId ?: msg.clientMsgId
            val isStarred = msgStarKey in starredMessageIds
            val isPoll = msg.mediaType == "poll" && !msg.isDeleted
            val uriHandler = LocalUriHandler.current
            val primaryUrl = remember(msg.body) { extractFirstUrl(msg.body) }
            CascadingMessageContextMenu(
                caption = msg.body.ifBlank { msg.mediaLabel ?: msg.fileName ?: "Message" },
                fromMe = msg.fromMe,
                timestampLabel = formatBubbleTime(msg.timestampMs),
                showPreviewPill = msg.mediaType == null,
                primaryUrl = primaryUrl,
                canEdit = msg.fromMe && !msg.isDeleted && msg.mediaType == null,
                canRevoke = msg.fromMe && !msg.isDeleted,
                isStarred = isStarred,
                canVotePoll = isPoll,
                onDismiss = { selectedContextMsg = null },
                onOpenLink = { url ->
                    runCatching { uriHandler.openUri(url) }
                        .onFailure { Toast.makeText(context, "Couldn't open link", Toast.LENGTH_SHORT).show() }
                },
                onCopyLink = { url ->
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                        ?.setPrimaryClip(ClipData.newPlainText("link", url))
                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                },
                onReply = {
                    editingMsg = null
                    replyingToMsg = msg
                },
                onForward = if (availableForwardChats.isNotEmpty() && !msg.isDeleted && !msg.isUndecryptable) {
                    { forwardingMsgs = listOf(msg) }
                } else null,
                onSelect = { multiSelectedMsgIds = setOf(msg.clientMsgId) },
                onEdit = {
                    replyingToMsg = null
                    editingMsg = msg
                    draftText = msg.body
                },
                onToggleStar = { onStarMessage(msg, !isStarred) },
                onVotePoll = { votingPollMsg = msg },
                onReact = { emoji -> onReactMessage(msg.clientMsgId, emoji) },
                onCopy = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("message", msg.body))
                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                },
                onDelete = { onDeleteMessage(msg.clientMsgId) },
                onRevokeForEveryone = { onRevokeMessage(msg.clientMsgId) },
                onInfo = { infoSheetMsg = msg }
            )
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                @Composable
                fun CleanAttachAction(
                    label: String,
                    icon: androidx.compose.ui.graphics.vector.ImageVector,
                    bg: Color,
                    fg: Color,
                    onClick: () -> Unit
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onClick)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = CircleShape,
                            color = bg
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = fg,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                CleanAttachAction(
                    label = "Gallery",
                    icon = Icons.Rounded.PhotoLibrary,
                    bg = MaterialTheme.colorScheme.primaryContainer,
                    fg = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        showAttachSheet = false
                        visualMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                )
                CleanAttachAction(
                    label = "Document",
                    icon = Icons.Rounded.Description,
                    bg = MaterialTheme.colorScheme.secondaryContainer,
                    fg = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        showAttachSheet = false
                        documentPicker.launch(arrayOf("*/*"))
                    }
                )
                CleanAttachAction(
                    label = "Poll",
                    icon = Icons.Rounded.Poll,
                    bg = MaterialTheme.colorScheme.tertiaryContainer,
                    fg = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = {
                        showAttachSheet = false
                        showPollDialog = true
                    }
                )
            }
        }
    }

    if (showPollDialog) {
        var pollQuestion by remember { mutableStateOf("") }
        var opt1 by remember { mutableStateOf("") }
        var opt2 by remember { mutableStateOf("") }
        var opt3 by remember { mutableStateOf("") }
        var multiSelect by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            title = { Text("Create Poll") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pollQuestion,
                        onValueChange = { pollQuestion = it },
                        label = { Text("Question") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt1,
                        onValueChange = { opt1 = it },
                        label = { Text("Option 1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt2,
                        onValueChange = { opt2 = it },
                        label = { Text("Option 2") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt3,
                        onValueChange = { opt3 = it },
                        label = { Text("Option 3 (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow multiple answers", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = multiSelect, onCheckedChange = { multiSelect = it })
                    }
                }
            },
            confirmButton = {
                val opts = listOf(opt1, opt2, opt3).map { it.trim() }.filter { it.isNotEmpty() }
                TextButton(
                    enabled = pollQuestion.isNotBlank() && opts.size >= 2,
                    onClick = {
                        showPollDialog = false
                        onSendPoll(pollQuestion.trim(), opts, multiSelect)
                    }
                ) {
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPollDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    votingPollMsg?.let { pollMsg ->
        val parsedOptions = remember(pollMsg.clientMsgId) {
            pollMsg.body.lines()
                .map { it.trim() }
                .filter { it.startsWith("• ") }
                .map { it.removePrefix("• ").trim() }
                .filter { it.isNotEmpty() }
        }
        val pollQuestion = remember(pollMsg.clientMsgId) {
            pollMsg.body.lines().firstOrNull()?.trim()?.ifBlank { "Vote on poll" } ?: "Vote on poll"
        }
        var selectedOptions by remember(pollMsg.clientMsgId) { mutableStateOf(setOf<String>()) }
        AlertDialog(
            onDismissRequest = { votingPollMsg = null },
            title = { Text(pollQuestion) },
            text = {
                if (parsedOptions.isEmpty()) {
                    Text("No selectable options were found in this poll.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        parsedOptions.forEach { option ->
                            val checked = option in selectedOptions
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedOptions = if (checked) selectedOptions - option else selectedOptions + option
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedOptions = if (isChecked) selectedOptions + option else selectedOptions - option
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(option, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedOptions.isNotEmpty(),
                    onClick = {
                        val chosen = selectedOptions.toList()
                        votingPollMsg = null
                        onVotePoll(pollMsg, chosen)
                    }
                ) {
                    Text("Vote")
                }
            },
            dismissButton = {
                TextButton(onClick = { votingPollMsg = null }) { Text("Cancel") }
            }
        )
    }

    infoSheetMsg?.let { infoMsg ->
        val receipts = receiptTimestampsProvider(infoMsg)
        val fullFmt = remember { SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()) }
        val sentText = if (infoMsg.timestampMs > 0L) fullFmt.format(Date(infoMsg.timestampMs)) else "Unknown"
        val deliveredText = when {
            !infoMsg.fromMe -> sentText
            receipts?.deliveredAtMs != null -> fullFmt.format(Date(receipts.deliveredAtMs))
            infoMsg.outboxStatus == OutboxStatus.DELIVERED || infoMsg.outboxStatus == OutboxStatus.READ -> "Delivered"
            infoMsg.outboxStatus == OutboxStatus.SENT -> "Sent to server"
            infoMsg.outboxStatus == OutboxStatus.FAILED -> "Failed to send"
            else -> "Pending"
        }
        val readText = when {
            !infoMsg.fromMe -> "Opened on this device"
            receipts?.readAtMs != null -> fullFmt.format(Date(receipts.readAtMs))
            infoMsg.outboxStatus == OutboxStatus.READ -> "Read"
            else -> "Not yet read"
        }
        ModalBottomSheet(
            onDismissRequest = { infoSheetMsg = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Message info",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = infoMsg.body.ifBlank { infoMsg.fileName ?: infoMsg.mediaLabel ?: "Message" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        MessageInfoRow(
                            icon = Icons.Rounded.Schedule,
                            label = if (infoMsg.fromMe) "Sent" else "Received",
                            value = sentText
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        MessageInfoRow(
                            icon = Icons.Rounded.DoneAll,
                            label = "Delivered",
                            value = deliveredText
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        MessageInfoRow(
                            icon = Icons.Rounded.CheckCircle,
                            label = "Read / Viewed",
                            value = readText,
                            highlight = infoMsg.outboxStatus == OutboxStatus.READ
                        )
                    }
                }
            }
        }
    }

    if (forwardingMsgs.isNotEmpty()) {
            val forwardKey = forwardingMsgs.first().clientMsgId + "_" + forwardingMsgs.size
            var forwardQuery by remember(forwardKey) { mutableStateOf("") }
            var selectedTargets by remember(forwardKey) { mutableStateOf(setOf<String>()) }
            val filteredChats = remember(availableForwardChats, forwardQuery) {
                val q = forwardQuery.trim()
                if (q.isEmpty()) availableForwardChats
                else availableForwardChats.filter { c ->
                    c.displayName.contains(q, ignoreCase = true) ||
                        c.phoneNumber.contains(q, ignoreCase = true) ||
                        c.jid.contains(q, ignoreCase = true)
                }
            }
            ModalBottomSheet(
                onDismissRequest = { forwardingMsgs = emptyList() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (forwardingMsgs.size == 1) "Forward to…" else "Forward ${forwardingMsgs.size} messages to…",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = forwardQuery,
                        onValueChange = { forwardQuery = it },
                        placeholder = { Text("Search chats") },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(filteredChats, key = { it.jid }) { targetChat ->
                            val isChecked = targetChat.jid in selectedTargets
                            val targetTitle = remember(targetChat.displayName, targetChat.jid, targetChat.phoneNumber) {
                                ContactPhoneFormatter.formatChatTitle(
                                    targetChat.displayName,
                                    targetChat.jid,
                                    targetChat.phoneNumber
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedTargets = if (isChecked) {
                                            selectedTargets - targetChat.jid
                                        } else {
                                            selectedTargets + targetChat.jid
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selectedTargets = if (checked) {
                                            selectedTargets + targetChat.jid
                                        } else {
                                            selectedTargets - targetChat.jid
                                        }
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = targetTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            val targets = selectedTargets.toList()
                            val batch = forwardingMsgs
                            forwardingMsgs = emptyList()
                            if (targets.isNotEmpty()) {
                                batch.forEach { m -> onForwardMessage(m, targets) }
                            }
                        },
                        enabled = selectedTargets.isNotEmpty(),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        val n = selectedTargets.size
                        Text(
                            when (n) {
                                0 -> "Select a chat"
                                1 -> "Forward to 1 chat"
                                else -> "Forward to $n chats"
                            }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
    }

    failedSheetMsg?.let { failed ->
        ModalBottomSheet(onDismissRequest = { failedSheetMsg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Message not sent", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = {
                        failedSheetMsg = null
                        onRetryFailed(failed)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Retry sending")
                }
                TextButton(
                    onClick = {
                        failedSheetMsg = null
                        onDeleteMessage(failed.clientMsgId)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text("Delete message", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun MessageInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    highlight: Boolean = false
) {
    val semantics = LocalWhatsForkSemantics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) semantics.receiptRead else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun MediaViewerOverlay(
    mediaPath: String?,
    label: String,
    galleryItems: List<Pair<String, String>> = emptyList(),
    onSaveToGallery: ((String) -> Unit)? = null,
    onShareMedia: ((String) -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = remember(galleryItems, mediaPath, label) {
        when {
            galleryItems.isNotEmpty() -> galleryItems
            !mediaPath.isNullOrBlank() -> listOf(mediaPath to label)
            else -> emptyList()
        }
    }
    val initialPage = remember(pages, mediaPath) {
        if (mediaPath == null) 0 else pages.indexOfFirst { it.first == mediaPath }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pages.size.coerceAtLeast(1) })
    var showChrome by remember { mutableStateOf(true) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var dismissDragY by remember { mutableFloatStateOf(0f) }
    val enterAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        enterAnim.animateTo(1f, animationSpec = GoogleMessagesMotion.enterSpec(300))
    }
    LaunchedEffect(pagerState.currentPage) {
        zoomScale = 1f
        panX = 0f
        panY = 0f
    }

    val currentItem = pages.getOrNull(pagerState.currentPage)
    val activePath = currentItem?.first ?: mediaPath
    val activeLabel = currentItem?.second ?: label
    val backdropAlpha = (1f - (dismissDragY / 600f).coerceIn(0f, 0.78f))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = backdropAlpha))
            .graphicsLayer { translationY = dismissDragY }
            .pointerInput(zoomScale <= 1.05f) {
                if (zoomScale <= 1.05f) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dismissDragY > 220f) {
                                onBack()
                            } else {
                                dismissDragY = 0f
                            }
                        },
                        onDragCancel = { dismissDragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dismissDragY = (dismissDragY + dragAmount).coerceAtLeast(0f)
                        }
                    )
                }
            }
    ) {
        if (pages.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = zoomScale <= 1.05f,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val (pagePath, pageLabel) = pages[pageIndex]
                val pageFile = remember(pagePath) { File(pagePath) }
                val isVideo = remember(pagePath) {
                    pageFile.extension.lowercase(Locale.US) in setOf("mp4", "mkv", "3gp", "webm", "mov", "m4v")
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!isVideo) {
                                Modifier
                                    .pointerInput(pagePath) {
                                        detectTapGestures(
                                            onTap = { showChrome = !showChrome },
                                            onDoubleTap = {
                                                if (zoomScale > 1.1f) {
                                                    zoomScale = 1f
                                                    panX = 0f
                                                    panY = 0f
                                                } else {
                                                    zoomScale = 2.4f
                                                }
                                            }
                                        )
                                    }
                                    .pointerInput(pagePath) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val nextScale = (zoomScale * zoom).coerceIn(1f, 4f)
                                            zoomScale = nextScale
                                            if (nextScale > 1f) {
                                                panX += pan.x
                                                panY += pan.y
                                            } else {
                                                panX = 0f
                                                panY = 0f
                                            }
                                        }
                                    }
                            } else {
                                Modifier.pointerInput(pagePath) {
                                    detectTapGestures(onTap = { showChrome = !showChrome })
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isVideo) {
                        val isCurrent = pagerState.currentPage == pageIndex
                        key(pageFile.absolutePath) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setVideoPath(pageFile.absolutePath)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = false
                                            if (isCurrent) start()
                                        }
                                    }
                                },
                                update = { vv ->
                                    if (!isCurrent && vv.isPlaying) {
                                        vv.pause()
                                    }
                                },
                                onRelease = { vv ->
                                    runCatching { vv.stopPlayback() }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        AsyncImage(
                            model = pageFile,
                            contentDescription = pageLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val isCurrent = pagerState.currentPage == pageIndex
                                    val sVal = (0.88f + 0.12f * enterAnim.value) * (if (isCurrent) zoomScale else 1f)
                                    scaleX = sVal
                                    scaleY = sVal
                                    translationX = if (isCurrent) panX else 0f
                                    translationY = if (isCurrent) panY else 0f
                                    alpha = enterAnim.value
                                }
                        )
                    }
                }
            }
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(GoogleMessagesMotion.fadeEnterSpec(180)),
            exit = fadeOut(GoogleMessagesMotion.fadeExitSpec(140)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (pages.size > 1) {
                        Text(
                            text = "${pagerState.currentPage + 1} of ${pages.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
                if (!activePath.isNullOrBlank() && onShareMedia != null) {
                    IconButton(onClick = { onShareMedia(activePath) }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share media",
                            tint = Color.White
                        )
                    }
                }
                if (!activePath.isNullOrBlank() && onSaveToGallery != null) {
                    IconButton(onClick = { onSaveToGallery(activePath) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save to gallery",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * 1:1 Material 3 Expressive Google Messages Contact Details / Chat Info screen (matches 1000126108.png):
 * - Centered 88dp avatar + contact title on `surfaceContainer`
 * - 4-column wide tonal pill action bar (Pin, Mute, Archive, Search)
 * - Segmented grouped `surfaceContainerLowest` cards (20dp outer / 4dp inner corners, 2dp gap)
 * - Dedicated End-to-end encryption & Verify keys card
 */
@Composable
fun ChatInfoScreen(
    chat: ChatEntity?,
    avatarPath: String? = null,
    onRequestAvatar: () -> Unit = {},
    onOpenAvatarViewer: (String) -> Unit = {},
    groupInfo: WaGroupInfo? = null,
    chatStorageBytes: Long = 0L,
    disappearingTimer: DisappearingTimer = DisappearingTimer.OFF,
    mediaVisibility: MediaVisibilityOption = MediaVisibilityOption.DEFAULT,
    isLocked: Boolean = false,
    isFavourite: Boolean = false,
    isStatusMuted: Boolean = false,
    isBlocked: Boolean = false,
    onToggleBlock: (Boolean) -> Unit = {},
    onTogglePin: (Boolean) -> Unit = {},
    onToggleMute: (Boolean) -> Unit,
    onToggleArchive: (Boolean) -> Unit,
    onSearchInChat: () -> Unit = {},
    onOpenMediaDocsLinks: () -> Unit = {},
    onOpenChatTheme: () -> Unit = {},
    onOpenDisappearing: () -> Unit = {},
    onSelectMediaVisibility: (MediaVisibilityOption) -> Unit = {},
    onToggleChatLock: (Boolean) -> Unit = {},
    onToggleFavourite: (Boolean) -> Unit = {},
    onToggleStatusMute: (Boolean) -> Unit = {},
    onClearChat: () -> Unit = {},
    onEditGroupSubject: (String) -> Unit = {},
    onEditGroupDescription: (String) -> Unit = {},
    onCopyGroupInviteLink: () -> Unit = {},
    onLeaveGroup: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val semantics = LocalWhatsForkSemantics.current
    val context = LocalContext.current
    val (avatarBg, avatarFg) = googleMessagesAvatarColors(chat?.jid ?: "chat", isDark)
    val displayName = chat?.let { ContactPhoneFormatter.formatChatTitle(it.displayName, it.jid, it.phoneNumber) } ?: "Contact"
    val isPinned = chat?.isPinned == true
    val isMuted = chat?.isMuted == true
    val isArchived = chat?.isArchived == true
    LaunchedEffect(chat?.jid) { onRequestAvatar() }
    var showMediaVisDialog by remember { mutableStateOf(false) }
    var confirmClearChat by remember { mutableStateOf(false) }
    var confirmLeaveGroup by remember { mutableStateOf(false) }
    var showEditSubjectDialog by remember { mutableStateOf(false) }
    var showEditDescDialog by remember { mutableStateOf(false) }

    val infoListState = rememberLazyListState()
    val showCollapsedTitle by remember {
        derivedStateOf {
            infoListState.firstVisibleItemIndex > 0 || infoListState.firstVisibleItemScrollOffset > 150
        }
    }
    val collapsedAlpha by animateFloatAsState(
        targetValue = if (showCollapsedTitle) 1f else 0f,
        animationSpec = GoogleMessagesMotion.fadeEnterSpec(200),
        label = "chatInfoHeaderFade"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = collapsedAlpha },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = avatarBg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!avatarPath.isNullOrBlank()) {
                            AsyncImage(
                                model = File(avatarPath),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = avatarFg
                            )
                        }
                    }
                }
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val infoNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = infoListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = infoNavBottom + 36.dp)
        ) {

        // Centered 88dp hero avatar + display name
        item(key = "hero_profile") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier
                        .size(88.dp)
                        .then(
                            if (!avatarPath.isNullOrBlank()) {
                                Modifier.clickable { onOpenAvatarViewer(avatarPath) }
                            } else Modifier
                        ),
                    shape = CircleShape,
                    color = avatarBg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            !avatarPath.isNullOrBlank() -> AsyncImage(
                                model = File(avatarPath),
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            chat?.isGroup == true -> Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = avatarFg,
                                modifier = Modifier.size(44.dp)
                            )
                            displayName.firstOrNull()?.isLetter() == true -> Text(
                                text = displayName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Medium,
                                color = avatarFg
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = avatarFg,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                val phone = chat?.phoneNumber
                if (!phone.isNullOrBlank() && phone != displayName) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = phone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1:1 4-column wide tonal pill quick actions (matches 1000126108.png)
        item(key = "pill_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ChatInfoPillAction(
                    icon = Icons.Rounded.PushPin,
                    label = if (isPinned) "Pinned" else "Pin",
                    active = isPinned,
                    onClick = { onTogglePin(!isPinned) },
                    modifier = Modifier.weight(1f)
                )
                ChatInfoPillAction(
                    icon = Icons.Outlined.NotificationsOff,
                    label = if (isMuted) "Muted" else "Mute",
                    active = isMuted,
                    onClick = { onToggleMute(!isMuted) },
                    modifier = Modifier.weight(1f)
                )
                ChatInfoPillAction(
                    icon = Icons.Outlined.Archive,
                    label = if (isArchived) "Unarchive" else "Archive",
                    active = isArchived,
                    onClick = { onToggleArchive(!isArchived) },
                    modifier = Modifier.weight(1f)
                )
                ChatInfoPillAction(
                    icon = Icons.Rounded.Search,
                    label = "Search",
                    active = false,
                    onClick = onSearchInChat,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Grouped M3E Contact Settings Sections
        item(key = "settings_sections") {
            val storageLabel = if (chatStorageBytes >= 1_048_576L) {
                String.format("%.1f MB", chatStorageBytes / 1_048_576.0)
            } else {
                "${(chatStorageBytes / 1024L)} KB"
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "MEDIA & PERSONALISATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 6.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        ChatInfoListRow(
                            icon = Icons.Rounded.Image,
                            title = "Media, docs & links",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = storageLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = onOpenMediaDocsLinks
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Outlined.Palette,
                            title = "Chat theme & wallpaper",
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = onOpenChatTheme
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Rounded.Folder,
                            title = "Media visibility",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = mediaVisibility.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = { showMediaVisDialog = true }
                        )
                    }
                }

                Text(
                    text = "CHAT PREFERENCES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        ChatInfoListRow(
                            icon = Icons.Rounded.Timer,
                            title = "Disappearing messages",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = disappearingTimer.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = onOpenDisappearing
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Rounded.Lock,
                            title = "Chat lock",
                            trailing = {
                                Switch(checked = isLocked, onCheckedChange = onToggleChatLock)
                            },
                            onClick = { onToggleChatLock(!isLocked) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            title = "Favourite",
                            trailing = {
                                Switch(checked = isFavourite, onCheckedChange = onToggleFavourite)
                            },
                            onClick = { onToggleFavourite(!isFavourite) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Outlined.Archive,
                            title = "Archive",
                            trailing = {
                                Switch(checked = isArchived, onCheckedChange = onToggleArchive)
                            },
                            onClick = { onToggleArchive(!isArchived) }
                        )
                    }
                }

                Text(
                    text = "NOTIFICATIONS & SAFETY",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        ChatInfoListRow(
                            icon = Icons.Outlined.Notifications,
                            title = "Mute notifications",
                            trailing = {
                                Switch(checked = isMuted, onCheckedChange = onToggleMute)
                            },
                            onClick = { onToggleMute(!isMuted) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Outlined.NotificationsOff,
                            title = "Mute status updates",
                            trailing = {
                                Switch(checked = isStatusMuted, onCheckedChange = onToggleStatusMute)
                            },
                            onClick = { onToggleStatusMute(!isStatusMuted) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "Clear chat",
                            isDestructive = true,
                            onClick = { confirmClearChat = true }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ChatInfoListRow(
                            icon = Icons.Outlined.Block,
                            title = if (isBlocked) "Unblock contact" else "Block contact",
                            isDestructive = !isBlocked,
                            onClick = { onToggleBlock(!isBlocked) }
                        )
                    }
                }

                if (chat?.isGroup == true || chat?.jid?.endsWith("@g.us") == true) {
                    Text(
                        text = "GROUP MANAGEMENT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column {
                            ChatInfoListRow(
                                icon = Icons.Outlined.Edit,
                                title = "Edit group name",
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = { showEditSubjectDialog = true }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                            ChatInfoListRow(
                                icon = Icons.Rounded.Description,
                                title = "Edit group description",
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = { showEditDescDialog = true }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                            ChatInfoListRow(
                                icon = Icons.Rounded.Link,
                                title = "Copy invite link",
                                onClick = onCopyGroupInviteLink
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                            ChatInfoListRow(
                                icon = Icons.AutoMirrored.Rounded.ExitToApp,
                                title = "Leave group",
                                isDestructive = true,
                                onClick = { confirmLeaveGroup = true }
                            )
                        }
                    }
                }
            }
        }

        // 1:1 Encryption & Verify Keys card (matches bottom of 1000126108.png)
        item(key = "encryption_card") {
            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    append("End-to-end encryption: ")
                                    withStyle(
                                        SpanStyle(
                                            color = semantics.encryptionAccent,
                                            fontWeight = FontWeight.Medium
                                        )
                                    ) {
                                        append("On")
                                    }
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Your outbound messages can only be read or shared with people in your chat.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Toast.makeText(
                                    context,
                                    "Signal Protocol session active for ${chat?.jid ?: "chat"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Verify keys",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Verify end-to-end encryption with this contact",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (groupInfo != null) {
            if (groupInfo.description.isNotBlank()) {
                item(key = "group_topic") {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Group description",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = groupInfo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            if (groupInfo.participants.isNotEmpty()) {
                item(key = "group_members_hdr") {
                    Text(
                        text = "Participants (${groupInfo.participants.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 6.dp)
                    )
                }
                items(groupInfo.participants.size, key = { idx -> "gp_$idx" }) { idx ->
                    val member = groupInfo.participants[idx]
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 1.dp),
                        shape = WhatsForkRadii.groupedRowShape(idx, groupInfo.participants.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = member.jid.substringBefore("@"),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (member.isAdmin) {
                                Text(
                                    text = "Admin",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showMediaVisDialog) {
        AlertDialog(
            onDismissRequest = { showMediaVisDialog = false },
            title = { Text("Show newly downloaded media from this chat in your device's gallery?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MediaVisibilityOption.entries.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectMediaVisibility(opt)
                                    showMediaVisDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = mediaVisibility == opt,
                                onClick = {
                                    onSelectMediaVisibility(opt)
                                    showMediaVisDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(opt.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMediaVisDialog = false }) { Text("Close") }
            }
        )
    }
    if (confirmClearChat) {
        AlertDialog(
            onDismissRequest = { confirmClearChat = false },
            title = { Text("Clear this chat?") },
            text = { Text("Messages in this conversation will be cleared locally and synced to your linked devices.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearChat = false
                    onClearChat()
                }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearChat = false }) { Text("Cancel") }
            }
        )
    }
    if (confirmLeaveGroup) {
        AlertDialog(
            onDismissRequest = { confirmLeaveGroup = false },
            title = { Text("Leave group?") },
            text = { Text("You will stop receiving new messages from this group.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeaveGroup = false
                    onLeaveGroup()
                }) {
                    Text("Leave", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeaveGroup = false }) { Text("Cancel") }
            }
        )
    }
    if (showEditSubjectDialog) {
        var subjectInput by remember(displayName) { mutableStateOf(displayName) }
        AlertDialog(
            onDismissRequest = { showEditSubjectDialog = false },
            title = { Text("Edit group name") },
            text = {
                OutlinedTextField(
                    value = subjectInput,
                    onValueChange = { subjectInput = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = subjectInput.isNotBlank(),
                    onClick = {
                        val next = subjectInput.trim()
                        showEditSubjectDialog = false
                        onEditGroupSubject(next)
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditSubjectDialog = false }) { Text("Cancel") }
            }
        )
    }
    if (showEditDescDialog) {
        var descInput by remember(groupInfo?.description) { mutableStateOf(groupInfo?.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditDescDialog = false },
            title = { Text("Edit group description") },
            text = {
                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Description") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val next = descInput.trim()
                        showEditDescDialog = false
                        onEditGroupDescription(next)
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDescDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatInfoPillAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .bouncyPress(0.95f),
            shape = CircleShape,
            color = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            onClick = onClick
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChatInfoListRow(
    icon: ImageVector,
    title: String,
    isDestructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .bouncyPress(0.98f)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

private fun isSameDay(aMs: Long, bMs: Long): Boolean =
    FastTimeFormatter.isSameLocalDay(aMs, bMs)

private fun formatDayTimeDivider(tsMs: Long): String =
    FastTimeFormatter.formatDayTimeDivider(tsMs)

@Composable
private fun InlineTrayAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(18.dp),
            color = bg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

private val QuickEmojiGrid = listOf(
    "😂", "❤️", "😍", "🙏", "🔥", "👍", "😭", "😊",
    "🤣", "😘", "🥰", "😁", "✨", "🎉", "💯", "🙌",
    "😎", "🤔", "😢", "😡", "🤯", "🥳", "😴", "🤝",
    "👏", "💪", "🫶", "🤩", "😅", "😇", "😉", "😌",
    "👌", "✌️", "🤞", "🫡", "🥹", "😬", "🫠", "👀"
)

@Composable
private fun InlineEmojiTray(
    onPickEmoji: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            QuickEmojiGrid.chunked(8).forEach { rowEmojis ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowEmojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onPickEmoji(emoji) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun IncomingTypingBubble(
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val dotOffsets = List(3) { idx ->
        if (reducedMotion) {
            null
        } else {
            transition.animateFloat(
                initialValue = 0f,
                targetValue = -4.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 460, delayMillis = idx * 140),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "typing_dot_$idx"
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 56.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomEnd = 20.dp,
                bottomStart = 6.dp
            ),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRecording) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Recording audio",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                }
                dotOffsets.forEachIndexed { idx, anim ->
                    val dy = anim?.value ?: 0f
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .graphicsLayer { translationY = dy.dp.toPx() }
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (reducedMotion) 0.55f + idx * 0.15f else 0.75f
                                )
                            )
                    )
                }
            }
        }
    }
}
