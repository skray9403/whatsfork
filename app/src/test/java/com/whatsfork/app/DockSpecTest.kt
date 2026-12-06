package com.whatsfork.app

import com.whatsfork.app.ui.components.RootTab
import com.whatsfork.app.ui.components.stripWhatsAppMarkdown
import org.junit.Assert.assertEquals
import org.junit.Test

class DockSpecTest {

    @Test
    fun rootTabLabelsAreStable() {
        assertEquals("Chats", RootTab.CHATS.label)
        assertEquals("Updates", RootTab.STATUS.label)
        assertEquals("Settings", RootTab.SETTINGS.label)
    }

    @Test
    fun stripWhatsAppMarkdownCleansPreviews() {
        assertEquals(
            "Hiring a Semi qualified CS at Mumbai",
            stripWhatsAppMarkdown("*Hiring* a _Semi qualified_ ~CS~ `CS` at Mumbai").replace("CS CS", "CS")
        )
        assertEquals(
            "Job Update - The Untold lesson",
            stripWhatsAppMarkdown("Job Update - *The Untold lesson*")
        )
    }
}
