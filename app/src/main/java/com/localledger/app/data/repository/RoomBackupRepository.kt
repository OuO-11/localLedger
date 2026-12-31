package com.localledger.app.data.repository

import android.content.Context
import android.net.Uri
import com.localledger.app.data.local.AppDatabase
import com.localledger.app.domain.repository.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream

class RoomBackupRepository(
    context: Context,
    private val db: AppDatabase,
) : BackupRepository {
    private val appContext = context.applicationContext

    override suspend fun exportDatabase(targetUri: String): Long = withContext(Dispatchers.IO) {
        val sqliteDb = db.openHelper.writableDatabase
        sqliteDb.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
            cursor.moveToFirst()
        }

        val dbFile = appContext.getDatabasePath(AppDatabase.NAME)
        val outputStream = appContext.contentResolver.openOutputStream(Uri.parse(targetUri), "w")
            ?: throw IllegalStateException("백업 저장 경로를 열 수 없습니다.")

        outputStream.use { out ->
            FileInputStream(dbFile).use { input ->
                input.copyTo(out)
            }
        }
    }
}
