package com.rus07.app.ui.util

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

/**
 * Typography rules for Rus07: Russian Cyrillic glyphs are naturally tall,
 * so hero phrases scale by 1.3× (with proportional line height) to stay visually
 * dominant without awkward wrapping or clipped ascenders/descenders.
 */
object LangType {
    const val heroScale: Float = 1.3f

    fun russianHero(style: TextStyle): TextStyle =
        style.copy(
            fontSize = (style.fontSize.value * heroScale).sp,
            lineHeight = (style.lineHeight.value * heroScale).sp
        )

    fun russian(style: TextStyle): TextStyle = style
}
