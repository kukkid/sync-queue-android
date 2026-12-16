package dev.kukkid.syncqueue.backoff

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExponentialBackoffPolicyTest {
    @Test
    fun `delay doubles per attempt without jitter`() {
        val policy = ExponentialBackoffPolicy(
            baseDelayMillis = 1_000L,
            maxDelayMillis = 8_000L,
            jitterRatio = 0.0,
        )

        assertEquals(1_000L, policy.delayMillis(1))
        assertEquals(2_000L, policy.delayMillis(2))
        assertEquals(4_000L, policy.delayMillis(3))
        assertEquals(8_000L, policy.delayMillis(4))
        assertEquals(8_000L, policy.delayMillis(9))
    }

    @Test
    fun `jitter stays within ratio bounds and respects the cap`() {
        val policy = ExponentialBackoffPolicy(
            baseDelayMillis = 1_000L,
            maxDelayMillis = 4_000L,
            jitterRatio = 0.25,
            random = Random(42),
        )

        repeat(50) {
            val first = policy.delayMillis(1)
            assertTrue(first in 750L..1_250L)

            val third = policy.delayMillis(3)
            assertTrue(third in 3_000L..4_000L)

            val capped = policy.delayMillis(10)
            assertTrue(capped in 3_000L..4_000L)
        }
    }
}
