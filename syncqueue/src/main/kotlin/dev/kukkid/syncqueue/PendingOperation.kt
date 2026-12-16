package dev.kukkid.syncqueue

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.TypeConverter

enum class OperationStatus {
    PENDING,
    IN_FLIGHT,
    FAILED,
    COMPLETED,
}

@Entity(
    tableName = "pending_operations",
    indices = [Index(value = ["status", "nextAttemptAt"])],
)
data class PendingOperation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val payload: String,
    val status: OperationStatus = OperationStatus.PENDING,
    val attempts: Int = 0,
    val createdAt: Long,
    val nextAttemptAt: Long = createdAt,
)

class SyncQueueConverters {
    @TypeConverter
    fun fromStatus(status: OperationStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): OperationStatus = OperationStatus.valueOf(value)
}

@Dao
interface PendingOperationDao {
    @Insert
    suspend fun insert(operation: PendingOperation): Long

    @Query(
        """
        SELECT * FROM pending_operations
        WHERE status = 'PENDING' AND nextAttemptAt <= :now
        ORDER BY createdAt ASC
        LIMIT :limit
        """,
    )
    suspend fun claimDue(now: Long, limit: Int): List<PendingOperation>

    @Query("UPDATE pending_operations SET status = 'IN_FLIGHT' WHERE id IN (:ids)")
    suspend fun markInFlight(ids: List<Long>)

    @Query("UPDATE pending_operations SET status = 'COMPLETED' WHERE id = :id")
    suspend fun markCompleted(id: Long)

    @Query(
        """
        UPDATE pending_operations
        SET status = 'PENDING', attempts = :attempts, nextAttemptAt = :nextAttemptAt
        WHERE id = :id
        """,
    )
    suspend fun reschedule(id: Long, attempts: Int, nextAttemptAt: Long)

    @Query("UPDATE pending_operations SET status = 'FAILED', attempts = :attempts WHERE id = :id")
    suspend fun markFailed(id: Long, attempts: Int)

    @Query("SELECT COUNT(*) FROM pending_operations WHERE status = 'PENDING'")
    suspend fun pendingCount(): Int
}
