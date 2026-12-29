package com.saferqr.app

import android.app.Application
import com.saferqr.app.data.local.SaferQrDatabase
import com.saferqr.app.data.repository.HistoryRepository

class SaferQrApplication : Application() {
    val database: SaferQrDatabase by lazy { SaferQrDatabase.getInstance(this) }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database.scanHistoryDao()) }
}
