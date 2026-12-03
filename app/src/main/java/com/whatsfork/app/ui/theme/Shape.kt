package com.whatsfork.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val WhatsForkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

object WhatsForkRadii {
    val GroupedOuter = 20.dp
    val GroupedInner = 4.dp
    val BubbleOuter = 20.dp
    val BubbleInner = 6.dp
    val ContextMenu = 22.dp
    val BannerCard = 16.dp

    fun groupedRowShape(index: Int, count: Int): RoundedCornerShape {
        if (count <= 1) return RoundedCornerShape(GroupedOuter)
        return when (index) {
            0 -> RoundedCornerShape(
                topStart = GroupedOuter,
                topEnd = GroupedOuter,
                bottomStart = GroupedInner,
                bottomEnd = GroupedInner
            )
            count - 1 -> RoundedCornerShape(
                topStart = GroupedInner,
                topEnd = GroupedInner,
                bottomStart = GroupedOuter,
                bottomEnd = GroupedOuter
            )
            else -> RoundedCornerShape(GroupedInner)
        }
    }
}
