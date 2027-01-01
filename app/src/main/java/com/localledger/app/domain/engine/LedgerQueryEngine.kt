package com.localledger.app.domain.engine

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.FilterCriteria
import com.localledger.app.domain.model.FilterKind
import com.localledger.app.domain.model.FilteredLedgerResult
import com.localledger.app.domain.model.LedgerDay
import com.localledger.app.domain.model.LedgerMonthData
import com.localledger.app.domain.model.LedgerRow
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxLabels
import com.localledger.app.domain.model.TxType
import java.util.Locale

object LedgerQueryEngine {

    fun normalizeForSearch(value: String): String =
        value.lowercase(Locale.ROOT).filterNot { it.isWhitespace() || it == '·' }

    fun assembleMonth(
        year: Int,
        month: Int,
        transactions: List<LedgerTransaction>,
        accounts: List<Account>,
        categories: List<Category>,
        memos: List<DailyMemo>,
    ): LedgerMonthData {
        val accountNames = accounts.associateBy({ it.id }, { it.name })
        val categoryNames = categories.associateBy({ it.id }, { it.name })
        val memoByDate = memos.associateBy({ it.memoDate }, { it.content })

        val txByDate = transactions.groupBy { it.txDate }
        val allDates = LinkedHashSet<String?>()
        allDates.addAll(txByDate.keys)
        allDates.addAll(memoByDate.keys)

        val sortedDates = allDates.sortedWith(compareBy<String?, String?>(nullsFirst(reverseOrder())) { it })

        val days = sortedDates.map { date ->
            val dayTxs = txByDate[date].orEmpty()
            val orderedRows = orderDayRows(dayTxs, accountNames, categoryNames)
            LedgerDay(
                date = date,
                rows = orderedRows,
                memo = date?.let { memoByDate[it] },
                totals = AccountBalanceCalculator.totals(dayTxs),
            )
        }

        return LedgerMonthData(
            year = year,
            month = month,
            days = days,
            summary = AccountBalanceCalculator.totals(transactions),
        )
    }

    fun searchAndFilter(
        query: String,
        filter: FilterCriteria,
        transactions: List<LedgerTransaction>,
        accounts: List<Account>,
        categories: List<Category>,
        memos: List<DailyMemo>,
    ): FilteredLedgerResult {
        val accountNames = accounts.associateBy({ it.id }, { it.name })
        val categoryNames = categories.associateBy({ it.id }, { it.name })
        val memoByDate = memos.associateBy({ it.memoDate }, { it.content })
        val normalizedQuery = normalizeForSearch(query)

        val matched = transactions.filter { tx ->
            matchesFilter(tx, filter) &&
                matchesQuery(tx, normalizedQuery, accountNames, categoryNames, memoByDate)
        }

        val sorted = matched.sortedWith(
            compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txDate }
                .thenBy(nullsLast(reverseOrder())) { it.txTime }
                .thenByDescending { it.id },
        )

        // Keep matching parents and children adjacent, without adding non-matching
        // transactions to the result or its accounting totals.
        val rows = sorted.groupBy { it.txDate }.values.flatMap { day ->
            orderDayRows(day, accountNames, categoryNames)
        }
        // A matching parent still displays its fixed-expanded children. Context
        // rows do not participate in the result count or filtered totals.
        val matchedIds = matched.mapTo(HashSet()) { it.id }
        val parentIds = matched.filter { it.splitRole == SplitRole.PARENT_TOTAL }.mapTo(HashSet()) { it.id }
        val contextualChildren = transactions.filter {
            it.parentId?.let(parentIds::contains) == true && it.id !in matchedIds
        }
        val displayRows = if (contextualChildren.isEmpty()) rows else
            (matched + contextualChildren).groupBy { it.txDate }.entries
                .sortedWith(compareBy(nullsLast(reverseOrder<String>())) { it.key })
                .flatMap { (_, day) ->
                    orderDayRows(day, accountNames, categoryNames).map { row ->
                        row.copy(isFilterContext = row.tx.id !in matchedIds)
                    }
                }

