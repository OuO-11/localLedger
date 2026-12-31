package com.localledger.app.testing

import com.localledger.app.domain.engine.StatsCalculator
import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.BudgetRepository
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.DailyMemoRepository
import com.localledger.app.domain.repository.StatsRepository
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.Locale

class FixedNow(
    private val value: String = "2027-01-01T12:00:00",
) : NowProvider {
    override fun now(): String = value
}

data class TxSnapshot(
    val items: Map<Long, LedgerTransaction>,
    val nextId: Long,
)

class FakeTransactionRepository : TransactionRepository {
    private var nextId: Long = 1L
    private val state = MutableStateFlow<Map<Long, LedgerTransaction>>(emptyMap())

    fun snapshot(): TxSnapshot = TxSnapshot(
        items = LinkedHashMap(state.value),
        nextId = nextId,
    )

    fun restore(snapshot: TxSnapshot) {
        state.value = LinkedHashMap(snapshot.items)
        nextId = snapshot.nextId
    }

    override suspend fun getById(id: Long): LedgerTransaction? = state.value[id]

    override suspend fun getChildren(parentId: Long): List<LedgerTransaction> =
        state.value.values.filter { it.parentId == parentId }.sortedBy { it.id }

    override suspend fun getAdvancesSettledBy(settlementTxId: Long): List<LedgerTransaction> =
        state.value.values.filter { it.settledByTxId == settlementTxId }.sortedBy { it.id }

    override suspend fun getAll(): List<LedgerTransaction> =
        state.value.values.sortedWith(
            compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txDate }
                .thenBy(nullsLast(reverseOrder())) { it.txTime }
                .thenByDescending { it.id },
        )

    override suspend fun insert(tx: LedgerTransaction): Long {
        val assignedId = if (tx.id == 0L) nextId++ else tx.id.also {
            if (it >= nextId) nextId = it + 1L
        }
        val stored = tx.copy(id = assignedId)
        val nextMap = LinkedHashMap(state.value)
        nextMap[assignedId] = stored
        state.value = nextMap
        return assignedId
    }

    override suspend fun update(tx: LedgerTransaction) {
        val nextMap = LinkedHashMap(state.value)
        nextMap[tx.id] = tx
        state.value = nextMap
    }

    override suspend fun deleteById(id: Long) {
        val nextMap = LinkedHashMap(state.value)
        deleteRecursive(nextMap, id)
        state.value = nextMap
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        val nextMap = LinkedHashMap(state.value)
        for (id in ids) {
            deleteRecursive(nextMap, id)
        }
        state.value = nextMap
    }

    private fun deleteRecursive(map: MutableMap<Long, LedgerTransaction>, id: Long) {
        if (!map.containsKey(id)) return
        // Mirror ON DELETE CASCADE on parent_id
        val childIds = map.values.filter { it.parentId == id }.map { it.id }
        for (childId in childIds) {
            deleteRecursive(map, childId)
        }
        map.remove(id)
        // Mirror ON DELETE SET NULL on settled_by_tx_id (leaves settlement_status untouched)
        val referencingIds = map.values.filter { it.settledByTxId == id }.map { it.id }
        for (refId in referencingIds) {
            val current = map[refId] ?: continue
            map[refId] = current.copy(settledByTxId = null)
        }
    }

    override fun observeByMonth(year: Int, month: Int): Flow<List<LedgerTransaction>> {
        val prefix = String.format(Locale.ROOT, "%04d-%02d", year, month)
        return state.map { map ->
            map.values
                .filter { it.txDate?.startsWith(prefix) == true }
                .sortedWith(
                    compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txDate }
                        .thenBy(nullsLast(reverseOrder())) { it.txTime }
                        .thenByDescending { it.id },
                )
        }
    }

    override fun observeAll(): Flow<List<LedgerTransaction>> = state.map { map ->
        map.values.sortedWith(
            compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txDate }
                .thenBy(nullsLast(reverseOrder())) { it.txTime }
                .thenByDescending { it.id },
        )
    }

    override fun observeUnsettledAdvances(): Flow<List<LedgerTransaction>> = state.map { map ->
        map.values
            .filter {
                it.splitRole == SplitRole.ADVANCE_PAY &&
                    it.settlementStatus == SettlementStatus.UNSETTLED
            }
            .sortedWith(
                compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txDate }
                    .thenByDescending { it.id },
            )
    }
}

class SnapshotTransactionRunner(
    private val txRepo: FakeTransactionRepository,
) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        val saved = txRepo.snapshot()
        return try {
            block()
        } catch (t: Throwable) {
            txRepo.restore(saved)
            throw t
        }
    }
}

