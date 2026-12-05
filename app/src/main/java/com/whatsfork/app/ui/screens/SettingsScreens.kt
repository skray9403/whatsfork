package com.whatsfork.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
    ABOUT("About & Safety")
}

@Composable
fun SettingsRoot(
    prefs: UserPreferences,
    avatarPath: String?,
    connectionState: ConnectionState,
    onRequestOwnAvatar: () -> Unit = {},
    onOpenSubRoute: (SettingsSubRoute) -> Unit,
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

    val preferencesRows = listOf(
        Triple(SettingsSubRoute.CHATS, Icons.Rounded.ChatBubbleOutline, "Themes, wallpaper, font size & custom lists"),
        Triple(
            SettingsSubRoute.APPEARANCE,
            Icons.Rounded.Palette,
            "${prefs.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} theme & motion"
        ),
        Triple(SettingsSubRoute.NOTIFICATIONS, Icons.Rounded.Notifications, "Tones, reactions, high priority & channels")
    )

    val connectionLabel = connectionState.name.lowercase().replaceFirstChar { it.uppercase() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Settings",
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            onLeadingClick = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Hero Profile Card
            item(key = "hero_profile") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSubRoute(SettingsSubRoute.PROFILE) },
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(64.dp),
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
                                        modifier = Modifier.size(32.dp)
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
                                text = "Your Profile",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = prefs.profileName.ifBlank { "Set your name" },
                                style = MaterialTheme.typography.titleLarge,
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
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Edit profile",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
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

            // Standalone Sync Device Contacts tonal pill
            item(key = "sync_contacts_pill") {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(CircleShape)
                        .clickable {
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
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Sync device contacts",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // PREFERENCES
            item(key = "section_preferences") {
                SettingsSectionHeader("PREFERENCES")
            }
            items(preferencesRows.size, key = { "pref_$it" }) { index ->
                val (route, icon, subtitle) = preferencesRows[index]
                SettingsGroupRow(
                    title = route.title,
                    subtitle = subtitle,
                    icon = icon,
                    shape = WhatsForkRadii.groupedRowShape(index, preferencesRows.size),
                    onClick = { onOpenSubRoute(route) }
                )
            }

            // SECURITY
            item(key = "section_security") {
                SettingsSectionHeader("SECURITY")
            }
            item(key = "row_privacy") {
                SettingsGroupRow(
                    title = SettingsSubRoute.PRIVACY.title,
                    subtitle = "Receipts, presence, blocked contacts & app lock",
                    icon = Icons.Rounded.Lock,
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    onClick = { onOpenSubRoute(SettingsSubRoute.PRIVACY) }
                )
            }

            // DEVICE
            item(key = "section_device") {
                SettingsSectionHeader("DEVICE")
            }
            item(key = "row_storage_device") {
                SettingsGroupRow(
                    title = SettingsSubRoute.STORAGE.title,
                    subtitle = "Connection: $connectionLabel · Cache & battery",
                    icon = Icons.Rounded.Storage,
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    onClick = { onOpenSubRoute(SettingsSubRoute.STORAGE) }
                )
            }

            // INFORMATION
            item(key = "section_information") {
                SettingsSectionHeader("INFORMATION")
            }
            item(key = "row_about") {
                SettingsGroupRow(
                    title = SettingsSubRoute.ABOUT.title,
                    subtitle = "On-device bridge, risks & scope",
                    icon = Icons.Rounded.Info,
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    onClick = { onOpenSubRoute(SettingsSubRoute.ABOUT) }
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsGroupRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(14.dp))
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Storage & Device",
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "connection_card") {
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
                                text = "Connection & Bridge",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Live State: ${connectionState.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Bridge: $aarVersion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Soak Targets: <=5s active latency · <=15s network-switch reconnect · 0% missed messages (24h)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onReconnect,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Reconnect Now")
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
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Exempt from Battery Optimization")
                            }
                        }
                    }
                }

                item(key = "storage_card") {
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
                                text = "Decrypted Media & Avatar Cache",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
                                Text("Clear Media & Avatar Cache")
                            }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "in_app_toggles") {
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
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            SettingsSwitchRow(
                                title = "High priority notifications",
                                subtitle = "Show previews of notifications at the top of the screen",
                                checked = prefs.highPriorityNotifications,
                                onCheckedChange = onToggleHighPriority
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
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
                                text = "Android Notification Channels",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "WhatsFork splits high-importance Messages from the silent Background Connection notification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        putExtra(Settings.EXTRA_CHANNEL_ID, WhatsForkForegroundService.CHANNEL_MESSAGES)
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Messages Channel Settings")
                            }
                            OutlinedButton(
                                onClick = { showWarning = true },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Background Connection Channel")
                            }
                        }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "receipts_presence_group") {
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
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            SettingsSwitchRow(
                                title = "Typing indicator",
                                subtitle = "Show 'typing…' to contacts while composing messages",
                                checked = prefs.sendTypingIndicator,
                                onCheckedChange = onToggleTypingIndicator
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            SettingsSwitchRow(
                                title = "Show online status",
                                subtitle = "Turn off for ghost mode (stay unavailable)",
                                checked = prefs.showOnlinePresence,
                                onCheckedChange = onToggleOnlinePresence
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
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
                    Surface(
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(
                                text = "Blocked contacts (${blockedJids.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (blockedJids.isEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "No blocked contacts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Spacer(Modifier.height(8.dp))
                                blockedJids.sorted().forEach { bJid ->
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
                    Surface(
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Lock-Screen Notification Content", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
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
                                    Text(mode.name.replace('_', ' '), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }

                item(key = "danger_actions") {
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
    onToggleReducedMotion: (Boolean) -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Appearance",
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "theme_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Theme", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            ThemeMode.entries.forEach { mode ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { onSelectTheme(mode) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = prefs.themeMode == mode,
                                        onClick = { onSelectTheme(mode) }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "motion_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        SettingsSwitchRow(
                            title = "Reduced Motion",
                            subtitle = "Minimize spring animations and transitions",
                            checked = prefs.reducedMotion,
                            onCheckedChange = onToggleReducedMotion
                        )
                    }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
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
}
