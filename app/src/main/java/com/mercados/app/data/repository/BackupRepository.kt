package com.mercados.app.data.repository

import com.mercados.app.data.backup.BackupStats
import com.mercados.app.data.backup.ZipBackupManager
import com.mercados.app.data.database.AppDatabase
import java.io.InputStream
import java.io.OutputStream

class BackupRepository(private val database: AppDatabase) {

    suspend fun exportZipBackup(outputStream: OutputStream): BackupStats {
        return ZipBackupManager.exportToZip(outputStream, database)
    }

    suspend fun importZipBackup(inputStream: InputStream): BackupStats {
        return ZipBackupManager.importFromZip(inputStream, database)
    }
}
