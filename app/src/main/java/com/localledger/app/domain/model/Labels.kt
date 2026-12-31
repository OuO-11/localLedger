package com.localledger.app.domain.model

object TxLabels {
    fun typeLabel(txType: TxType): String = when (txType) {
        TxType.INCOME -> "수입"
        TxType.EXPENSE -> "지출"
        TxType.TRANSFER -> "이동"
        TxType.SAVING -> "저축"
        TxType.DEBT_LEND -> "빌려준 돈"
        TxType.DEBT_COLLECT -> "받은 돈"
        TxType.DEBT_BORROW -> "빌린 돈"
        TxType.DEBT_REPAY -> "갚은 돈"
    }

    fun statusLabel(tx: LedgerTransaction): String = when {
        tx.splitRole == SplitRole.ADVANCE_PAY && tx.settlementStatus == SettlementStatus.UNSETTLED -> "대납·미정산"
        tx.splitRole == SplitRole.ADVANCE_PAY && tx.settlementStatus == SettlementStatus.SETTLED -> "대납·정산완료"
        tx.splitRole == SplitRole.SETTLEMENT_IN -> "정산받음"
        tx.splitRole == SplitRole.MY_EXPENSE -> "내 지출"
        tx.splitRole == SplitRole.PARENT_TOTAL -> "대납 분할"
        else -> typeLabel(tx.txType)
    }
}
