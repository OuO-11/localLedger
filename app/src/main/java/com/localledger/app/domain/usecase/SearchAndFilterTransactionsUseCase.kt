package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.LedgerQueryEngine
import com.localledger.app.domain.model.FilterCriteria
import com.localledger.app.domain.model.FilteredLedgerResult
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.CategoryRepository
import com.localledger.app.domain.repository.DailyMemoRepository
import com.localledger.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn

class SearchAndFilterTransactionsUseCase(
    private val txRepo: TransactionRepository,
    private val accountRepo: AccountRepository,
    private val categoryRepo: CategoryRepository,
    private val memoRepo: DailyMemoRepository,
) {
    operator fun invoke(query: String, filter: FilterCriteria): Flow<FilteredLedgerResult> =
        combine(
            txRepo.observeAll(),
            accountRepo.observeAccounts(),
            categoryRepo.observeCategories(),
            memoRepo.observeAllMemos(),
        ) { txs, accounts, categories, memos ->
            LedgerQueryEngine.searchAndFilter(
                query = query,
                filter = filter,
                transactions = txs,
                accounts = accounts,
                categories = categories,
                memos = memos,
            )
        }.flowOn(Dispatchers.Default)
}
