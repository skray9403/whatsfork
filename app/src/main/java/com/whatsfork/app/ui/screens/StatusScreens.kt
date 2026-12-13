package com.whatsfork.app.ui.screens
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.imePadding

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.VideoView
import androidx.compose.foundation.layout.navigationBars
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.StatusEntity
import com.whatsfork.app.data.repository.ChannelInfo
import com.whatsfork.app.data.repository.ChannelMessageInfo
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.bouncyPress
import com.whatsfork.app.ui.components.buildWhatsAppFormattedText
import com.whatsfork.app.ui.components.segmentedCardShape
import com.whatsfork.app.ui.components.stripWhatsAppMarkdown
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.ui.theme.googleMessagesAvatarColors
import java.io.File
import com.whatsfork.app.util.FastTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import com.whatsfork.app.ui.theme.LocalExpressiveGradients
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.graphics.graphicsLayer

const val STATUS_EXPIRY_MS = 24L * 60L * 60L * 1000L

fun StatusEntity.isDisplayableStatus(): Boolean =
    !authorJid.equals("status@broadcast", ignoreCase = true) &&
        !authorName.equals("status@broadcast", ignoreCase = true) &&
        !previewText.contains("Waiting for encrypted message", ignoreCase = true)

fun StatusEntity.isExpiredStatus(nowMs: Long = System.currentTimeMillis()): Boolean =
    timestampMs > 0L && (nowMs - timestampMs) >= STATUS_EXPIRY_MS

