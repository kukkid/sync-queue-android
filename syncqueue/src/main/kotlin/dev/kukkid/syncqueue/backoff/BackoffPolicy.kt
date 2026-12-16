package dev.kukkid.syncqueue.backoff

import kotlin.random.Random

/**
 * Computes the delay before the next retry for a one-based [attempt].
 */
fun interface BackoffPolicy {
    fun delayMillis(attempt: Int): Long
}

/**
 * Exponential backoff with bounded symmetric jitter around each delay.
 *
 * Jitter is clipped so the returned delay never exceeds [maxDelayMillis].
 */
class ExponentialBackoffPolicy(
    private val baseDelayMillis: Long = 1_000L,
    private val maxDelayMillis: Long = 60_000L,
    private val jitterRatio: Double = 0.2,
    private val random: Random = Random.Default,
) : BackoffPolicy {
    init {
        require(baseDelayMillis > 0L) { "baseDelayMillis must be positive" }
        require(maxDelayMillis >= baseDelayMillis) {
            "maxDelayMillis must be greater than or equal to baseDelayMillis"
        }
        require(jitterRatio in 0.0..1.0) { "jitterRatio must be between 0.0 and 1.0" }
    }

    override fun delayMillis(attempt: Int): Long {
        require(attempt > 0) { "attempt must be one-based and positive" }
        val shift = (attempt - 1).coerceIn(0, 20)
        val multiplier = 1L shl shift
        val base = if (baseDelayMillis > maxDelayMillis / multiplier) {
            maxDelayMillis
        } else {
            baseDelayMillis * multiplier
        }
        val spread = (base * jitterRatio).toLong()
        val low = (base - spread).coerceAtLeast(1L)
        val high = (base + spread).coerceAtMost(maxDelayMillis)
        if (high <= low) return low
        return random.nextLong(low, high + 1)
    }
}
