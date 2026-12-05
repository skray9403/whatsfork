package com.whatsfork.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.data.preferences.LockScreenContentMode
import com.whatsfork.app.data.preferences.ThemeMode
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.service.WhatsForkForegroundService
import com.whatsfork.app.util.ContactPhoneFormatter
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.theme.WhatsForkRadii

enum class SettingsSubRoute(val title: String) {
    PROFILE("Profile"),
    CHATS("Chats"),
    LISTS("Lists"),
    CONNECTION("Connection & OEM"),
    NOTIFICATIONS("Notifications"),
    PRIVACY("Privacy & Security"),
    STORAGE("Storage & Cache"),
    APPEARANCE("Appearance"),
    ABOUT("Risks & About")
}

@Composable
fun SettingsRoot(
    connectionState: ConnectionState,
    onOpenSubRoute: (SettingsSubRoute) -> Unit,
    onSyncContacts: suspend () -> Int = { 0 },
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    val rows = listOf(
        Triple(SettingsSubRoute.PROFILE, Icons.Rounded.Person, "Name, about & profile info"),
        Triple(SettingsSubRoute.CHATS, Icons.Rounded.ChatBubbleOutline, "Theme, font size, enter is send, media visibility"),
        Triple(SettingsSubRoute.LISTS, Icons.Rounded.FilterList, "Filter presets & custom chat lists"),
        Triple(SettingsSubRoute.APPEARANCE, Icons.Rounded.Palette, "App theme, default chat theme & motion"),
        Triple(SettingsSubRoute.NOTIFICATIONS, Icons.Rounded.Notifications, "Tones, reactions, high priority & channels"),
        Triple(SettingsSubRoute.PRIVACY, Icons.Rounded.Lock, "App lock, lock screen, unlink"),
        Triple(SettingsSubRoute.STORAGE, Icons.Rounded.Storage, "Decrypted media cache"),
        Triple(SettingsSubRoute.CONNECTION, Icons.Rounded.Wifi, "Status: ${connectionState.name}"),
        Triple(SettingsSubRoute.ABOUT, Icons.Rounded.Info, "Ban/ToS disclosure & scope")
    )

    Column(modifier = modifier.fillMaxSize()) {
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
            item(key = "sync_contacts_row") {
                SettingsGroupRow(
                    title = "Sync Device Contacts",
                    subtitle = "Match phone numbers with your Android address book",
                    icon = Icons.Rounded.Contacts,
                    shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                    onClick = {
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
                )
                Spacer(Modifier.heightIn(min = 10.dp))
            }
            items(rows.size) { index ->
                val (route, icon, subtitle) = rows[index]
                SettingsGroupRow(
                    title = route.title,
                    subtitle = subtitle,
                    icon = icon,
                    shape = WhatsForkRadii.groupedRowShape(index, rows.size),
                    onClick = { onOpenSubRoute(route) }
                )
            }
        }
    }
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
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
    }
}

@Composable
fun ConnectionDiagnosticsScreen(
    connectionState: ConnectionState,
    aarVersion: String,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Live State: ${connectionState.name}", style = MaterialTheme.typography.titleMedium)
                Text("Bridge: $aarVersion", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Soak Targets: <=5s active latency · <=15s network-switch reconnect · 0% missed messages (24h)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = onReconnect,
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

@Composable
fun NotificationSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showWarning by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "WhatsFork splits high-importance Messages from the silent Background Connection notification.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = {
                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, WhatsForkForegroundService.CHANNEL_MESSAGES)
                }
                runCatching { context.startActivity(intent) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Messages Channel Settings")
        }
        OutlinedButton(
            onClick = { showWarning = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Background Connection Channel")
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
private fun PrivacySwitchRow(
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
            title = "Privacy",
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "receipts_presence_group") {
                    Surface(
                        shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column {
                            PrivacySwitchRow(
                                title = "Read receipts",
                                subtitle = "If turned off, you won't send blue-tick read receipts when opening chats",
                                checked = prefs.sendReadReceipts,
                                onCheckedChange = onToggleReadReceipts
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            PrivacySwitchRow(
                                title = "Typing indicator",
                                subtitle = "Show 'typing…' to contacts while composing messages",
                                checked = prefs.sendTypingIndicator,
                                onCheckedChange = onToggleTypingIndicator
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            PrivacySwitchRow(
                                title = "Show online status",
                                subtitle = "Turn off for ghost mode (stay unavailable)",
                                checked = prefs.showOnlinePresence,
                                onCheckedChange = onToggleOnlinePresence
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            PrivacySwitchRow(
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
                        PrivacySwitchRow(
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
                    Column {
                        Text("Lock-Screen Notification Content", style = MaterialTheme.typography.titleMedium)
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

                item(key = "danger_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onUnlinkDevice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Unlink Device (Preserve Archive)")
                        }
                        OutlinedButton(
                            onClick = { confirmClear = true },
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
fun StorageSettingsScreen(
    cacheBytes: Long,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mb = String.format(java.util.Locale.US, "%.2f MB", cacheBytes / (1024f * 1024f))
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Decrypted Media Cache", style = MaterialTheme.typography.titleMedium)
                Text(mb, style = MaterialTheme.typography.headlineMedium)
            }
        }
        Button(
            onClick = onClearCache,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Clear Decrypted Media Cache")
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    prefs: UserPreferences,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Theme", style = MaterialTheme.typography.titleMedium)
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
                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reduced Motion", style = MaterialTheme.typography.titleMedium)
            Switch(checked = prefs.reducedMotion, onCheckedChange = onToggleReducedMotion)
        }
    }
}

@Composable
fun AboutRisksScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Risks & How WhatsFork Connects", style = MaterialTheme.typography.titleLarge)
        Text(
            "WhatsFork runs whatsapp-rust directly on your device without a relay server. Because it is an unofficial client, Meta may restrict or ban accounts. Voice and video calls are not supported in v1.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