        return FilteredLedgerResult(
            rows = rows,
            count = rows.size,
            summary = AccountBalanceCalculator.totals(sorted),
            displayRows = displayRows,
        )
    }

    private fun orderDayRows(
        dayTxs: List<LedgerTransaction>,
        accountNames: Map<Long, String>,
        categoryNames: Map<Long, String>,
    ): List<LedgerRow> {
        val childrenByParent = dayTxs
            .filter { it.parentId != null }
            .groupBy { it.parentId!! }

        val topLevel = dayTxs
            .filter { it.parentId == null }
            .sortedWith(
                compareBy<LedgerTransaction, String?>(nullsLast(reverseOrder())) { it.txTime }
                    .thenByDescending { it.id },
            )

        val emittedIds = HashSet<Long>()
        val rows = ArrayList<LedgerRow>(dayTxs.size)

        for (tx in topLevel) {
            rows.add(toLedgerRow(tx, accountNames, categoryNames, isChild = false))
            emittedIds.add(tx.id)

            if (tx.splitRole == SplitRole.PARENT_TOTAL) {
                val orderedChildren = childrenByParent[tx.id].orEmpty().sortedWith(
                    compareBy<LedgerTransaction> {
                        if (it.splitRole == SplitRole.MY_EXPENSE) 0 else 1
                    }.thenBy { it.id },
                )
                for (child in orderedChildren) {
                    rows.add(toLedgerRow(child, accountNames, categoryNames, isChild = true))
                    emittedIds.add(child.id)
                }
            }
        }

        val orphanChildren = dayTxs
            .filter { it.id !in emittedIds }
            .sortedBy { it.id }
        for (child in orphanChildren) {
            rows.add(toLedgerRow(child, accountNames, categoryNames, isChild = true))
        }

        return rows
    }

    private fun toLedgerRow(
        tx: LedgerTransaction,
        accountNames: Map<Long, String>,
        categoryNames: Map<Long, String>,
        isChild: Boolean,
    ): LedgerRow = LedgerRow(
        tx = tx,
        categoryName = tx.categoryId?.let { categoryNames[it] },
        fromAccountName = tx.fromAccountId?.let { accountNames[it] },
        toAccountName = tx.toAccountId?.let { accountNames[it] },
        statusLabel = TxLabels.statusLabel(tx),
        isChild = isChild,
    )

    private fun matchesFilter(tx: LedgerTransaction, filter: FilterCriteria): Boolean {
        if (filter.startDate != null || filter.endDate != null) {
            val date = tx.txDate ?: return false
            if (filter.startDate != null && date < filter.startDate) return false
            if (filter.endDate != null && date > filter.endDate) return false
        }

        if (filter.accountIds.isNotEmpty()) {
            val fromMatch = tx.fromAccountId != null && tx.fromAccountId in filter.accountIds
            val toMatch = tx.toAccountId != null && tx.toAccountId in filter.accountIds
            if (!fromMatch && !toMatch) return false
        }

        if (filter.kinds.isNotEmpty() && filter.kinds.none { matchesKind(tx, it) }) {
            return false
        }

        if (filter.categoryIds.isNotEmpty() || filter.includeUncategorized) {
            if (tx.categoryId == null) {
                if (!filter.includeUncategorized) return false
            } else if (tx.categoryId !in filter.categoryIds) return false
        }

        if (filter.minAmount != null && tx.amount < filter.minAmount) return false
        if (filter.maxAmount != null && tx.amount > filter.maxAmount) return false

        return true
    }

    private fun matchesKind(tx: LedgerTransaction, kind: FilterKind): Boolean = when (kind) {
        FilterKind.EXPENSE -> tx.txType == TxType.EXPENSE
        FilterKind.INCOME -> tx.txType == TxType.INCOME
        FilterKind.TRANSFER -> tx.txType == TxType.TRANSFER
        FilterKind.SAVING -> tx.txType == TxType.SAVING
        FilterKind.ADVANCE_UNSETTLED ->
            tx.splitRole == SplitRole.ADVANCE_PAY && tx.settlementStatus == SettlementStatus.UNSETTLED
        FilterKind.ADVANCE_SETTLED ->
            tx.splitRole == SplitRole.ADVANCE_PAY && tx.settlementStatus == SettlementStatus.SETTLED
        FilterKind.SETTLEMENT_IN -> tx.splitRole == SplitRole.SETTLEMENT_IN
    }

    private fun matchesQuery(
        tx: LedgerTransaction,
        normalizedQuery: String,
        accountNames: Map<Long, String>,
        categoryNames: Map<Long, String>,
        memoByDate: Map<String, String>,
    ): Boolean {
        if (normalizedQuery.isEmpty()) return true
        val candidates = listOf(
            tx.description,
            tx.merchantRaw,
            tx.categoryId?.let { categoryNames[it] }.orEmpty(),
            tx.fromAccountId?.let { accountNames[it] }.orEmpty(),
            tx.toAccountId?.let { accountNames[it] }.orEmpty(),
            tx.counterpartyName,
            tx.txDate?.let { memoByDate[it] }.orEmpty(),
            TxLabels.statusLabel(tx),
            TxLabels.typeLabel(tx.txType),
        )
        return candidates.any { candidate ->
            candidate.isNotEmpty() && normalizeForSearch(candidate).contains(normalizedQuery)
        }
    }
}
