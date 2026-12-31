package com.localledger.app.domain.engine

import com.localledger.app.domain.model.AdvanceRow
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitError
import com.localledger.app.domain.model.SplitPlan
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType

object SplitEngine {

    fun validate(total: Long, rows: List<AdvanceRow>): SplitError? {
        if (total <= 0L) {
            return SplitError.InvalidRow(index = -1, reason = "총 결제 금액은 0보다 커야 합니다.")
        }
        if (rows.isEmpty()) {
            return SplitError.EmptyRows()
        }

        var sum = 0L
        for (index in rows.indices) {
            val row = rows[index]
            if (row.name.trim().isEmpty()) {
                return SplitError.InvalidRow(index = index, reason = "대납자 이름이 비어 있습니다.")
            }
            if (row.amount <= 0L) {
                return SplitError.InvalidRow(index = index, reason = "대납 금액은 0보다 커야 합니다.")
            }
            sum = try {
                Math.addExact(sum, row.amount)
            } catch (_: ArithmeticException) {
                return SplitError.ExceedsTotal(total = total, advanceSum = Long.MAX_VALUE)
            }
        }

        if (sum > total) {
            return SplitError.ExceedsTotal(total = total, advanceSum = sum)
        }
        return null
    }

    fun plan(
        parent: LedgerTransaction,
        rows: List<AdvanceRow>,
        now: String,
    ): Result<SplitPlan> {
        if (parent.parentId != null) {
            return Result.failure(SplitError.NotSplittable(parent.id, "세부단 거래는 다시 분할할 수 없습니다."))
        }
        if (parent.splitRole != SplitRole.NONE) {
            return Result.failure(SplitError.NotSplittable(parent.id, "이미 분할되었거나 특수 역할 거래입니다."))
        }
        if (parent.txType != TxType.EXPENSE) {
            return Result.failure(SplitError.NotSplittable(parent.id, "지출 거래만 대납 분할할 수 있습니다."))
        }

        val validationError = validate(parent.amount, rows)
        if (validationError != null) {
            return Result.failure(validationError)
        }

        var advanceSum = 0L
        for (row in rows) {
            advanceSum += row.amount
        }
        val remaining = parent.amount - advanceSum

        val updatedParent = parent.copy(
            splitRole = SplitRole.PARENT_TOTAL,
            includeInTotals = false,
            updatedAt = now,
        )

        val children = ArrayList<LedgerTransaction>(rows.size + if (remaining > 0L) 1 else 0)
        if (remaining > 0L) {
            children.add(
                LedgerTransaction(
                    id = 0L,
                    parentId = parent.id,
                    splitRole = SplitRole.MY_EXPENSE,
                    txType = TxType.EXPENSE,
                    txDate = parent.txDate,
                    txTime = parent.txTime,
                    amount = remaining,
                    fromAccountId = parent.fromAccountId,
                    toAccountId = null,
                    categoryId = parent.categoryId,
                    counterpartyName = "",
                    settlementStatus = SettlementStatus.NONE,
                    settledByTxId = null,
                    merchantRaw = parent.merchantRaw,
                    description = parent.description,
                    includeInTotals = true,
                    reviewStatus = parent.reviewStatus,
                    updatedAt = now,
                ),
            )
        }

        for (row in rows) {
            children.add(
                LedgerTransaction(
                    id = 0L,
                    parentId = parent.id,
                    splitRole = SplitRole.ADVANCE_PAY,
                    txType = TxType.DEBT_LEND,
                    txDate = parent.txDate,
                    txTime = parent.txTime,
                    amount = row.amount,
                    fromAccountId = parent.fromAccountId,
                    toAccountId = null,
                    categoryId = parent.categoryId,
                    counterpartyName = row.name.trim(),
                    settlementStatus = SettlementStatus.UNSETTLED,
                    settledByTxId = null,
                    merchantRaw = parent.merchantRaw,
                    description = parent.description,
                    includeInTotals = false,
                    reviewStatus = parent.reviewStatus,
                    updatedAt = now,
                ),
            )
        }

        return Result.success(SplitPlan(parent = updatedParent, children = children))
    }
}
