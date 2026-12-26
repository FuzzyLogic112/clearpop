package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.engine.CooldownTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownTrackerTest {
    @Test
    fun `retry respects the window cap without consuming another session action`() {
        val tracker = CooldownTracker(burstWindowMs = 1_000L)
        tracker.recordTriggered("com.a", "Splash", "r1", 1_000L, targetFingerprint = "skip")
        fun gate(now: Long) = tracker.evaluateTargetGate(
            "com.a", "Splash", "r1", "skip", 5_000L, 1, now, maxTriggersPerSession = 1,
        )
        assertTrue(gate(1_500L) == CooldownTracker.TargetGate.BLOCKED)
        assertTrue(gate(2_000L) == CooldownTracker.TargetGate.ALLOW_RETRY_GESTURE)
    }

    @Test
    fun `blocks same rule within cooldown window and allows after elapsed`() {
        val tracker = CooldownTracker(burstWindowMs = 4_000L)
        assertTrue(tracker.canTrigger("com.a", "Main", "r1", 1000L, 3, 1_000L))
        tracker.recordTriggered("com.a", "Main", "r1", 1_000L)

        assertFalse(tracker.canTrigger("com.a", "Main", "r1", 1000L, 3, 1_999L))
        assertTrue(tracker.canTrigger("com.a", "Main", "r1", 1000L, 3, 2_000L))
    }

    @Test
    fun `isolates cooldowns across different packages and rules`() {
        val tracker = CooldownTracker()
        tracker.recordTriggered("com.a", "Main", "r1", 1_000L)

        assertTrue(tracker.canTrigger("com.b", "Main", "r1", 1000L, 3, 1_100L))
        assertTrue(tracker.canTrigger("com.a", "Main", "r2", 1000L, 3, 1_100L))
    }

    @Test
    fun `enforces per-window burst cap across multiple rules to prevent infinite dialog loops`() {
        val tracker = CooldownTracker(burstWindowMs = 4_000L)
        tracker.recordTriggered("com.a", "PopupAct", "r1", 1_000L)
        tracker.recordTriggered("com.a", "PopupAct", "r2", 1_500L)
        tracker.recordTriggered("com.a", "PopupAct", "r3", 2_000L)

        // Burst cap of 3 reached within 4s window even for a brand-new rule r4
        assertFalse(tracker.canTrigger("com.a", "PopupAct", "r4", 500L, 3, 2_500L))
        // Different activity is unaffected
        assertTrue(tracker.canTrigger("com.a", "OtherAct", "r4", 500L, 3, 2_500L))
        // Once oldest entry ages out past 4000ms (at 5000ms), trigger is allowed again
        assertTrue(tracker.canTrigger("com.a", "PopupAct", "r4", 500L, 3, 5_001L))
    }

    @Test
    fun `clear resets both cooldowns and burst counters`() {
        val tracker = CooldownTracker()
        tracker.recordTriggered("com.a", "Main", "r1", 1_000L)
        assertFalse(tracker.canTrigger("com.a", "Main", "r1", 5_000L, 1, 1_200L))
        tracker.clear()
        assertTrue(tracker.canTrigger("com.a", "Main", "r1", 5_000L, 1, 1_200L))
    }
}
