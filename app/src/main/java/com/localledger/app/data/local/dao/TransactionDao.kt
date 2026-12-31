package com.localledger.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.localledger.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE parent_id = :parentId ORDER BY id ASC")
    suspend fun getChildren(parentId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE settled_by_tx_id = :settlementTxId ORDER BY id ASC")
    suspend fun getAdvancesSettledBy(settlementTxId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY tx_date DESC, tx_time DESC, id DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Insert
    suspend fun insertAll(txs: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query(
        """
        SELECT * FROM transactions
        WHERE tx_date LIKE :ymPrefix || '%'
        ORDER BY tx_date DESC, tx_time DESC, id DESC
        """,
    )
    fun observeByMonth(ymPrefix: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY tx_date DESC, tx_time DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE split_role = 'ADVANCE_PAY'
          AND settlement_status = 'UNSETTLED'
        ORDER BY tx_date DESC, id DESC
        """,
    )
    fun observeUnsettledAdvances(): Flow<List<TransactionEntity>>

    @Query(
        """
        UPDATE transactions
        SET settlement_status = 'SETTLED',
            settled_by_tx_id = :settlementId,
            updated_at = :now
        WHERE id = :advanceId
        """,
    )
    suspend fun markSettled(advanceId: Long, settlementId: Long, now: String)
}
