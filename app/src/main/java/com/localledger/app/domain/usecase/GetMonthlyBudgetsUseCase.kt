package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.StatsCalculator
import com.localledger.app.domain.model.BudgetProgress
import com.localledger.app.domain.repository.BudgetRepository
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetMonthlyBudgetsUseCase(
    private val budgetRepo: BudgetRepository,
    private val txRepo: TransactionRepository,
    private val categoryRepo: CategoryRepository,
) {
    operator fun invoke(year: Int, month: Int): Flow<List<BudgetProgress>> {
        require(month in 1..12) { "월은 1~12 사이여야 합니다: $month" }
        return combine(
            budgetRepo.observeBudgetsForMonth(year, month),
            txRepo.observeByMonth(year, month),
            categoryRepo.observeCategories(),
        ) { budgets, txs, categories ->
            StatsCalculator.budgetProgress(
                budgets = budgets,
                transactions = txs,
                categories = categories,
                year = year,
                month = month,
            )
        }
    }
}
