package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementError
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.TransactionRepository
import com.localledger.app.domain.repository.TransactionRunner

class SettleAdvanceManuallyUseCase(
    private val runner: TransactionRunner,
    private val txRepo: TransactionRepository,
    private val accountRepo: AccountRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(
        advanceTxId: Long,
        depositAccountId: Long,
        settledDate: String,
    ): Result<Long> = resultOf {
        Validators.requireIsoDate(settledDate)
        runner.inTransaction {
            val advance = txRepo.getById(advanceTxId) ?: throw ValidationError.NotFound(advanceTxId)
            if (advance.splitRole != SplitRole.ADVANCE_PAY) {
                throw SettlementError.NotAdvance(advance.id)
            }
            if (advance.settlementStatus == SettlementStatus.SETTLED) {
                throw SettlementError.AlreadySettled(advance.id)
            }
            accountRepo.getAccount(depositAccountId) ?: throw ValidationError.NotFound(depositAccountId)

            val now = nowProvider.now()
            val settlementTx = LedgerTransaction(
                id = 0L,
                parentId = null,
                splitRole = SplitRole.SETTLEMENT_IN,
                txType = TxType.DEBT_COLLECT,
                txDate = settledDate,
                txTime = null,
                amount = advance.amount,
                fromAccountId = null,
                toAccountId = depositAccountId,
                categoryId = null,
                counterpartyName = advance.counterpartyName,
                settlementStatus = SettlementStatus.NONE,
                settledByTxId = null,
                merchantRaw = advance.counterpartyName,
                description = "${advance.counterpartyName} 정산받음".trim(),
                includeInTotals = false,
                reviewStatus = ReviewStatus.USER_CONFIRMED,
                updatedAt = now,
            )
            val settlementId = txRepo.insert(settlementTx)
            txRepo.update(
                advance.copy(
                    settlementStatus = SettlementStatus.SETTLED,
                    settledByTxId = settlementId,
                    updatedAt = now,
                ),
            )
            settlementId
        }
    }
}
