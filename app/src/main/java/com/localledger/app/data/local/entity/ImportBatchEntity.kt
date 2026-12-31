package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localledger.app.domain.model.ImportSourceType

@Entity(
    tableName = "import_batches",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["account_id"], name = "idx_batches_account"),
    ],
)
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "account_id")
    val accountId: Long,
    @ColumnInfo(name = "source_type")
    val sourceType: ImportSourceType,
    @ColumnInfo(name = "file_count")
    val fileCount: Int = 1,
    @ColumnInfo(name = "range_start")
    val rangeStart: String? = null,
    @ColumnInfo(name = "range_end")
    val rangeEnd: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: String,
)
