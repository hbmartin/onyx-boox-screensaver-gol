package me.haroldmartin.golwallpaper.data

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.storageId
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

private const val IMAGE_EXTENSION = ".img"
private const val TEMP_EXTENSION = ".tmp"
private const val HEX_FORMAT = "%02x"

internal fun overlayImageFile(rootDir: File, packageName: String, slotId: String): File =
    File(rootDir, "${hashOverlayKey(packageName, slotId)}$IMAGE_EXTENSION")

internal fun writeOverlayFileAtomically(file: File, bytes: ByteArray): Boolean = try {
    val parent = file.parentFile
    if (parent != null && !parent.exists()) {
        parent.mkdirs()
    }
    val tempFile = File(file.parentFile, "${file.name}$TEMP_EXTENSION")
    tempFile.writeBytes(bytes)
    if (!tempFile.renameTo(file)) {
        file.writeBytes(bytes)
        tempFile.delete()
    }
    true
} catch (_: IOException) {
    false
}

internal fun replaceOverlayInList(
    current: List<ExternalOverlay>,
    updated: ExternalOverlay,
): List<ExternalOverlay> =
    current.filterNot { overlay -> overlay.storageId() == updated.storageId() } + updated

internal fun checkOverlaySlotCapacity(
    current: List<ExternalOverlay>,
    existing: ExternalOverlay?,
    packageName: String,
): String? {
    if (existing != null) return null
    val packageSlots = current.count { overlay -> overlay.packageName == packageName }
    return when {
        packageSlots >= ExternalOverlayContract.MAX_SLOTS_PER_PACKAGE -> {
            "Maximum overlays per package reached"
        }
        current.size >= ExternalOverlayContract.MAX_TOTAL_SLOTS -> {
            "Maximum total overlays reached"
        }
        else -> {
            null
        }
    }
}

private fun hashOverlayKey(packageName: String, slotId: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest("$packageName\u0000$slotId".toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte ->
        String.format(Locale.ROOT, HEX_FORMAT, byte)
    }
}
