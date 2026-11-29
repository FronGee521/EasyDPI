package dev.easydpi.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Colors and type taken from the reference screens (monochrome terminal look). */
object Ui {
    val BG = Color(0xFF0B0B0B)
    val FG = Color(0xFFEDEDED)
    val DIM = Color(0xFFB8B8B8)
    val SEL = Color(0xFFBDBDBD)      // selected row
    val RULE = Color(0xFFD0D0D0)     // dividers and status box border
    val CHIP = Color(0xFF555555)     // "Stopped" chip
    /** Swap for a bundled mono TTF (res/font) to match the reference typeface exactly. */
    val MONO = FontFamily.Monospace
}
