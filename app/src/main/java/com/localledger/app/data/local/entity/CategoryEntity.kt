package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.localledger.app.domain.model.CategoryType

@Entity(
    tableName = "categories",
    indices = [
        Index(
            value = ["tx_type", "name"],
            unique = true,
            name = "idx_categories_type_name",
        ),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "tx_type")
    val txType: CategoryType,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
)
