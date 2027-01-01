package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class UpdateTransactionUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(
        txId: Long,
        categoryId: Long?,
        description: String,
        counterpartyName: String? = null,
    ): Result<Unit> = resultOf {
        runner.inTransaction {
            val existing = txRepo.getById(txId) ?: throw ValidationError.NotFound(txId)
            val now = nowProvider.now()
            val updated = existing.copy(
                categoryId = categoryId,
                description = description.trim(),
                counterpartyName = counterpartyName?.trim() ?: existing.counterpartyName,
                updatedAt = now,
            )
            txRepo.update(updated)

            if (existing.splitRole == SplitRole.PARENT_TOTAL && existing.categoryId != categoryId) {
                val children = txRepo.getChildren(existing.id)
                for (child in children) {
                    txRepo.update(
                        child.copy(
                            categoryId = categoryId,
                            updatedAt = now,
                        ),
                    )
                }
            }
        }
    }
}
