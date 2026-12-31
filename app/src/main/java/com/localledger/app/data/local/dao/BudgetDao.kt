package com.localledger.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.localledger.app.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE (year = :year AND month = :month) OR (year = 0 AND month = 0)")
    fun observeForMonth(year: Int, month: Int): Flow<List<BudgetEntity>>

    @Query(
        """
        SELECT * FROM budgets
        WHERE year = :year
          AND month = :month
          AND ((:categoryId IS NULL AND category_id IS NULL) OR category_id = :categoryId)
        LIMIT 1
        """,
    )
    suspend fun find(year: Int, month: Int, categoryId: Long?): BudgetEntity?

    @Insert
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("SELECT * FROM budgets ORDER BY year ASC, month ASC, id ASC")
    suspend fun getAll(): List<BudgetEntity>
}
