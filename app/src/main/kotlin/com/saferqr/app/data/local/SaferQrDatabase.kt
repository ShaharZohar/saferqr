package com.saferqr.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ScanHistoryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SaferQrDatabase : RoomDatabase() {
    abstract fun scanHistoryDao(): ScanHistoryDao

    companion object {
        @Volatile
        private var instance: SaferQrDatabase? = null

        fun getInstance(context: Context): SaferQrDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SaferQrDatabase::class.java,
                    "safer_qr_history.db",
                ).build().also { instance = it }
            }
        }
    }
}
