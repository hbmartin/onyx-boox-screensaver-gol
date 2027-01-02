package me.haroldmartin.golwallpaper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.ExternalOverlaySettingsUpdate
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.isExpired
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoCard
import me.haroldmartin.riso.RisoGlyph
import me.haroldmartin.riso.RisoGlyphs
import me.haroldmartin.riso.RisoIconButton
import me.haroldmartin.riso.RisoOptionGroup
import me.haroldmartin.riso.RisoSwitchRow
import me.haroldmartin.riso.RisoTheme

private val OVERLAY_ACTION_BUTTON_SIZE = 48.dp
private val OVERLAY_ACTION_ICON_SIZE = 28.dp
private val OVERLAY_ACTION_STROKE_WIDTH = 4.dp

internal data class ExternalOverlayCardState(
    val overlay: ExternalOverlay,
    val appLabel: String,
    val isRefreshable: Boolean,
    val nowMillis: Long,
)

@Composable
internal fun ExternalOverlayCard(
    state: ExternalOverlayCardState,
    callbacks: ExternalOverlaysCallbacks,
    modifier: Modifier = Modifier,
) {
    val overlay = state.overlay
    val statusText = overlayStatusLabel(overlay = overlay, nowMillis = state.nowMillis)

    RisoCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(RisoTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        ) {
            OverlayCardHeader(
                label = overlay.label,
                appLabel = state.appLabel,
                statusText = statusText,
                onRemove = { callbacks.onRemoveOverlay(overlay) },
            )
            RisoSwitchRow(
                checked = overlay.isEnabled,
                onCheckedChange = { enabled ->
                    callbacks.onUpdateOverlay(overlay, overlay.toSettingsUpdate(isEnabled = enabled))
                },
            ) {
                Text(stringResource(R.string.external_overlays_enable))
            }
            if (overlay.isEnabled) {
                ExternalOverlayOptions(
                    overlay = overlay,
                    isRefreshable = state.isRefreshable,
                    onUpdate = { update -> callbacks.onUpdateOverlay(overlay, update) },
                    onRequestRefresh = { callbacks.onRequestOverlayRefresh(overlay) },
                )
            }
        }
    }
}

@Composable
private fun OverlayCardHeader(
    label: String,
    appLabel: String,
    statusText: String?,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                style = RisoTheme.typography.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (statusText != null) "$appLabel · $statusText" else appLabel
            Text(
                text = subtitle,
                style = RisoTheme.typography.supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RisoIconButton(
            onClick = onRemove,
            contentDescription = stringResource(R.string.external_overlays_remove),
            modifier = Modifier.size(OVERLAY_ACTION_BUTTON_SIZE),
        ) {
            RisoGlyph(
                glyph = RisoGlyphs.Close,
                modifier = Modifier.size(OVERLAY_ACTION_ICON_SIZE),
                strokeWidth = OVERLAY_ACTION_STROKE_WIDTH,
            )
        }
    }
}

@Composable
private fun ExternalOverlayOptions(
    overlay: ExternalOverlay,
    isRefreshable: Boolean,
    onUpdate: (ExternalOverlaySettingsUpdate) -> Unit,
    onRequestRefresh: () -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
) {
    RisoOptionGroup(
        label = stringResource(R.string.calendar_position),
        options = listOf(
            stringResource(R.string.calendar_top_left) to OverlayCorner.TOP_LEFT,
            stringResource(R.string.calendar_top_right) to OverlayCorner.TOP_RIGHT,
            stringResource(R.string.calendar_bottom_left) to OverlayCorner.BOTTOM_LEFT,
            stringResource(R.string.calendar_bottom_right) to OverlayCorner.BOTTOM_RIGHT,
        ),
        selected = overlay.corner,
        onSelectionChange = { corner -> onUpdate(overlay.toSettingsUpdate(corner = corner)) },
    )
    RisoOptionGroup(
        label = stringResource(R.string.calendar_size),
        options = listOf(
            stringResource(R.string.calendar_small) to OverlaySize.SMALL,
            stringResource(R.string.calendar_medium) to OverlaySize.MEDIUM,
            stringResource(R.string.calendar_large) to OverlaySize.LARGE,
        ),
        selected = overlay.size,
        onSelectionChange = { size -> onUpdate(overlay.toSettingsUpdate(size = size)) },
    )
    RisoOptionGroup(
        label = stringResource(R.string.external_overlays_style),
        options = listOf(
            stringResource(R.string.external_overlays_style_rgba) to OverlayRenderMode.RGBA,
            stringResource(R.string.external_overlays_style_mask) to OverlayRenderMode.ALPHA_MASK,
        ),
        selected = overlay.renderMode,
        onSelectionChange = { mode -> onUpdate(overlay.toSettingsUpdate(renderMode = mode)) },
    )
    RisoSwitchRow(
        checked = overlay.hasFrame,
        onCheckedChange = { hasFrame -> onUpdate(overlay.toSettingsUpdate(hasFrame = hasFrame)) },
    ) {
        Text(stringResource(R.string.external_overlays_show_frame))
    }
    if (isRefreshable) {
        RisoButton(onClick = onRequestRefresh) {
            Text(stringResource(R.string.external_overlays_refresh))
        }
    }
}

@Composable
private fun overlayStatusLabel(overlay: ExternalOverlay, nowMillis: Long): String? {
    val isPendingApproval = !overlay.isEnabled && overlay.hasImage && !overlay.isExpired(nowMillis)
    return when {
        isPendingApproval -> stringResource(R.string.external_overlays_status_pending)
        overlay.isExpired(nowMillis) -> stringResource(R.string.external_overlays_status_expired)
        !overlay.hasImage -> stringResource(R.string.external_overlays_status_no_image)
        else -> null
    }
}

private fun ExternalOverlay.toSettingsUpdate(
    isEnabled: Boolean = this.isEnabled,
    corner: OverlayCorner = this.corner,
    size: OverlaySize = this.size,
    renderMode: OverlayRenderMode = this.renderMode,
    hasFrame: Boolean = this.hasFrame,
): ExternalOverlaySettingsUpdate = ExternalOverlaySettingsUpdate(
    isEnabled = isEnabled,
    corner = corner,
    size = size,
    renderMode = renderMode,
    hasFrame = hasFrame,
)
