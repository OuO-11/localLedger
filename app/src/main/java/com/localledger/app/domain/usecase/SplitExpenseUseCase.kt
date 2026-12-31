package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.SplitEngine
import com.localledger.app.domain.model.AdvanceRow
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class SplitExpenseUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(
        parentTxId: Long,
        rows: List<AdvanceRow>,
    ): Result<List<Long>> = resultOf {
        runner.inTransaction {
            val parent = txRepo.getById(parentTxId) ?: throw ValidationError.NotFound(parentTxId)
            val plan = SplitEngine.plan(parent = parent, rows = rows, now = nowProvider.now()).getOrThrow()
            txRepo.update(plan.parent)
            plan.children.map { child -> txRepo.insert(child) }
        }
    }
}
