package com.saferqr.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val rawPayload: String,
    val formatName: String,
    val payloadType: String,
    val title: String,
    val subtitle: String,
    val categoryName: String,
    val riskLevelName: String,
    val resolvedFinalUrl: String? = null,
    val redirectChainJson: String? = null,
    val notes: String = "",
    val isPinned: Boolean = false,
    val scannedAt: Long = System.currentTimeMillis(),
)
