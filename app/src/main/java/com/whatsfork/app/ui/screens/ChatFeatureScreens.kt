package com.whatsfork.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.LaunchedEffect
import coil3.compose.AsyncImage
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.preferences.ChatFontSize
import com.whatsfork.app.data.preferences.ChatThemePreset
import com.whatsfork.app.data.preferences.DisappearingTimer
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.util.ContactPhoneFormatter
import java.io.File

private val URL_REGEX = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+", RegexOption.IGNORE_CASE)

/**
 * Bifurcated in-chat search & attachments screen:
 * Tabs for Media (photos/videos), Docs (PDFs/files), Links (extracted URLs), plus keyword search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMediaDocsLinksScreen(
    chatTitle: String,
    messages: List<MessageEntity>,
    onOpenMedia: (MessageEntity) -> Unit,
    onBack: () -> Unit,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) messages else messages.filter {
            it.body.lowercase().contains(q) ||
                (it.fileName?.lowercase()?.contains(q) == true) ||
                (it.mediaLabel?.lowercase()?.contains(q) == true)
        }
    }

    val mediaItems = remember(filtered) {
        filtered.filter { it.mediaType == "image" || it.mediaType == "video" || it.mediaType == "sticker" }
    }
    val docItems = remember(filtered) {
        filtered.filter { it.mediaType == "document" }
    }
    val linkItems = remember(filtered) {
        filtered.flatMap { msg ->
            URL_REGEX.findAll(msg.body).map { match -> match.value to msg }.toList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = chatTitle,
            subtitle = "Media, docs & links",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search in chat…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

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
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Media (${mediaItems.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Docs (${docItems.size})") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Links (${linkItems.size})") }
                    )
                }

                when (selectedTab) {
                    0 -> {
                        if (mediaItems.isEmpty()) {
                            EmptyAttachmentState(
                                icon = Icons.Rounded.Image,
                                text = "No photos or videos in this chat"
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(mediaItems, key = { it.clientMsgId }) { msg ->
                                    val localFile = msg.mediaPath?.let { File(it) }?.takeIf { it.exists() }
                                    Surface(
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onOpenMedia(msg) },
                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (localFile != null && msg.mediaType != "video") {
                                                AsyncImage(
                                                    model = localFile,
                                                    contentDescription = msg.mediaLabel,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (msg.mediaDecryptProgress != null) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(22.dp),
                                                            strokeWidth = 2.dp,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = "Loading…",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (msg.mediaType == "video") {
                                                                Icons.Rounded.Videocam
                                                            } else {
                                                                Icons.Rounded.Download
                                                            },
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = if (localFile != null) "Video" else "Tap to load",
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

                    1 -> {
                        if (docItems.isEmpty()) {
                            EmptyAttachmentState(
                                icon = Icons.Rounded.Description,
                                text = "No documents in this chat"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(docItems, key = { it.clientMsgId }) { msg ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenMedia(msg) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(42.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Description,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = msg.fileName ?: msg.body.ifBlank { "Document" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val sizeLabel = msg.fileLength?.let { bytes ->
                                                    if (bytes >= 1_048_576) String.format("%.1f MB", bytes / 1_048_576.0)
                                                    else "${(bytes / 1024).coerceAtLeast(1)} KB"
                                                } ?: ""
                                                Text(
                                                    text = listOfNotNull(
                                                        sizeLabel.takeIf { it.isNotEmpty() },
                                                        if (msg.mediaPath != null) "Downloaded" else "Tap to download"
                                                    ).joinToString(" • "),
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

                    2 -> {
                        if (linkItems.isEmpty()) {
                            EmptyAttachmentState(
                                icon = Icons.Rounded.Link,
                                text = "No links shared in this chat"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(linkItems, key = { (url, msg) -> "${msg.clientMsgId}_$url" }) { (url, msg) ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                }.onFailure {
                                                    Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(42.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Link,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = url,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (msg.body.trim() != url.trim()) {
                                                    Text(
                                                        text = msg.body,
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
            }
        }
    }
}

@Composable
private fun EmptyAttachmentState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Google Messages-style Chat Theme & Wallpaper picker (`1000126830.png`).
 */
