package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.DeleteError
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettledHandlingMode
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.repository.TransactionRepository

internal suspend fun handleSettledChildren(
    txRepo: TransactionRepository,
    parentId: Long,
    children: List<LedgerTransaction>,
    mode: SettledHandlingMode?,
    now: String,
) {
    val settledChildren = children.filter {
        it.splitRole == SplitRole.ADVANCE_PAY &&
            it.settlementStatus == SettlementStatus.SETTLED &&
            it.settledByTxId != null
    }
    if (settledChildren.isEmpty()) return

    if (mode == null) {
        throw DeleteError.SettledModeRequired(
            parentId = parentId,
            settledCount = settledChildren.size,
        )
    }

    val settlementIds = settledChildren.mapNotNull { it.settledByTxId }.distinct()
    for (settlementId in settlementIds) {
        val settlementTx = txRepo.getById(settlementId) ?: continue
        when (mode) {
            SettledHandlingMode.CONVERT_TO_INCOME -> {
                txRepo.update(
                    settlementTx.copy(
                        txType = TxType.INCOME,
                        splitRole = SplitRole.NONE,
                        includeInTotals = true,
                        settlementStatus = SettlementStatus.NONE,
                        updatedAt = now,
                    ),
                )
            }

            SettledHandlingMode.DELETE_ALL -> {
                txRepo.deleteById(settlementTx.id)
            }
        }
    }
}
