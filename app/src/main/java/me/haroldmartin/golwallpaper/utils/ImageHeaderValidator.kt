package me.haroldmartin.golwallpaper.utils

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.OverlayImageDimensions

private val PNG_SIGNATURE = byteArrayOf(
    0x89.toByte(),
    0x50,
    0x4E,
    0x47,
    0x0D,
    0x0A,
    0x1A,
    0x0A,
)
private val PNG_IHDR = byteArrayOf(0x49, 0x48, 0x44, 0x52)
private val RIFF_MAGIC = byteArrayOf(0x52, 0x49, 0x46, 0x46)
private val WEBP_MAGIC = byteArrayOf(0x57, 0x45, 0x42, 0x50)
private val VP8_CHUNK = byteArrayOf(0x56, 0x50, 0x38, 0x20)
private val VP8L_CHUNK = byteArrayOf(0x56, 0x50, 0x38, 0x4C)
private val VP8X_CHUNK = byteArrayOf(0x56, 0x50, 0x38, 0x58)

private const val PNG_MIN_LENGTH = 24
private const val PNG_IHDR_OFFSET = 12
private const val PNG_WIDTH_OFFSET = 16
private const val PNG_HEIGHT_OFFSET = 20

private const val WEBP_MIN_LENGTH = 25
private const val WEBP_MAGIC_OFFSET = 8
private const val WEBP_CHUNK_OFFSET = 12
private const val WEBP_VP8L_SIGNATURE = 0x2F
private const val WEBP_VP8L_SIG_OFFSET = 20
private const val WEBP_VP8L_BITS_OFFSET = 21
private const val WEBP_VP8L_DIM_MASK = 0x3FFF
private const val WEBP_VP8L_HEIGHT_SHIFT = 14
private const val WEBP_VP8X_MIN_LENGTH = 30
private const val WEBP_VP8X_WIDTH_OFFSET = 24
private const val WEBP_VP8X_HEIGHT_OFFSET = 27
private const val WEBP_VP8_MIN_LENGTH = 30
private const val WEBP_VP8_START_0 = 0x9D
private const val WEBP_VP8_START_1 = 0x01
private const val WEBP_VP8_START_2 = 0x2A
private const val WEBP_VP8_START_OFFSET = 23
private const val WEBP_VP8_WIDTH_OFFSET = 26
private const val WEBP_VP8_HEIGHT_OFFSET = 28
private const val WEBP_VP8_DIM_MASK = 0x3FFF

private const val BYTE_MASK = 0xFF
private const val BITS_PER_BYTE = 8
private const val INT32_BYTE_COUNT = 4
private const val UINT24_BYTE_COUNT = 3
private const val UINT16_BYTE_COUNT = 2

fun parseOverlayImageDimensions(bytes: ByteArray): OverlayImageDimensions? {
    val dimensions = parsePngDimensions(bytes) ?: parseWebpDimensions(bytes)
    return dimensions?.takeIf(::isWithinOverlayDimensionLimits)
}

fun isWithinOverlayDimensionLimits(dimensions: OverlayImageDimensions): Boolean {
    val width = dimensions.width
    val height = dimensions.height
    return width in 1..ExternalOverlayContract.MAX_IMAGE_DIMENSION &&
        height in 1..ExternalOverlayContract.MAX_IMAGE_DIMENSION &&
        width.toLong() * height.toLong() <= ExternalOverlayContract.MAX_IMAGE_PIXELS
}

private fun parsePngDimensions(bytes: ByteArray): OverlayImageDimensions? {
    val isPng = bytes.size >= PNG_MIN_LENGTH &&
        bytes.matchesAt(offset = 0, expected = PNG_SIGNATURE) &&
        bytes.matchesAt(offset = PNG_IHDR_OFFSET, expected = PNG_IHDR)
    if (!isPng) return null
    val width = bytes.readBigEndianInt(PNG_WIDTH_OFFSET)
    val height = bytes.readBigEndianInt(PNG_HEIGHT_OFFSET)
    return if (width > 0 && height > 0) OverlayImageDimensions(width, height) else null
}

