package com.localledger.app.domain.engine

import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.BudgetProgress
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.CategoryStat
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType
import java.util.Locale

object StatsCalculator {

    fun monthlyTotals(transactions: List<LedgerTransaction>): Map<String, TotalsSummary> {
        val buckets = sortedMapOf<String, TotalsSummary>()
        for (tx in transactions) {
            if (!tx.includeInTotals) continue
            val date = tx.txDate ?: continue
            if (date.length < 7) continue
            val ym = date.substring(0, 7)
            val delta = when (tx.txType) {
                TxType.EXPENSE -> TotalsSummary(expense = tx.amount)
                TxType.INCOME -> TotalsSummary(income = tx.amount)
                TxType.SAVING -> TotalsSummary(saving = tx.amount)
                else -> continue
            }
            buckets[ym] = (buckets[ym] ?: TotalsSummary()) + delta
        }
        return buckets
    }

    fun categoryStats(
        transactions: List<LedgerTransaction>,
        categories: List<Category>,
        type: TxType,
    ): List<CategoryStat> {
        val nameById = categories.associateBy({ it.id }, { it.name })
        val sums = LinkedHashMap<Long?, Long>()
        var grandTotal = 0L

        for (tx in transactions) {
            if (!tx.includeInTotals || tx.txType != type) continue
            sums[tx.categoryId] = (sums[tx.categoryId] ?: 0L) + tx.amount
            grandTotal += tx.amount
        }

        return sums.entries
            .map { (categoryId, amount) ->
                val ratio = if (grandTotal > 0L) amount * 100.0 / grandTotal else 0.0
                val name = categoryId?.let { nameById[it] } ?: "미분류"
                CategoryStat(
                    categoryId = categoryId,
                    categoryName = name,
                    amount = amount,
                    ratioPercent = ratio,
                )
            }
            .sortedWith(compareByDescending<CategoryStat> { it.amount }.thenBy { it.categoryName })
    }

    fun budgetProgress(
        budgets: List<Budget>,
        transactions: List<LedgerTransaction>,
        categories: List<Category>,
        year: Int,
        month: Int,
    ): List<BudgetProgress> {
        val categoryById = categories.associateBy { it.id }
        val ymPrefix = String.format(Locale.ROOT, "%04d-%02d", year, month)

        val monthBudgets = budgets.filter { it.year == year && it.month == month }.associateBy { it.categoryId }
        val commonBudgets = budgets.filter { it.year == 0 && it.month == 0 }.associateBy { it.categoryId }
        val allCategoryKeys = LinkedHashSet<Long?>().apply {
            addAll(monthBudgets.keys)
            addAll(commonBudgets.keys)
        }

        var totalExpense = 0L
        val expenseByCategory = HashMap<Long?, Long>()
        for (tx in transactions) {
            if (!tx.includeInTotals || tx.txType != TxType.EXPENSE) continue
            val date = tx.txDate ?: continue
            if (!date.startsWith(ymPrefix)) continue
            totalExpense += tx.amount
            expenseByCategory[tx.categoryId] = (expenseByCategory[tx.categoryId] ?: 0L) + tx.amount
        }

        return allCategoryKeys
            .mapNotNull { categoryId ->
                val specific = monthBudgets[categoryId]
                val chosen = specific ?: commonBudgets[categoryId] ?: return@mapNotNull null
                val used = if (categoryId == null) totalExpense else (expenseByCategory[categoryId] ?: 0L)
                val rate = when {
                    chosen.amount > 0L -> used * 100.0 / chosen.amount
                    used > 0L -> 100.0
                    else -> 0.0
                }
                val name = if (categoryId == null) "전체 예산" else (categoryById[categoryId]?.name ?: "미분류")
                BudgetProgress(
                    budgetId = chosen.id,
                    categoryId = categoryId,
                    categoryName = name,
                    budgetAmount = chosen.amount,
                    usedAmount = used,
                    ratePercent = rate,
                    isOver = used > chosen.amount,
                    isCommonFallback = specific == null,
                )
            }
            .sortedWith(
                compareBy<BudgetProgress> { if (it.categoryId == null) 0 else 1 }
                    .thenBy { it.categoryId?.let { id -> categoryById[id]?.sortOrder } ?: 0 }
                    .thenBy { it.categoryName },
            )
    }
}
