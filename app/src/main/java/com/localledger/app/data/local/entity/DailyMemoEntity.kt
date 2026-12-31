package com.localledger.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_memos")
data class DailyMemoEntity(
    @PrimaryKey
    @ColumnInfo(name = "memo_date")
    val memoDate: String,
    @ColumnInfo(name = "content")
    val content: String = "",
    @ColumnInfo(name = "updated_at")
    val updatedAt: String,
)
