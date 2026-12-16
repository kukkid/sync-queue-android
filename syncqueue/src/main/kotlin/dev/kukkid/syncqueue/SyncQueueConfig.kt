package dev.kukkid.syncqueue

/**
 * Tuning knobs for [SyncQueue].
 */
data class SyncQueueConfig(
    val batchSize: Int = 25,
    val maxAttempts: Int = 5,
) {
    init {
        require(batchSize > 0) { "batchSize must be positive" }
        require(maxAttempts > 0) { "maxAttempts must be positive" }
    }
}
