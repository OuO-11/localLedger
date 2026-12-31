package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.DeleteError
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.SettledHandlingMode
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class DeleteTransactionUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(
        txId: Long,
        settledMode: SettledHandlingMode? = null,
    ): Result<Unit> = resultOf {
        runner.inTransaction {
            val target = txRepo.getById(txId) ?: throw ValidationError.NotFound(txId)
            val now = nowProvider.now()

            val isImmutableChild =
                (target.splitRole == SplitRole.MY_EXPENSE || target.splitRole == SplitRole.ADVANCE_PAY) &&
                    target.parentId != null
            if (isImmutableChild) {
                throw DeleteError.ChildImmutable(target.id)
            }

            when (target.splitRole) {
                SplitRole.SETTLEMENT_IN -> {
                    val linkedAdvances = txRepo.getAdvancesSettledBy(target.id)
                    for (advance in linkedAdvances) {
                        txRepo.update(
                            advance.copy(
                                settlementStatus = SettlementStatus.UNSETTLED,
                                settledByTxId = null,
                                updatedAt = now,
                            ),
                        )
                    }
                    txRepo.deleteById(target.id)
                }

                SplitRole.PARENT_TOTAL -> {
                    val children = txRepo.getChildren(target.id)
                    handleSettledChildren(
                        txRepo = txRepo,
                        parentId = target.id,
                        children = children,
                        mode = settledMode,
                        now = now,
                    )
                    if (children.isNotEmpty()) {
                        txRepo.deleteByIds(children.map { it.id })
                    }
                    txRepo.deleteById(target.id)
                }

                else -> {
                    txRepo.deleteById(target.id)
                }
            }
        }
    }
}
