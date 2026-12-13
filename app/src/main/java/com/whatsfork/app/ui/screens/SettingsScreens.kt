package com.whatsfork.app.ui.screens
import com.whatsfork.app.util.FastTimeFormatter
import com.whatsfork.app.ui.components.stripWhatsAppMarkdown
import com.whatsfork.app.data.db.StatusEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.ChatEntity
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items

import androidx.compose.material3.IconButton

import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.navigationBars
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.data.preferences.LockScreenContentMode
import com.whatsfork.app.data.preferences.ThemeMode
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.service.WhatsForkForegroundService
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.bouncyPress
import com.whatsfork.app.ui.components.segmentedCardShape
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.util.ContactPhoneFormatter
import java.io.File
import kotlinx.coroutines.launch

enum class SettingsSubRoute(val title: String) {
    PROFILE("Profile"),
    CHATS("Chats & Lists"),
    LISTS("Lists"),
    APPEARANCE("Appearance"),
    NOTIFICATIONS("Notifications"),
    PRIVACY("Privacy & Security"),
    STORAGE("Storage & Device"),
    STARRED("Starred Messages"),
    STATUS_ARCHIVE("Status Archive"),
    ABOUT("About & Safety")
}

private data class SettingsHubEntry(
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoot(
    prefs: UserPreferences,
    avatarPath: String?,
    connectionState: ConnectionState,
    archivedCount: Int = 0,
    starredCount: Int = 0,
    archivedStatusCount: Int = 0,
    onRequestOwnAvatar: () -> Unit = {},
    onOpenSubRoute: (SettingsSubRoute) -> Unit,
    onOpenArchived: () -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    onSyncContacts: suspend () -> Int = { 0 },
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        onRequestOwnAvatar()
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val count = onSyncContacts()
                Toast.makeText(
                    context,
                    if (count > 0) "Synced contacts ($count chats updated)" else "Contacts synced",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            Toast.makeText(context, "Contacts permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    val triggerContactSync: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            scope.launch {
                val count = onSyncContacts()
                Toast.makeText(
                    context,
                    if (count > 0) "Synced contacts ($count chats updated)" else "Contacts already up to date",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    val connectionLabel = connectionState.name.lowercase().replaceFirstChar { it.uppercase() }
    val themeLabel = prefs.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
    var showMarkAllReadConfirm by remember { mutableStateOf(false) }

    val quickEntries = listOf(
        SettingsHubEntry(
            title = "Starred Messages",
            badge = starredCount.takeIf { it > 0 }?.toString(),
            icon = Icons.Outlined.StarOutline,
            onClick = { onOpenSubRoute(SettingsSubRoute.STARRED) }
        ),
        SettingsHubEntry(
            title = "Status Archive",
            subtitle = "Saved statuses older than 24h",
            badge = archivedStatusCount.takeIf { it > 0 }?.toString(),
            icon = Icons.Outlined.History,
            onClick = { onOpenSubRoute(SettingsSubRoute.STATUS_ARCHIVE) }
        ),
        SettingsHubEntry(
            title = "Archived",
            badge = archivedCount.takeIf { it > 0 }?.toString(),
            icon = Icons.Outlined.Archive,
            onClick = onOpenArchived
        ),
        SettingsHubEntry(
            title = "Mark all as read",
            icon = Icons.Outlined.MarkChatRead,
            onClick = { showMarkAllReadConfirm = true }
        ),
        SettingsHubEntry(
            title = "Sync device contacts",
            icon = Icons.Outlined.Sync,
            onClick = triggerContactSync
        )
    )

    val preferenceEntries = listOf(
        SettingsHubEntry(
            title = SettingsSubRoute.CHATS.title,
            subtitle = "Themes, wallpaper, font size & custom lists",
            icon = Icons.Outlined.ChatBubbleOutline,
            onClick = { onOpenSubRoute(SettingsSubRoute.CHATS) }
        ),
        SettingsHubEntry(
            title = SettingsSubRoute.APPEARANCE.title,
            subtitle = "$themeLabel theme & motion",
            icon = Icons.Outlined.Palette,
            onClick = { onOpenSubRoute(SettingsSubRoute.APPEARANCE) }
        ),
        SettingsHubEntry(
            title = SettingsSubRoute.NOTIFICATIONS.title,
            subtitle = "Tones, reactions, high priority & channels",
            icon = Icons.Outlined.Notifications,
            onClick = { onOpenSubRoute(SettingsSubRoute.NOTIFICATIONS) }
        ),
        SettingsHubEntry(
            title = SettingsSubRoute.PRIVACY.title,
            subtitle = "Receipts, presence, blocked contacts & app lock",
            icon = Icons.Outlined.Lock,
            onClick = { onOpenSubRoute(SettingsSubRoute.PRIVACY) }
        )
    )

    val deviceEntries = listOf(
        SettingsHubEntry(
            title = SettingsSubRoute.STORAGE.title,
            subtitle = "Connection: $connectionLabel · Cache & battery",
            icon = Icons.Outlined.Dns,
            onClick = { onOpenSubRoute(SettingsSubRoute.STORAGE) }
        ),
        SettingsHubEntry(
            title = SettingsSubRoute.ABOUT.title,
            subtitle = "On-device bridge, risks & scope",
            icon = Icons.Outlined.Info,
            onClick = { onOpenSubRoute(SettingsSubRoute.ABOUT) }
        )
    )

    val settingsCardBg = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = navBottom + 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Google Messages-style Profile row
            item(key = "hero_profile") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(0.98f),
                    shape = RoundedCornerShape(24.dp),
                    color = settingsCardBg,
                    onClick = { onOpenSubRoute(SettingsSubRoute.PROFILE) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(48.dp)) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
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
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 1.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit profile",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = prefs.profileName.ifBlank { "Set your name" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = prefs.profileAbout.ifBlank { "Hey there! I am using WhatsFork." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Compact on-device whatsapp-rust bridge status pill
            item(key = "hub_bridge_status") {
                val isOnline = connectionState == ConnectionState.CONNECTED
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(0.985f),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isOnline) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    onClick = { onOpenSubRoute(SettingsSubRoute.STORAGE) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isOnline) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                        Text(
                            text = "$connectionLabel · whatsapp-rust bridge",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isOnline) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open bridge diagnostics",
                            tint = if (isOnline) {
                                MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Segmented Stack 1: Quick Hub Actions (Archived + Mark all as read)
            item(key = "hub_quick_stack") {
                SettingsSegmentedStack(entries = quickEntries)
            }

            // Segmented Stack 2: Preferences & Privacy
            item(key = "hub_prefs_stack") {
                SettingsSegmentedStack(entries = preferenceEntries)
            }

            // Segmented Stack 3: Device & About
            item(key = "hub_device_stack") {
                SettingsSegmentedStack(entries = deviceEntries)
            }
        }
    }

    if (showMarkAllReadConfirm) {
        AlertDialog(
            onDismissRequest = { showMarkAllReadConfirm = false },
            title = { Text("Mark all chats as read?") },
            text = { Text("Unread badges across all conversations will be cleared.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMarkAllReadConfirm = false
                        onMarkAllRead()
                        Toast.makeText(context, "All chats marked as read", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Mark all read")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMarkAllReadConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSegmentedStack(entries: List<SettingsHubEntry>) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        entries.forEachIndexed { index, entry ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyPress(0.985f),
                shape = segmentedCardShape(index, entries.size),
                color = cardBg,
                onClick = entry.onClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (entry.subtitle != null) 64.dp else 56.dp)
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!entry.subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(1.dp))
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!entry.badge.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = entry.badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer)
    )
}

@Composable
private fun SettingsListRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .bouncyPress(0.98f)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun StorageAndDeviceSettingsScreen(
    connectionState: ConnectionState,
    aarVersion: String,
    cacheBytes: Long,
    onReconnect: () -> Unit,
    onClearCache: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mb = String.format(java.util.Locale.US, "%.2f MB", cacheBytes / (1024f * 1024f))
    var showDiagnostics by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Storage & Device",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            item(key = "connection_section") {
                SettingsSectionHeader("Connection and bridge")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (connectionState == ConnectionState.CONNECTED) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.tertiary
                                        }
                                    )
                            )
                            Text(
                                text = connectionState.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Bridge: $aarVersion",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDiagnostics = !showDiagnostics }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Connection diagnostics",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(visible = showDiagnostics) {
                            Text(
                                text = "Soak targets: <=5s active latency · <=15s network-switch reconnect · 0% missed messages over 24h.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onReconnect,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Reconnect now")
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Battery optimization settings")
                        }
                    }
                }
            }

            item(key = "storage_section") {
                SettingsSectionHeader("Decrypted media and avatar cache")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = mb,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Clearing cache frees local storage without deleting your chat history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onClearCache,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Clear media & avatar cache")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    prefs: UserPreferences,
    onToggleConversationTones: (Boolean) -> Unit,
    onToggleHighPriority: (Boolean) -> Unit,
    onToggleReactionNotifications: (Boolean) -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWarning by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Notifications",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            item(key = "in_app_toggles") {
                SettingsSectionHeader("In-app alerts")
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        SettingsSwitchRow(
                            title = "Conversation tones",
                            subtitle = "Play sounds for incoming and outgoing messages",
                            checked = prefs.conversationTones,
                            onCheckedChange = onToggleConversationTones
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "High priority notifications",
                            subtitle = "Show previews of notifications at the top of the screen",
                            checked = prefs.highPriorityNotifications,
                            onCheckedChange = onToggleHighPriority
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Reaction notifications",
                            subtitle = "Show notifications for emoji reactions to messages you send",
                            checked = prefs.reactionNotifications,
                            onCheckedChange = onToggleReactionNotifications
                        )
                    }
                }
            }

            item(key = "system_channels") {
                SettingsSectionHeader("Android notification channels")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        SettingsListRow(
                            title = "Messages channel",
                            subtitle = "Customize sound, vibration, and heads-up alerts for chats",
                            onClick = {
                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    putExtra(Settings.EXTRA_CHANNEL_ID, WhatsForkForegroundService.CHANNEL_MESSAGES)
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        )
                        SettingsDivider()
                        SettingsListRow(
                            title = "Background connection channel",
                            subtitle = "Keeps WhatsFork connected in the background for live delivery",
                            onClick = { showWarning = true }
                        )
                    }
                }
            }
        }
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            title = { Text("Keep Background Connection Active") },
            text = { Text("Disabling the Background Connection channel can cause OEM battery killers to stop incoming message delivery.") },
            confirmButton = {
                TextButton(onClick = {
                    showWarning = false
                    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        putExtra(Settings.EXTRA_CHANNEL_ID, WhatsForkForegroundService.CHANNEL_CONNECTION)
                    }
                    runCatching { context.startActivity(intent) }
                }) { Text("Open Channel Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PrivacySettingsScreen(
    prefs: UserPreferences,
    blockedJids: Set<String> = emptySet(),
    onToggleReadReceipts: (Boolean) -> Unit = {},
    onToggleTypingIndicator: (Boolean) -> Unit = {},
    onToggleOnlinePresence: (Boolean) -> Unit = {},
    onToggleDisableLinkPreviews: (Boolean) -> Unit = {},
    onUnblockContact: (String) -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit,
    onSelectLockScreenMode: (LockScreenContentMode) -> Unit,
    onUnlinkDevice: () -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Privacy & Security",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            item(key = "receipts_presence_group") {
                SettingsSectionHeader("Messaging privacy")
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        SettingsSwitchRow(
                            title = "Read receipts",
                            subtitle = "If turned off, you won't send blue-tick read receipts when opening chats",
                            checked = prefs.sendReadReceipts,
                            onCheckedChange = onToggleReadReceipts
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Typing indicator",
                            subtitle = "Show 'typing…' to contacts while composing messages",
                            checked = prefs.sendTypingIndicator,
                            onCheckedChange = onToggleTypingIndicator
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Show online status",
                            subtitle = "Turn off for ghost mode (stay unavailable)",
                            checked = prefs.showOnlinePresence,
                            onCheckedChange = onToggleOnlinePresence
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Disable link previews",
                            subtitle = "Synced with WhatsApp to help protect your IP address",
                            checked = prefs.disableLinkPreviews,
                            onCheckedChange = onToggleDisableLinkPreviews
                        )
                    }
                }
            }

            item(key = "app_lock_group") {
                SettingsSectionHeader("Security")
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    SettingsSwitchRow(
                        title = "Biometric / PIN App Lock",
                        subtitle = "Require device authentication for WhatsFork and locked chats",
                        checked = prefs.appLockEnabled,
                        onCheckedChange = onToggleAppLock
                    )
                }
            }

            item(key = "blocked_contacts_card") {
                SettingsSectionHeader("Blocked contacts (${blockedJids.size})")
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        if (blockedJids.isEmpty()) {
                            Text(
                                text = "No blocked contacts",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            blockedJids.sorted().forEachIndexed { idx, bJid ->
                                if (idx > 0) SettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ContactPhoneFormatter.formatPhoneNumber(bJid),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onUnblockContact(bJid) }) {
                                        Text("Unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "lock_screen_content") {
                SettingsSectionHeader("Lock-screen notifications")
                Surface(
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        LockScreenContentMode.entries.forEach { mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectLockScreenMode(mode) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = prefs.lockScreenContentMode == mode,
                                    onClick = { onSelectLockScreenMode(mode) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    mode.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }

            item(key = "danger_actions") {
                SettingsSectionHeader("Device management")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onUnlinkDevice,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Unlink Device (Preserve Archive)")
                    }
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Delete Local Data", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all local data?") },
            text = { Text("Removes all preserved Room chats and messages from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearHistory()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AppearanceSettingsScreen(
    prefs: UserPreferences,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onToggleAmoledBlack: (Boolean) -> Unit = {},
    onToggleExpressiveGradients: (Boolean) -> Unit = {},
    onToggleUseSystemFont: (Boolean) -> Unit = {},
    onToggleReducedMotion: (Boolean) -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val themeModes = ThemeMode.entries

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Appearance",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            item(key = "theme_segmented") {
                SettingsSectionHeader("Theme")
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    themeModes.forEachIndexed { index, mode ->
                        val label = when (mode) {
                            ThemeMode.DYNAMIC -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                        SegmentedButton(
                            selected = prefs.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = themeModes.size)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
            item(key = "dynamic_color_card") {
                SettingsSectionHeader("Color")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column {
                        SettingsSwitchRow(
                            title = "Dynamic Color",
                            subtitle = "Adapt palette to your wallpaper (Material You)",
                            checked = prefs.dynamicColor,
                            onCheckedChange = onToggleDynamicColor
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "AMOLED Pure Black",
                            subtitle = "True #000000 dark canvas for OLED displays",
                            checked = prefs.amoledBlack,
                            onCheckedChange = onToggleAmoledBlack
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = "Expressive Gradients",
                            subtitle = "Tonal gradients on bubbles, status rings, dock & header",
                            checked = prefs.expressiveGradients,
                            onCheckedChange = onToggleExpressiveGradients
                        )
                    }
                }
            }
            item(key = "typography_card") {
                SettingsSectionHeader("Typography")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    SettingsSwitchRow(
                        title = "System Font",
                        subtitle = "Use your device's default typeface instead of Plus Jakarta Sans",
                        checked = prefs.useSystemFont,
                        onCheckedChange = onToggleUseSystemFont
                    )
                }
            }
            item(key = "motion_card") {
                SettingsSectionHeader("Motion")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    SettingsSwitchRow(
                        title = "Reduced Motion",
                        subtitle = "Minimize spatial animations and shape transitions",
                        checked = prefs.reducedMotion,
                        onCheckedChange = onToggleReducedMotion
                    )
                }
            }
        }
    }
}

@Composable
fun AboutRisksScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "About & Safety",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            item(key = "about_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Risks & How WhatsFork Connects",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "WhatsFork runs whatsapp-rust directly on your device without a relay server. Your keys, sessions, and local Room archive stay exclusively on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Because WhatsFork is an unofficial third-party client, Meta may restrict or ban accounts at any time. Voice and video calls are not supported.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StarredMessagesScreen(
    starredMessages: List<MessageEntity>,
    chats: List<ChatEntity>,
    onOpenChat: (String) -> Unit,
    onUnstar: (MessageEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chatNameByJid = remember(chats) {
        chats.associate { it.jid to it.displayName }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Starred Messages",
            subtitle = if (starredMessages.isEmpty()) null else "${starredMessages.size} saved",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
        if (starredMessages.isEmpty()) {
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
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No starred messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Long-press any message in a chat and tap Star to keep it here for quick access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(starredMessages, key = { _, m -> m.clientMsgId }) { index, msg ->
                    val chatTitle = chatNameByJid[msg.chatJid]
                        ?: ContactPhoneFormatter.formatChatTitle("", msg.chatJid)
                    val senderLabel = if (msg.fromMe) "You" else msg.senderName.ifBlank { chatTitle }
                    val previewText = when {
                        msg.body.isNotBlank() -> stripWhatsAppMarkdown(msg.body)
                        !msg.mediaLabel.isNullOrBlank() -> msg.mediaLabel
                        !msg.mediaType.isNullOrBlank() -> msg.mediaType.replaceFirstChar { it.uppercase() }
                        else -> "Message"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(segmentedCardShape(index, starredMessages.size))
                            .clickable { onOpenChat(msg.chatJid) },
                        shape = segmentedCardShape(index, starredMessages.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (senderLabel == chatTitle) chatTitle else "$senderLabel · $chatTitle",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = FastTimeFormatter.formatRelativeChatListTime(msg.timestampMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onUnstar(msg) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Unstar message",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusArchiveScreen(
    archivedStatuses: List<StatusEntity>,
    resolveLocalPath: (String) -> String?,
    onOpenStatus: (StatusEntity) -> Unit,
    onSaveToGallery: (String) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClearAll by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Status Archive",
            subtitle = if (archivedStatuses.isEmpty()) "Older than 24h" else "${archivedStatuses.size} saved",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            trailingContent = {
                if (archivedStatuses.isNotEmpty()) {
                    TextButton(onClick = { confirmClearAll = true }) {
                        Text("Clear all", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
        if (archivedStatuses.isEmpty()) {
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
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No archived statuses yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Statuses automatically expire from Updates after 24 hours and are saved here locally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(archivedStatuses, key = { _, st -> st.id }) { index, st ->
                    val localPath = remember(st.id) { resolveLocalPath(st.id) }
                    val localFile = remember(localPath) {
                        localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(segmentedCardShape(index, archivedStatuses.size))
                            .clickable { onOpenStatus(st) },
                        shape = segmentedCardShape(index, archivedStatuses.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (localFile != null) {
                                AsyncImage(
                                    model = localFile,
                                    contentDescription = st.authorName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (st.isMine) "My status" else st.authorName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (st.previewText.isNotBlank()) {
                                    Text(
                                        text = stripWhatsAppMarkdown(st.previewText),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = FastTimeFormatter.formatMonthDayTime24(st.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (localFile != null) {
                                IconButton(
                                    onClick = { onSaveToGallery(localFile.absolutePath) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Save to gallery",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteStatus(st.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove archived status",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear archived statuses?") },
            text = { Text("This removes all saved expired statuses and their cached media from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    onClearAll()
                }) {
                    Text("Clear all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") }
            }
        )
    }
}
