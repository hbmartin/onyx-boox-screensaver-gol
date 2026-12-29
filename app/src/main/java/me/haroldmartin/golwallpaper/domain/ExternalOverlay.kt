package me.haroldmartin.golwallpaper.domain

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import java.util.Locale

private const val MAX_SLOT_ID_LENGTH = 64
private const val MAX_LABEL_LENGTH = 64
private val VALID_SLOT_ID_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")
private val WHITESPACE_REGEX = Regex("\\s+")

enum class OverlayRenderMode {
    RGBA,
    ALPHA_MASK,
}

data class OverlayImageDimensions(
    val width: Int,
    val height: Int,
)

data class DiscoveredOverlayApp(
    val packageName: String,
    val displayName: String,
)

data class ExternalOverlay(
    val packageName: String,
    val slotId: String,
    val label: String,
    val isEnabled: Boolean = false,
    val corner: OverlayCorner = OverlayCorner.TOP_LEFT,
    val size: OverlaySize = OverlaySize.MEDIUM,
    val renderMode: OverlayRenderMode = OverlayRenderMode.RGBA,
    val hasFrame: Boolean = true,
    val updatedAtMillis: Long = 0L,
    val expiresAtMillis: Long? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val hasImage: Boolean = false,
    val contentVersion: Long = 0L,
)

data class IncomingOverlayMetadata(
    val label: String? = null,
    val preferredCorner: OverlayCorner? = null,
    val preferredSize: OverlaySize? = null,
    val preferredRenderMode: OverlayRenderMode? = null,
    val hasFrameHint: Boolean? = null,
    val ttlMillis: Long? = null,
)

data class IncomingOverlayPush(
    val packageName: String,
    val slotId: String,
    val dimensions: OverlayImageDimensions,
    val metadata: IncomingOverlayMetadata,
)

data class ExternalOverlaySettingsUpdate(
    val isEnabled: Boolean,
    val corner: OverlayCorner,
    val size: OverlaySize,
    val renderMode: OverlayRenderMode,
    val hasFrame: Boolean,
)

data class OverlayRenderContext(
    val width: Int,
    val height: Int,
    val backgroundColor: Int,
    val foregroundColor: Int,
    val isRandomBackground: Boolean,
)

sealed interface OverlayWriteResult {
    data class Stored(val overlay: ExternalOverlay) : OverlayWriteResult
    data class Rejected(val reason: String) : OverlayWriteResult
}

fun ExternalOverlay.storageId(): String = "$packageName:$slotId"

fun ExternalOverlay.isExpired(nowMillis: Long): Boolean =
    expiresAtMillis != null && nowMillis >= expiresAtMillis

fun ExternalOverlay.isRenderable(nowMillis: Long): Boolean =
    isEnabled && hasImage && !isExpired(nowMillis)

fun sanitizeSlotId(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    val isValid = trimmed.length in 1..MAX_SLOT_ID_LENGTH &&
        trimmed != "." &&
        trimmed != ".." &&
        VALID_SLOT_ID_REGEX.matches(trimmed)
    return if (isValid) trimmed else null
}

fun sanitizeOverlayLabel(raw: String?, fallback: String): String {
    val cleaned = raw
        .orEmpty()
        .replace(WHITESPACE_REGEX, " ")
        .trim()
        .take(MAX_LABEL_LENGTH)
    return cleaned.ifEmpty { fallback.take(MAX_LABEL_LENGTH) }
}

fun computeExpirationMillis(nowMillis: Long, ttlMillis: Long?): Long? =
    if (ttlMillis == null || ttlMillis <= 0L) {
        null
    } else {
        nowMillis + ttlMillis.coerceAtMost(ExternalOverlayContract.MAX_TTL_MILLIS)
    }

fun mergeIncomingOverlay(
    existing: ExternalOverlay?,
    push: IncomingOverlayPush,
    nowMillis: Long,
): ExternalOverlay {
    val expiresAt = computeExpirationMillis(
        nowMillis = nowMillis,
        ttlMillis = push.metadata.ttlMillis,
    )
    val sanitizedLabel = sanitizeOverlayLabel(
        raw = push.metadata.label,
        fallback = existing?.label ?: push.slotId,
    )
    return if (existing == null) {
        ExternalOverlay(
            packageName = push.packageName,
            slotId = push.slotId,
            label = sanitizedLabel,
            isEnabled = false,
            corner = push.metadata.preferredCorner ?: OverlayCorner.TOP_LEFT,
            size = push.metadata.preferredSize ?: OverlaySize.MEDIUM,
            renderMode = push.metadata.preferredRenderMode ?: OverlayRenderMode.RGBA,
            hasFrame = push.metadata.hasFrameHint ?: true,
            updatedAtMillis = nowMillis,
            expiresAtMillis = expiresAt,
            imageWidth = push.dimensions.width,
            imageHeight = push.dimensions.height,
            hasImage = true,
            contentVersion = 1L,
        )
    } else {
        existing.copy(
            label = sanitizedLabel,
            updatedAtMillis = nowMillis,
            expiresAtMillis = expiresAt,
            imageWidth = push.dimensions.width,
            imageHeight = push.dimensions.height,
            hasImage = true,
            contentVersion = existing.contentVersion + 1L,
        )
    }
}

fun parseOverlayRenderMode(raw: String?): OverlayRenderMode? =
    when (raw?.run { trim().lowercase(Locale.ROOT) }) {
        ExternalOverlayContract.RENDER_MODE_RGBA -> OverlayRenderMode.RGBA
        ExternalOverlayContract.RENDER_MODE_ALPHA_MASK -> OverlayRenderMode.ALPHA_MASK
        else -> null
    }

fun parseOverlayCorner(raw: String?): OverlayCorner? =
    when (raw?.run { trim().lowercase(Locale.ROOT) }) {
        ExternalOverlayContract.CORNER_TOP_LEFT -> OverlayCorner.TOP_LEFT
        ExternalOverlayContract.CORNER_TOP_RIGHT -> OverlayCorner.TOP_RIGHT
        ExternalOverlayContract.CORNER_BOTTOM_LEFT -> OverlayCorner.BOTTOM_LEFT
        ExternalOverlayContract.CORNER_BOTTOM_RIGHT -> OverlayCorner.BOTTOM_RIGHT
        else -> null
    }

fun parseOverlaySize(raw: String?): OverlaySize? =
    when (raw?.run { trim().lowercase(Locale.ROOT) }) {
        ExternalOverlayContract.SIZE_SMALL -> OverlaySize.SMALL
        ExternalOverlayContract.SIZE_MEDIUM -> OverlaySize.MEDIUM
        ExternalOverlayContract.SIZE_LARGE -> OverlaySize.LARGE
        else -> null
    }
