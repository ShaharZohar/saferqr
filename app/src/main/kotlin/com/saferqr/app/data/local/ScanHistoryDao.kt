package com.saferqr.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanHistoryDao {
    @Query("SELECT * FROM scan_history ORDER BY isPinned DESC, scannedAt DESC")
    fun observeAll(): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanHistoryEntity?

    @Query("SELECT * FROM scan_history WHERE rawPayload = :rawPayload ORDER BY scannedAt DESC LIMIT 1")
    suspend fun findLatestByRawPayload(rawPayload: String): ScanHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ScanHistoryEntity): Long

    @Query("UPDATE scan_history SET scannedAt = :timestamp WHERE id = :id")
    suspend fun updateTimestamp(id: Long, timestamp: Long)

    @Query(
        """
        UPDATE scan_history
        SET resolvedFinalUrl = :finalUrl,
            redirectChainJson = :chainJson,
            riskLevelName = :riskLevelName
        WHERE id = :id
        """,
    )
    suspend fun updateUnrollResult(
        id: Long,
        finalUrl: String?,
        chainJson: String?,
        riskLevelName: String,
    )

    @Query("UPDATE scan_history SET isPinned = NOT isPinned WHERE id = :id")
    suspend fun togglePinned(id: Long)

    @Query("UPDATE scan_history SET title = :title, categoryName = :categoryName, notes = :notes WHERE id = :id")
    suspend fun updateMetadata(id: Long, title: String, categoryName: String, notes: String)

    @Query("DELETE FROM scan_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scan_history WHERE isPinned = 0")
    suspend fun clearUnpinned()
}
