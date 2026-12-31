package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localledger.app.domain.model.DedupStatus
import com.localledger.app.domain.model.Direction

@Entity(
    tableName = "raw_import_items",
    foreignKeys = [
        ForeignKey(
            entity = ImportBatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batch_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["account_id", "fingerprint"], name = "idx_raw_fingerprint"),
        Index(value = ["batch_id"], name = "idx_raw_batch"),
    ],
)
data class RawImportItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "batch_id")
    val batchId: Long,
    @ColumnInfo(name = "account_id")
    val accountId: Long,
    @ColumnInfo(name = "tx_date")
    val txDate: String? = null,
    @ColumnInfo(name = "tx_time")
    val txTime: String? = null,
    @ColumnInfo(name = "direction")
    val direction: Direction,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "balance_after")
    val balanceAfter: Long? = null,
    @ColumnInfo(name = "merchant_raw")
    val merchantRaw: String = "",
    @ColumnInfo(name = "seq_order")
    val seqOrder: Int = 0,
    @ColumnInfo(name = "dedup_status")
    val dedupStatus: DedupStatus = DedupStatus.UNIQUE,
    @ColumnInfo(name = "fingerprint")
    val fingerprint: String = "",
)
