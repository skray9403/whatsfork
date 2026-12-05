package com.whatsfork.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import com.whatsfork.app.bridge.WaGroupInfo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Send
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.media.VoiceNotePlayer
import com.whatsfork.app.media.VoiceNoteRecorder
import com.whatsfork.app.ui.components.CascadingMessageContextMenu
import com.whatsfork.app.ui.components.FloatingIconPill
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.WhatsForkMessageBubble
import com.whatsfork.app.ui.theme.WhatsForkRadii
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatEntity?,
    messages: List<MessageEntity>,
    onSendMessage: (String, MessageEntity?) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onSendMedia: (Uri, String) -> Unit,
    onSendVoiceNote: (File, Int, String) -> Unit,
    onSendPoll: (String, List<String>, Boolean) -> Unit = { _, _, _ -> },
    onRetryFailed: (MessageEntity) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onRevokeMessage: (String) -> Unit,
    onReactMessage: (String, String) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onRetryUndecryptable: (MessageEntity) -> Unit,
    onOpenMedia: (MessageEntity) -> Unit,
    onOpenChatInfo: () -> Unit,
    onBack: () -> Unit,
    typingState: String? = null,
    showBackPill: Boolean = true,
    modifier: Modifier = Modifier
) {
    var draftText by remember { mutableStateOf("") }
    var replyingToMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var editingMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedContextMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var failedSheetMsg by remember { mutableStateOf<MessageEntity?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }

    val clipboard = LocalClipboardManager.current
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

    LaunchedEffect(isRecording) {
        if (!isRecording) {
            recordingSeconds = 0
            return@LaunchedEffect
        }
        recordingSeconds = 0
        while (isRecording) {
            delay(1_000L)
            recordingSeconds += 1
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        val headerSubtitle = when {
            typingState?.contains("recording") == true -> "recording audio…"
            typingState != null -> "typing…"
            else -> chat?.phoneNumber ?: "End-to-end encrypted"
        }
        FloatingPillHeader(
            title = chat?.displayName ?: "Chat",
            subtitle = headerSubtitle,
            avatarKey = chat?.jid ?: "chat",
            subtitleAccent = typingState != null,
            leadingIcon = if (showBackPill) Icons.Rounded.ArrowBack else null,
            onLeadingClick = if (showBackPill) onBack else null,
            trailingContent = {
                FloatingIconPill(
                    icon = Icons.Rounded.Info,
                    description = "Chat info",
                    onClick = onOpenChatInfo
                )
            }
        )

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Start chatting with ${chat?.displayName ?: "this contact"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "End-to-end encrypted on-device via Rust core.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                reverseLayout = true,
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                itemsIndexed(messages, key = { _, m -> m.clientMsgId }) { index, msg ->
                    val newer = messages.getOrNull(index - 1)
                    val older = messages.getOrNull(index + 1)
                    val clusteredBottom = newer != null && newer.fromMe == msg.fromMe && !newer.isUnsupportedCall
                    val clusteredTop = older != null && older.fromMe == msg.fromMe && !older.isUnsupportedCall

                    val showDateHeader = older == null || !isSameDay(msg.timestampMs, older.timestampMs)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showDateHeader) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formatDayDivider(msg.timestampMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        WhatsForkMessageBubble(
                            message = msg,
                            isClusteredTop = clusteredTop && !showDateHeader,
                            isClusteredBottom = clusteredBottom,
                            isPlayingVoice = playingMsgId == msg.clientMsgId,
                            quotedMessage = msg.replyToMsgId?.let { messageLookup[it] },
                            showSenderName = chat?.isGroup == true,
                        onBubbleTapOrLongPress = { selectedContextMsg = msg },
                        onFailedTap = { failedSheetMsg = msg },
                        onUndecryptableTap = { onRetryUndecryptable(msg) },
                        onMediaTap = {
                            val isVoice = msg.mediaType == "voice" || msg.mediaType == "audio"
                            if (isVoice && msg.mediaPath != null) {
                                val nowPlaying = voicePlayer.toggle(msg.mediaPath) {
                                    playingMsgId = null
                                }
                                playingMsgId = if (nowPlaying) msg.clientMsgId else null
                            } else {
                                onOpenMedia(msg)
                            }
                        }
                        )
                    }
                }
            }
        }

        // Active Reply or Edit banner above composer
        val activeBannerMsg = editingMsg ?: replyingToMsg
        if (activeBannerMsg != null) {
            val isEditing = editingMsg != null
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Edit else Icons.Rounded.Reply,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Editing message" else "Replying to ${activeBannerMsg.senderName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = activeBannerMsg.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isEditing) {
                                editingMsg = null
                                draftText = ""
                            } else {
                                replyingToMsg = null
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 52dp Pill Composer (Text + Attach + Voice Note Recording)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isRecording) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            recorder.stopAndDiscard()
                            isRecording = false
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel recording",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        val mins = recordingSeconds / 60
                        val secs = recordingSeconds % 60
                        Text(
                            text = "Recording %d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = {
                        val recorded = recorder.stop()
                        isRecording = false
                        if (recorded != null) {
                            onSendVoiceNote(recorded.file, recorded.durationSec, recorded.mimeType)
                        }
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Send voice note",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = { showAttachSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add attachment or poll",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(start = 18.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = "Text message",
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
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (draftText.isEmpty()) {
                            IconButton(
                                onClick = {
                                    visualMediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = "Quick photo or video",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                val hasText = draftText.isNotBlank()
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = if (hasText) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    onClick = {
                        if (hasText) {
                            val trimmed = draftText.trim()
                            if (trimmed.isNotEmpty()) {
                                val targetEdit = editingMsg
                                if (targetEdit != null) {
                                    onEditMessage(targetEdit.clientMsgId, trimmed)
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
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hasText) Icons.Rounded.Send else Icons.Rounded.Mic,
                            contentDescription = if (hasText) "Send message" else "Record voice note",
                            tint = if (hasText) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Share attachment", style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = {
                        showAttachSheet = false
                        visualMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Photo or Video")
                }
                TextButton(
                    onClick = {
                        showAttachSheet = false
                        documentPicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Document or File")
                }
                TextButton(
                    onClick = {
                        showAttachSheet = false
                        showPollDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Poll, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Poll")
                }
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

    selectedContextMsg?.let { msg ->
        CascadingMessageContextMenu(
            caption = msg.senderName,
            canEdit = msg.fromMe && !msg.isDeleted && msg.mediaType == null,
            canRevoke = msg.fromMe && !msg.isDeleted,
            onDismiss = { selectedContextMsg = null },
            onReply = {
                editingMsg = null
                replyingToMsg = msg
            },
            onEdit = {
                replyingToMsg = null
                editingMsg = msg
                draftText = msg.body
            },
            onReact = { emoji -> onReactMessage(msg.clientMsgId, emoji) },
            onCopy = {
                clipboard.setText(AnnotatedString(msg.body))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            },
            onDelete = { onDeleteMessage(msg.clientMsgId) },
            onRevokeForEveryone = { onRevokeMessage(msg.clientMsgId) }
        )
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
fun MediaViewerOverlay(
    mediaPath: String?,
    label: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (mediaPath != null) {
                AsyncImage(
                    model = File(mediaPath),
                    contentDescription = label,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            FloatingPillHeader(
                title = label,
                leadingIcon = Icons.Rounded.ArrowBack,
                onLeadingClick = onBack,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

@Composable
fun ChatInfoScreen(
    chat: ChatEntity?,
    groupInfo: WaGroupInfo? = null,
    onTogglePin: (Boolean) -> Unit = {},
    onToggleMute: (Boolean) -> Unit,
    onToggleArchive: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        FloatingPillHeader(
            title = groupInfo?.subject?.ifBlank { null } ?: chat?.displayName ?: "Chat Info",
            subtitle = if (chat?.isGroup == true) {
                groupInfo?.let { "${it.participants.size} members" } ?: "Group"
            } else {
                chat?.phoneNumber
            },
            leadingIcon = Icons.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = WhatsForkRadii.groupedRowShape(0, 3),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Pin chat", style = MaterialTheme.typography.titleMedium)
                            Switch(
                                checked = chat?.isPinned == true,
                                onCheckedChange = onTogglePin
                            )
                        }
                    }
                    Surface(
                        shape = WhatsForkRadii.groupedRowShape(1, 3),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Mute notifications", style = MaterialTheme.typography.titleMedium)
                            Switch(
                                checked = chat?.isMuted == true,
                                onCheckedChange = onToggleMute
                            )
                        }
                    }
                    Surface(
                        shape = WhatsForkRadii.groupedRowShape(2, 3),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Archive chat", style = MaterialTheme.typography.titleMedium)
                            Switch(
                                checked = chat?.isArchived == true,
                                onCheckedChange = onToggleArchive
                            )
                        }
                    }
                }
            }

            if (groupInfo != null && groupInfo.description.isNotBlank()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Description",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = groupInfo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            if (groupInfo != null && groupInfo.participants.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${groupInfo.participants.size} Participants",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                itemsIndexed(groupInfo.participants, key = { _, p -> p.jid }) { idx, p ->
                    Surface(
                        shape = WhatsForkRadii.groupedRowShape(idx, groupInfo.participants.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "+${p.phone}",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (p.isAdmin) {
                                Text(
                                    text = "Admin",
                                    style = MaterialTheme.typography.labelSmall,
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

private fun isSameDay(aMs: Long, bMs: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = aMs }
    val cb = Calendar.getInstance().apply { timeInMillis = bMs }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

private fun formatDayDivider(tsMs: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = tsMs }
    return when {
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "Today"
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
        else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(tsMs))
    }
}
