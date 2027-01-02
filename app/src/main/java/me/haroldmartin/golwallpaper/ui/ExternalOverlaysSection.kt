package me.haroldmartin.golwallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import me.haroldmartin.golwallpaper.ExternalOverlaysUiState
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.domain.DiscoveredOverlayApp
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.storageId
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoCard
import me.haroldmartin.riso.RisoExpandableSection
import me.haroldmartin.riso.RisoTheme

@Composable
fun ExternalOverlaysSection(
    overlays: List<ExternalOverlay>,
    uiState: ExternalOverlaysUiState,
    callbacks: ExternalOverlaysCallbacks,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
) {
    var isExpanded by remember { mutableStateOf(false) }
    val enabledLabels = overlays
        .filter(ExternalOverlay::isEnabled)
        .joinToString { overlay -> overlay.label }
    val hasEnabled = overlays.any(ExternalOverlay::isEnabled)

    RisoExpandableSection(
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it },
        modifier = modifier,
        title = {
            ExternalOverlaysSectionTitle(
                isExpanded = isExpanded,
                hasEnabled = hasEnabled,
                enabledLabels = enabledLabels,
            )
        },
    ) {
        ExternalOverlaysContent(
            overlays = overlays,
            uiState = uiState,
            callbacks = callbacks,
            nowMillis = nowMillis,
        )
    }
}

@Composable
private fun RowScope.ExternalOverlaysSectionTitle(
    isExpanded: Boolean,
    hasEnabled: Boolean,
    enabledLabels: String,
) {
    val isStatusVisible = !isExpanded && hasEnabled
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = stringResource(R.string.external_overlays_section_title),
            fontWeight = FontWeight.Bold,
            style = RisoTheme.typography.title,
        )
        if (isStatusVisible && enabledLabels.isNotEmpty()) {
            Text(
                text = enabledLabels,
                style = RisoTheme.typography.supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (isStatusVisible) {
        ExternalOverlaysEnabledBadge()
    }
}

@Composable
private fun ExternalOverlaysEnabledBadge() {
    Text(
        text = stringResource(R.string.calendar_status_on),
        color = RisoTheme.colors.surface,
        fontWeight = FontWeight.Bold,
        style = RisoTheme.typography.label,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(
                color = RisoTheme.colors.content,
                shape = RisoTheme.shapes.control,
            )
            .padding(
                horizontal = RisoTheme.spacing.small,
                vertical = RisoTheme.spacing.extraSmall,
            ),
    )
}

@Composable
private fun ExternalOverlaysContent(
    overlays: List<ExternalOverlay>,
    uiState: ExternalOverlaysUiState,
    callbacks: ExternalOverlaysCallbacks,
    nowMillis: Long,
) = Column(
    modifier = Modifier.padding(start = RisoTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
) {
    val discoveredPackages = uiState.discoveredApps.map(DiscoveredOverlayApp::packageName).toSet()
    val registeredPackages = overlays.map(ExternalOverlay::packageName).toSet()
    val unpushedApps = uiState.discoveredApps.filterNot { app ->
        app.packageName in registeredPackages
    }

    if (overlays.isEmpty() && unpushedApps.isEmpty()) {
        Text(
            text = stringResource(R.string.external_overlays_empty),
            style = RisoTheme.typography.supporting,
        )
    }

    overlays.forEach { overlay ->
        key(overlay.storageId()) {
            ExternalOverlayCard(
                state = ExternalOverlayCardState(
                    overlay = overlay,
                    appLabel = uiState.appLabels[overlay.packageName] ?: overlay.packageName,
                    isRefreshable = overlay.packageName in discoveredPackages,
                    nowMillis = nowMillis,
                ),
                callbacks = callbacks,
            )
        }
    }

    if (unpushedApps.isNotEmpty()) {
        Text(
            text = stringResource(R.string.external_overlays_discovered_title),
            fontWeight = FontWeight.Bold,
        )
        unpushedApps.forEach { app ->
            key(app.packageName) {
                DiscoveredOverlayAppCard(
                    app = app,
                    onRequestRefresh = { callbacks.onRequestAppRefresh(app.packageName) },
                )
            }
        }
    }
}

@Composable
private fun DiscoveredOverlayAppCard(
    app: DiscoveredOverlayApp,
    onRequestRefresh: () -> Unit,
) {
    RisoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RisoTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.packageName,
                    style = RisoTheme.typography.supporting,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RisoButton(onClick = onRequestRefresh) {
                Text(stringResource(R.string.external_overlays_refresh))
            }
        }
    }
}
