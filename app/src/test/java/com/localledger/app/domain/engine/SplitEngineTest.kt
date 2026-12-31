package com.localledger.app.domain.engine

import com.localledger.app.domain.model.AdvanceRow
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitError
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitEngineTest {

    private val now = "2027-01-01T12:00:00"

    private fun expenseTx(
        id: Long = 1L,
        amount: Long = 30_000L,
        txType: TxType = TxType.EXPENSE,
        splitRole: SplitRole = SplitRole.NONE,
        parentId: Long? = null,
    ) = LedgerTransaction(
        id = id,
        parentId = parentId,
        splitRole = splitRole,
        txType = txType,
        txDate = "2027-01-01",
        amount = amount,
        fromAccountId = 10L,
        categoryId = 20L,
        merchantRaw = "김밥천국",
        description = "점심 회식",
        includeInTotals = true,
        updatedAt = now,
    )

    @Test
    fun threeWaySplitCreatesMyExpenseFirstAndTwoAdvances() {
        val parent = expenseTx(amount = 30_000L)
        val rows = listOf(
            AdvanceRow(name = " 김명수 ", amount = 10_000L),
            AdvanceRow(name = "김철수", amount = 10_000L),
        )

        val plan = SplitEngine.plan(parent, rows, now).getOrThrow()

        assertEquals(SplitRole.PARENT_TOTAL, plan.parent.splitRole)
        assertFalse(plan.parent.includeInTotals)
        assertEquals(3, plan.children.size)
        assertEquals(30_000L, plan.children.sumOf { it.amount })

        val myExpense = plan.children[0]
        assertEquals(SplitRole.MY_EXPENSE, myExpense.splitRole)
        assertEquals(TxType.EXPENSE, myExpense.txType)
        assertEquals(10_000L, myExpense.amount)
        assertTrue(myExpense.includeInTotals)
        assertEquals(parent.id, myExpense.parentId)

        val firstAdvance = plan.children[1]
        assertEquals(SplitRole.ADVANCE_PAY, firstAdvance.splitRole)
        assertEquals(TxType.DEBT_LEND, firstAdvance.txType)
        assertEquals(SettlementStatus.UNSETTLED, firstAdvance.settlementStatus)
        assertEquals("김명수", firstAdvance.counterpartyName)
        assertEquals(10_000L, firstAdvance.amount)
        assertFalse(firstAdvance.includeInTotals)

        val secondAdvance = plan.children[2]
        assertEquals(SplitRole.ADVANCE_PAY, secondAdvance.splitRole)
        assertEquals("김철수", secondAdvance.counterpartyName)
        assertEquals(10_000L, secondAdvance.amount)
        assertFalse(secondAdvance.includeInTotals)
    }

    @Test
    fun fullAdvanceSplitOmitsMyExpenseRow() {
        val parent = expenseTx(amount = 30_000L)
        val rows = listOf(
            AdvanceRow(name = "김명수", amount = 10_000L),
            AdvanceRow(name = "김철수", amount = 20_000L),
        )

        val plan = SplitEngine.plan(parent, rows, now).getOrThrow()

        assertEquals(2, plan.children.size)
        assertTrue(plan.children.all { it.splitRole == SplitRole.ADVANCE_PAY })
        assertEquals(30_000L, plan.children.sumOf { it.amount })
    }

    @Test
    fun advanceSumExceedingTotalReturnsExceedsTotal() {
        val parent = expenseTx(amount = 30_000L)
        val rows = listOf(
            AdvanceRow(name = "김명수", amount = 20_000L),
            AdvanceRow(name = "김철수", amount = 15_000L),
        )

        val error = SplitEngine.plan(parent, rows, now).exceptionOrNull()
        assertTrue(error is SplitError.ExceedsTotal)
        val exceeds = error as SplitError.ExceedsTotal
        assertEquals(30_000L, exceeds.total)
        assertEquals(35_000L, exceeds.advanceSum)
    }

    @Test
    fun blankNameOrZeroAmountReturnsInvalidRow() {
        val parent = expenseTx(amount = 30_000L)

        val blankErr = SplitEngine.plan(
            parent,
            listOf(AdvanceRow(name = "   ", amount = 10_000L)),
            now,
        ).exceptionOrNull()
        assertTrue(blankErr is SplitError.InvalidRow)

        val zeroErr = SplitEngine.plan(
            parent,
            listOf(AdvanceRow(name = "김명수", amount = 0L)),
            now,
        ).exceptionOrNull()
        assertTrue(zeroErr is SplitError.InvalidRow)
    }

    @Test
    fun emptyRowsReturnsEmptyRowsError() {
        val parent = expenseTx(amount = 30_000L)
        val error = SplitEngine.plan(parent, emptyList(), now).exceptionOrNull()
        assertTrue(error is SplitError.EmptyRows)
    }

    @Test
    fun incomeOrAlreadySplitParentReturnsNotSplittable() {
        val incomeError = SplitEngine.plan(
            expenseTx(txType = TxType.INCOME),
            listOf(AdvanceRow(name = "김명수", amount = 10_000L)),
            now,
        ).exceptionOrNull()
        assertTrue(incomeError is SplitError.NotSplittable)

        val alreadySplitError = SplitEngine.plan(
            expenseTx(splitRole = SplitRole.PARENT_TOTAL),
            listOf(AdvanceRow(name = "김명수", amount = 10_000L)),
            now,
        ).exceptionOrNull()
        assertTrue(alreadySplitError is SplitError.NotSplittable)
    }
}
