package com.whatsfork.app.ui.screens
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.AnimatedVisibility
import com.whatsfork.app.ui.theme.GoogleMessagesMotion
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaContact
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.preferences.UserPreferences
import com.whatsfork.app.data.repository.HistorySyncUiState
import com.whatsfork.app.ui.components.FloatingPillHeader
import com.whatsfork.app.ui.components.bouncyPress
import com.whatsfork.app.ui.components.stripWhatsAppMarkdown
import com.whatsfork.app.ui.theme.LocalWhatsForkSemantics
import com.whatsfork.app.ui.theme.WhatsForkRadii
import com.whatsfork.app.ui.theme.googleMessagesAvatarColors
import com.whatsfork.app.util.ContactPhoneFormatter
import java.io.File
import com.whatsfork.app.util.FastTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import com.whatsfork.app.ui.theme.LocalExpressiveGradients

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatsRoot(
    chats: List<ChatEntity>,
    historySyncState: HistorySyncUiState,
    connectionState: ConnectionState,
    listState: LazyListState,
    onChatClick: (String) -> Unit,
    onPeekChat: (ChatEntity) -> Unit = {},
    onSearchClick: () -> Unit,
    onDiagnosticsClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    onPinChats: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onMuteChats: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onArchiveChats: (Set<String>) -> Unit = {},
    onDeleteChats: (Set<String>) -> Unit = {},
    prefs: UserPreferences = UserPreferences(),
    contacts: List<WaContact> = emptyList(),
    avatarPaths: Map<String, String> = emptyMap(),
    chatDrafts: Map<String, String> = emptyMap(),
    onRequestAvatar: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inlineSearchFocusRequester = remember { FocusRequester() }
    var selectedJids by remember { mutableStateOf<Set<String>>(emptySet()) }
    val inSelectionMode = selectedJids.isNotEmpty()
    var isInlineSearchOpen by remember { mutableStateOf(false) }
    var inlineSearchQuery by remember { mutableStateOf("") }
    var isNumericKeypad by remember { mutableStateOf(false) }
    var showSelectionOverflow by remember { mutableStateOf(false) }
    var searchFilterTab by remember { mutableIntStateOf(0) } // 0=All, 1=Unread, 2=Groups

    BackHandler(enabled = isInlineSearchOpen) {
        isInlineSearchOpen = false
        inlineSearchQuery = ""
        searchFilterTab = 0
        keyboardController?.hide()
    }

    LaunchedEffect(isInlineSearchOpen) {
        if (isInlineSearchOpen) {
            kotlinx.coroutines.delay(90)
            runCatching { inlineSearchFocusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }
    val semantics = LocalWhatsForkSemantics.current
    val scope = rememberCoroutineScope()

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80
        }
    }
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val expressiveGradients = LocalExpressiveGradients.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (expressiveGradients) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .align(Alignment.TopStart)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = Offset(140f, 80f),
                            radius = 520f
                        )
                    )
            )
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual selection bar OR clean Google Messages-style top bar on `surfaceContainer`
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (inSelectionMode) {
                    val selectedChats = chats.filter { it.jid in selectedJids }
                    val allPinned = selectedChats.isNotEmpty() && selectedChats.all { it.isPinned }
                    val allMuted = selectedChats.isNotEmpty() && selectedChats.all { it.isMuted }

                    IconButton(onClick = { selectedJids = emptySet() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selection",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${selectedJids.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        onPinChats(selectedJids, !allPinned)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (allPinned) "Unpin" else "Pin",
                            tint = if (allPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onMuteChats(selectedJids, !allMuted)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = if (allMuted) "Unmute" else "Mute",
                            tint = if (allMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onArchiveChats(selectedJids)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Archive,
                            contentDescription = "Archive",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        onDeleteChats(selectedJids)
                        selectedJids = emptySet()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    Box {
                        IconButton(onClick = { showSelectionOverflow = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More selection options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showSelectionOverflow,
                            onDismissRequest = { showSelectionOverflow = false },
                            shape = RoundedCornerShape(24.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("Select all") },
                                onClick = {
                                    showSelectionOverflow = false
                                    selectedJids = chats.map { it.jid }.toSet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear selection") },
                                onClick = {
                                    showSelectionOverflow = false
                                    selectedJids = emptySet()
                                }
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = isInlineSearchOpen,
                        modifier = Modifier.fillMaxWidth(),
                        transitionSpec = {
                            if (targetState) {
                                (expandHorizontally(
                                    expandFrom = Alignment.End,
                                    animationSpec = GoogleMessagesMotion.enterSpec(280)
                                ) + fadeIn(GoogleMessagesMotion.fadeEnterSpec(200))) togetherWith
                                    fadeOut(GoogleMessagesMotion.fadeExitSpec(120))
                            } else {
                                fadeIn(GoogleMessagesMotion.fadeEnterSpec(180)) togetherWith
                                    (shrinkHorizontally(
                                        shrinkTowards = Alignment.End,
                                        animationSpec = GoogleMessagesMotion.exitSpec(220)
                                    ) + fadeOut(GoogleMessagesMotion.fadeExitSpec(140)))
                            }
                        },
                        label = "homeHeaderSearchMorph"
                    ) { searchExpanded ->
                        if (searchExpanded) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            isInlineSearchOpen = false
                                            inlineSearchQuery = ""
                                            isNumericKeypad = false
                                            searchFilterTab = 0
                                            keyboardController?.hide()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Close search",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (inlineSearchQuery.isEmpty()) {
                                            Text(
                                                text = "Search chats, contacts, or phone",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = inlineSearchQuery,
                                            onValueChange = { inlineSearchQuery = it },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = if (isNumericKeypad) KeyboardType.Phone else KeyboardType.Text,
                                                imeAction = ImeAction.Search
                                            ),
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(inlineSearchFocusRequester)
                                        )
                                    }
                                    if (inlineSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { inlineSearchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            isNumericKeypad = !isNumericKeypad
                                            inlineSearchFocusRequester.requestFocus()
                                            keyboardController?.show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isNumericKeypad) Icons.Rounded.Keyboard else Icons.Rounded.Dialpad,
                                            contentDescription = if (isNumericKeypad) "Switch to text keyboard" else "Open number keypad",
                                            tint = if (isNumericKeypad) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "WhatsFork",
                                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (connectionState != ConnectionState.CONNECTED) {
                                        Spacer(Modifier.width(8.dp))
                                        val statusTint = if (connectionState == ConnectionState.RECONNECTING) {
                                            semantics.statusReconnecting
                                        } else {
                                            semantics.statusOffline
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = statusTint.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = if (connectionState == ConnectionState.RECONNECTING) "Connecting" else "Offline",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusTint,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val ownAvatarPath = avatarPaths["me"]
                                LaunchedEffect(Unit) { onRequestAvatar("me") }
                                Surface(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .bouncyPress(0.92f)
                                        .semantics { contentDescription = "Settings and profile" },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                    onClick = onSettingsClick
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (!ownAvatarPath.isNullOrBlank()) {
                                            AsyncImage(
                                                model = File(ownAvatarPath),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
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

            // Pull-down-to-search & new chat with smooth spring snap-back
            val density = LocalDensity.current
            val pullTriggerPx = with(density) { 72.dp.toPx() }
            val pullDownAnim = remember { Animatable(0f) }
            var pullHapticFired by remember { mutableStateOf(false) }
            val pullToSearchConnection = remember(listState, isInlineSearchOpen, inSelectionMode) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (!isInlineSearchOpen && !inSelectionMode &&
                            source == NestedScrollSource.UserInput &&
                            pullDownAnim.value > 0f && available.y < 0f
                        ) {
                            val next = (pullDownAnim.value + available.y).coerceAtLeast(0f)
                            scope.launch { pullDownAnim.snapTo(next) }
                            if (next < pullTriggerPx) pullHapticFired = false
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (
                            !isInlineSearchOpen && !inSelectionMode &&
                            source == NestedScrollSource.UserInput &&
                            available.y > 0f &&
                            listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0
                        ) {
                            val next = (pullDownAnim.value + available.y * 0.55f).coerceIn(0f, pullTriggerPx * 1.45f)
                            if (next >= pullTriggerPx && !pullHapticFired) {
                                pullHapticFired = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch { pullDownAnim.snapTo(next) }
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        val reached = pullDownAnim.value >= pullTriggerPx
                        pullHapticFired = false
                        if (reached) {
                            isInlineSearchOpen = true
                        }
                        if (pullDownAnim.value > 0f) {
                            scope.launch {
                                pullDownAnim.animateTo(0f, GoogleMessagesMotion.spatialSpring())
                            }
                        }
                        return Velocity.Zero
                    }
                }
            }

            // 1:1 M3E rounded-top elevated conversation sheet (`surfaceContainerLowest`)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .nestedScroll(pullToSearchConnection),
                shape = RoundedCornerShape(
                    topStart = WhatsForkRadii.SheetTop,
                    topEnd = WhatsForkRadii.SheetTop
                ),
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 128.dp)
                    ) {
                    if (connectionState == ConnectionState.CLIENT_OUTDATED_405) {
                        item(key = "banner_405") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clickable(onClick = onDiagnosticsClick),
                                shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Update, contentDescription = null)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "WhatsApp protocol update required (405)",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Update WhatsFork to continue syncing. Tap for diagnostics.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (historySyncState.isSyncing) {
                        item(key = "banner_sync") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(WhatsForkRadii.BannerCard),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val syncProgress = if (historySyncState.totalChats > 0) {
                                            (historySyncState.syncedChats.toFloat() / historySyncState.totalChats.toFloat()).coerceIn(0f, 1f)
                                        } else 0f
                                        Text(
                                            text = "Syncing history (${historySyncState.syncedMessages} msgs)",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "${(syncProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val barProgress = if (historySyncState.totalChats > 0) {
                                        (historySyncState.syncedChats.toFloat() / historySyncState.totalChats.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { barProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }

                    if (chats.isEmpty()) {
                        item(key = "empty_chats") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 24.dp),
                                shape = RoundedCornerShape(WhatsForkRadii.GroupedOuter),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(52.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Text(
                                        text = "No conversations yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "WhatsApp history syncs automatically in the background, or tap Start chat below.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        val qTrim = inlineSearchQuery.trim()
                        val digitsOnly = qTrim.filter { it.isDigit() }
                        val showPhoneDirectRow = isInlineSearchOpen && digitsOnly.length >= 7

                        if (isInlineSearchOpen) {
                            item(key = "inline_search_filters") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("All", "Unread", "Groups").forEachIndexed { idx, label ->
                                        FilterChip(
                                            selected = searchFilterTab == idx,
                                            onClick = { searchFilterTab = idx },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }

                        if (showPhoneDirectRow) {
                            item(key = "inline_new_chat_phone") {
                                val normalizedDigits = if (digitsOnly.length == 10 && digitsOnly[0] in '6'..'9') {
                                    "91$digitsOnly"
                                } else {
                                    digitsOnly
                                }
                                val targetJid = "$normalizedDigits@s.whatsapp.net"
                                val formattedNum = ContactPhoneFormatter.formatPhoneNumber(normalizedDigits, isLid = false)
                                val dialContext = LocalContext.current
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(44.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Person,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = formattedNum,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Direct number",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            FilledTonalButton(
                                                onClick = {
                                                    runCatching {
                                                        dialContext.startActivity(
                                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$normalizedDigits"))
                                                        )
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .bouncyPress(0.95f),
                                                shape = CircleShape
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Call,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Call")
                                            }
                                            Button(
                                                onClick = {
                                                    isInlineSearchOpen = false
                                                    inlineSearchQuery = ""
                                                    isNumericKeypad = false
                                                    searchFilterTab = 0
                                                    keyboardController?.hide()
                                                    onChatClick(targetJid)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .bouncyPress(0.95f),
                                                shape = CircleShape
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Message")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val displayedChats = if (!isInlineSearchOpen) {
                            chats
                        } else {
                            chats.filter { c ->
                                val matchesFilter = when (searchFilterTab) {
                                    1 -> c.unreadCount > 0
                                    2 -> c.isGroup
                                    else -> true
                                }
                                val matchesQuery = qTrim.isEmpty() ||
                                    c.displayName.contains(qTrim, ignoreCase = true) ||
                                    c.phoneNumber.contains(qTrim, ignoreCase = true) ||
                                    c.lastMessagePreview.contains(qTrim, ignoreCase = true) ||
                                    (digitsOnly.length >= 4 && c.jid.contains(digitsOnly))
                                matchesFilter && matchesQuery
                            }
                        }

                        items(displayedChats, key = { it.jid }, contentType = { "chat_row" }) { chat ->
                            val isSelected = chat.jid in selectedJids
                            if (inSelectionMode) {
                                ChatRow(
                                modifier = Modifier.animateItem(
                                    placementSpec = GoogleMessagesMotion.snappySpring()
                                ),
                                chat = chat,
                                avatarPath = avatarPaths[chat.jid],
                                draftText = chatDrafts[chat.jid],
                                onRequestAvatar = { onRequestAvatar(chat.jid) },
                                isSelected = isSelected,
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                    } else {
                                        if (isInlineSearchOpen) {
                                            isInlineSearchOpen = false
                                            inlineSearchQuery = ""
                                            searchFilterTab = 0
                                            keyboardController?.hide()
                                        }
                                        onChatClick(chat.jid)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                },
                                onAvatarLongClick = {
                                    if (!inSelectionMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPeekChat(chat)
                                    }
                                }
                            )
                            } else {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { target ->
                                        when (target) {
                                            SwipeToDismissBoxValue.StartToEnd -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onPinChats(setOf(chat.jid), !chat.isPinned)
                                                false
                                            }
                                            SwipeToDismissBoxValue.EndToStart -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onArchiveChats(setOf(chat.jid))
                                                false
                                            }
                                            SwipeToDismissBoxValue.Settled -> false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    backgroundContent = {
                                        val dir = dismissState.dismissDirection
                                        val isPinDir = dir == SwipeToDismissBoxValue.StartToEnd
                                        val bgColor = when (dir) {
                                            SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                            SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.secondaryContainer
                                            else -> Color.Transparent
                                        }
                                        val iconTint = when (dir) {
                                            SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.onPrimaryContainer
                                            SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> Color.Transparent
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                .clip(RoundedCornerShape(WhatsForkRadii.BannerCard))
                                                .background(bgColor)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = if (isPinDir) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            if (dir != SwipeToDismissBoxValue.Settled) {
                                                Icon(
                                                    imageVector = if (isPinDir) {
                                                        if (chat.isPinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin
                                                    } else {
                                                        Icons.Rounded.Archive
                                                    },
                                                    contentDescription = if (isPinDir) {
                                                        if (chat.isPinned) "Unpin chat" else "Pin chat"
                                                    } else {
                                                        "Archive chat"
                                                    },
                                                    tint = iconTint
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    ChatRow(
                                modifier = Modifier.animateItem(
                                    placementSpec = GoogleMessagesMotion.snappySpring()
                                ),
                                chat = chat,
                                avatarPath = avatarPaths[chat.jid],
                                draftText = chatDrafts[chat.jid],
                                onRequestAvatar = { onRequestAvatar(chat.jid) },
                                isSelected = isSelected,
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                    } else {
                                        if (isInlineSearchOpen) {
                                            isInlineSearchOpen = false
                                            inlineSearchQuery = ""
                                            searchFilterTab = 0
                                            keyboardController?.hide()
                                        }
                                        onChatClick(chat.jid)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedJids = if (isSelected) selectedJids - chat.jid else selectedJids + chat.jid
                                },
                                onAvatarLongClick = {
                                    if (!inSelectionMode) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPeekChat(chat)
                                    }
                                }
                            )
                                }
                            }
                        }

                        if (isInlineSearchOpen && searchFilterTab != 2) {
                            val existingJids = displayedChats.map { it.jid }.toSet()
                            val matchingContacts = contacts.filter { ct ->
                                ct.jid !in existingJids && (
                                    qTrim.isEmpty() ||
                                        ct.name.contains(qTrim, ignoreCase = true) ||
                                        ct.phone.contains(qTrim, ignoreCase = true) ||
                                        (digitsOnly.length >= 4 && ct.phone.filter { it.isDigit() }.contains(digitsOnly))
                                )
                            }.take(if (qTrim.isEmpty()) 15 else 30)

                            if (matchingContacts.isNotEmpty()) {
                                item(key = "inline_contacts_header") {
                                    Text(
                                        text = "New chat",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 6.dp)
                                    )
                                }
                                items(matchingContacts, key = { "contact_${it.jid}" }) { ct ->
                                    val cName = ct.name.ifBlank { ContactPhoneFormatter.formatPhoneNumber(ct.phone.ifBlank { ct.jid }, isLid = false) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                isInlineSearchOpen = false
                                                inlineSearchQuery = ""
                                                searchFilterTab = 0
                                                keyboardController?.hide()
                                                onChatClick(ct.jid)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                                        val (bg, fg) = googleMessagesAvatarColors(ct.jid, isDark)
                                        Surface(
                                            modifier = Modifier.size(44.dp),
                                            shape = CircleShape,
                                            color = bg
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = cName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = fg
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cName,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (ct.phone.isNotBlank()) {
                                                Text(
                                                    text = ContactPhoneFormatter.formatPhoneNumber(ct.phone, isLid = false),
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

                    // Pull-down search indicator pill
                    val pullProgress = (pullDownAnim.value / pullTriggerPx).coerceIn(0f, 1f)
                    if (pullProgress > 0.08f) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .graphicsLayer {
                                    alpha = pullProgress
                                    scaleX = 0.85f + 0.15f * pullProgress
                                    scaleY = 0.85f + 0.15f * pullProgress
                                    translationY = pullDownAnim.value * 0.28f
                                },
                            shape = CircleShape,
                            color = if (pullProgress >= 1f) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (pullProgress >= 1f) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (pullProgress >= 1f) "Release to search or chat" else "Pull for search & new chat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (pullProgress >= 1f) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isScrolled,
            enter = slideInVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 2 } +
                scaleIn(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.72f) +
                fadeIn(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = slideOutVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 2 } +
                scaleOut(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(), targetScale = 0.72f) +
                fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp)
        ) {
            Box(modifier = Modifier.padding(10.dp)) {
                Surface(
                    modifier = Modifier
                        .size(42.dp)
                        .bouncyPress(0.90f)
                        .semantics { contentDescription = "Scroll to top" },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 3.dp,
                    onClick = { scope.launch { listState.animateScrollToItem(0) } }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 1:1 Google Messages M3E conversation row: 42dp optically balanced avatar (long-press to sneak-peek),
 * tight title-to-preview lockup, inline media icon, crisp unread hierarchy, and compact 20dp badge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRow(
    chat: ChatEntity,
    onClick: () -> Unit,
    avatarPath: String? = null,
    draftText: String? = null,
    onRequestAvatar: (() -> Unit)? = null,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onAvatarLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(chat.jid) { onRequestAvatar?.invoke() }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (avatarBg, avatarFg) = googleMessagesAvatarColors(chat.jid, isDark)
    val isUnread = chat.unreadCount > 0
    val formattedTitle = remember(chat.displayName, chat.jid, chat.phoneNumber) {
        ContactPhoneFormatter.formatChatTitle(chat.displayName, chat.jid, chat.phoneNumber)
    }
    val isUnsavedNumber = remember(chat.isGroup, chat.displayName, formattedTitle) {
        !chat.isGroup && (
            chat.displayName.isBlank() ||
            chat.displayName.startsWith("+") ||
            chat.displayName.startsWith("WhatsApp User", ignoreCase = true) ||
            ContactPhoneFormatter.isUnformattedNumericName(chat.displayName) ||
            formattedTitle.startsWith("+") ||
            formattedTitle.startsWith("WhatsApp User", ignoreCase = true)
        )
    }
    val previewInfo = remember(chat.lastMessagePreview) {
        parsePreviewIconAndText(chat.lastMessagePreview)
    }

    val rowInteraction = remember { MutableInteractionSource() }
    val rowPressed by rowInteraction.collectIsPressedAsState()
    val rowCorner by animateDpAsState(
        targetValue = when {
            rowPressed -> 18.dp
            isSelected -> 28.dp
            else -> 0.dp
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "chat_row_corner"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isSelected || rowPressed) 8.dp else 0.dp,
                vertical = if (isSelected) 2.dp else 0.dp
            )
            .clip(RoundedCornerShape(rowCorner.coerceAtLeast(0.dp)))
            .background(
                when {
                    isSelected -> MaterialTheme.colorScheme.surfaceContainerHigh
                    rowPressed -> MaterialTheme.colorScheme.surfaceContainerLow
                    else -> Color.Transparent
                }
            )
            .bouncyPress(0.985f)
            .semantics(mergeDescendants = true) {}
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .heightIn(min = 68.dp)
            .padding(horizontal = if (isSelected || rowPressed) 10.dp else 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val avatarShape = if (chat.isGroup) RoundedCornerShape(14.dp) else CircleShape
        Surface(
            modifier = Modifier
                .size(44.dp)
                .clip(avatarShape)
                .clearAndSetSemantics {}
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onAvatarLongClick ?: onLongClick
                ),
            shape = avatarShape,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                isUnsavedNumber && avatarPath.isNullOrBlank() -> MaterialTheme.colorScheme.surfaceContainerHighest
                else -> avatarBg
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    isSelected -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    !avatarPath.isNullOrBlank() -> AsyncImage(
                        model = File(avatarPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    chat.isGroup -> Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = null,
                        tint = avatarFg,
                        modifier = Modifier.size(21.dp)
                    )
                    isUnsavedNumber -> Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Unsaved number",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    formattedTitle.firstOrNull()?.isLetter() == true -> Text(
                        text = formattedTitle.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = avatarFg
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = formatRelativeChatTime(chat.lastMessageTimestampMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!draftText.isNullOrBlank()) {
                    Text(
                        text = "Draft: ",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = draftText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    if (previewInfo.first != null) {
                        Icon(
                            imageVector = previewInfo.first!!,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = previewInfo.second,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (chat.isMuted) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = "Muted",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (chat.isPinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "Pinned",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isUnread) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 20.dp)
                                .semantics {
                                    contentDescription = if (chat.unreadCount == 1) "1 unread message" else "${chat.unreadCount} unread messages"
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val DocPreviewExtRegex = Regex("""\.(pdf|docx?|xlsx?|pptx?|zip|apk|txt|csv)$""", RegexOption.IGNORE_CASE)

private fun parsePreviewIconAndText(raw: String): Pair<ImageVector?, String> {
    val cleaned = stripWhatsAppMarkdown(raw).trim()
    val lower = cleaned.lowercase(Locale.US)
    if (lower == "synced chat") return null to ""
    return when {
        lower == "[photo]" || lower.startsWith("[photo]") -> Icons.Outlined.Image to "Photo"
        lower == "[video]" || lower.startsWith("[video]") -> Icons.Outlined.Videocam to "Video"
        lower == "[voice message]" || lower == "[audio]" -> Icons.Outlined.Mic to "Voice message"
        lower == "[document]" -> Icons.Outlined.Description to "Document"
        cleaned.startsWith("📊") -> Icons.Outlined.Poll to cleaned.removePrefix("📊").trim().ifBlank { "Poll" }
        DocPreviewExtRegex.containsMatchIn(cleaned) -> Icons.Outlined.Description to cleaned
        else -> null to cleaned
    }
}

private fun formatRelativeChatTime(timestampMs: Long): String =
    FastTimeFormatter.formatRelativeChatListTime(timestampMs)

@Composable
private fun ModernM3ESearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(80L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(52.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    maxLines = 1,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(end = 12.dp).size(20.dp)
                )
            }
        }
    }
}

@Composable
fun SearchScreen(
    chats: List<ChatEntity>,
    matchedMessages: List<MessageEntity> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        ModernM3ESearchBar(
            query = query,
            onQueryChange = {
                query = it
                onQueryChange(it)
            },
            placeholder = "Search messages or chats",
            onBack = onBack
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
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Unread", "Groups").forEach { chip ->
                        val selected = selectedFilter == chip
                        Surface(
                            onClick = { selectedFilter = chip },
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.bouncyPress(0.95f)
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                val filteredChats = chats.filter { chat ->
                    val matchesQuery = query.isBlank() ||
                        chat.displayName.contains(query, ignoreCase = true) ||
                        chat.lastMessagePreview.contains(query, ignoreCase = true)
                    val matchesChip = when (selectedFilter) {
                        "Unread" -> chat.unreadCount > 0
                        "Groups" -> chat.isGroup
                        else -> true
                    }
                    matchesQuery && matchesChip
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp)
                ) {
                    if (filteredChats.isNotEmpty()) {
                        items(filteredChats, key = { "chat_${it.jid}" }) { chat ->
                            ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                        }
                    }
                    if (query.isNotBlank() && matchedMessages.isNotEmpty()) {
                        item(key = "messages_header") {
                            Text(
                                text = "Messages (${matchedMessages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(matchedMessages, key = { "msg_${it.clientMsgId}" }) { msg ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 3.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                onClick = { onChatClick(msg.chatJid) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = msg.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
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

@Composable
fun ContactPickerScreen(
    chats: List<ChatEntity>,
    onSelectChat: (String) -> Unit,
    onBack: () -> Unit,
    contacts: List<WaContact> = emptyList(),
    onStartChatByPhone: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val cleanQuery = query.trim()
    val qLower = cleanQuery.lowercase()
    val digitsOnly = cleanQuery.filter { it.isDigit() }

    val matchingChats = remember(chats, qLower) {
        if (qLower.isEmpty()) chats.take(25)
        else chats.filter {
            it.displayName.lowercase().contains(qLower) ||
                it.phoneNumber.contains(qLower) ||
                it.jid.contains(qLower)
        }
    }
    val matchingContacts = remember(contacts, qLower) {
        if (qLower.isEmpty()) contacts.take(40)
        else contacts.filter {
            it.name.lowercase().contains(qLower) ||
                it.phone.contains(qLower) ||
                it.jid.contains(qLower)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        ModernM3ESearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Name or phone number",
            onBack = onBack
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)
            ) {
                if (digitsOnly.length >= 7) {
                    item(key = "direct_phone_action") {
                        val formatted = ContactPhoneFormatter.formatPhoneNumber(digitsOnly)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clickable { onStartChatByPhone(cleanQuery) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Phone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Message $formatted",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Start a new WhatsApp chat with this number",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (matchingChats.isNotEmpty()) {
                    item(key = "recent_chats_header") {
                        Text(
                            text = "Existing chats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                    items(matchingChats, key = { "chat_${it.jid}" }) { chat ->
                        ChatRow(chat = chat, onClick = { onSelectChat(chat.jid) })
                    }
                }

                if (matchingContacts.isNotEmpty()) {
                    item(key = "contacts_header") {
                        Text(
                            text = "Contacts",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                    items(matchingContacts, key = { "contact_${it.jid}" }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChat(contact.jid) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = contact.name.take(1).uppercase().ifBlank { "?" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ContactPhoneFormatter.formatChatTitle(contact.name, contact.jid, contact.phone),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = ContactPhoneFormatter.formatPhoneNumber(contact.phone.ifBlank { contact.jid })
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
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

@Composable
fun ArchivedChatsScreen(
    archivedChats: List<ChatEntity>,
    onChatClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        FloatingPillHeader(
            title = "Archived",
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
            ) {
                items(archivedChats, key = { it.jid }) { chat ->
                    ChatRow(chat = chat, onClick = { onChatClick(chat.jid) })
                }
            }
        }
    }
}
