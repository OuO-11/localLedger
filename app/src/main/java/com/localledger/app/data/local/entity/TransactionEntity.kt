package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["settled_by_tx_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["from_account_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_account_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = RawImportItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_raw_out_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = RawImportItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_raw_in_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(
            value = ["tx_date", "tx_time"],
            orders = [Index.Order.DESC, Index.Order.DESC],
            name = "idx_tx_date",
        ),
        Index(value = ["parent_id"], name = "idx_tx_parent"),
        Index(value = ["split_role", "settlement_status"], name = "idx_tx_settlement"),
        Index(value = ["from_account_id"], name = "idx_tx_from_account"),
        Index(value = ["to_account_id"], name = "idx_tx_to_account"),
        Index(value = ["category_id"], name = "idx_tx_category"),
        Index(value = ["settled_by_tx_id"], name = "idx_tx_settled_by"),
        Index(value = ["source_raw_out_id"], name = "idx_tx_raw_out"),
        Index(value = ["source_raw_in_id"], name = "idx_tx_raw_in"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "parent_id")
    val parentId: Long? = null,
    @ColumnInfo(name = "split_role")
    val splitRole: SplitRole = SplitRole.NONE,
    @ColumnInfo(name = "tx_type")
    val txType: TxType,
    @ColumnInfo(name = "tx_date")
    val txDate: String? = null,
    @ColumnInfo(name = "tx_time")
    val txTime: String? = null,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "from_account_id")
    val fromAccountId: Long? = null,
    @ColumnInfo(name = "to_account_id")
    val toAccountId: Long? = null,
    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,
    @ColumnInfo(name = "counterparty_name")
    val counterpartyName: String = "",
    @ColumnInfo(name = "settlement_status")
    val settlementStatus: SettlementStatus = SettlementStatus.NONE,
    @ColumnInfo(name = "settled_by_tx_id")
    val settledByTxId: Long? = null,
    @ColumnInfo(name = "merchant_raw")
    val merchantRaw: String = "",
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "include_in_totals")
    val includeInTotals: Boolean = true,
    @ColumnInfo(name = "source_raw_out_id")
    val sourceRawOutId: Long? = null,
    @ColumnInfo(name = "source_raw_in_id")
    val sourceRawInId: Long? = null,
    @ColumnInfo(name = "review_status")
    val reviewStatus: ReviewStatus = ReviewStatus.USER_CONFIRMED,
    @ColumnInfo(name = "updated_at")
    val updatedAt: String,
)
