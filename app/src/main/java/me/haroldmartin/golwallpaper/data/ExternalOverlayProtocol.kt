package me.haroldmartin.golwallpaper.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import androidx.core.os.BundleCompat
import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.IncomingOverlayMetadata
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderContext
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.calculateMaxContentDimensions
import me.haroldmartin.golwallpaper.domain.parseOverlayCorner
import me.haroldmartin.golwallpaper.domain.parseOverlayRenderMode
import me.haroldmartin.golwallpaper.domain.parseOverlaySize
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale

private const val STREAM_BUFFER_SIZE = 16 * 1024

internal data class ParsedOverlayPush(
    val metadata: IncomingOverlayMetadata,
    val isRedrawRequested: Boolean,
)

internal fun parseOverlayMetadataFromBundle(extras: Bundle?): ParsedOverlayPush {
    val hasFrame = if (extras != null && extras.containsKey(ExternalOverlayContract.EXTRA_SHOW_FRAME)) {
        extras.getBoolean(ExternalOverlayContract.EXTRA_SHOW_FRAME)
    } else {
        null
    }
    val ttlMillis = if (extras != null && extras.containsKey(ExternalOverlayContract.EXTRA_TTL_MILLIS)) {
        extras.getLong(ExternalOverlayContract.EXTRA_TTL_MILLIS)
    } else {
        null
    }
    return ParsedOverlayPush(
        metadata = IncomingOverlayMetadata(
            label = extras?.getString(ExternalOverlayContract.EXTRA_LABEL),
            preferredCorner = parseOverlayCorner(extras?.getString(ExternalOverlayContract.EXTRA_CORNER)),
            preferredSize = parseOverlaySize(extras?.getString(ExternalOverlayContract.EXTRA_SIZE)),
            preferredRenderMode = parseOverlayRenderMode(
                extras?.getString(ExternalOverlayContract.EXTRA_RENDER_MODE),
            ),
            hasFrameHint = hasFrame,
            ttlMillis = ttlMillis,
        ),
        isRedrawRequested = extras?.getBoolean(
            ExternalOverlayContract.EXTRA_TRIGGER_REDRAW,
            false,
        ) == true,
    )
}

internal fun parseOverlayMetadataFromUri(uri: Uri): ParsedOverlayPush = ParsedOverlayPush(
    metadata = IncomingOverlayMetadata(
        label = uri.getQueryParameter(ExternalOverlayContract.QUERY_LABEL),
        preferredCorner = parseOverlayCorner(uri.getQueryParameter(ExternalOverlayContract.QUERY_CORNER)),
        preferredSize = parseOverlaySize(uri.getQueryParameter(ExternalOverlayContract.QUERY_SIZE)),
        preferredRenderMode = parseOverlayRenderMode(
            uri.getQueryParameter(ExternalOverlayContract.QUERY_MODE),
        ),
        hasFrameHint = uri.getQueryParameter(ExternalOverlayContract.QUERY_FRAME)?.toBooleanStrictOrNull(),
        ttlMillis = uri.getQueryParameter(ExternalOverlayContract.QUERY_TTL_MS)?.toLongOrNull(),
    ),
    isRedrawRequested = uri.getQueryParameter(ExternalOverlayContract.QUERY_REDRAW)
        ?.toBooleanStrictOrNull() == true,
)

internal fun readImageBytesFromBundle(
    context: Context,
    extras: Bundle?,
): ByteArray? {
    if (extras == null) return null
    val fd = BundleCompat.getParcelable(
        extras,
        ExternalOverlayContract.EXTRA_IMAGE_FD,
        ParcelFileDescriptor::class.java,
    )
    val uri = if (fd == null) extractImageUri(extras) else null
    return when {
        fd != null -> readFromParcelFileDescriptor(fd)
        uri != null -> readFromContentUri(context = context, uri = uri)
        else -> extras.getByteArray(ExternalOverlayContract.EXTRA_IMAGE_BYTES)?.takeIf { bytes ->
            bytes.isNotEmpty() && bytes.size <= ExternalOverlayContract.MAX_INLINE_BYTES
        }
    }
}

