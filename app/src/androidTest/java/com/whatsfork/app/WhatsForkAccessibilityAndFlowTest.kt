package com.whatsfork.app

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.ui.components.RootTab
import com.whatsfork.app.ui.components.WhatsForkDockSpecs
import com.whatsfork.app.ui.components.ZeroSumMorphingDock
import com.whatsfork.app.ui.screens.ChatDetailScreen
import com.whatsfork.app.ui.screens.DeviceLinkingScreen
import com.whatsfork.app.ui.screens.RiskDisclosureScreen
import com.whatsfork.app.ui.theme.WhatsForkTheme
import org.junit.Rule
import org.junit.Test

class WhatsForkAccessibilityAndFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun riskDisclosure_blocksContinueUntilAcknowledged() {
        var continued = false
        composeRule.setContent {
            WhatsForkTheme {
                RiskDisclosureScreen(onContinue = { continued = true })
            }
        }
        composeRule.onNodeWithText("Continue to Linking").assertIsDisabled()
        composeRule.onNodeWithText("I understand WhatsFork is unofficial and accept the account risk.")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Continue to Linking")
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assert(continued)
    }

    @Test
    fun deviceLinking_exposesSingleDeviceCodeAndLoggedOutConfirmDialog() {
        composeRule.setContent {
            WhatsForkTheme {
                DeviceLinkingScreen(
                    loggedOutBannerVisible = true,
                    pairingCode = "1234-5678",
                    qrPayload = null,
                    aarAvailable = true,
                    onRequestPairingCode = {},
                    onRequestQr = {},
                    onClearLocalHistory = {},
                    onDismissLoggedOutBanner = {}
                )
            }
        }
        composeRule.onNodeWithText("Single-Device Phone Pairing").assertExists()
        composeRule.onNodeWithText("Copy Code").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Clear local history")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Clear local history?").assertExists()
    }

    @Test
    fun chatDetail_rendersUndecryptableAndFailedOutboxActionsWithSemantics() {
        val sampleChat = ChatEntity(
            jid = "123@s.whatsapp.net",
            displayName = "Alex",
            phoneNumber = "+15550101",
            lastMessagePreview = "Hello",
            lastMessageTimestampMs = 1700000000000L
        )
        val messages = listOf(
            MessageEntity(
                clientMsgId = "m1",
                chatJid = sampleChat.jid,
                senderJid = "me",
                senderName = "You",
                body = "Failed msg",
                timestampMs = 1700000002000L,
                fromMe = true,
                outboxStatus = OutboxStatus.FAILED
            ),
            MessageEntity(
                clientMsgId = "m2",
                chatJid = sampleChat.jid,
                senderJid = sampleChat.jid,
                senderName = "Alex",
                body = "",
                timestampMs = 1700000001000L,
                fromMe = false,
                isUndecryptable = true
            )
        )

        composeRule.setContent {
            WhatsForkTheme {
                ChatDetailScreen(
                    chat = sampleChat,
                    messages = messages,
                    onSendMessage = {},
                    onRetryFailed = {},
                    onDeleteMessage = {},
                    onReactMessage = { _, _ -> },
                    onRetryUndecryptable = {},
                    onOpenMedia = {},
                    onOpenChatInfo = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Message failed, tap for options").assertExists()
        composeRule.onNodeWithContentDescription("Waiting for encrypted message").assertExists()
        composeRule.onNodeWithText("Failed msg").performClick()
        composeRule.onNodeWithText("Retry sending").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Delete message").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun morphingDock_exposesTabSemanticsAnd48dpTargets() {
        composeRule.setContent {
            WhatsForkTheme {
                ZeroSumMorphingDock(
                    currentSpec = WhatsForkDockSpecs.root(RootTab.CHATS),
                    previousSpec = WhatsForkDockSpecs.root(RootTab.CHATS),
                    predictiveBackProgress = 0f,
                    activeTab = RootTab.CHATS,
                    isScrolled = false,
                    visible = true,
                    onTabSelected = {},
                    onFabClick = {},
                    onBackClick = {},
                    onRightActionClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Chats tab")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("Status tab").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("Settings tab").assertHeightIsAtLeast(48.dp)
    }
}
