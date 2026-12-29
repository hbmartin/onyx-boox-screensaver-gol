package me.haroldmartin.golwallpaper

import android.graphics.Bitmap
import me.haroldmartin.golwallpaper.data.FileExternalOverlayStore
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.calculateMaxContentDimensions
import me.haroldmartin.golwallpaper.domain.isRenderable
import me.haroldmartin.golwallpaper.domain.storageId
import me.haroldmartin.golwallpaper.utils.ExternalOverlayBitmap
import me.haroldmartin.golwallpaper.utils.Resolution
import me.haroldmartin.golwallpaper.utils.decodeExternalOverlayBitmap
import me.haroldmartin.golwallpaper.utils.height
import me.haroldmartin.golwallpaper.utils.width

internal data class PreviewOverlayCacheKey(
    val storageId: String,
    val contentVersion: Long,
    val targetWidth: Int,
    val targetHeight: Int,
)

internal data class CachedOverlayEntry(
    val key: PreviewOverlayCacheKey,
    val bitmap: Bitmap,
    val corner: OverlayCorner,
    val size: OverlaySize,
    val renderMode: OverlayRenderMode,
    val hasFrame: Boolean,
)

internal data class PreparedOverlaySync(
    val nextEntries: List<CachedOverlayEntry>,
    val newlyDecodedBitmaps: List<Bitmap>,
)

/**
 * Caches decoded external overlay bitmaps across full-screen preview playback ticks so playing
 * the Game of Life preview does not re-decode PNG/WebP files from disk on every frame.
 *
 * Call [prepareSync] on an IO dispatcher, then cancel and join any in-flight preview render before
 * calling [commitSync] or [clear] so recycled bitmaps are never drawn concurrently.
 */
internal class PreviewExternalOverlayCache(
    private val store: FileExternalOverlayStore,
) {
    private val lock = Any()

    @Suppress("AvoidVarsExceptWithDelegate")
    private var entries: List<CachedOverlayEntry> = emptyList()

    fun prepareSync(
        overlays: List<ExternalOverlay>,
        resolution: Resolution,
        nowMillis: Long = System.currentTimeMillis(),
    ): PreparedOverlaySync {
        val active = overlays.filter { overlay -> overlay.isRenderable(nowMillis) }
        val previousByKey = synchronized(lock) { entries }.associateBy(CachedOverlayEntry::key)
        val resolved = active.mapNotNull { overlay ->
            resolveEntry(
                overlay = overlay,
                resolution = resolution,
                previousByKey = previousByKey,
            )
        }
        return PreparedOverlaySync(
            nextEntries = resolved.map(ResolvedEntry::entry),
            newlyDecodedBitmaps = resolved
                .filter(ResolvedEntry::isNewlyDecoded)
                .map { item -> item.entry.bitmap },
        )
    }

    fun commitSync(prepared: PreparedOverlaySync) {
        val retainedBitmaps = prepared.nextEntries.map(CachedOverlayEntry::bitmap).toSet()
        val previous = synchronized(lock) {
            val current = entries
            entries = prepared.nextEntries
            current
        }
        previous
            .map(CachedOverlayEntry::bitmap)
            .filterNot { bitmap -> bitmap in retainedBitmaps }
            .forEach(Bitmap::recycle)
    }

    fun discardPrepared(prepared: PreparedOverlaySync) {
        prepared.newlyDecodedBitmaps.forEach(Bitmap::recycle)
    }

    fun snapshot(): List<ExternalOverlayBitmap> = synchronized(lock) {
        entries
            .filterNot { entry -> entry.bitmap.isRecycled }
            .map { entry ->
                ExternalOverlayBitmap(
                    bitmap = entry.bitmap,
                    corner = entry.corner,
                    size = entry.size,
                    renderMode = entry.renderMode,
                    hasFrame = entry.hasFrame,
                )
            }
    }

    fun clear() {
        val toRecycle = synchronized(lock) {
            val current = entries
            entries = emptyList()
            current
        }
        toRecycle.forEach { entry -> entry.bitmap.recycle() }
    }

    private fun resolveEntry(
        overlay: ExternalOverlay,
        resolution: Resolution,
        previousByKey: Map<PreviewOverlayCacheKey, CachedOverlayEntry>,
    ): ResolvedEntry? {
        val maxContent = calculateMaxContentDimensions(
            bitmapWidth = resolution.width,
            bitmapHeight = resolution.height,
            size = overlay.size,
            hasFrame = overlay.hasFrame,
        )
        val key = PreviewOverlayCacheKey(
            storageId = overlay.storageId(),
            contentVersion = overlay.contentVersion,
            targetWidth = maxContent.width,
            targetHeight = maxContent.height,
        )
        val reused = previousByKey[key]?.takeIf { entry -> !entry.bitmap.isRecycled }
        val bitmap = reused?.bitmap
            ?: store.imageFileFor(packageName = overlay.packageName, slotId = overlay.slotId)
                ?.let { file ->
                    decodeExternalOverlayBitmap(
                        file = file,
                        maxWidth = maxContent.width,
                        maxHeight = maxContent.height,
                    )
                }
        return bitmap?.let { resolvedBitmap ->
            ResolvedEntry(
                entry = CachedOverlayEntry(
                    key = key,
                    bitmap = resolvedBitmap,
                    corner = overlay.corner,
                    size = overlay.size,
                    renderMode = overlay.renderMode,
                    hasFrame = overlay.hasFrame,
                ),
                isNewlyDecoded = reused == null,
            )
        }
    }
}

private data class ResolvedEntry(
    val entry: CachedOverlayEntry,
    val isNewlyDecoded: Boolean,
)