@Suppress("AvoidVarsExceptWithDelegate")
internal fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(STREAM_BUFFER_SIZE)
    var total = 0
    return try {
        while (true) {
            val count = input.read(buffer)
            if (count <= 0) break
            total += count
            if (total > maxBytes) return null
            output.write(buffer, 0, count)
        }
        output.toByteArray().takeIf(ByteArray::isNotEmpty)
    } catch (_: IOException) {
        null
    }
}

internal fun buildContextBundle(
    renderContext: OverlayRenderContext,
    overlay: ExternalOverlay?,
): Bundle {
    val size = overlay?.size ?: OverlaySize.MEDIUM
    val corner = overlay?.corner ?: OverlayCorner.TOP_LEFT
    val hasFrame = overlay?.hasFrame ?: true
    val maxContent = calculateMaxContentDimensions(
        bitmapWidth = renderContext.width,
        bitmapHeight = renderContext.height,
        size = size,
        hasFrame = hasFrame,
    )
    return Bundle().apply {
        putBoolean(ExternalOverlayContract.EXTRA_OK, true)
        putInt(ExternalOverlayContract.EXTRA_PROTOCOL_VERSION, ExternalOverlayContract.PROTOCOL_VERSION)
        putInt(ExternalOverlayContract.EXTRA_WIDTH, renderContext.width)
        putInt(ExternalOverlayContract.EXTRA_HEIGHT, renderContext.height)
        putInt(ExternalOverlayContract.EXTRA_BG_COLOR, renderContext.backgroundColor)
        putInt(ExternalOverlayContract.EXTRA_FG_COLOR, renderContext.foregroundColor)
        putBoolean(ExternalOverlayContract.EXTRA_IS_RANDOM_BG, renderContext.isRandomBackground)
        putInt(ExternalOverlayContract.EXTRA_CARD_MAX_WIDTH, maxContent.width)
        putInt(ExternalOverlayContract.EXTRA_CARD_MAX_HEIGHT, maxContent.height)
        putString(ExternalOverlayContract.EXTRA_CORNER, corner.name.lowercase(Locale.ROOT))
        putString(ExternalOverlayContract.EXTRA_SIZE, size.name.lowercase(Locale.ROOT))
        if (overlay != null) {
            putBoolean(ExternalOverlayContract.EXTRA_IS_ENABLED, overlay.isEnabled)
            putString(ExternalOverlayContract.EXTRA_SLOT_ID, overlay.slotId)
        }
    }
}

internal fun buildResultBundle(
    isOk: Boolean,
    status: String,
    error: String? = null,
): Bundle = Bundle().apply {
    putBoolean(ExternalOverlayContract.EXTRA_OK, isOk)
    putString(ExternalOverlayContract.EXTRA_STATUS, status)
    if (error != null) {
        putString(ExternalOverlayContract.EXTRA_ERROR, error)
    }
}

private fun extractImageUri(extras: Bundle): Uri? =
    BundleCompat.getParcelable(
        extras,
        ExternalOverlayContract.EXTRA_IMAGE_URI,
        Uri::class.java,
    ) ?: extras.getString(ExternalOverlayContract.EXTRA_IMAGE_URI)?.takeIf(String::isNotBlank)?.toUri()

private fun readFromParcelFileDescriptor(fd: ParcelFileDescriptor): ByteArray? =
    ParcelFileDescriptor.AutoCloseInputStream(fd).use { stream ->
        readBoundedBytes(input = stream, maxBytes = ExternalOverlayContract.MAX_IMAGE_BYTES)
    }

private fun readFromContentUri(context: Context, uri: Uri): ByteArray? {
    val isAllowedContentUri = uri.scheme == ContentResolver.SCHEME_CONTENT &&
        uri.authority != ExternalOverlayContract.AUTHORITY &&
        context.checkUriPermission(
            uri,
            Binder.getCallingPid(),
            Binder.getCallingUid(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        ) == PackageManager.PERMISSION_GRANTED
    if (!isAllowedContentUri) return null
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            readBoundedBytes(input = stream, maxBytes = ExternalOverlayContract.MAX_IMAGE_BYTES)
        }
    } catch (_: SecurityException) {
        null
    } catch (_: IOException) {
        null
    }
}
