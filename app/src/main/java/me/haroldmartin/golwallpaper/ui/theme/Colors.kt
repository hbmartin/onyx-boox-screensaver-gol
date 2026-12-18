package me.haroldmartin.golwallpaper.ui.theme

import androidx.compose.ui.graphics.toArgb
import me.haroldmartin.riso.RisoPaletteColor

const val RANDOM_COLOR = -2

val ALL_COLORS: List<RisoPaletteColor> = RisoPaletteColor.entries

/** Picks a random palette color as ARGB, skipping palette colors whose ARGB is in [except]. */
fun randomPaletteArgb(except: Set<Int>): Int {
    val excludedColors = RisoPaletteColor.entries.filter { color -> color.color.toArgb() in except }.toSet()
    return RisoPaletteColor.random(except = excludedColors).color.toArgb()
}
