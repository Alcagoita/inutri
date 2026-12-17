package com.inutri

import androidx.compose.ui.graphics.Color

/**
 * Brand and tone (CLAUDE.md): watermelon palette, and no other colours. Lime and salmon are never text colours on
 * light backgrounds; soft seed is for secondary text only (INU-115). No red anywhere.
 */
object Brand {
    val Rind = Color(0xFF1F5135)
    val Lime = Color(0xFFA8D13C)
    val LightGreen = Color(0xFFDDEFC8)
    val Salmon = Color(0xFFF28C7C)
    val Cream = Color(0xFFFBF6EE)
    val Seed = Color(0xFF2E2A26)
    val Honey = Color(0xFFF2C26B)
    val LightSalmon = Color(0xFFFCE3DD)
    val SoftSeed = Color(0xFF5E574F)

    /** Borders of white cards, fields and neutral chips: a palette colour, not a grey of its own. */
    val Border = LightGreen
}
