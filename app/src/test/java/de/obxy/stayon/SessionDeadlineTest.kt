package de.obxy.stayon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionDeadlineTest {
    @Test
    fun unlimitedSessionHasNoDeadline() {
        assertNull(sessionDeadline(startedAt = 42_000L, durationMinutes = 0))
    }

    @Test
    fun allLimitedDurationsCountFromTheOriginalStart() {
        assertEquals(942_000L, sessionDeadline(startedAt = 42_000L, durationMinutes = 15))
        assertEquals(1_842_000L, sessionDeadline(startedAt = 42_000L, durationMinutes = 30))
        assertEquals(3_642_000L, sessionDeadline(startedAt = 42_000L, durationMinutes = 60))
        assertEquals(7_242_000L, sessionDeadline(startedAt = 42_000L, durationMinutes = 120))
    }

    @Test
    fun elapsedTimeContinuesPastTheIntRange() {
        assertEquals(3_000_900_000L, sessionDeadline(startedAt = 3_000_000_000L, durationMinutes = 15))
    }
}
