package me.haroldmartin.golwallpaper

import me.haroldmartin.golwallpaper.domain.DiscoveredOverlayApp

data class ExternalOverlaysUiState(
    val discoveredApps: List<DiscoveredOverlayApp> = emptyList(),
    val appLabels: Map<String, String> = emptyMap(),
)