private fun parseWebpDimensions(bytes: ByteArray): OverlayImageDimensions? {
    val isWebp = bytes.size >= WEBP_MIN_LENGTH &&
        bytes.matchesAt(offset = 0, expected = RIFF_MAGIC) &&
        bytes.matchesAt(offset = WEBP_MAGIC_OFFSET, expected = WEBP_MAGIC)
    return when {
        !isWebp -> null
        bytes.matchesAt(WEBP_CHUNK_OFFSET, VP8X_CHUNK) -> parseVp8xDimensions(bytes)
        bytes.matchesAt(WEBP_CHUNK_OFFSET, VP8L_CHUNK) -> parseVp8lDimensions(bytes)
        bytes.matchesAt(WEBP_CHUNK_OFFSET, VP8_CHUNK) -> parseVp8Dimensions(bytes)
        else -> null
    }
}

private fun parseVp8xDimensions(bytes: ByteArray): OverlayImageDimensions? {
    if (bytes.size < WEBP_VP8X_MIN_LENGTH) return null
    val width = bytes.readLittleEndian(WEBP_VP8X_WIDTH_OFFSET, UINT24_BYTE_COUNT) + 1
    val height = bytes.readLittleEndian(WEBP_VP8X_HEIGHT_OFFSET, UINT24_BYTE_COUNT) + 1
    return OverlayImageDimensions(width = width, height = height)
}

private fun parseVp8lDimensions(bytes: ByteArray): OverlayImageDimensions? {
    val signature = bytes.unsignedByteAt(WEBP_VP8L_SIG_OFFSET)
    if (bytes.size < WEBP_MIN_LENGTH || signature != WEBP_VP8L_SIGNATURE) return null
    val bits = bytes.readLittleEndian(WEBP_VP8L_BITS_OFFSET, INT32_BYTE_COUNT)
    val width = (bits and WEBP_VP8L_DIM_MASK) + 1
    val height = ((bits ushr WEBP_VP8L_HEIGHT_SHIFT) and WEBP_VP8L_DIM_MASK) + 1
    return OverlayImageDimensions(width = width, height = height)
}

private fun parseVp8Dimensions(bytes: ByteArray): OverlayImageDimensions? {
    val hasStartCode = bytes.size >= WEBP_VP8_MIN_LENGTH &&
        bytes.unsignedByteAt(WEBP_VP8_START_OFFSET) == WEBP_VP8_START_0 &&
        bytes.unsignedByteAt(WEBP_VP8_START_OFFSET + 1) == WEBP_VP8_START_1 &&
        bytes.unsignedByteAt(WEBP_VP8_START_OFFSET + 2) == WEBP_VP8_START_2
    if (!hasStartCode) return null
    val width = bytes.readLittleEndian(WEBP_VP8_WIDTH_OFFSET, UINT16_BYTE_COUNT) and WEBP_VP8_DIM_MASK
    val height = bytes.readLittleEndian(WEBP_VP8_HEIGHT_OFFSET, UINT16_BYTE_COUNT) and WEBP_VP8_DIM_MASK
    return if (width > 0 && height > 0) OverlayImageDimensions(width = width, height = height) else null
}

private fun ByteArray.matchesAt(offset: Int, expected: ByteArray): Boolean =
    offset + expected.size <= size &&
        expected.indices.all { index -> getOrNull(offset + index) == expected.getOrNull(index) }

private fun ByteArray.unsignedByteAt(offset: Int): Int =
    (getOrNull(offset)?.toInt() ?: 0) and BYTE_MASK

private fun ByteArray.readBigEndianInt(offset: Int): Int =
    (0 until INT32_BYTE_COUNT).fold(0) { acc, index ->
        (acc shl BITS_PER_BYTE) or unsignedByteAt(offset + index)
    }

private fun ByteArray.readLittleEndian(offset: Int, byteCount: Int): Int =
    (0 until byteCount).fold(0) { acc, index ->
        acc or (unsignedByteAt(offset + index) shl (index * BITS_PER_BYTE))
    }
