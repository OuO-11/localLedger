package com.localledger.app.domain.engine

import com.localledger.app.domain.model.IntegrityIssue
import com.localledger.app.domain.model.IntegrityReport
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType

object IntegrityChecker {

    fun check(
        transactions: List<LedgerTransaction>,
        dbMonthlyTotals: Map<String, TotalsSummary>? = null,
    ): IntegrityReport {
        val issues = ArrayList<IntegrityIssue>()
        val txById = transactions.associateBy { it.id }
        val childrenByParent = transactions
            .filter { it.parentId != null }
            .groupBy { it.parentId!! }

        for (tx in transactions) {
            if (tx.amount <= 0L) {
                issues.add(IntegrityIssue.NonPositiveAmount(tx.id, tx.amount))
            }

            if (tx.splitRole == SplitRole.PARENT_TOTAL) {
                val childSum = childrenByParent[tx.id].orEmpty().sumOf { it.amount }
                if (childSum != tx.amount) {
                    issues.add(
                        IntegrityIssue.ParentChildSumMismatch(
                            parentId = tx.id,
                            parentAmount = tx.amount,
                            childSum = childSum,
                        ),
                    )
                }
            }

            val isChildRole = tx.splitRole == SplitRole.MY_EXPENSE || tx.splitRole == SplitRole.ADVANCE_PAY
            if (isChildRole && tx.parentId == null) {
                issues.add(IntegrityIssue.ChildWithoutParent(tx.id))
            }

            val parentId = tx.parentId
            if (parentId != null) {
                val parent = txById[parentId]
                if (parent == null) {
                    issues.add(IntegrityIssue.OrphanChild(tx.id, parentId))
                } else if (parent.splitRole != SplitRole.PARENT_TOTAL) {
                    issues.add(IntegrityIssue.InvalidParentRole(tx.id, parentId))
                }
            }

            if (tx.splitRole == SplitRole.ADVANCE_PAY) {
                when (tx.settlementStatus) {
                    SettlementStatus.SETTLED -> {
                        val settledById = tx.settledByTxId
                        if (settledById == null) {
                            issues.add(
                                IntegrityIssue.BrokenSettlementLink(
                                    txId = tx.id,
                                    settledByTxId = null,
                                    reason = "정산완료 상태이나 settled_by_tx_id가 비어 있습니다.",
                                ),
                            )
                        } else {
                            val target = txById[settledById]
                            if (target == null) {
                                issues.add(
                                    IntegrityIssue.BrokenSettlementLink(
                                        txId = tx.id,
                                        settledByTxId = settledById,
                                        reason = "연결된 정산 입금 거래를 찾을 수 없습니다.",
                                    ),
                                )
                            } else if (target.splitRole != SplitRole.SETTLEMENT_IN) {
                                issues.add(
                                    IntegrityIssue.BrokenSettlementLink(
                                        txId = tx.id,
                                        settledByTxId = settledById,
                                        reason = "연결된 거래가 SETTLEMENT_IN 역할이 아닙니다.",
                                    ),
                                )
                            }
                        }
                    }

                    SettlementStatus.UNSETTLED -> {
                        if (tx.settledByTxId != null) {
                            issues.add(
                                IntegrityIssue.BrokenSettlementLink(
                                    txId = tx.id,
                                    settledByTxId = tx.settledByTxId,
                                    reason = "미정산 상태이나 settled_by_tx_id가 남아 있습니다.",
                                ),
                            )
                        }
                    }

                    SettlementStatus.NONE -> Unit
                }
            } else if (tx.settledByTxId != null) {
                issues.add(
                    IntegrityIssue.BrokenSettlementLink(
                        txId = tx.id,
                        settledByTxId = tx.settledByTxId,
                        reason = "ADVANCE_PAY가 아닌 거래에 settled_by_tx_id가 설정되어 있습니다.",
                    ),
                )
            }
        }

        val ledgerMonthly = StatsCalculator.monthlyTotals(transactions)
        val txsByMonth = transactions
            .filter { it.txDate != null && it.txDate.length >= 7 }
            .groupBy { it.txDate!!.substring(0, 7) }

        for ((ym, ledgerTotals) in ledgerMonthly) {
            val monthTxs = txsByMonth[ym].orEmpty()
            val statsTotals = TotalsSummary(
                expense = StatsCalculator.categoryStats(monthTxs, emptyList(), TxType.EXPENSE).sumOf { it.amount },
                income = StatsCalculator.categoryStats(monthTxs, emptyList(), TxType.INCOME).sumOf { it.amount },
                saving = StatsCalculator.categoryStats(monthTxs, emptyList(), TxType.SAVING).sumOf { it.amount },
            )
            if (ledgerTotals != statsTotals) {
                issues.add(
                    IntegrityIssue.MonthlyTotalMismatch(
                        yearMonth = ym,
                        ledger = ledgerTotals,
                        other = statsTotals,
                        source = "STATS",
                    ),
                )
            }
        }

        if (dbMonthlyTotals != null) {
            val allMonths = (ledgerMonthly.keys + dbMonthlyTotals.keys).toSortedSet()
            for (ym in allMonths) {
                val ledgerTotals = ledgerMonthly[ym] ?: TotalsSummary()
                val dbTotals = dbMonthlyTotals[ym] ?: TotalsSummary()
                if (ledgerTotals != dbTotals) {
                    issues.add(
                        IntegrityIssue.MonthlyTotalMismatch(
                            yearMonth = ym,
                            ledger = ledgerTotals,
                            other = dbTotals,
                            source = "DB",
                        ),
                    )
                }
            }
        }

        return IntegrityReport(issues = issues, checkedCount = transactions.size)
    }
}
