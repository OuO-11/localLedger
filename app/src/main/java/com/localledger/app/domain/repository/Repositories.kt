package com.localledger.app.domain.repository

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.MigrationSummary
import com.localledger.app.domain.model.TotalsSummary
import kotlinx.coroutines.flow.Flow

interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}

interface TransactionRepository {
    suspend fun getById(id: Long): LedgerTransaction?
    suspend fun getChildren(parentId: Long): List<LedgerTransaction>
    suspend fun getAdvancesSettledBy(settlementTxId: Long): List<LedgerTransaction>
    suspend fun getAll(): List<LedgerTransaction>
    suspend fun insert(tx: LedgerTransaction): Long
    suspend fun update(tx: LedgerTransaction)
    suspend fun deleteById(id: Long)
    suspend fun deleteByIds(ids: List<Long>)
    fun observeByMonth(year: Int, month: Int): Flow<List<LedgerTransaction>>
    fun observeAll(): Flow<List<LedgerTransaction>>
    fun observeUnsettledAdvances(): Flow<List<LedgerTransaction>>
}

interface AccountRepository {
    fun observeAccounts(): Flow<List<Account>>
    suspend fun getAccount(id: Long): Account?
    suspend fun insertAccount(account: Account): Long
    suspend fun updateAccount(account: Account)
}

interface CategoryRepository {
    fun observeCategories(): Flow<List<Category>>
    suspend fun getCategory(id: Long): Category?
    suspend fun findCategory(type: CategoryType, name: String): Category?
    suspend fun insertCategory(category: Category): Long
    suspend fun updateCategory(category: Category)
}

interface BudgetRepository {
    fun observeBudgetsForMonth(year: Int, month: Int): Flow<List<Budget>>
    suspend fun findBudget(year: Int, month: Int, categoryId: Long?): Budget?
    suspend fun insertBudget(budget: Budget): Long
    suspend fun updateBudget(budget: Budget)
}

interface DailyMemoRepository {
    fun observeMemosByMonth(year: Int, month: Int): Flow<List<DailyMemo>>
    fun observeAllMemos(): Flow<List<DailyMemo>>
    suspend fun upsertMemo(memo: DailyMemo)
    suspend fun deleteMemo(date: String)
}

interface StatsRepository {
    suspend fun monthlyTotalsFromDb(): Map<String, TotalsSummary>
}

interface ThemeRepository {
    val isDarkTheme: Flow<Boolean>
    suspend fun setDarkTheme(isDark: Boolean)
}

interface BackupRepository {
    suspend fun exportDatabase(targetUri: String): Long
}

interface LegacyImportGateway {
    suspend fun importLegacyDb(sourceUri: String): MigrationSummary
}
