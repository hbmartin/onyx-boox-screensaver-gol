package me.haroldmartin.golwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.ui.theme.RANDOM_COLOR
import me.haroldmartin.riso.RisoColorChoice
import me.haroldmartin.riso.RisoColorChooser
import me.haroldmartin.riso.RisoDisclosureRow
import me.haroldmartin.riso.RisoPaletteColor
import me.haroldmartin.riso.RisoTheme

@Composable
@Suppress("MultipleEmitters")
fun ColorPicker(label: String, selectedColor: Int, onClick: (Int) -> Unit) {
    var isPaletteVisible by remember { mutableStateOf(false) }
    val selectedChoice = selectedColor.toRisoColorChoice()

    RisoDisclosureRow(
        expanded = isPaletteVisible,
        onExpandedChange = { isPaletteVisible = it },
    ) {
        Text(
            modifier = Modifier.padding(horizontal = RisoTheme.spacing.small),
            fontWeight = FontWeight.Bold,
            text = label,
        )
        if (selectedColor != RANDOM_COLOR) {
            Box(
                modifier = Modifier
                    .size(RisoTheme.spacing.medium)
                    .background(Color(selectedColor))
                    .border(RisoTheme.borders.standard, RisoTheme.colors.outline),
            )
        } else {
            Text(stringResource(R.string.random))
        }
    }
    if (isPaletteVisible) {
        Box(modifier = Modifier.padding(start = RisoTheme.spacing.medium)) {
            RisoColorChooser(
                selection = selectedChoice,
                onSelectionChange = { choice -> onClick(choice.toPersistedColor()) },
            )
        }
    }
}

private fun Int.toRisoColorChoice(): RisoColorChoice? = if (this == RANDOM_COLOR) {
    RisoColorChoice.Random
} else {
    RisoPaletteColor.entries
        .firstOrNull { paletteColor -> paletteColor.color.toArgb() == this }
        ?.let(RisoColorChoice::Palette)
}

private fun RisoColorChoice.toPersistedColor(): Int = when (this) {
    is RisoColorChoice.Palette -> value.color.toArgb()
    RisoColorChoice.Random -> RANDOM_COLOR
}