class FakeAccountRepository : AccountRepository {
    private var nextId: Long = 1L
    private val state = MutableStateFlow<Map<Long, Account>>(emptyMap())

    override fun observeAccounts(): Flow<List<Account>> = state.map { map ->
        map.values.sortedWith(compareBy<Account> { it.sortOrder }.thenBy { it.id })
    }

    override suspend fun getAccount(id: Long): Account? = state.value[id]

    override suspend fun insertAccount(account: Account): Long {
        val assignedId = if (account.id == 0L) nextId++ else account.id.also {
            if (it >= nextId) nextId = it + 1L
        }
        val nextMap = LinkedHashMap(state.value)
        nextMap[assignedId] = account.copy(id = assignedId)
        state.value = nextMap
        return assignedId
    }

    override suspend fun updateAccount(account: Account) {
        val nextMap = LinkedHashMap(state.value)
        nextMap[account.id] = account
        state.value = nextMap
    }
}

class FakeCategoryRepository : CategoryRepository {
    private var nextId: Long = 1L
    private val state = MutableStateFlow<Map<Long, Category>>(emptyMap())

    override fun observeCategories(): Flow<List<Category>> = state.map { map ->
        map.values.sortedWith(compareBy<Category> { it.txType }.thenBy { it.sortOrder }.thenBy { it.id })
    }

    override suspend fun getCategory(id: Long): Category? = state.value[id]

    override suspend fun findCategory(type: CategoryType, name: String): Category? =
        state.value.values.firstOrNull { it.txType == type && it.name == name }

    override suspend fun insertCategory(category: Category): Long {
        val assignedId = if (category.id == 0L) nextId++ else category.id.also {
            if (it >= nextId) nextId = it + 1L
        }
        val nextMap = LinkedHashMap(state.value)
        nextMap[assignedId] = category.copy(id = assignedId)
        state.value = nextMap
        return assignedId
    }

    override suspend fun updateCategory(category: Category) {
        val nextMap = LinkedHashMap(state.value)
        nextMap[category.id] = category
        state.value = nextMap
    }
}

class FakeBudgetRepository : BudgetRepository {
    private var nextId: Long = 1L
    private val state = MutableStateFlow<Map<Long, Budget>>(emptyMap())

    override fun observeBudgetsForMonth(year: Int, month: Int): Flow<List<Budget>> = state.map { map ->
        map.values.filter { (it.year == year && it.month == month) || (it.year == 0 && it.month == 0) }
    }

    override suspend fun findBudget(year: Int, month: Int, categoryId: Long?): Budget? =
        state.value.values.firstOrNull {
            it.year == year && it.month == month && it.categoryId == categoryId
        }

    override suspend fun insertBudget(budget: Budget): Long {
        val assignedId = if (budget.id == 0L) nextId++ else budget.id.also {
            if (it >= nextId) nextId = it + 1L
        }
        val nextMap = LinkedHashMap(state.value)
        nextMap[assignedId] = budget.copy(id = assignedId)
        state.value = nextMap
        return assignedId
    }

    override suspend fun updateBudget(budget: Budget) {
        val nextMap = LinkedHashMap(state.value)
        nextMap[budget.id] = budget
        state.value = nextMap
    }
}

class FakeDailyMemoRepository : DailyMemoRepository {
    private val state = MutableStateFlow<Map<String, DailyMemo>>(emptyMap())

    override fun observeMemosByMonth(year: Int, month: Int): Flow<List<DailyMemo>> {
        val prefix = String.format(Locale.ROOT, "%04d-%02d", year, month)
        return state.map { map ->
            map.values.filter { it.memoDate.startsWith(prefix) }.sortedByDescending { it.memoDate }
        }
    }

    override fun observeAllMemos(): Flow<List<DailyMemo>> = state.map { map ->
        map.values.sortedByDescending { it.memoDate }
    }

    override suspend fun upsertMemo(memo: DailyMemo) {
        val nextMap = LinkedHashMap(state.value)
        nextMap[memo.memoDate] = memo
        state.value = nextMap
    }

    override suspend fun deleteMemo(date: String) {
        val nextMap = LinkedHashMap(state.value)
        nextMap.remove(date)
        state.value = nextMap
    }
}

class FakeStatsRepository(
    private val txRepo: FakeTransactionRepository,
) : StatsRepository {
    override suspend fun monthlyTotalsFromDb(): Map<String, TotalsSummary> =
        StatsCalculator.monthlyTotals(txRepo.getAll())
}
