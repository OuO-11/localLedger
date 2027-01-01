package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.SplitEngine
import com.localledger.app.domain.model.AdvanceRow
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitError
import com.localledger.app.domain.model.SplitRole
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
            val now = nowProvider.now()
            val children = if (parent.splitRole == SplitRole.PARENT_TOTAL) txRepo.getChildren(parent.id) else emptyList()
            val existingAdvances = children.filter { it.splitRole == SplitRole.ADVANCE_PAY }.associateBy { it.id }
            val providedIds = rows.mapNotNull { it.existingTxId }
            if (providedIds.distinct().size != providedIds.size || providedIds.any { it !in existingAdvances }) {
                throw SplitError.NotSplittable(parent.id, "기존 대납 행이 변경되었습니다. 다시 열어 주세요.")
            }
            for (settled in existingAdvances.values.filter { it.settlementStatus == SettlementStatus.SETTLED }) {
                val row = rows.find { it.existingTxId == settled.id }
                if (row == null || row.amount != settled.amount || row.name.trim() != settled.counterpartyName) {
                    throw SplitError.NotSplittable(parent.id, "정산완료 행은 먼저 연결된 정산받음 내역을 삭제한 뒤 수정할 수 있습니다.")
                }
            }
            val original = if (parent.splitRole == SplitRole.PARENT_TOTAL) parent.copy(splitRole = SplitRole.NONE) else parent
            val plan = SplitEngine.plan(parent = original, rows = rows, now = now).getOrThrow()
            txRepo.update(plan.parent)
            var advanceIndex = 0
            val keptIds = mutableSetOf<Long>()
            val savedIds = plan.children.map { child ->
                val existing = if (child.splitRole == SplitRole.MY_EXPENSE) {
                    children.firstOrNull { it.splitRole == SplitRole.MY_EXPENSE }
                } else {
                    rows[advanceIndex++].existingTxId?.let { existingAdvances[it] }
                }
                if (existing == null) {
                    txRepo.insert(child)
                } else {
                    // Keep the user's detail/category edits and any existing settlement link.
                    txRepo.update(existing.copy(amount = child.amount, counterpartyName = child.counterpartyName, updatedAt = now))
                    keptIds.add(existing.id)
                    existing.id
                }
            }
            val removedIds = children.filter { it.id !in keptIds }.map { it.id }
            if (removedIds.isNotEmpty()) txRepo.deleteByIds(removedIds)
            savedIds
        }
    }
}
