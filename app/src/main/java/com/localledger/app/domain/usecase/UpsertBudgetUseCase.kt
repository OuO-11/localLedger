package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.BudgetRepository

class UpsertBudgetUseCase(
    private val budgetRepo: BudgetRepository,
) {
    suspend operator fun invoke(
        categoryId: Long?,
        year: Int,
        month: Int,
        amount: Long,
    ): Result<Unit> = resultOf {
        if (amount < 0L) {
            throw ValidationError.InvalidAmount(amount)
        }
        val isCommon = year == 0 && month == 0
        val isSpecific = year > 0 && month in 1..12
        if (!isCommon && !isSpecific) {
            throw ValidationError.InvalidDate("$year-$month")
        }

        val existing = budgetRepo.findBudget(year = year, month = month, categoryId = categoryId)
        if (existing != null) {
            budgetRepo.updateBudget(existing.copy(amount = amount))
        } else {
            budgetRepo.insertBudget(
                Budget(
                    id = 0L,
                    year = year,
                    month = month,
                    categoryId = categoryId,
                    amount = amount,
                ),
            )
        }
    }
}
