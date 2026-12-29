package me.haroldmartin.golwallpaper.ui

import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.ExternalOverlaySettingsUpdate

data class ExternalOverlaysCallbacks(
    val onUpdateOverlay: (ExternalOverlay, ExternalOverlaySettingsUpdate) -> Unit,
    val onRemoveOverlay: (ExternalOverlay) -> Unit,
    val onRequestOverlayRefresh: (ExternalOverlay) -> Unit,
    val onRequestAppRefresh: (String) -> Unit,
)
