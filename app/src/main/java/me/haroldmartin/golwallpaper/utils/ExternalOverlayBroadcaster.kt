package me.haroldmartin.golwallpaper.utils

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.DiscoveredOverlayApp
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderContext
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.calculateMaxContentDimensions
import java.util.Locale

fun discoverExternalOverlayApps(context: Context): List<DiscoveredOverlayApp> {
    val queryIntent = Intent(ExternalOverlayContract.ACTION_REQUEST_OVERLAY_UPDATE)
    val receivers = queryOverlayReceivers(context.packageManager, queryIntent)
    return receivers
        .asSequence()
        .mapNotNull { resolveInfo -> resolveInfo.activityInfo?.packageName }
        .filter { pkg -> pkg != context.packageName }
        .distinct()
        .map { pkg ->
            DiscoveredOverlayApp(
                packageName = pkg,
                displayName = resolveAppLabel(context = context, packageName = pkg),
            )
        }
        .sortedBy { app -> app.displayName.lowercase(Locale.ROOT) }
        .toList()
}

fun resolveAppLabel(context: Context, packageName: String): String = try {
    val appInfo = getApplicationInfoCompat(context.packageManager, packageName)
    context.packageManager.getApplicationLabel(appInfo).toString().ifBlank { packageName }
} catch (_: PackageManager.NameNotFoundException) {
    packageName
}

fun requestOverlayUpdate(
    context: Context,
    overlay: ExternalOverlay,
    renderContext: OverlayRenderContext,
) {
    sendOverlayUpdateBroadcast(
        context = context,
        packageName = overlay.packageName,
        slotId = overlay.slotId,
        corner = overlay.corner,
        size = overlay.size,
        hasFrame = overlay.hasFrame,
        renderContext = renderContext,
    )
}

fun requestAppOverlayUpdate(
    context: Context,
    packageName: String,
    renderContext: OverlayRenderContext,
) {
    sendOverlayUpdateBroadcast(
        context = context,
        packageName = packageName,
        slotId = null,
        corner = OverlayCorner.TOP_LEFT,
        size = OverlaySize.MEDIUM,
        hasFrame = true,
        renderContext = renderContext,
    )
}

fun requestEnabledOverlayUpdates(
    context: Context,
    overlays: List<ExternalOverlay>,
    renderContext: OverlayRenderContext,
) {
    overlays
        .filter(ExternalOverlay::isEnabled)
        .forEach { overlay ->
            requestOverlayUpdate(
                context = context,
                overlay = overlay,
                renderContext = renderContext,
            )
        }
}

@Suppress("DEPRECATION")
private fun queryOverlayReceivers(
    packageManager: PackageManager,
    intent: Intent,
): List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    packageManager.queryBroadcastReceivers(intent, PackageManager.ResolveInfoFlags.of(0L))
} else {
    packageManager.queryBroadcastReceivers(intent, 0)
}

@Suppress("DEPRECATION")
private fun getApplicationInfoCompat(
    packageManager: PackageManager,
    packageName: String,
): ApplicationInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
} else {
    packageManager.getApplicationInfo(packageName, 0)
}

@Suppress("LongParameterList")
private fun sendOverlayUpdateBroadcast(
    context: Context,
    packageName: String,
    slotId: String?,
    corner: OverlayCorner,
    size: OverlaySize,
    hasFrame: Boolean,
    renderContext: OverlayRenderContext,
) {
    val maxContent = calculateMaxContentDimensions(
        bitmapWidth = renderContext.width,
        bitmapHeight = renderContext.height,
        size = size,
        hasFrame = hasFrame,
    )
    val intent = Intent(ExternalOverlayContract.ACTION_REQUEST_OVERLAY_UPDATE)
        .setPackage(packageName)
        .putExtra(ExternalOverlayContract.EXTRA_PROTOCOL_VERSION, ExternalOverlayContract.PROTOCOL_VERSION)
        .putExtra(ExternalOverlayContract.EXTRA_WIDTH, renderContext.width)
        .putExtra(ExternalOverlayContract.EXTRA_HEIGHT, renderContext.height)
        .putExtra(ExternalOverlayContract.EXTRA_CARD_MAX_WIDTH, maxContent.width)
        .putExtra(ExternalOverlayContract.EXTRA_CARD_MAX_HEIGHT, maxContent.height)
        .putExtra(ExternalOverlayContract.EXTRA_BG_COLOR, renderContext.backgroundColor)
        .putExtra(ExternalOverlayContract.EXTRA_FG_COLOR, renderContext.foregroundColor)
        .putExtra(ExternalOverlayContract.EXTRA_IS_RANDOM_BG, renderContext.isRandomBackground)
        .putExtra(ExternalOverlayContract.EXTRA_CORNER, corner.name.lowercase(Locale.ROOT))
        .putExtra(ExternalOverlayContract.EXTRA_SIZE, size.name.lowercase(Locale.ROOT))
        .apply {
            if (slotId != null) {
                putExtra(ExternalOverlayContract.EXTRA_SLOT_ID, slotId)
            }
        }
    context.sendBroadcast(intent)
}
