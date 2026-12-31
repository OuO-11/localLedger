package com.localledger.app.domain.engine

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType

object AccountBalanceCalculator {

    fun affectsBalance(tx: LedgerTransaction): Boolean =
        tx.splitRole != SplitRole.MY_EXPENSE && tx.splitRole != SplitRole.ADVANCE_PAY

    fun balanceOf(account: Account, transactions: List<LedgerTransaction>): Long {
        var balance = account.initialBalance
        for (tx in transactions) {
            if (!affectsBalance(tx)) continue
            if (tx.toAccountId == account.id) balance += tx.amount
            if (tx.fromAccountId == account.id) balance -= tx.amount
        }
        return balance
    }

    fun balances(accounts: List<Account>, transactions: List<LedgerTransaction>): Map<Long, Long> {
        val result = LinkedHashMap<Long, Long>(accounts.size)
        for (account in accounts) {
            result[account.id] = account.initialBalance
        }
        for (tx in transactions) {
            if (!affectsBalance(tx)) continue
            val toId = tx.toAccountId
            if (toId != null && result.containsKey(toId)) {
                result[toId] = (result[toId] ?: 0L) + tx.amount
            }
            val fromId = tx.fromAccountId
            if (fromId != null && result.containsKey(fromId)) {
                result[fromId] = (result[fromId] ?: 0L) - tx.amount
            }
        }
        return result
    }

    fun totals(transactions: List<LedgerTransaction>): TotalsSummary {
        var expense = 0L
        var income = 0L
        var saving = 0L
        for (tx in transactions) {
            if (!tx.includeInTotals) continue
            when (tx.txType) {
                TxType.EXPENSE -> expense += tx.amount
                TxType.INCOME -> income += tx.amount
                TxType.SAVING -> saving += tx.amount
                else -> Unit
            }
        }
        return TotalsSummary(expense = expense, income = income, saving = saving)
    }
}
