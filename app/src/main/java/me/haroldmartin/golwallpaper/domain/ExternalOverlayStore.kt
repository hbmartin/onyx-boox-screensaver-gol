package me.haroldmartin.golwallpaper.domain

import java.io.File
import kotlinx.coroutines.flow.StateFlow

fun interface OverlayImageValidator {
    fun validate(bytes: ByteArray): OverlayImageDimensions?
}

interface ExternalOverlayStore {
    val overlays: StateFlow<List<ExternalOverlay>>

    fun getOverlaysSnapshot(): List<ExternalOverlay>

    fun getOverlay(packageName: String, slotId: String): ExternalOverlay?

    fun upsertImage(
        packageName: String,
        slotId: String,
        imageBytes: ByteArray,
        metadata: IncomingOverlayMetadata,
    ): OverlayWriteResult

    fun clearImage(packageName: String, slotId: String): Boolean

    fun removeOverlay(packageName: String, slotId: String): Boolean

    fun updateSettings(
        packageName: String,
        slotId: String,
        settings: ExternalOverlaySettingsUpdate,
    ): ExternalOverlay?

    fun imageFileFor(packageName: String, slotId: String): File?
}
