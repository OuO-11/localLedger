package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.LedgerQueryEngine
import com.localledger.app.domain.model.LedgerMonthData
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.DailyMemoRepository
import com.localledger.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn

class GetLedgerByMonthUseCase(
    private val txRepo: TransactionRepository,
    private val accountRepo: AccountRepository,
    private val categoryRepo: CategoryRepository,
    private val memoRepo: DailyMemoRepository,
) {
    operator fun invoke(year: Int, month: Int): Flow<LedgerMonthData> {
        require(month in 1..12) { "월은 1~12 사이여야 합니다: $month" }
        return combine(
            txRepo.observeByMonth(year, month),
            accountRepo.observeAccounts(),
            categoryRepo.observeCategories(),
            memoRepo.observeMemosByMonth(year, month),
        ) { txs, accounts, categories, memos ->
            LedgerQueryEngine.assembleMonth(
                year = year,
                month = month,
                transactions = txs,
                accounts = accounts,
                categories = categories,
                memos = memos,
            )
        }.flowOn(Dispatchers.Default)
    }
}
