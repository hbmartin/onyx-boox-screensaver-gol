package me.haroldmartin.golwallpaper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.domain.Layer
import me.haroldmartin.golwallpaper.domain.RulePreset
import me.haroldmartin.riso.RisoCard
import me.haroldmartin.riso.RisoDisclosureRow
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphs
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoOptionGroup
import me.haroldmartin.riso.RisoTheme

private val LAYER_ACTION_BUTTON_SIZE = 48.dp
private val LAYER_ACTION_ICON_SIZE = 28.dp
private val LAYER_ACTION_STROKE_WIDTH = 4.dp

@Composable
fun LayerCard(
    layer: Layer,
    index: Int,
    layerCount: Int,
    callbacks: LayerCallbacks,
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember { mutableStateOf(false) }

    RisoCard(
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(RisoTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        ) {
            LayerHeader(
                index = index,
                layerCount = layerCount,
                isExpanded = isExpanded,
                callbacks = callbacks,
                onToggleExpansion = { isExpanded = !isExpanded },
            )
            if (isExpanded) {
                Column(
                    modifier = Modifier.padding(start = RisoTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
                ) {
                    ColorPicker(
                        label = stringResource(R.string.fg_color),
                        selectedColor = layer.fgColor,
                        onClick = callbacks.onColorChange,
                    )
                    RulePicker(
                        selectedRule = layer.rule,
                        onSelect = callbacks.onRuleChange,
                    )
                    PatternPicker(
                        selectedPattern = layer.startingPattern,
                        onClick = callbacks.onResetPattern,
                    )
                }
            }
        }
    }
}

@Composable
private fun LayerHeader(
    index: Int,
    layerCount: Int,
    isExpanded: Boolean,
    callbacks: LayerCallbacks,
    onToggleExpansion: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RisoDisclosureRow(
            expanded = isExpanded,
            onExpandedChange = { onToggleExpansion() },
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(R.string.layer_number, index + 1),
                modifier = Modifier.padding(horizontal = RisoTheme.spacing.small),
                fontWeight = FontWeight.Bold,
                style = RisoTheme.typography.title,
            )
        }
        LayerIconButton(
            glyph = RisoGlyphs.ArrowUp,
            description = stringResource(R.string.move_layer_up),
            enabled = index > 0,
            onClick = callbacks.onMoveUp,
        )
        LayerIconButton(
            glyph = RisoGlyphs.ArrowDown,
            description = stringResource(R.string.move_layer_down),
            enabled = index < layerCount - 1,
            onClick = callbacks.onMoveDown,
        )
        LayerIconButton(
            glyph = RisoGlyphs.Close,
            description = stringResource(R.string.delete_layer),
            enabled = layerCount > 1,
            onClick = callbacks.onDelete,
        )
    }
}

@Composable
private fun LayerIconButton(
    glyph: RisoGlyphs,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    RisoIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(LAYER_ACTION_BUTTON_SIZE)
            .semantics { contentDescription = description },
    ) {
        RisoGlyph(
            glyph = glyph,
            modifier = Modifier.size(LAYER_ACTION_ICON_SIZE),
            strokeWidth = LAYER_ACTION_STROKE_WIDTH,
        )
    }
}

@Composable
private fun RulePicker(selectedRule: String, onSelect: (String) -> Unit) {
    var isExpanded by remember { mutableStateOf(false) }
    val selectedPreset = RulePreset.entries.firstOrNull { preset -> preset.rule == selectedRule }
    val selectedName = selectedPreset?.displayName() ?: selectedRule

    RisoDisclosureRow(
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it },
    ) {
        Text(
            text = stringResource(R.string.rule_selected, selectedName),
            modifier = Modifier.padding(horizontal = RisoTheme.spacing.small),
            fontWeight = FontWeight.Bold,
        )
    }
    if (isExpanded) {
        RisoOptionGroup(
            label = null,
            options = RulePreset.entries.map { preset -> preset.displayName() to preset.rule },
            selected = selectedRule,
            onSelectionChange = onSelect,
        )
    }
}
