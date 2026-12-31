package com.localledger.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.localledger.app.data.local.entity.ImportBatchEntity
import com.localledger.app.data.local.entity.RawImportItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ImportDao {
    @Insert
    suspend fun insertBatch(batch: ImportBatchEntity): Long

    @Insert
    suspend fun insertRawItems(items: List<RawImportItemEntity>): List<Long>

    @Query("SELECT * FROM raw_import_items WHERE batch_id = :batchId ORDER BY seq_order ASC, id ASC")
    suspend fun getRawItemsByBatch(batchId: Long): List<RawImportItemEntity>

    @Query(
        """
        SELECT * FROM raw_import_items
        WHERE account_id = :accountId
          AND fingerprint = :fingerprint
        LIMIT 1
        """,
    )
    suspend fun findRawByFingerprint(accountId: Long, fingerprint: String): RawImportItemEntity?

    @Query("SELECT * FROM import_batches ORDER BY created_at DESC, id DESC")
    fun observeBatches(): Flow<List<ImportBatchEntity>>
}
