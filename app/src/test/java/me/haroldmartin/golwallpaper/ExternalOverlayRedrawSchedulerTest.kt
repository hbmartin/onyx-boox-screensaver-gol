package me.haroldmartin.golwallpaper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExternalOverlayRedrawSchedulerTest {
    @Test
    fun `first redraw runs immediately`() {
        val decision = computeRedrawSchedule(
            previousScheduledAtMillis = -1L,
            nowMillis = 10_000L,
            cooldownMillis = 30_000L,
        )

        assertEquals(RedrawScheduleDecision(delayMillis = 0L, scheduledAtMillis = 10_000L), decision)
    }

    @Test
    fun `push within cooldown schedules single delayed redraw at cooldown boundary`() {
        val decision = computeRedrawSchedule(
            previousScheduledAtMillis = 10_000L,
            nowMillis = 15_000L,
            cooldownMillis = 30_000L,
        )

        assertEquals(RedrawScheduleDecision(delayMillis = 25_000L, scheduledAtMillis = 40_000L), decision)
    }

    @Test
    fun `push while delayed redraw is already pending is coalesced without timestamp drift`() {
        val decision = computeRedrawSchedule(
            previousScheduledAtMillis = 40_000L,
            nowMillis = 20_000L,
            cooldownMillis = 30_000L,
        )

        assertNull(decision)
    }

    @Test
    fun `push after cooldown elapses runs immediately`() {
        val decision = computeRedrawSchedule(
            previousScheduledAtMillis = 40_000L,
            nowMillis = 70_000L,
            cooldownMillis = 30_000L,
        )

        assertEquals(RedrawScheduleDecision(delayMillis = 0L, scheduledAtMillis = 70_000L), decision)
    }
}
