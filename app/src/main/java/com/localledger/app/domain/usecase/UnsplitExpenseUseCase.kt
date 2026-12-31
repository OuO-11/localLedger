package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.SettledHandlingMode
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitError
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class UnsplitExpenseUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(
        parentTxId: Long,
        settledMode: SettledHandlingMode? = null,
    ): Result<Unit> = resultOf {
        runner.inTransaction {
            val parent = txRepo.getById(parentTxId) ?: throw ValidationError.NotFound(parentTxId)
            if (parent.splitRole != SplitRole.PARENT_TOTAL) {
                throw SplitError.NotSplit(parent.id)
            }
            val now = nowProvider.now()
            val children = txRepo.getChildren(parent.id)

            handleSettledChildren(
                txRepo = txRepo,
                parentId = parent.id,
                children = children,
                mode = settledMode,
                now = now,
            )

            if (children.isNotEmpty()) {
                txRepo.deleteByIds(children.map { it.id })
            }

            txRepo.update(
                parent.copy(
                    splitRole = SplitRole.NONE,
                    txType = TxType.EXPENSE,
                    includeInTotals = true,
                    settlementStatus = SettlementStatus.NONE,
                    settledByTxId = null,
                    counterpartyName = "",
                    updatedAt = now,
                ),
            )
        }
    }
}
