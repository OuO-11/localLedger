package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchant_category_stats",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(
            value = ["merchant_key", "category_id"],
            unique = true,
            name = "idx_stats_unique",
        ),
        Index(
            value = ["merchant_key", "hit_count"],
            orders = [Index.Order.ASC, Index.Order.DESC],
            name = "idx_stats_merchant",
        ),
        Index(value = ["category_id"], name = "idx_stats_category"),
    ],
)
data class MerchantCategoryStatEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "merchant_key")
    val merchantKey: String,
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    @ColumnInfo(name = "hit_count")
    val hitCount: Int = 1,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: String,
)
