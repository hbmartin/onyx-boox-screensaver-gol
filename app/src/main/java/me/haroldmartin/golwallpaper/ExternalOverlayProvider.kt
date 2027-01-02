package me.haroldmartin.golwallpaper

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.net.toUri
import me.haroldmartin.golwallpaper.data.ParsedOverlayPush
import me.haroldmartin.golwallpaper.data.buildContextBundle
import me.haroldmartin.golwallpaper.data.buildResultBundle
import me.haroldmartin.golwallpaper.data.parseOverlayMetadataFromBundle
import me.haroldmartin.golwallpaper.data.parseOverlayMetadataFromUri
import me.haroldmartin.golwallpaper.data.readBoundedBytes
import me.haroldmartin.golwallpaper.data.readImageBytesFromBundle
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayWriteResult
import me.haroldmartin.golwallpaper.domain.calculateMaxContentDimensions
import me.haroldmartin.golwallpaper.domain.sanitizeSlotId
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.launch

private const val TAG = "ExternalOverlayProvider"
private const val CODE_CONTEXT = 1
private const val CODE_SLOTS = 2
private const val CODE_SLOT_ITEM = 3

private val CONTEXT_COLUMNS = arrayOf(
    ExternalOverlayContract.EXTRA_PROTOCOL_VERSION,
    ExternalOverlayContract.EXTRA_WIDTH,
    ExternalOverlayContract.EXTRA_HEIGHT,
    ExternalOverlayContract.EXTRA_BG_COLOR,
    ExternalOverlayContract.EXTRA_FG_COLOR,
    ExternalOverlayContract.EXTRA_IS_RANDOM_BG,
)

private val SLOT_COLUMNS = arrayOf(
    ExternalOverlayContract.COLUMN_SLOT_ID,
    ExternalOverlayContract.COLUMN_LABEL,
    ExternalOverlayContract.COLUMN_IS_ENABLED,
    ExternalOverlayContract.COLUMN_CORNER,
    ExternalOverlayContract.COLUMN_SIZE,
    ExternalOverlayContract.COLUMN_RENDER_MODE,
    ExternalOverlayContract.COLUMN_HAS_FRAME,
    ExternalOverlayContract.COLUMN_HAS_IMAGE,
    ExternalOverlayContract.COLUMN_UPDATED_AT_MILLIS,
    ExternalOverlayContract.COLUMN_EXPIRES_AT_MILLIS,
    ExternalOverlayContract.EXTRA_CARD_MAX_WIDTH,
    ExternalOverlayContract.EXTRA_CARD_MAX_HEIGHT,
)

/**
 * Exported [ContentProvider] allowing external Android apps and shell tools to push bitmap
 * overlays into GoL Screensaver's no-backup cache.
 *
 * Caller identity is verified via Binder UID so each package can only manage its own slots.
 * Reading overlay images back through this provider is rejected.
 */
