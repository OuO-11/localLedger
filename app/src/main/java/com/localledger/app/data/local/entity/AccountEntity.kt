package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localledger.app.domain.model.AccountType

@Entity(
    tableName = "accounts",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_account_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["linked_account_id"], name = "idx_accounts_linked"),
    ],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "institution")
    val institution: String = "",
    @ColumnInfo(name = "type")
    val type: AccountType,
    @ColumnInfo(name = "initial_balance")
    val initialBalance: Long = 0L,
    @ColumnInfo(name = "linked_account_id")
    val linkedAccountId: Long? = null,
    @ColumnInfo(name = "billing_day")
    val billingDay: Int? = null,
    @ColumnInfo(name = "color_hex")
    val colorHex: String = "#64748B",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
)
