package dev.kukkid.syncqueue

import dev.kukkid.syncqueue.backoff.BackoffPolicy
import dev.kukkid.syncqueue.backoff.ExponentialBackoffPolicy

/**
 * Durable, offline-first queue backed by Room.
 *
 * Call [enqueue] while offline; [flush] replays due operations in FIFO order, marking each
 * one completed or rescheduling it with [backoffPolicy] until [SyncQueueConfig.maxAttempts]
 * is reached.
 */
class SyncQueue(
    private val dao: PendingOperationDao,
    private val config: SyncQueueConfig,
    private val dispatch: suspend (PendingOperation) -> Unit,
    private val backoffPolicy: BackoffPolicy = ExponentialBackoffPolicy(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * Persists a new operation and returns its row id.
     */
    suspend fun enqueue(type: String, payload: String): Long {
        val now = clock()
        return dao.insert(
            PendingOperation(
                type = type,
                payload = payload,
                createdAt = now,
                nextAttemptAt = now,
            ),
        )
    }

    /**
     * Processes due operations in batches until no more work is currently claimable.
     * Returns the number of operations attempted.
     */
    suspend fun flush(): Int {
        var attempted = 0
        while (true) {
            val now = clock()
            val batch = dao.claimDue(now, config.batchSize)
            if (batch.isEmpty()) break

            dao.markInFlight(batch.map { it.id })
            for (operation in batch) {
                attempt(operation, now)
                attempted++
            }
            if (batch.size < config.batchSize) break
        }
        return attempted
    }

    private suspend fun attempt(operation: PendingOperation, now: Long) {
        val attempts = operation.attempts + 1
        try {
            dispatch(operation)
            dao.markCompleted(operation.id)
        } catch (_: Exception) {
            if (attempts >= config.maxAttempts) {
                dao.markFailed(operation.id, attempts)
            } else {
                val nextAttemptAt = now + backoffPolicy.delayMillis(attempts)
                dao.reschedule(operation.id, attempts, nextAttemptAt)
            }
        }
    }
}
