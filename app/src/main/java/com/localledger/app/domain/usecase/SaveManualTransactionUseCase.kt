package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.SplitEngine
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.ManualTxDraft
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class SaveManualTransactionUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(draft: ManualTxDraft): Result<Long> = resultOf {
        if (draft.amount <= 0L) {
            throw ValidationError.InvalidAmount(draft.amount)
        }
        Validators.requireIsoDate(draft.txDate)

        val (fromId, toId) = when (draft.txType) {
            TxType.EXPENSE -> {
                val from = draft.fromAccountId ?: throw ValidationError.MissingAccount()
                from to null
            }

            TxType.INCOME -> {
                val to = draft.toAccountId ?: throw ValidationError.MissingAccount()
                null to to
            }

            TxType.TRANSFER, TxType.SAVING -> {
                val from = draft.fromAccountId ?: throw ValidationError.MissingAccount()
                val to = draft.toAccountId ?: throw ValidationError.MissingAccount()
                if (from == to) throw ValidationError.SameAccount()
                from to to
            }

            else -> throw ValidationError.UnsupportedType(draft.txType)
        }

        if (draft.splitRows.isNotEmpty()) {
            if (draft.txType != TxType.EXPENSE) {
                throw ValidationError.SplitNotAllowed()
            }
            val splitError = SplitEngine.validate(draft.amount, draft.splitRows)
            if (splitError != null) {
                throw splitError
            }
        }

        val includeInTotals = draft.txType == TxType.INCOME ||
            draft.txType == TxType.EXPENSE ||
            draft.txType == TxType.SAVING

        runner.inTransaction {
            val now = nowProvider.now()
            val baseTx = LedgerTransaction(
                id = 0L,
                parentId = null,
                splitRole = SplitRole.NONE,
                txType = draft.txType,
                txDate = draft.txDate,
                txTime = draft.txTime,
                amount = draft.amount,
                fromAccountId = fromId,
                toAccountId = toId,
                categoryId = draft.categoryId,
                counterpartyName = "",
                settlementStatus = SettlementStatus.NONE,
                settledByTxId = null,
                merchantRaw = draft.merchantRaw.trim(),
                description = draft.description.trim(),
                includeInTotals = includeInTotals,
                reviewStatus = ReviewStatus.USER_CONFIRMED,
                updatedAt = now,
            )
            val savedId = txRepo.insert(baseTx)

            if (draft.splitRows.isNotEmpty()) {
                val plan = SplitEngine.plan(
                    parent = baseTx.copy(id = savedId),
                    rows = draft.splitRows,
                    now = now,
                ).getOrThrow()
                txRepo.update(plan.parent)
                for (child in plan.children) {
                    txRepo.insert(child)
                }
            }
            savedId
        }
    }
}
