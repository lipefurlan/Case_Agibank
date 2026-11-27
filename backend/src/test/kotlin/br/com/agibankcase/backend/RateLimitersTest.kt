package br.com.agibankcase.backend

import br.com.agibankcase.backend.ratelimit.DailyQuota
import br.com.agibankcase.backend.ratelimit.SlidingWindowLimiter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** Relógio que o teste consegue avançar. */
private class MutableClock(var now: Instant) : Clock() {
    override fun getZone() = ZoneOffset.UTC
    override fun withZone(zone: java.time.ZoneId?) = this
    override fun instant() = now
}

class RateLimitersTest {

    @Test
    fun `cota diaria zera no dia seguinte`() {
        val clock = MutableClock(Instant.parse("2026-11-26T23:59:00Z"))
        val quota = DailyQuota(limit = 2, clock = clock)
        quota.consume("a"); quota.consume("a")
        assertEquals(0, quota.remaining("a"))
        assertEquals(2, quota.remaining("b"))

        clock.now = clock.now.plus(Duration.ofMinutes(2)) // virou o dia (UTC)
        assertEquals(2, quota.remaining("a"))
    }

    @Test
    fun `janela deslizante libera depois do tempo`() {
        val clock = MutableClock(Instant.parse("2026-11-26T12:00:00Z"))
        val limiter = SlidingWindowLimiter(limit = 2, windowMillis = 60_000, clock = clock)
        assertTrue(limiter.allow("a"))
        assertTrue(limiter.allow("a"))
        assertFalse(limiter.allow("a"))

        clock.now = clock.now.plusSeconds(61)
        assertTrue(limiter.allow("a"))
    }
}