@Composable
fun StatusRoot(
    statuses: List<StatusEntity>,
    channels: List<ChannelInfo>,
    avatarPaths: Map<String, String> = emptyMap(),
    isLoadingChannels: Boolean = false,
    onRequestAvatar: (String) -> Unit = {},
    onOpenStatus: (StatusEntity) -> Unit,
    onCreateStatus: () -> Unit = {},
    onRefreshChannels: () -> Unit = {},
    onJoinChannel: (String) -> Unit = {},
    onOpenChannel: (ChannelInfo) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semantics = LocalWhatsForkSemantics.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var showJoinChannelDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Updates",
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showJoinChannelDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Follow channel by link",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onCreateStatus) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "New status update",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "status_section_header") {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp)
                )
            }

            val visibleStatuses = statuses.filter { st ->
                st.isDisplayableStatus() && !st.isExpiredStatus(nowMs)
            }
            if (visibleStatuses.isEmpty()) {
                item(key = "empty_status") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(44.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "No status updates yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Share a photo or text update that disappears after 24 hours.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = onCreateStatus,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create status")
                            }
                        }
                    }
                }
            } else {
                item(key = "status_segmented_list") {
                    val bundledGroups = remember(visibleStatuses) {
                        visibleStatuses
                            .groupBy { st ->
                                when {
                                    st.isMine -> "me"
                                    st.authorName.isNotBlank() && !st.authorName.startsWith("+") ->
                                        "name:${st.authorName.trim().lowercase(Locale.US)}"
                                    else -> "jid:${st.authorJid.substringBefore('@')}"
                                }
                            }
                            .values
                            .map { list -> list.sortedBy { it.timestampMs } }
                            .sortedByDescending { group -> group.maxOf { it.timestampMs } }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        bundledGroups.forEachIndexed { idx, group ->
                            val latest = group.last()
                            val firstUnviewed = group.firstOrNull { !it.isViewed } ?: latest
                            val avatarKey = if (latest.isMine) "me" else latest.authorJid
                            val avatarPath = avatarPaths[avatarKey]
                            LaunchedEffect(avatarKey) {
                                onRequestAvatar(avatarKey)
                            }
                            val unviewedColor = semantics.statusRingUnviewed
                            val viewedColor = semantics.statusRingViewed
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyPress(0.985f),
                                shape = segmentedCardShape(idx, bundledGroups.size),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                onClick = { onOpenStatus(firstUnviewed) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 66.dp)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Segmented WhatsApp-style status ring (1 arc per bundled update)
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val expressiveGradients = LocalExpressiveGradients.current
                                        val ringPrimary = MaterialTheme.colorScheme.primary
                                        val ringTertiary = MaterialTheme.colorScheme.tertiary
                                        val ringSecondary = MaterialTheme.colorScheme.secondary
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val count = group.size.coerceAtMost(24)
                                            val strokePx = 2.4.dp.toPx()
                                            val gapDeg = if (count > 1) 8f else 0f
                                            val sweep = (360f - count * gapDeg) / count
                                            val unviewedBrush = if (expressiveGradients) {
                                                Brush.sweepGradient(
                                                    colors = listOf(ringPrimary, ringTertiary, ringSecondary, ringPrimary)
                                                )
                                            } else {
                                                null
                                            }
                                            group.take(count).forEachIndexed { segIdx, st ->
                                                val startAngle = -90f + segIdx * (sweep + gapDeg) + gapDeg / 2f
                                                if (!st.isViewed && unviewedBrush != null) {
                                                    drawArc(
                                                        brush = unviewedBrush,
                                                        startAngle = startAngle,
                                                        sweepAngle = sweep,
                                                        useCenter = false,
                                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                                    )
                                                } else {
                                                    drawArc(
                                                        color = if (st.isViewed) viewedColor else unviewedColor,
                                                        startAngle = startAngle,
                                                        sweepAngle = sweep,
                                                        useCenter = false,
                                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.size(40.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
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
                                                        text = latest.authorName.take(1).uppercase(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = latest.authorName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (latest.isMine) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = "Yours",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        val subtitle = if (group.size > 1) {
                                            "${group.size} updates · ${formatShortTimestamp(latest.timestampMs)}"
                                        } else {
                                            val rawPreview = stripWhatsAppMarkdown(latest.previewText).trim()
                                            val cleanPreview = when (rawPreview) {
                                                "[Photo]" -> "Photo"
                                                "[Video]" -> "Video"
                                                "[Audio]", "[Voice]" -> "Audio"
                                                else -> rawPreview
                                            }
                                            val ts = formatShortTimestamp(latest.timestampMs)
                                            if (cleanPreview.isNotBlank()) "$cleanPreview · $ts" else ts
                                        }
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CHANNELS SECTION (true M3E segmented card stack with per-channel avatar palette)
            item(key = "channels_section_header") {
                Text(
                    text = "Channels",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 2.dp)
                )
            }

            if (channels.isEmpty()) {
                item(key = "empty_channels") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No followed channels",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Channels you follow on WhatsApp appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "channels_segmented_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        channels.forEachIndexed { idx, channel ->
                            val (chBg, chFg) = googleMessagesAvatarColors(channel.jid, isDark)
                            val subLine = remember(channel.subscriberCount, channel.description) {
                                buildString {
                                    channel.subscriberCount?.takeIf { it > 0L }?.let {
                                        append(formatCompactCount(it))
                                        append(" followers")
                                    }
                                    val cleanDesc = stripWhatsAppMarkdown(channel.description)
                                    if (cleanDesc.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(cleanDesc)
                                    }
                                }.ifBlank { "WhatsApp Channel" }
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyPress(0.985f),
                                shape = segmentedCardShape(idx, channels.size),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                onClick = { onOpenChannel(channel) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 66.dp)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.size(42.dp),
                                        shape = CircleShape,
                                        color = chBg
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = channel.name.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = chFg,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = channel.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (channel.muted) {
                                                Icon(
                                                    imageVector = Icons.Outlined.NotificationsOff,
                                                    contentDescription = "Muted",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(1.dp))
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    if (showJoinChannelDialog) {
        var inviteInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinChannelDialog = false },
            title = { Text("Follow channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a WhatsApp channel link or invite code to follow it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = inviteInput,
                        onValueChange = { inviteInput = it },
                        label = { Text("Channel link or invite code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = inviteInput.isNotBlank(),
                    onClick = {
                        val cleaned = inviteInput.trim()
                        showJoinChannelDialog = false
                        onJoinChannel(cleaned)
                    }
                ) {
                    Text("Follow")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinChannelDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun StatusViewerOverlay(
    status: StatusEntity,
    bundledStatuses: List<StatusEntity> = listOf(status),
    resolveLocalPath: (String) -> String? = { null },
    imagePath: String? = null,
    onEnsureMedia: (suspend (String) -> String?)? = null,
    onSaveToGallery: ((String) -> Unit)? = null,
    onOpenExternalVideo: ((String) -> Unit)? = null,
    isAuthorMuted: Boolean = false,
    onToggleMuteAuthor: ((Boolean) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    onMarkViewed: ((String) -> Unit)? = null,
    onReplyStatus: ((StatusEntity, String) -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val queue = remember(bundledStatuses, status.id) {
        bundledStatuses.ifEmpty { listOf(status) }
    }
    // Key ONLY on initial status.id so Room updates (e.g. marking a status viewed) never reset currentIndex!
    var currentIndex by remember(status.id) {
        mutableIntStateOf(queue.indexOfFirst { it.id == status.id }.coerceAtLeast(0))
    }
    val safeIndex = currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    if (safeIndex != currentIndex) {
        currentIndex = safeIndex
    }
    val activeStatus = queue.getOrElse(safeIndex) { status }

    LaunchedEffect(activeStatus.id) {
        if (!activeStatus.isViewed) {
            onMarkViewed?.invoke(activeStatus.id)
        }
    }

    var progress by remember(activeStatus.id) { mutableFloatStateOf(0f) }
    var confirmDelete by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var replyDraft by remember(activeStatus.id) { mutableStateOf("") }
    var isReplyFocused by remember { mutableStateOf(false) }
    val initialPath = remember(activeStatus.id, imagePath) {
        resolveLocalPath(activeStatus.id) ?: if (activeStatus.id == status.id) imagePath else null
    }
    var resolvedPath by remember(activeStatus.id, initialPath) { mutableStateOf(initialPath) }
    var isLoadingMedia by remember(activeStatus.id) { mutableStateOf(false) }
    var retryTick by remember(activeStatus.id) { mutableIntStateOf(0) }

    LaunchedEffect(activeStatus.id, retryTick) {
        if (resolvedPath.isNullOrBlank() && onEnsureMedia != null) {
            isLoadingMedia = true
            val fetched = onEnsureMedia(activeStatus.id)
            if (!fetched.isNullOrBlank()) {
                resolvedPath = fetched
            }
            isLoadingMedia = false
        }
    }

    var videoDurationMs by remember(activeStatus.id) { mutableLongStateOf(0L) }
    LaunchedEffect(activeStatus.id, confirmDelete, isLoadingMedia, isPaused, isReplyFocused, replyDraft.isNotEmpty(), videoDurationMs) {
        if (confirmDelete || isLoadingMedia || isPaused || isReplyFocused || replyDraft.isNotEmpty()) return@LaunchedEffect
        val totalMs = if (videoDurationMs > 1000L) videoDurationMs else 7000L
        val stepMs = 50L
        val startProgress = progress
        var elapsed = (startProgress * totalMs).toLong()
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            progress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        }
        if (currentIndex + 1 < queue.size) {
            currentIndex += 1
        } else {
            onBack()
        }
    }

    val mediaFile = resolvedPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    val isVideoFile = mediaFile?.extension?.lowercase(Locale.US) in setOf("mp4", "mkv", "3gp", "webm")
    val isImmersiveDark = mediaFile != null || isLoadingMedia
    val bgColor = if (isImmersiveDark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surface
    val fgColor = if (isImmersiveDark) Color.White else MaterialTheme.colorScheme.onSurface
    val subFgColor = if (isImmersiveDark) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    var dismissDragY by remember { mutableFloatStateOf(0f) }
    val dismissAlpha = (1f - (dismissDragY / 600f).coerceIn(0f, 0.75f))
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor.copy(alpha = dismissAlpha))
            .graphicsLayer { translationY = dismissDragY }
            .pointerInput(Unit) {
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
            .pointerInput(activeStatus.id, currentIndex, queue.size) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.30f) {
                            if (currentIndex > 0) {
                                currentIndex -= 1
                            } else {
                                progress = 0f
                            }
                        } else {
                            if (currentIndex + 1 < queue.size) {
                                currentIndex += 1
                            } else {
                                onBack()
                            }
                        }
                    }
                )
            }
    ) {
        when {
            isLoadingMedia -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color.White)
                    Text(
                        text = "Loading status media…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
            mediaFile != null && isVideoFile -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    key(activeStatus.id, mediaFile.absolutePath) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    tag = mediaFile.absolutePath
                                    setVideoPath(mediaFile.absolutePath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        if (mp.duration > 0) {
                                            videoDurationMs = mp.duration.toLong()
                                        }
                                        if (!isPaused && !confirmDelete) {
                                            start()
                                        }
                                    }
                                    setOnCompletionListener {
                                        if (currentIndex + 1 < queue.size) {
                                            currentIndex += 1
                                        } else {
                                            onBack()
                                        }
                                    }
                                }
                            },
                            update = { vv ->
                                if (vv.tag != mediaFile.absolutePath) {
                                    vv.tag = mediaFile.absolutePath
                                    vv.stopPlayback()
                                    vv.setVideoPath(mediaFile.absolutePath)
                                }
                                if (isPaused || confirmDelete) {
                                    if (vv.isPlaying) vv.pause()
                                } else {
                                    if (!vv.isPlaying) runCatching { vv.start() }
                                }
                            },
                            onRelease = { vv ->
                                runCatching { vv.stopPlayback() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                val cleanVidCaption = activeStatus.previewText
                    .removePrefix("Video · ")
                    .trim()
                    .takeIf {
                        it.isNotBlank() &&
                            !it.equals("[Video]", ignoreCase = true) &&
                            !it.equals("Video status", ignoreCase = true)
                    }
                if (cleanVidCaption != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cleanVidCaption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            mediaFile != null -> {
                key(activeStatus.id, mediaFile.absolutePath) {
                    AsyncImage(
                        model = mediaFile,
                        contentDescription = "Status photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                val cleanCaption = activeStatus.previewText
                    .removePrefix("Photo · ")
                    .removePrefix("Video · ")
                    .trim()
                    .takeIf {
                        it.isNotBlank() &&
                            !it.equals("[Photo]", ignoreCase = true) &&
                            !it.equals("Photo status", ignoreCase = true)
                    }
                if (cleanCaption != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cleanCaption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = activeStatus.previewText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 40.dp)
                        )
                    }
                    if (onEnsureMedia != null) {
                        FilledTonalButton(
                            onClick = { retryTick++ },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry loading media")
                        }
                    }
                }
            }
        }

        // Top translucent header overlay
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    if (isImmersiveDark) {
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)
                        )
                    } else {
                        Brush.verticalGradient(colors = listOf(bgColor, bgColor))
                    }
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                queue.forEachIndexed { segIdx, _ ->
                    val segProgress = when {
                        segIdx < currentIndex -> 1f
                        segIdx == currentIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { segProgress },
                        color = if (isImmersiveDark) Color.White else MaterialTheme.colorScheme.primary,
                        trackColor = if (isImmersiveDark) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = fgColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeStatus.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatShortTimestamp(activeStatus.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = subFgColor
                    )
                }
                if (!activeStatus.isMine && onToggleMuteAuthor != null) {
                    IconButton(onClick = { onToggleMuteAuthor(!isAuthorMuted) }) {
                        Icon(
                            imageVector = if (isAuthorMuted) {
                                Icons.Outlined.NotificationsActive
                            } else {
                                Icons.Outlined.NotificationsOff
                            },
                            contentDescription = if (isAuthorMuted) "Unmute status updates" else "Mute status updates",
                            tint = fgColor
                        )
                    }
                }
                if (mediaFile != null && onSaveToGallery != null) {
                    IconButton(onClick = { onSaveToGallery(mediaFile.absolutePath) }) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save status media",
                            tint = fgColor
                        )
                    }
                }
                if (status.isMine && onDelete != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete status",
                            tint = if (isImmersiveDark) Color(0xFFFF8A80) else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (!activeStatus.isMine && onReplyStatus != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    color = if (isImmersiveDark) {
                        Color.Black.copy(alpha = 0.56f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isImmersiveDark) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (replyDraft.isEmpty()) {
                            Text(
                                text = "Reply to ${activeStatus.authorName}\u2026",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isImmersiveDark) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = replyDraft,
                            onValueChange = { replyDraft = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = fgColor),
                            cursorBrush = SolidColor(if (isImmersiveDark) Color.White else MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isReplyFocused = it.isFocused }
                        )
                    }
                }
                if (replyDraft.isNotBlank()) {
                    Surface(
                        onClick = {
                            val trimmed = replyDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onReplyStatus(activeStatus, trimmed)
                                replyDraft = ""
                                isReplyFocused = false
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send status reply",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete status update?") },
            text = { Text("This revokes your status update for everyone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(activeStatus.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun StatusComposerScreen(
    onPostTextStatus: (String) -> Unit,
    onPostImageStatus: (Uri, String) -> Unit,
    onPostVideoStatus: (Uri, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var selectedMediaUri by remember { mutableStateOf<Uri?>(null) }
    val isVideo = remember(selectedMediaUri) {
        selectedMediaUri?.let { uri ->
            context.contentResolver.getType(uri)?.startsWith("video/") == true
        } == true
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedMediaUri = uri
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FloatingPillHeader(
            title = "New Status",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surface
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedMediaUri != null) {
                if (isVideo) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Video attached",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ready to upload as a video status",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { selectedMediaUri = null }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove video")
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        AsyncImage(
                            model = selectedMediaUri,
                            contentDescription = "Selected status photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            onClick = { selectedMediaUri = null }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove media",
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (selectedMediaUri == null) "Attach photo or video" else "Change media")
            }

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = {
                    Text(if (selectedMediaUri == null) "Share a status update" else "Add a caption (optional)")
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            val canPost = selectedMediaUri != null || text.isNotBlank()
            Button(
                onClick = {
                    val media = selectedMediaUri
                    if (media != null) {
                        if (isVideo) {
                            onPostVideoStatus(media, text.trim())
                        } else {
                            onPostImageStatus(media, text.trim())
                        }
                    } else if (text.isNotBlank()) {
                        onPostTextStatus(text.trim())
                    }
                },
                enabled = canPost,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    when {
                        selectedMediaUri != null && isVideo -> "Post Video Status"
                        selectedMediaUri != null -> "Post Photo Status"
                        else -> "Post Text Status"
                    }
                )
            }
        }
    }
}

@Composable
fun ChannelDetailScreen(
    channel: ChannelInfo,
    messages: List<ChannelMessageInfo>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onUnfollow: () -> Unit,
    onReactPost: (Long, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmUnfollow by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showChannelInfo by remember { mutableStateOf(false) }
    var descriptionExpanded by remember { mutableStateOf(false) }

    val subtitle = remember(channel.subscriberCount, channel.muted) {
        val followers = channel.subscriberCount?.takeIf { it > 0L }?.let { "${formatCompactCount(it)} followers" }
        when {
            followers != null && channel.muted -> "$followers · Muted"
            followers != null -> followers
            channel.muted -> "Muted channel"
            else -> "Channel"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = channel.name,
            subtitle = subtitle,
            avatarKey = channel.jid,
            onTitleClick = { showChannelInfo = true },
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            trailingContent = {
                IconButton(onClick = { onToggleMute(!channel.muted) }) {
                    Icon(
                        imageVector = if (channel.muted) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = if (channel.muted) "Unmute channel" else "Mute channel",
                        tint = if (channel.muted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { showOverflow = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Channel options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Channel info") },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                showOverflow = false
                                showChannelInfo = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh posts") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                showOverflow = false
                                onRefresh()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Unfollow", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOverflow = false
                                confirmUnfollow = true
                            }
                        )
                    }
                }
            }
        )

        val chNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = chNavBottom + 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (channel.description.isNotBlank()) {
                item(key = "channel_desc_card") {
                    val isLong = channel.description.length > 110
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        onClick = { if (isLong) descriptionExpanded = !descriptionExpanded }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = channel.description.trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLong) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (descriptionExpanded) "Show less" else "Read more",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (isLoading && messages.isEmpty()) {
                item(key = "loading_channel") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (messages.isEmpty()) {
                item(key = "empty_channel_msgs") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Text(
                            text = "No recent posts available in this channel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(messages, key = { "cmsg_${it.serverId}" }, contentType = { "channel_post" }) { msg ->
                    val linkColor = MaterialTheme.colorScheme.primary
                    val formattedPost = remember(msg.text, linkColor) {
                        val normalized = msg.text.replace(ExcessiveBlankLinesRegex, "\n\n").trim()
                        buildWhatsAppFormattedText(normalized, linkColor)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = formattedPost,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            if (msg.reactions.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(msg.reactions) { rxn ->
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            onClick = { onReactPost(msg.serverId, rxn.emoji) }
                                        ) {
                                            Text(
                                                text = "${rxn.emoji} ${formatCompactCount(rxn.count)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("👍", "❤️", "😂", "😮", "🔥").forEach { emoji ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        onClick = { onReactPost(msg.serverId, emoji) }
                                    ) {
                                        Text(
                                            text = emoji,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatShortTimestamp(msg.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (msg.viewsCount > 0L) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Visibility,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = formatCompactCount(msg.viewsCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showChannelInfo) {
        AlertDialog(
            onDismissRequest = { showChannelInfo = false },
            title = { Text(channel.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    channel.subscriberCount?.takeIf { it > 0L }?.let {
                        Text(
                            text = "${formatCompactCount(it)} followers",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = channel.description.ifBlank { "No channel description." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showChannelInfo = false }) { Text("Close") }
            }
        )
    }

    if (confirmUnfollow) {
        AlertDialog(
            onDismissRequest = { confirmUnfollow = false },
            title = { Text("Unfollow ${channel.name}?") },
            text = { Text("You will stop receiving updates from this channel.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmUnfollow = false
                    onUnfollow()
                }) {
                    Text("Unfollow", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnfollow = false }) { Text("Cancel") }
            }
        )
    }
}

private val ExcessiveBlankLinesRegex = Regex("""\n{3,}""")

private fun formatCompactCount(n: Long): String = when {
    n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1_000L -> String.format(Locale.US, "%.1fK", n / 1_000.0)
    else -> n.toString()
}

private fun formatShortTimestamp(tsMs: Long): String =
    FastTimeFormatter.formatMonthDayTime24(tsMs)