@Composable
fun ChatThemeScreen(
    title: String = "Chat theme",
    initialTheme: ChatThemePreset,
    initialWallpaperUri: String?,
    onApply: (ChatThemePreset, String?) -> Unit,
    onResetToDefault: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var selectedTheme by remember(initialTheme) { mutableStateOf(initialTheme) }
    var selectedWallpaper by remember(initialWallpaperUri) { mutableStateOf(initialWallpaperUri) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedWallpaper = uri.toString()
        }
    }

    val outBubbleColor = Color(if (isDark) selectedTheme.outBubbleDark else selectedTheme.outBubbleLight)
    val inBubbleColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Only you will see these changes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    onApply(selectedTheme, selectedWallpaper)
                    onBack()
                },
                shape = CircleShape
            ) {
                Text("Apply")
            }
        }

        // Live preview card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!selectedWallpaper.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(selectedWallpaper),
                        contentDescription = "Wallpaper preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (isDark) 0.38f else 0.14f))
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    Surface(
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(20.dp),
                        color = outBubbleColor
                    ) {
                        Text(
                            text = "I will call you tonight",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Surface(
                        modifier = Modifier.align(Alignment.Start),
                        shape = RoundedCornerShape(20.dp),
                        color = inBubbleColor
                    ) {
                        Text(
                            text = "Sounds good. Talk to you soon",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Surface(
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(20.dp),
                        color = outBubbleColor
                    ) {
                        Text(
                            text = "Yes, that sounds great!",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = {
                selectedTheme = ChatThemePreset.DEFAULT
                selectedWallpaper = null
                onResetToDefault()
            },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reset to default")
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Colours", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ChatThemePreset.entries) { preset ->
                        val isSelected = preset == selectedTheme
                        Surface(
                            modifier = Modifier
                                .size(50.dp)
                                .clickable { selectedTheme = preset },
                            shape = if (isSelected) RoundedCornerShape(16.dp) else CircleShape,
                            color = Color(if (isDark) preset.outBubbleDark else preset.outBubbleLight),
                            border = if (isSelected) {
                                BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = preset.label,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text("Wallpaper", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = {
                        wallpaperPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedWallpaper != null) "Change photo" else "Choose a photo")
                }
            }
        }
    }
}

/**
 * Disappearing messages timer screen (`1000126821.png`).
 */
@Composable
fun DisappearingMessagesScreen(
    chatTitle: String,
    currentTimer: DisappearingTimer,
    onSelectTimer: (DisappearingTimer) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Disappearing messages",
            subtitle = "You, $chatTitle",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.CenterHorizontally),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Text(
                    text = "Make messages in this chat disappear",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "New messages in this chat will be marked with the selected retention timer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Message timer",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                DisappearingTimer.entries.forEach { timer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTimer(timer) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentTimer == timer,
                            onClick = { onSelectTimer(timer) }
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = timer.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

/**
 * Custom Lists & Filter Presets screen (`1000126825.png`).
 */
@Composable
fun ListsSettingsScreen(
    prefs: UserPreferences,
    chats: List<ChatEntity>,
    onSaveCustomList: (String, Set<String>) -> Unit,
    onDeleteCustomList: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Lists",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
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
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "intro") {
                    Text(
                        text = "Any list you create becomes a filter pill at the top of your Chats tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create a custom list")
                    }
                }

                item(key = "presets_header") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Your lists",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val presets = listOf(
                    "Unread" to "Preset",
                    "Favourites" to "${prefs.favouriteChatJids.size} chats",
                    "Groups" to "Preset",
                    "People" to "Preset"
                )
                items(presets) { (name, sub) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                items(prefs.customLists.entries.toList(), key = { it.key }) { (name, jids) ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${jids.size} chats",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteCustomList(name) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete list",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var listName by remember { mutableStateOf("") }
        var pickedJids by remember { mutableStateOf<Set<String>>(emptySet()) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create custom list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = listName,
                        onValueChange = { listName = it },
                        label = { Text("List name (e.g. Work, Family)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(chats.take(40), key = { it.jid }) { chat ->
                            val checked = chat.jid in pickedJids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pickedJids = if (checked) pickedJids - chat.jid else pickedJids + chat.jid
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        pickedJids = if (it) pickedJids + chat.jid else pickedJids - chat.jid
                                    }
                                )
                                Text(
                                    text = ContactPhoneFormatter.formatChatTitle(chat.displayName, chat.jid, chat.phoneNumber),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomList(listName, pickedJids)
                        showCreateDialog = false
                    },
                    enabled = listName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Profile settings screen (`1000126829.png`).
 */
@Composable
fun ProfileSettingsScreen(
    prefs: UserPreferences,
    avatarPath: String? = null,
    onRequestOwnAvatar: () -> Unit = {},
    onChangePhoto: (Uri) -> Unit = {},
    onRemovePhoto: () -> Unit = {},
    onSaveProfile: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var name by remember(prefs.profileName) { mutableStateOf(prefs.profileName) }
    var about by remember(prefs.profileAbout) { mutableStateOf(prefs.profileAbout) }
    LaunchedEffect(Unit) { onRequestOwnAvatar() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onChangePhoto(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Profile",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(96.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!avatarPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(avatarPath),
                                    contentDescription = "Your profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = "Change profile photo",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = CircleShape
                    ) {
                        Text(if (avatarPath.isNullOrBlank()) "Set photo" else "Change photo")
                    }
                    if (!avatarPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onRemovePhoto,
                            shape = CircleShape
                        ) {
                            Text("Remove")
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = about,
                    onValueChange = { about = it },
                    label = { Text("About") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveProfile(name, about)
                        Toast.makeText(context, "Profile saved", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Save profile")
                }
            }
        }
    }
}

/**
 * Chats settings screen (`1000126826.png`).
 */
@Composable
fun ChatsSettingsScreen(
    prefs: UserPreferences,
    onToggleEnterIsSend: (Boolean) -> Unit,
    onToggleMediaVisibility: (Boolean) -> Unit,
    onSelectFontSize: (ChatFontSize) -> Unit,
    onToggleKeepArchived: (Boolean) -> Unit,
    onOpenDefaultChatTheme: () -> Unit,
    onOpenLists: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontSizes = ChatFontSize.entries

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FloatingPillHeader(
            title = "Chats & Lists",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surface
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "display_group") {
                Text(
                    text = "DISPLAY & FILTERS",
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clickable(onClick = onOpenLists)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lists & Filter Pills", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (prefs.customLists.isEmpty()) {
                                        "Manage favourites & custom chat filters"
                                    } else {
                                        val n = prefs.customLists.size; if (n == 1) "1 custom list · Filter pills & favourites" else "$n custom lists · Filter pills & favourites"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .clickable(onClick = onOpenDefaultChatTheme)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Default chat theme", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = ChatThemePreset.fromId(prefs.defaultChatThemeId).label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "chat_toggles_group") {
                Text(
                    text = "CHAT BEHAVIOUR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 6.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        ToggleSettingRow(
                            title = "Enter is send",
                            subtitle = "Enter key will send your message",
                            checked = prefs.enterIsSend,
                            onCheckedChange = onToggleEnterIsSend
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ToggleSettingRow(
                            title = "Media visibility",
                            subtitle = "Show newly downloaded media in your device's gallery",
                            checked = prefs.mediaVisibilityDefault,
                            onCheckedChange = onToggleMediaVisibility
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                        ToggleSettingRow(
                            title = "Keep chats archived",
                            subtitle = "Archived chats stay archived when you receive a new message",
                            checked = prefs.keepChatsArchived,
                            onCheckedChange = onToggleKeepArchived
                        )
                    }
                }
            }

            item(key = "font_size_segmented") {
                Text(
                    text = "FONT SIZE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 6.dp)
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    fontSizes.forEachIndexed { index, size ->
                        SegmentedButton(
                            selected = prefs.chatFontSize == size,
                            onClick = { onSelectFontSize(size) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = fontSizes.size)
                        ) {
                            Text(size.label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
