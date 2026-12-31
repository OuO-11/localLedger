package com.localledger.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.localledger.app.data.local.entity.DailyMemoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyMemoDao {
    @Query("SELECT * FROM daily_memos WHERE memo_date LIKE :ymPrefix || '%' ORDER BY memo_date DESC")
    fun observeByMonth(ymPrefix: String): Flow<List<DailyMemoEntity>>

    @Query("SELECT * FROM daily_memos ORDER BY memo_date DESC")
    fun observeAll(): Flow<List<DailyMemoEntity>>

    @Query("SELECT * FROM daily_memos WHERE memo_date = :date LIMIT 1")
    suspend fun get(date: String): DailyMemoEntity?

    @Upsert
    suspend fun upsert(memo: DailyMemoEntity)

    @Query("DELETE FROM daily_memos WHERE memo_date = :date")
    suspend fun delete(date: String)
}
