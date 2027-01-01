package com.localledger.app.domain.engine

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.FilterCriteria
import com.localledger.app.domain.model.FilterKind
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQueryEngineTest {

    private val now = "2027-01-01T12:00:00"
    private val accounts = listOf(
        Account(id = 1L, name = "신한은행", type = AccountType.BANK_PAY),
        Account(id = 2L, name = "토스", type = AccountType.BANK_PAY),
    )
    private val categories = listOf(
        Category(id = 10L, txType = CategoryType.EXPENSE, name = "식비", sortOrder = 1),
        Category(id = 11L, txType = CategoryType.EXPENSE, name = "교통", sortOrder = 2),
        Category(id = 12L, txType = CategoryType.INCOME, name = "급여", sortOrder = 1),
    )
    private val memos = listOf(
        DailyMemo(memoDate = "2027-01-05", content = "제주 여행 출발", updatedAt = now),
    )

    private val sampleTxs = listOf(
        LedgerTransaction(
            id = 1L,
            splitRole = SplitRole.PARENT_TOTAL,
            txType = TxType.EXPENSE,
            txDate = "2027-01-05",
            amount = 30_000L,
            fromAccountId = 1L,
            categoryId = 10L,
            description = "저녁 모임",
            includeInTotals = false,
            updatedAt = now,
        ),
        LedgerTransaction(
            id = 2L,
            parentId = 1L,
            splitRole = SplitRole.MY_EXPENSE,
            txType = TxType.EXPENSE,
            txDate = "2027-01-05",
            amount = 10_000L,
            fromAccountId = 1L,
            categoryId = 10L,
            description = "저녁 모임",
            includeInTotals = true,
            updatedAt = now,
        ),
        LedgerTransaction(
            id = 3L,
            parentId = 1L,
            splitRole = SplitRole.ADVANCE_PAY,
            txType = TxType.DEBT_LEND,
            txDate = "2027-01-05",
            amount = 20_000L,
            fromAccountId = 1L,
            categoryId = 10L,
            counterpartyName = "김명수",
            settlementStatus = SettlementStatus.UNSETTLED,
            description = "저녁 모임",
            includeInTotals = false,
            updatedAt = now,
        ),
        LedgerTransaction(
            id = 4L,
            splitRole = SplitRole.SETTLEMENT_IN,
            txType = TxType.DEBT_COLLECT,
            txDate = "2027-01-06",
            amount = 20_000L,
            toAccountId = 2L,
            counterpartyName = "김철수",
            description = "김철수 정산받음",
            includeInTotals = false,
            updatedAt = now,
        ),
        LedgerTransaction(
            id = 5L,
            splitRole = SplitRole.NONE,
            txType = TxType.TRANSFER,
            txDate = "2027-01-06",
            amount = 50_000L,
            fromAccountId = 1L,
            toAccountId = 2L,
            description = "용돈 이체",
            includeInTotals = false,
            updatedAt = now,
        ),
        LedgerTransaction(
            id = 6L,
            splitRole = SplitRole.NONE,
            txType = TxType.EXPENSE,
            txDate = "2027-01-07",
            amount = 10_000L,
            fromAccountId = 2L,
            categoryId = 11L,
            description = "버스",
            includeInTotals = true,
            updatedAt = now,
        ),
    )

    @Test
    fun searchIgnoresWhitespaceAndMatchesMemoAccountAndStatusLabels() {
        val byMemo = LedgerQueryEngine.searchAndFilter(
            query = "제주여행",
            filter = FilterCriteria(),
            transactions = sampleTxs,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(3, byMemo.count)

        val byStatus = LedgerQueryEngine.searchAndFilter(
            query = "대납미정산",
            filter = FilterCriteria(),
            transactions = sampleTxs,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(1, byStatus.count)
        assertEquals(3L, byStatus.rows.first().tx.id)

        val byAccount = LedgerQueryEngine.searchAndFilter(
            query = "토스",
            filter = FilterCriteria(),
            transactions = sampleTxs,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(3, byAccount.count)
        assertEquals(10_000L, byAccount.summary.expense)
        assertEquals(0L, byAccount.summary.income)
    }

    @Test
    fun filterUsesOrWithinKindsAndAndAcrossGroupsWithoutDoubleCounting() {
        val filter = FilterCriteria(
            accountIds = setOf(1L),
            kinds = setOf(FilterKind.EXPENSE, FilterKind.ADVANCE_UNSETTLED),
        )
        assertEquals(2, filter.activeCount)

        val result = LedgerQueryEngine.searchAndFilter(
            query = "",
            filter = filter,
            transactions = sampleTxs,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(3, result.count)
        assertEquals(10_000L, result.summary.expense)
        assertEquals(0L, result.summary.income)
    }

    @Test
    fun filteredParentRemainsExpandedWithoutCountingContextRows() {
        val result = LedgerQueryEngine.searchAndFilter(
            query = "",
            filter = FilterCriteria(minAmount = 30_000L, maxAmount = 30_000L),
            transactions = sampleTxs,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(1, result.count)
        assertEquals(listOf(1L), result.rows.map { it.tx.id })
        assertEquals(listOf(1L, 2L, 3L), result.displayRows.map { it.tx.id })
        assertFalse(result.displayRows.first().isFilterContext)
        assertTrue(result.displayRows.drop(1).all { it.isFilterContext })
        assertEquals(0L, result.summary.expense)
    }

    @Test
    fun uncategorizedDrillDownUsesExactCategoryAndType() {
        val unknown = sampleTxs.last().copy(id = 7L, categoryId = null)
        val result = LedgerQueryEngine.searchAndFilter(
            query = "",
            filter = FilterCriteria(
                startDate = "2027-01-01", endDate = "2027-01-31",
                kinds = setOf(FilterKind.EXPENSE), includeUncategorized = true,
            ),
            transactions = sampleTxs + unknown,
            accounts = accounts,
            categories = categories,
            memos = memos,
        )
        assertEquals(1, result.count)
        assertEquals(7L, result.rows.single().tx.id)
        assertEquals(10_000L, result.summary.expense)
    }

    @Test
    fun categoryStatsAndBudgetFallbackComputeCorrectly() {
        val stats = StatsCalculator.categoryStats(sampleTxs, categories, TxType.EXPENSE)
        assertEquals(2, stats.size)
        assertEquals(10_000L, stats[0].amount)
        assertEquals(50.0, stats[0].ratioPercent, 0.001)
        assertEquals(10_000L, stats[1].amount)
        assertEquals(50.0, stats[1].ratioPercent, 0.001)

        val budgets = listOf(
            Budget(id = 1L, year = 0, month = 0, categoryId = null, amount = 100_000L),
            Budget(id = 2L, year = 0, month = 0, categoryId = 10L, amount = 5_000L),
            Budget(id = 3L, year = 2027, month = 1, categoryId = 10L, amount = 20_000L),
        )
        val progress = StatsCalculator.budgetProgress(budgets, sampleTxs, categories, 2027, 1)
        assertEquals(2, progress.size)

        val overall = progress[0]
        assertEquals("전체 예산", overall.categoryName)
        assertEquals(20_000L, overall.usedAmount)
        assertEquals(20.0, overall.ratePercent, 0.001)
        assertFalse(overall.isOver)
        assertTrue(overall.isCommonFallback)

        val food = progress[1]
        assertEquals("식비", food.categoryName)
        assertEquals(20_000L, food.budgetAmount)
        assertEquals(10_000L, food.usedAmount)
        assertFalse(food.isCommonFallback)
    }
}
