package com.localledger.app.domain.model

data class Account(
    val id: Long = 0L,
    val name: String,
    val institution: String = "",
    val type: AccountType,
    val initialBalance: Long = 0L,
    val linkedAccountId: Long? = null,
    val billingDay: Int? = null,
    val colorHex: String = "#64748B",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
)

data class Category(
    val id: Long = 0L,
    val txType: CategoryType,
    val name: String,
    val sortOrder: Int = 0,
)

data class LedgerTransaction(
    val id: Long = 0L,
    val parentId: Long? = null,
    val splitRole: SplitRole = SplitRole.NONE,
    val txType: TxType,
    val txDate: String?,
    val txTime: String? = null,
    val amount: Long,
    val fromAccountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val counterpartyName: String = "",
    val settlementStatus: SettlementStatus = SettlementStatus.NONE,
    val settledByTxId: Long? = null,
    val merchantRaw: String = "",
    val description: String = "",
    val includeInTotals: Boolean = true,
    val sourceRawOutId: Long? = null,
    val sourceRawInId: Long? = null,
    val reviewStatus: ReviewStatus = ReviewStatus.USER_CONFIRMED,
    val updatedAt: String,
)

data class Budget(
    val id: Long = 0L,
    val year: Int = 0,
    val month: Int = 0,
    val categoryId: Long? = null,
    val amount: Long = 0L,
)

data class DailyMemo(
    val memoDate: String,
    val content: String,
    val updatedAt: String,
)

data class MerchantCategoryStat(
    val id: Long = 0L,
    val merchantKey: String,
    val categoryId: Long,
    val hitCount: Int = 1,
    val lastUsedAt: String,
)

data class TotalsSummary(
    val expense: Long = 0L,
    val income: Long = 0L,
    val saving: Long = 0L,
) {
    val net: Long get() = income - expense

    operator fun plus(other: TotalsSummary): TotalsSummary = TotalsSummary(
        expense = expense + other.expense,
        income = income + other.income,
        saving = saving + other.saving,
    )
}
