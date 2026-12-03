package com.mercados.app

import android.app.Application
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.importer.BatchPhotoProcessor
import com.mercados.app.data.network.NfceApiService
import com.mercados.app.data.repository.BackupRepository
import com.mercados.app.data.repository.PriceHistoryRepository
import com.mercados.app.data.repository.ReceiptRepository

class MercadosApplication : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    val apiService: NfceApiService by lazy {
        NfceApiService.create()
    }

    val receiptRepository: ReceiptRepository by lazy {
        ReceiptRepository(this, database, apiService)
    }

    val priceHistoryRepository: PriceHistoryRepository by lazy {
        PriceHistoryRepository(database)
    }

    val backupRepository: BackupRepository by lazy {
        BackupRepository(database)
    }

    val batchPhotoProcessor: BatchPhotoProcessor by lazy {
        BatchPhotoProcessor(this, database, apiService)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: MercadosApplication
            private set
    }
}
