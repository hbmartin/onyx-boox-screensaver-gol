package me.haroldmartin.golwallpaper.data

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import me.haroldmartin.golwallpaper.domain.ExternalOverlaySettingsUpdate
import me.haroldmartin.golwallpaper.domain.IncomingOverlayMetadata
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.OverlayWriteResult
import me.haroldmartin.golwallpaper.utils.fakePngHeader
import me.haroldmartin.golwallpaper.utils.parseOverlayImageDimensions
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileExternalOverlayStoreTest {
    @Test
    fun `stores png atomically defaults to disabled and reloads from disk`() {
        val tempDir = Files.createTempDirectory("overlay_store_test").toFile()
        try {
            val clock = MutableTestClock(10_000L)
            val store = FileExternalOverlayStore(
                baseDir = tempDir,
                imageValidator = ::parseOverlayImageDimensions,
                clock = clock,
            )

            val result = store.upsertImage(
                packageName = "com.example.weather",
                slotId = "today",
                imageBytes = fakePngHeader(width = 400, height = 200),
                metadata = IncomingOverlayMetadata(
                    label = "Weather",
                    preferredCorner = OverlayCorner.BOTTOM_LEFT,
                    preferredRenderMode = OverlayRenderMode.ALPHA_MASK,
                ),
            )

            val stored = assertIs<OverlayWriteResult.Stored>(result).overlay
            assertFalse(stored.isEnabled)
            assertEquals("Weather", stored.label)
            assertEquals(OverlayCorner.BOTTOM_LEFT, stored.corner)
            assertEquals(OverlayRenderMode.ALPHA_MASK, stored.renderMode)
            assertNotNull(store.imageFileFor("com.example.weather", "today"))
            assertEquals(listOf(stored), store.overlays.value)

            val reloaded = FileExternalOverlayStore(
                baseDir = tempDir,
                imageValidator = ::parseOverlayImageDimensions,
                clock = clock,
            )
            assertEquals(listOf(stored), reloaded.getOverlaysSnapshot())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `preserves user opt-in settings across image updates and deletes files on clear or remove`() {
        val tempDir = Files.createTempDirectory("overlay_store_update_test").toFile()
        try {
            val clock = MutableTestClock(1_000L)
            val store = FileExternalOverlayStore(
                baseDir = tempDir,
                imageValidator = ::parseOverlayImageDimensions,
                clock = clock,
            )

            store.upsertImage(
                packageName = "com.example.app",
                slotId = "slot1",
                imageBytes = fakePngHeader(width = 300, height = 150),
                metadata = IncomingOverlayMetadata(label = "Card"),
            )
            val enabled = store.updateSettings(
                packageName = "com.example.app",
                slotId = "slot1",
                settings = ExternalOverlaySettingsUpdate(
                    isEnabled = true,
                    corner = OverlayCorner.TOP_RIGHT,
                    size = OverlaySize.LARGE,
                    renderMode = OverlayRenderMode.ALPHA_MASK,
                    hasFrame = false,
                ),
            )
            assertNotNull(enabled)
            assertTrue(enabled.isEnabled)

            clock.nowMillis = 2_000L
            val second = assertIs<OverlayWriteResult.Stored>(
                store.upsertImage(
                    packageName = "com.example.app",
                    slotId = "slot1",
                    imageBytes = fakePngHeader(width = 500, height = 250),
                    metadata = IncomingOverlayMetadata(
                        preferredCorner = OverlayCorner.BOTTOM_RIGHT,
                        preferredSize = OverlaySize.SMALL,
                        preferredRenderMode = OverlayRenderMode.RGBA,
                        hasFrameHint = true,
                    ),
                ),
            ).overlay

            assertTrue(second.isEnabled)
            assertEquals(OverlayCorner.TOP_RIGHT, second.corner)
            assertEquals(OverlaySize.LARGE, second.size)
            assertEquals(OverlayRenderMode.ALPHA_MASK, second.renderMode)
            assertFalse(second.hasFrame)
            assertEquals(2L, second.contentVersion)

            assertTrue(store.clearImage("com.example.app", "slot1"))
            assertNull(store.imageFileFor("com.example.app", "slot1"))
            assertFalse(store.getOverlay("com.example.app", "slot1")?.hasImage ?: true)

            assertTrue(store.removeOverlay("com.example.app", "slot1"))
            assertNull(store.getOverlay("com.example.app", "slot1"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `rejects invalid images oversized payloads and slot count abuse`() {
        val tempDir = Files.createTempDirectory("overlay_store_limits_test").toFile()
        try {
            val store = FileExternalOverlayStore(
                baseDir = tempDir,
                imageValidator = ::parseOverlayImageDimensions,
                clock = MutableTestClock(1_000L),
            )

            assertIs<OverlayWriteResult.Rejected>(
                store.upsertImage(
                    packageName = "com.example.bad",
                    slotId = "../bad",
                    imageBytes = fakePngHeader(100, 100),
                    metadata = IncomingOverlayMetadata(),
                ),
            )
            assertIs<OverlayWriteResult.Rejected>(
                store.upsertImage(
                    packageName = "com.example.bad",
                    slotId = "ok",
                    imageBytes = "plain text".toByteArray(),
                    metadata = IncomingOverlayMetadata(),
                ),
            )
            assertIs<OverlayWriteResult.Rejected>(
                store.upsertImage(
                    packageName = "com.example.bad",
                    slotId = "huge",
                    imageBytes = ByteArray(ExternalOverlayContract.MAX_IMAGE_BYTES + 1),
                    metadata = IncomingOverlayMetadata(),
                ),
            )

            repeat(ExternalOverlayContract.MAX_SLOTS_PER_PACKAGE) { index ->
                assertIs<OverlayWriteResult.Stored>(
                    store.upsertImage(
                        packageName = "com.example.spam",
                        slotId = "slot_$index",
                        imageBytes = fakePngHeader(100, 100),
                        metadata = IncomingOverlayMetadata(),
                    ),
                )
            }
            assertIs<OverlayWriteResult.Rejected>(
                store.upsertImage(
                    packageName = "com.example.spam",
                    slotId = "slot_overflow",
                    imageBytes = fakePngHeader(100, 100),
                    metadata = IncomingOverlayMetadata(),
                ),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `pruneExpiredImages deletes expired image files and keeps fresh ones`() {
        val tempDir = Files.createTempDirectory("overlay_store_ttl_test").toFile()
        try {
            val clock = MutableTestClock(1_000L)
            val store = FileExternalOverlayStore(
                baseDir = tempDir,
                imageValidator = ::parseOverlayImageDimensions,
                clock = clock,
            )
            store.upsertImage(
                packageName = "com.example.app",
                slotId = "short",
                imageBytes = fakePngHeader(200, 100),
                metadata = IncomingOverlayMetadata(ttlMillis = 5_000L),
            )
            store.upsertImage(
                packageName = "com.example.app",
                slotId = "forever",
                imageBytes = fakePngHeader(200, 100),
                metadata = IncomingOverlayMetadata(ttlMillis = null),
            )

            clock.nowMillis = 6_000L
            store.pruneExpiredImages()

            assertNull(store.imageFileFor("com.example.app", "short"))
            assertFalse(store.getOverlay("com.example.app", "short")?.hasImage ?: true)
            assertNotNull(store.imageFileFor("com.example.app", "forever"))
            assertTrue(store.getOverlay("com.example.app", "forever")?.hasImage ?: false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `readBoundedBytes enforces max byte cap`() {
        val within = readBoundedBytes(ByteArrayInputStream(ByteArray(128)), maxBytes = 128)
        assertEquals(128, within?.size)

        val exceeded = readBoundedBytes(ByteArrayInputStream(ByteArray(129)), maxBytes = 128)
        assertNull(exceeded)

        val empty = readBoundedBytes(ByteArrayInputStream(ByteArray(0)), maxBytes = 128)
        assertNull(empty)
    }
}

private class MutableTestClock(var nowMillis: Long) : Clock() {
    override fun getZone(): ZoneOffset = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId?): Clock = this

    override fun instant(): Instant = Instant.ofEpochMilli(nowMillis)
}
