package com.localledger.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.localledger.app.data.local.entity.MerchantCategoryStatEntity
import com.localledger.app.domain.model.TxType
import kotlinx.coroutines.flow.Flow

@Dao
interface StatsDao {
    @Query(
        """
        SELECT
          COALESCE(SUM(CASE WHEN tx_type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS expense_sum,
          COALESCE(SUM(CASE WHEN tx_type = 'INCOME'  THEN amount ELSE 0 END), 0) AS income_sum,
          COALESCE(SUM(CASE WHEN tx_type = 'SAVING'  THEN amount ELSE 0 END), 0) AS saving_sum
        FROM transactions
        WHERE tx_date LIKE :ymPrefix || '%'
          AND include_in_totals = 1
        """,
    )
    suspend fun monthlyTotals(ymPrefix: String): MonthlyTotalsRow

    @Query(
        """
        SELECT
          substr(tx_date, 1, 7) AS ym,
          COALESCE(SUM(CASE WHEN tx_type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS expense_sum,
          COALESCE(SUM(CASE WHEN tx_type = 'INCOME'  THEN amount ELSE 0 END), 0) AS income_sum,
          COALESCE(SUM(CASE WHEN tx_type = 'SAVING'  THEN amount ELSE 0 END), 0) AS saving_sum
        FROM transactions
        WHERE tx_date IS NOT NULL
          AND include_in_totals = 1
        GROUP BY ym
        ORDER BY ym ASC
        """,
    )
    suspend fun allMonthTotals(): List<YearMonthTotalsRow>

    @Query(
        """
        SELECT
          a.id AS id,
          a.initial_balance
            + COALESCE(SUM(CASE WHEN t.to_account_id = a.id   THEN t.amount ELSE 0 END), 0)
            - COALESCE(SUM(CASE WHEN t.from_account_id = a.id THEN t.amount ELSE 0 END), 0) AS current_balance
        FROM accounts a
        LEFT JOIN transactions t
          ON (t.from_account_id = a.id OR t.to_account_id = a.id)
         AND t.split_role NOT IN ('MY_EXPENSE', 'ADVANCE_PAY')
        GROUP BY a.id
        """,
    )
    fun observeAccountBalances(): Flow<List<AccountBalanceRow>>

    @Query(
        """
        SELECT
          category_id AS category_id,
          COALESCE(SUM(amount), 0) AS total
        FROM transactions
        WHERE tx_date LIKE :ymPrefix || '%'
          AND include_in_totals = 1
          AND tx_type = :txType
        GROUP BY category_id
        ORDER BY total DESC
        """,
    )
    suspend fun categoryTotals(ymPrefix: String, txType: TxType): List<CategoryTotalRow>

    @Query(
        """
        SELECT * FROM merchant_category_stats
        WHERE merchant_key = :merchantKey
        ORDER BY hit_count DESC, last_used_at DESC
        """,
    )
    suspend fun findMerchantStats(merchantKey: String): List<MerchantCategoryStatEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMerchantStats(stats: List<MerchantCategoryStatEntity>): List<Long>

    @Query("SELECT COUNT(*) FROM merchant_category_stats")
    suspend fun countMerchantStats(): Int
}
