package dev.kukkid.syncqueue

/**
 * Tuning knobs for [SyncQueue]. All durations are in milliseconds.
 */
data class SyncQueueConfig(
    val batchSize: Int = 25,
    val maxAttempts: Int = 5,
    val baseBackoffMillis: Long = 2_000L,
    val maxBackoffMillis: Long = 15 * 60_000L,
) {
    init {
        require(batchSize > 0) { "batchSize must be positive" }
        require(maxAttempts > 0) { "maxAttempts must be positive" }
        require(baseBackoffMillis > 0L) { "baseBackoffMillis must be positive" }
        require(maxBackoffMillis >= baseBackoffMillis) {
            "maxBackoffMillis must be greater than or equal to baseBackoffMillis"
        }
    }

    /**
     * Exponential retry delay for the given one-based [attempt], capped at [maxBackoffMillis].
     */
    fun retryDelayMillis(attempt: Int): Long {
        val shift = (attempt - 1).coerceIn(0, 20)
        val multiplier = 1L shl shift
        if (baseBackoffMillis > maxBackoffMillis / multiplier) return maxBackoffMillis
        return baseBackoffMillis * multiplier
    }
}
