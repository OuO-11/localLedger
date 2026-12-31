package com.localledger.app.data.repository

import androidx.room.withTransaction
import com.localledger.app.data.local.AppDatabase
import com.localledger.app.data.local.dao.AccountDao
import com.localledger.app.data.local.dao.BudgetDao
import com.localledger.app.data.local.dao.CategoryDao
import com.localledger.app.data.local.dao.DailyMemoDao
import com.localledger.app.data.local.dao.StatsDao
import com.localledger.app.data.local.dao.TransactionDao
import com.localledger.app.data.local.entity.toDomain
import com.localledger.app.data.local.entity.toEntity
import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.BudgetRepository
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.DailyMemoRepository
import com.localledger.app.domain.repository.StatsRepository
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

class RoomTransactionRunner(
    private val db: AppDatabase,
) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T =
        db.withTransaction { block() }
}

class RoomTransactionRepository(
    private val dao: TransactionDao,
) : TransactionRepository {
    override suspend fun getById(id: Long): LedgerTransaction? =
        dao.getById(id)?.toDomain()

    override suspend fun getChildren(parentId: Long): List<LedgerTransaction> =
        dao.getChildren(parentId).map { it.toDomain() }

    override suspend fun getAdvancesSettledBy(settlementTxId: Long): List<LedgerTransaction> =
        dao.getAdvancesSettledBy(settlementTxId).map { it.toDomain() }

    override suspend fun getAll(): List<LedgerTransaction> =
        dao.getAll().map { it.toDomain() }

    override suspend fun insert(tx: LedgerTransaction): Long =
        dao.insert(tx.toEntity())

    override suspend fun update(tx: LedgerTransaction) {
        dao.update(tx.toEntity())
    }

    override suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        dao.deleteByIds(ids)
    }

    override fun observeByMonth(year: Int, month: Int): Flow<List<LedgerTransaction>> {
        val prefix = String.format(Locale.ROOT, "%04d-%02d", year, month)
        return dao.observeByMonth(prefix).map { list -> list.map { it.toDomain() } }
    }

    override fun observeAll(): Flow<List<LedgerTransaction>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeUnsettledAdvances(): Flow<List<LedgerTransaction>> =
        dao.observeUnsettledAdvances().map { list -> list.map { it.toDomain() } }
}

class RoomAccountRepository(
    private val dao: AccountDao,
) : AccountRepository {
    override fun observeAccounts(): Flow<List<Account>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAccount(id: Long): Account? =
        dao.getById(id)?.toDomain()

    override suspend fun insertAccount(account: Account): Long =
        dao.insert(account.toEntity())

    override suspend fun updateAccount(account: Account) {
        dao.update(account.toEntity())
    }
}

class RoomCategoryRepository(
    private val dao: CategoryDao,
) : CategoryRepository {
    override fun observeCategories(): Flow<List<Category>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getCategory(id: Long): Category? =
        dao.getById(id)?.toDomain()

    override suspend fun findCategory(type: CategoryType, name: String): Category? =
        dao.findByTypeAndName(type, name)?.toDomain()

    override suspend fun insertCategory(category: Category): Long =
        dao.insert(category.toEntity())

    override suspend fun updateCategory(category: Category) {
        dao.update(category.toEntity())
    }
}

class RoomBudgetRepository(
    private val dao: BudgetDao,
) : BudgetRepository {
    override fun observeBudgetsForMonth(year: Int, month: Int): Flow<List<Budget>> =
        dao.observeForMonth(year, month).map { list -> list.map { it.toDomain() } }

    override suspend fun findBudget(year: Int, month: Int, categoryId: Long?): Budget? =
        dao.find(year, month, categoryId)?.toDomain()

    override suspend fun insertBudget(budget: Budget): Long =
        dao.insert(budget.toEntity())

    override suspend fun updateBudget(budget: Budget) {
        dao.update(budget.toEntity())
    }
}

class RoomDailyMemoRepository(
    private val dao: DailyMemoDao,
) : DailyMemoRepository {
    override fun observeMemosByMonth(year: Int, month: Int): Flow<List<DailyMemo>> {
        val prefix = String.format(Locale.ROOT, "%04d-%02d", year, month)
        return dao.observeByMonth(prefix).map { list -> list.map { it.toDomain() } }
    }

    override fun observeAllMemos(): Flow<List<DailyMemo>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun upsertMemo(memo: DailyMemo) {
        dao.upsert(memo.toEntity())
    }

    override suspend fun deleteMemo(date: String) {
        dao.delete(date)
    }
}

class RoomStatsRepository(
    private val statsDao: StatsDao,
) : StatsRepository {
    override suspend fun monthlyTotalsFromDb(): Map<String, TotalsSummary> =
        statsDao.allMonthTotals().associate { row ->
            row.ym to TotalsSummary(
                expense = row.expenseSum,
                income = row.incomeSum,
                saving = row.savingSum,
            )
        }
}