@Suppress("TooManyFunctions")
class ExternalOverlayProvider : ContentProvider() {
    private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(ExternalOverlayContract.AUTHORITY, ExternalOverlayContract.PATH_CONTEXT, CODE_CONTEXT)
        addURI(ExternalOverlayContract.AUTHORITY, ExternalOverlayContract.PATH_SLOTS, CODE_SLOTS)
        addURI(
            ExternalOverlayContract.AUTHORITY,
            "${ExternalOverlayContract.PATH_SLOT}/*",
            CODE_SLOT_ITEM,
        )
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = when (uriMatcher.match(uri)) {
        CODE_CONTEXT -> "vnd.android.cursor.item/vnd.${ExternalOverlayContract.AUTHORITY}.context"
        CODE_SLOTS -> "vnd.android.cursor.dir/vnd.${ExternalOverlayContract.AUTHORITY}.slot"
        CODE_SLOT_ITEM -> "vnd.android.cursor.item/vnd.${ExternalOverlayContract.AUTHORITY}.slot"
        else -> null
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val appContext = requireAppContext()
        val caller = requireCallerPackage(appContext)
        AppContainer.init(appContext)
        return when (method) {
            ExternalOverlayContract.METHOD_PUT_OVERLAY -> handlePutOverlay(
                context = appContext,
                caller = caller,
                slotId = resolveSlotId(arg = arg, extras = extras),
                extras = extras,
            )
            ExternalOverlayContract.METHOD_CLEAR_OVERLAY -> handleClearOrRemove(
                context = appContext,
                caller = caller,
                slotId = resolveSlotId(arg = arg, extras = extras),
                shouldRemove = false,
            )
            ExternalOverlayContract.METHOD_REMOVE_OVERLAY -> handleClearOrRemove(
                context = appContext,
                caller = caller,
                slotId = resolveSlotId(arg = arg, extras = extras),
                shouldRemove = true,
            )
            ExternalOverlayContract.METHOD_GET_CONTEXT -> handleGetContext(
                context = appContext,
                caller = caller,
                slotId = resolveSlotId(arg = arg, extras = extras),
            )
            else -> buildResultBundle(
                isOk = false,
                status = ExternalOverlayContract.STATUS_ERROR,
                error = "Unknown method: $method",
            )
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val appContext = requireAppContext()
        val caller = requireCallerPackage(appContext)
        val slotId = validateWriteTarget(uri = uri, mode = mode)
        AppContainer.init(appContext)
        return openWritePipe(
            context = appContext,
            caller = caller,
            slotId = slotId,
            parsed = parseOverlayMetadataFromUri(uri),
        )
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val appContext = requireAppContext()
        val caller = requireCallerPackage(appContext)
        AppContainer.init(appContext)
        return when (uriMatcher.match(uri)) {
            CODE_CONTEXT -> queryContextCursor(appContext)
            CODE_SLOTS -> querySlotsCursor(
                context = appContext,
                overlays = AppContainer.externalOverlayStore.getOverlaysSnapshot()
                    .filter { overlay -> overlay.packageName == caller },
            )
            CODE_SLOT_ITEM -> querySingleSlotCursor(
                context = appContext,
                caller = caller,
                rawSlotId = uri.lastPathSegment,
            )
            else -> null
        }
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val appContext = requireAppContext()
        val caller = requireCallerPackage(appContext)
        val slotId = if (uriMatcher.match(uri) == CODE_SLOT_ITEM) {
            sanitizeSlotId(uri.lastPathSegment)
        } else {
            null
        }
        if (slotId == null) return 0
        AppContainer.init(appContext)
        val isEnabled = AppContainer.externalOverlayStore
            .getOverlay(packageName = caller, slotId = slotId)
            ?.isEnabled == true
        val isDeleted = AppContainer.externalOverlayStore.removeOverlay(
            packageName = caller,
            slotId = slotId,
        )
        if (isDeleted) {
            notifySlotChanged(context = appContext, slotId = slotId)
            if (isEnabled) {
                ExternalOverlayRedrawScheduler.requestRedraw(appContext)
            }
        }
        return if (isDeleted) 1 else 0
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private fun validateWriteTarget(uri: Uri, mode: String): String {
        val normalizedMode = mode.lowercase(Locale.ROOT)
        if (normalizedMode != "w" && normalizedMode != "wt") {
            throw SecurityException("Only write mode ('w' or 'wt') is supported for overlay slots")
        }
        val slotId = if (uriMatcher.match(uri) == CODE_SLOT_ITEM) {
            sanitizeSlotId(uri.lastPathSegment)
        } else {
            null
        }
        return slotId ?: throw FileNotFoundException("Unsupported or invalid overlay URI: $uri")
    }

    private fun handlePutOverlay(
        context: Context,
        caller: String,
        slotId: String?,
        extras: Bundle?,
    ): Bundle {
        val cleanSlotId = sanitizeSlotId(slotId)
        val imageBytes = cleanSlotId?.let {
            readImageBytesFromBundle(context = context, extras = extras)
        }
        return when {
            cleanSlotId == null -> buildResultBundle(
                isOk = false,
                status = ExternalOverlayContract.STATUS_ERROR,
                error = "Invalid or missing slot_id",
            )
            imageBytes == null -> buildResultBundle(
                isOk = false,
                status = ExternalOverlayContract.STATUS_ERROR,
                error = "Missing, unreadable, or oversized image payload",
            )
            else -> storeOverlayBytes(
                context = context,
                caller = caller,
                slotId = cleanSlotId,
                imageBytes = imageBytes,
                parsed = parseOverlayMetadataFromBundle(extras),
            )
        }
    }

    private fun storeOverlayBytes(
        context: Context,
        caller: String,
        slotId: String,
        imageBytes: ByteArray,
        parsed: ParsedOverlayPush,
    ): Bundle = when (
        val result = AppContainer.externalOverlayStore.upsertImage(
            packageName = caller,
            slotId = slotId,
            imageBytes = imageBytes,
            metadata = parsed.metadata,
        )
    ) {
        is OverlayWriteResult.Stored -> {
            notifySlotChanged(context = context, slotId = slotId)
            if (parsed.isRedrawRequested && result.overlay.isEnabled) {
                ExternalOverlayRedrawScheduler.requestRedraw(context)
            }
            buildResultBundle(
                isOk = true,
                status = if (result.overlay.isEnabled) {
                    ExternalOverlayContract.STATUS_STORED_ENABLED
                } else {
                    ExternalOverlayContract.STATUS_STORED_PENDING_APPROVAL
                },
            )
        }
        is OverlayWriteResult.Rejected -> {
            buildResultBundle(
                isOk = false,
                status = ExternalOverlayContract.STATUS_ERROR,
                error = result.reason,
            )
        }
    }

    private fun handleClearOrRemove(
        context: Context,
        caller: String,
        slotId: String?,
        shouldRemove: Boolean,
    ): Bundle {
        val cleanSlotId = sanitizeSlotId(slotId)
            ?: return buildResultBundle(
                isOk = false,
                status = ExternalOverlayContract.STATUS_ERROR,
                error = "Invalid or missing slot_id",
            )
        val isEnabled = AppContainer.externalOverlayStore
            .getOverlay(packageName = caller, slotId = cleanSlotId)
            ?.isEnabled == true
        val isChanged = if (shouldRemove) {
            AppContainer.externalOverlayStore.removeOverlay(packageName = caller, slotId = cleanSlotId)
        } else {
            AppContainer.externalOverlayStore.clearImage(packageName = caller, slotId = cleanSlotId)
        }
        if (isChanged) {
            notifySlotChanged(context = context, slotId = cleanSlotId)
            if (isEnabled) {
                ExternalOverlayRedrawScheduler.requestRedraw(context)
            }
        }
        val status = if (shouldRemove) {
            ExternalOverlayContract.STATUS_REMOVED
        } else {
            ExternalOverlayContract.STATUS_CLEARED
        }
        return buildResultBundle(isOk = isChanged, status = status)
    }

    private fun handleGetContext(
        context: Context,
        caller: String,
        slotId: String?,
    ): Bundle {
        val renderContext = AppContainer.overlayContextCache.getOrFallback(context)
        val overlay = sanitizeSlotId(slotId)?.let { cleanSlotId ->
            AppContainer.externalOverlayStore.getOverlay(packageName = caller, slotId = cleanSlotId)
        }
        return buildContextBundle(renderContext = renderContext, overlay = overlay)
    }

    private fun openWritePipe(
        context: Context,
        caller: String,
        slotId: String,
        parsed: ParsedOverlayPush,
    ): ParcelFileDescriptor {
        val pipe = try {
            ParcelFileDescriptor.createPipe()
        } catch (exception: IOException) {
            throw FileNotFoundException("Unable to open pipe").apply { initCause(exception) }
        }
        val readSide = pipe.getOrNull(0)
        val writeSide = pipe.getOrNull(1)
        if (readSide == null || writeSide == null) {
            readSide?.close()
            writeSide?.close()
            throw FileNotFoundException("Unable to allocate pipe descriptors")
        }
        AppContainer.ioScope.launch {
            val bytes = ParcelFileDescriptor.AutoCloseInputStream(readSide).use { input ->
                readBoundedBytes(input = input, maxBytes = ExternalOverlayContract.MAX_IMAGE_BYTES)
            }
            if (bytes != null) {
                storeOverlayBytes(
                    context = context,
                    caller = caller,
                    slotId = slotId,
                    imageBytes = bytes,
                    parsed = parsed,
                )
            } else {
                Log.w(TAG, "Rejected streamed overlay from $caller/$slotId: empty or oversized")
            }
        }
        return writeSide
    }

    private fun querySingleSlotCursor(
        context: Context,
        caller: String,
        rawSlotId: String?,
    ): Cursor {
        val slotId = sanitizeSlotId(rawSlotId) ?: return MatrixCursor(SLOT_COLUMNS)
        val overlay = AppContainer.externalOverlayStore.getOverlay(
            packageName = caller,
            slotId = slotId,
        )
        return querySlotsCursor(context = context, overlays = listOfNotNull(overlay))
    }

    private fun queryContextCursor(context: Context): Cursor {
        val renderContext = AppContainer.overlayContextCache.getOrFallback(context)
        return MatrixCursor(CONTEXT_COLUMNS).apply {
            addRow(
                arrayOf<Any?>(
                    ExternalOverlayContract.PROTOCOL_VERSION,
                    renderContext.width,
                    renderContext.height,
                    renderContext.backgroundColor,
                    renderContext.foregroundColor,
                    if (renderContext.isRandomBackground) 1 else 0,
                ),
            )
        }
    }

    private fun querySlotsCursor(context: Context, overlays: List<ExternalOverlay>): Cursor {
        val renderContext = AppContainer.overlayContextCache.getOrFallback(context)
        return MatrixCursor(SLOT_COLUMNS).apply {
            overlays.forEach { overlay ->
                val maxContent = calculateMaxContentDimensions(
                    bitmapWidth = renderContext.width,
                    bitmapHeight = renderContext.height,
                    size = overlay.size,
                    hasFrame = overlay.hasFrame,
                )
                addRow(
                    arrayOf<Any?>(
                        overlay.slotId,
                        overlay.label,
                        if (overlay.isEnabled) 1 else 0,
                        overlay.corner.name.lowercase(Locale.ROOT),
                        overlay.size.name.lowercase(Locale.ROOT),
                        overlay.renderMode.name.lowercase(Locale.ROOT),
                        if (overlay.hasFrame) 1 else 0,
                        if (overlay.hasImage) 1 else 0,
                        overlay.updatedAtMillis,
                        overlay.expiresAtMillis,
                        maxContent.width,
                        maxContent.height,
                    ),
                )
            }
        }
    }

    private fun requireAppContext(): Context =
        context?.applicationContext ?: error("ExternalOverlayProvider context unavailable")

    private fun requireCallerPackage(context: Context): String {
        val resolved = callingPackage?.takeIf(String::isNotBlank)
            ?: context.packageManager.getPackagesForUid(Binder.getCallingUid())?.firstOrNull()
        return resolved ?: throw SecurityException("Unable to verify calling package")
    }

    private fun resolveSlotId(arg: String?, extras: Bundle?): String? =
        arg?.takeIf(String::isNotBlank) ?: extras?.getString(ExternalOverlayContract.EXTRA_SLOT_ID)

    private fun notifySlotChanged(context: Context, slotId: String) {
        val uri = "${ExternalOverlayContract.CONTENT_URI}/${ExternalOverlayContract.PATH_SLOT}/$slotId".toUri()
        context.contentResolver.notifyChange(uri, null)
    }
}
