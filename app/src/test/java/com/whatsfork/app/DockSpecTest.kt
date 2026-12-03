package com.whatsfork.app

import com.whatsfork.app.ui.components.RootTab
import com.whatsfork.app.ui.components.WhatsForkDockSpecs
import com.whatsfork.app.ui.components.lerpDockSpec
import org.junit.Assert.assertEquals
import org.junit.Test

class DockSpecTest {

    @Test
    fun zeroSumInvariantHoldsAcrossAllModes() {
        val specs = listOf(
            WhatsForkDockSpecs.root(RootTab.CHATS),
            WhatsForkDockSpecs.root(RootTab.STATUS),
            WhatsForkDockSpecs.root(RootTab.SETTINGS),
            WhatsForkDockSpecs.subPage("Privacy & Security", hasRightAction = false),
            WhatsForkDockSpecs.subPage("Connection & OEM", hasRightAction = true)
        )
        specs.forEach { spec ->
            val sum = spec.leftW + spec.leftGap + spec.centerW + spec.rightGap + spec.rightW
            assertEquals(324f, sum, 0.01f)
        }
    }

    @Test
    fun predictiveBackLerpPreservesZeroSum() {
        val from = WhatsForkDockSpecs.subPage("Appearance", hasRightAction = false)
        val to = WhatsForkDockSpecs.root(RootTab.SETTINGS)
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { p ->
            val mid = lerpDockSpec(from, to, p)
            val sum = mid.leftW + mid.leftGap + mid.centerW + mid.rightGap + mid.rightW
            assertEquals(324f, sum, 0.01f)
        }
    }
}
