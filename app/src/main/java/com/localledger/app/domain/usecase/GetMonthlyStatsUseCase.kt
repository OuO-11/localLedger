package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.StatsCalculator
import com.localledger.app.domain.model.CategoryStat
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetMonthlyStatsUseCase(
    private val txRepo: TransactionRepository,
    private val categoryRepo: CategoryRepository,
) {
    operator fun invoke(year: Int, month: Int, type: TxType): Flow<List<CategoryStat>> {
        require(month in 1..12) { "월은 1~12 사이여야 합니다: $month" }
        return combine(
            txRepo.observeByMonth(year, month),
            categoryRepo.observeCategories(),
        ) { txs, categories ->
            StatsCalculator.categoryStats(
                transactions = txs,
                categories = categories,
                type = type,
            )
        }
    }
}
