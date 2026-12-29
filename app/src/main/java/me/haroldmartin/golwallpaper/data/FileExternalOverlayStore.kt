package me.haroldmartin.golwallpaper.data

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.ExternalOverlaySettingsUpdate
import me.haroldmartin.golwallpaper.domain.ExternalOverlayStore
import me.haroldmartin.golwallpaper.domain.IncomingOverlayMetadata
import me.haroldmartin.golwallpaper.domain.IncomingOverlayPush
import me.haroldmartin.golwallpaper.domain.OverlayImageValidator
import me.haroldmartin.golwallpaper.domain.OverlayWriteResult
import me.haroldmartin.golwallpaper.domain.isExpired
import me.haroldmartin.golwallpaper.domain.mergeIncomingOverlay
import me.haroldmartin.golwallpaper.domain.sanitizeSlotId
import me.haroldmartin.golwallpaper.domain.storageId
import java.io.File
import java.io.IOException
import java.time.Clock
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val OVERLAYS_DIR_NAME = "external_overlays"
private const val METADATA_FILE_NAME = "metadata.json"

class FileExternalOverlayStore(
    baseDir: File,
    private val imageValidator: OverlayImageValidator,
    private val clock: Clock = Clock.systemUTC(),
) : ExternalOverlayStore {
    private val rootDir = File(baseDir, OVERLAYS_DIR_NAME)
    private val metadataFile = File(rootDir, METADATA_FILE_NAME)
    private val lock = ReentrantLock()
    private val _overlays = MutableStateFlow<List<ExternalOverlay>>(emptyList())
    override val overlays: StateFlow<List<ExternalOverlay>> = _overlays.asStateFlow()

    @Suppress("AvoidVarsExceptWithDelegate")
    private var isLoaded = false

    override fun getOverlaysSnapshot(): List<ExternalOverlay> = lock.withLock {
        ensureLoadedLocked()
        _overlays.value
    }

    override fun getOverlay(packageName: String, slotId: String): ExternalOverlay? {
        val cleanSlotId = sanitizeSlotId(slotId) ?: return null
        return getOverlaysSnapshot().firstOrNull { overlay ->
            overlay.packageName == packageName && overlay.slotId == cleanSlotId
        }
    }

    override fun upsertImage(
        packageName: String,
        slotId: String,
        imageBytes: ByteArray,
        metadata: IncomingOverlayMetadata,
    ): OverlayWriteResult {
        val cleanSlotId = sanitizeSlotId(slotId)
        val isWithinSize = imageBytes.isNotEmpty() &&
            imageBytes.size <= ExternalOverlayContract.MAX_IMAGE_BYTES
        val dimensions = if (cleanSlotId != null && isWithinSize) {
            imageValidator.validate(imageBytes)
        } else {
            null
        }
        return when {
            cleanSlotId == null -> OverlayWriteResult.Rejected("Invalid slot_id")
            !isWithinSize -> OverlayWriteResult.Rejected("Image exceeds size limit or is empty")
            dimensions == null -> OverlayWriteResult.Rejected("Unsupported or oversized image")
            else -> storeValidatedImage(
                push = IncomingOverlayPush(
                    packageName = packageName,
                    slotId = cleanSlotId,
                    dimensions = dimensions,
                    metadata = metadata,
                ),
                imageBytes = imageBytes,
            )
        }
    }

    override fun clearImage(packageName: String, slotId: String): Boolean {
        val cleanSlotId = sanitizeSlotId(slotId) ?: return false
        return lock.withLock {
            ensureLoadedLocked()
            val current = _overlays.value
            val existing = current.firstOrNull { overlay ->
                overlay.packageName == packageName && overlay.slotId == cleanSlotId
            }
            if (existing == null) {
                false
            } else {
                overlayImageFile(rootDir = rootDir, packageName = packageName, slotId = cleanSlotId).delete()
                val cleared = existing.copy(
                    hasImage = false,
                    imageWidth = 0,
                    imageHeight = 0,
                    expiresAtMillis = null,
                    updatedAtMillis = clock.millis(),
                    contentVersion = existing.contentVersion + 1L,
                )
                persistMetadataLocked(replaceOverlayInList(current = current, updated = cleared))
            }
        }
    }

    override fun removeOverlay(packageName: String, slotId: String): Boolean {
        val cleanSlotId = sanitizeSlotId(slotId) ?: return false
        return lock.withLock {
            ensureLoadedLocked()
            val current = _overlays.value
            val remaining = current.filterNot { overlay ->
                overlay.packageName == packageName && overlay.slotId == cleanSlotId
            }
            if (remaining.size == current.size) {
                false
            } else {
                overlayImageFile(rootDir = rootDir, packageName = packageName, slotId = cleanSlotId).delete()
                persistMetadataLocked(remaining)
            }
        }
    }

    override fun updateSettings(
        packageName: String,
        slotId: String,
        settings: ExternalOverlaySettingsUpdate,
    ): ExternalOverlay? {
        val cleanSlotId = sanitizeSlotId(slotId) ?: return null
        return lock.withLock {
            ensureLoadedLocked()
            val current = _overlays.value
            val existing = current.firstOrNull { overlay ->
                overlay.packageName == packageName && overlay.slotId == cleanSlotId
            } ?: return@withLock null
            val updated = existing.copy(
                isEnabled = settings.isEnabled,
                corner = settings.corner,
                size = settings.size,
                renderMode = settings.renderMode,
                hasFrame = settings.hasFrame,
            )
            if (persistMetadataLocked(replaceOverlayInList(current, updated))) updated else null
        }
    }

    override fun imageFileFor(packageName: String, slotId: String): File? {
        val cleanSlotId = sanitizeSlotId(slotId) ?: return null
        val file = overlayImageFile(rootDir = rootDir, packageName = packageName, slotId = cleanSlotId)
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    fun pruneExpiredImages(): List<ExternalOverlay> = lock.withLock {
        ensureLoadedLocked()
        val nowMillis = clock.millis()
        val current = _overlays.value
        val hasExpiredWithImage = current.any { overlay ->
            overlay.hasImage && overlay.isExpired(nowMillis)
        }
        if (!hasExpiredWithImage) return@withLock current
        val updated = current.map { overlay ->
            if (overlay.hasImage && overlay.isExpired(nowMillis)) {
                overlayImageFile(
                    rootDir = rootDir,
                    packageName = overlay.packageName,
                    slotId = overlay.slotId,
                ).delete()
                overlay.copy(
                    hasImage = false,
                    imageWidth = 0,
                    imageHeight = 0,
                    contentVersion = overlay.contentVersion + 1L,
                )
            } else {
                overlay
            }
        }
        persistMetadataLocked(updated)
        _overlays.value
    }

    private fun storeValidatedImage(
        push: IncomingOverlayPush,
        imageBytes: ByteArray,
    ): OverlayWriteResult = lock.withLock {
        ensureLoadedLocked()
        val current = _overlays.value
        val existing = current.firstOrNull { overlay ->
            overlay.packageName == push.packageName && overlay.slotId == push.slotId
        }
        val limitError = checkOverlaySlotCapacity(
            current = current,
            existing = existing,
            packageName = push.packageName,
        )
        if (limitError != null) {
            OverlayWriteResult.Rejected(limitError)
        } else {
            val merged = mergeIncomingOverlay(
                existing = existing,
                push = push,
                nowMillis = clock.millis(),
            )
            val targetFile = overlayImageFile(
                rootDir = rootDir,
                packageName = merged.packageName,
                slotId = merged.slotId,
            )
            val isImageWritten = writeOverlayFileAtomically(file = targetFile, bytes = imageBytes)
            val updatedList = replaceOverlayInList(current = current, updated = merged)
            when {
                !isImageWritten -> OverlayWriteResult.Rejected("Failed to persist overlay image")
                persistMetadataLocked(updatedList) -> OverlayWriteResult.Stored(merged)
                else -> OverlayWriteResult.Rejected("Failed to persist overlay metadata")
            }
        }
    }

    private fun ensureLoadedLocked() {
        if (isLoaded) return
        val decoded = if (metadataFile.isFile) {
            try {
                ExternalOverlaySerializer.decode(metadataFile.readText(Charsets.UTF_8))
            } catch (_: IOException) {
                emptyList()
            }
        } else {
            emptyList()
        }
        val reconciled = decoded.map { overlay ->
            val hasFile = overlayImageFile(
                rootDir = rootDir,
                packageName = overlay.packageName,
                slotId = overlay.slotId,
            ).isFile
            if (overlay.hasImage && !hasFile) overlay.copy(hasImage = false) else overlay
        }.sortedBy(ExternalOverlay::storageId)
        _overlays.value = reconciled
        isLoaded = true
    }

    private fun persistMetadataLocked(updated: List<ExternalOverlay>): Boolean {
        val sorted = updated.sortedBy(ExternalOverlay::storageId)
        val encoded = ExternalOverlaySerializer.encode(sorted).toByteArray(Charsets.UTF_8)
        val isWritten = writeOverlayFileAtomically(file = metadataFile, bytes = encoded)
        if (isWritten) {
            _overlays.value = sorted
        }
        return isWritten
    }
}
