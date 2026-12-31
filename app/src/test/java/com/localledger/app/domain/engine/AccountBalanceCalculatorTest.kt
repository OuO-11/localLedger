package com.localledger.app.domain.engine

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountBalanceCalculatorTest {

    private val now = "2027-01-01T12:00:00"

    private val accountA = Account(
        id = 1L,
        name = "신한은행",
        type = AccountType.BANK_PAY,
        initialBalance = 100_000L,
    )

    private val accountB = Account(
        id = 2L,
        name = "토스",
        type = AccountType.BANK_PAY,
        initialBalance = 50_000L,
    )

    @Test
    fun splitPaymentChargesParentOnceAndExcludesChildrenFromBalance() {
        val txs = listOf(
            LedgerTransaction(
                id = 1L,
                splitRole = SplitRole.PARENT_TOTAL,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 30_000L,
                fromAccountId = accountA.id,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 2L,
                parentId = 1L,
                splitRole = SplitRole.MY_EXPENSE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 10_000L,
                fromAccountId = accountA.id,
                includeInTotals = true,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 3L,
                parentId = 1L,
                splitRole = SplitRole.ADVANCE_PAY,
                txType = TxType.DEBT_LEND,
                txDate = "2027-01-01",
                amount = 20_000L,
                fromAccountId = accountA.id,
                settlementStatus = SettlementStatus.UNSETTLED,
                includeInTotals = false,
                updatedAt = now,
            ),
        )

        assertEquals(70_000L, AccountBalanceCalculator.balanceOf(accountA, txs))
        val totals = AccountBalanceCalculator.totals(txs)
        assertEquals(10_000L, totals.expense)
        assertEquals(0L, totals.income)
        assertEquals(-10_000L, totals.net)
    }

    @Test
    fun settlementInIncreasesBalanceWithoutAddingToIncomeTotals() {
        val txs = listOf(
            LedgerTransaction(
                id = 1L,
                splitRole = SplitRole.PARENT_TOTAL,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 30_000L,
                fromAccountId = accountA.id,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 2L,
                parentId = 1L,
                splitRole = SplitRole.MY_EXPENSE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 10_000L,
                fromAccountId = accountA.id,
                includeInTotals = true,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 3L,
                parentId = 1L,
                splitRole = SplitRole.ADVANCE_PAY,
                txType = TxType.DEBT_LEND,
                txDate = "2027-01-01",
                amount = 20_000L,
                fromAccountId = accountA.id,
                settlementStatus = SettlementStatus.SETTLED,
                settledByTxId = 4L,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 4L,
                splitRole = SplitRole.SETTLEMENT_IN,
                txType = TxType.DEBT_COLLECT,
                txDate = "2027-01-02",
                amount = 10_000L,
                toAccountId = accountA.id,
                includeInTotals = false,
                updatedAt = now,
            ),
        )

        assertEquals(80_000L, AccountBalanceCalculator.balanceOf(accountA, txs))
        val totals = AccountBalanceCalculator.totals(txs)
        assertEquals(0L, totals.income)
        assertEquals(10_000L, totals.expense)
        assertEquals(-10_000L, totals.net)
    }

    @Test
    fun transferMovesBalancesBetweenAccountsWithoutAffectingTotals() {
        val txs = listOf(
            LedgerTransaction(
                id = 1L,
                splitRole = SplitRole.NONE,
                txType = TxType.TRANSFER,
                txDate = "2027-01-01",
                amount = 50_000L,
                fromAccountId = accountA.id,
                toAccountId = accountB.id,
                includeInTotals = false,
                updatedAt = now,
            ),
        )

        val balances = AccountBalanceCalculator.balances(listOf(accountA, accountB), txs)
        assertEquals(50_000L, balances[accountA.id])
        assertEquals(100_000L, balances[accountB.id])

        val totals = AccountBalanceCalculator.totals(txs)
        assertEquals(0L, totals.expense)
        assertEquals(0L, totals.income)
        assertEquals(0L, totals.saving)
        assertEquals(0L, totals.net)
    }
}
