package com.localledger.app.domain.model

data class SplitPlan(
    val parent: LedgerTransaction,
    val children: List<LedgerTransaction>,
)

data class LedgerRow(
    val tx: LedgerTransaction,
    val categoryName: String?,
    val fromAccountName: String?,
    val toAccountName: String?,
    val statusLabel: String,
    val isChild: Boolean,
    val isFilterContext: Boolean = false,
)

data class LedgerDay(
    val date: String?,
    val rows: List<LedgerRow>,
    val memo: String?,
    val totals: TotalsSummary,
)

data class LedgerMonthData(
    val year: Int,
    val month: Int,
    val days: List<LedgerDay>,
    val summary: TotalsSummary,
)

data class FilteredLedgerResult(
    val rows: List<LedgerRow>,
    val count: Int,
    val summary: TotalsSummary,
    val displayRows: List<LedgerRow> = rows,
)

data class AccountBalance(
    val account: Account,
    val balance: Long,
)

data class AssetGroup(
    val kind: AssetGroupKind,
    val accounts: List<AccountBalance>,
    val subtotal: Long,
)

data class AssetOverview(
    val groups: List<AssetGroup>,
    val totalBalance: Long,
    val unsettled: List<LedgerTransaction>,
    val unsettledTotal: Long,
)

data class CategoryStat(
    val categoryId: Long?,
    val categoryName: String,
    val amount: Long,
    val ratioPercent: Double,
)

data class BudgetProgress(
    val budgetId: Long,
    val categoryId: Long?,
    val categoryName: String,
    val budgetAmount: Long,
    val usedAmount: Long,
    val ratePercent: Double,
    val isOver: Boolean,
    val isCommonFallback: Boolean,
)

sealed interface IntegrityIssue {
    data class NonPositiveAmount(
        val txId: Long,
        val amount: Long,
    ) : IntegrityIssue

    data class ParentChildSumMismatch(
        val parentId: Long,
        val parentAmount: Long,
        val childSum: Long,
    ) : IntegrityIssue

    data class ChildWithoutParent(
        val txId: Long,
    ) : IntegrityIssue

    data class OrphanChild(
        val txId: Long,
        val missingParentId: Long,
    ) : IntegrityIssue

    data class InvalidParentRole(
        val txId: Long,
        val parentId: Long,
    ) : IntegrityIssue

    data class BrokenSettlementLink(
        val txId: Long,
        val settledByTxId: Long?,
        val reason: String,
    ) : IntegrityIssue

    data class MonthlyTotalMismatch(
        val yearMonth: String,
        val ledger: TotalsSummary,
        val other: TotalsSummary,
        val source: String,
    ) : IntegrityIssue
}

data class IntegrityReport(
    val issues: List<IntegrityIssue>,
    val checkedCount: Int,
) {
    val isClean: Boolean get() = issues.isEmpty()
}

data class MonthlyCheck(
    val yearMonth: String,
    val source: TotalsSummary,
    val migrated: TotalsSummary,
) {
    val matches: Boolean get() = source == migrated
}

data class MigrationSummary(
    val sourceCashbookRows: Int,
    val migratedCashbookRows: Int,
    val synthesizedParentRows: Int,
    val skippedZeroAmountRows: Int,
    val accountsImported: Int,
    val autoCreatedAccounts: Int,
    val categoriesImported: Int,
    val budgetsImported: Int,
    val fanRows: Int,
    val settledLinks: Int,
    val unsettledAdvances: Int,
    val skippedPushMessages: Long,
    val seededMerchantStats: Int,
    val needsReviewRows: Int,
    val monthlyChecks: List<MonthlyCheck>,
    val warnings: List<String>,
) {
    val isVerified: Boolean
        get() = monthlyChecks.all { it.matches } &&
            sourceCashbookRows == migratedCashbookRows + skippedZeroAmountRows
}
