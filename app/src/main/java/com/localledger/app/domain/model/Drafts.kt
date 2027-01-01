package com.localledger.app.domain.model

data class AdvanceRow(
    val name: String,
    val amount: Long,
    val existingTxId: Long? = null,
)

data class ManualTxDraft(
    val txType: TxType,
    val txDate: String,
    val txTime: String? = null,
    val amount: Long,
    val fromAccountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val description: String = "",
    val merchantRaw: String = "",
    val splitRows: List<AdvanceRow> = emptyList(),
)

data class AccountDraft(
    val id: Long? = null,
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

data class CategoryDraft(
    val id: Long? = null,
    val txType: CategoryType,
    val name: String,
    val sortOrder: Int = 0,
)

data class FilterCriteria(
    val startDate: String? = null,
    val endDate: String? = null,
    val accountIds: Set<Long> = emptySet(),
    val kinds: Set<FilterKind> = emptySet(),
    val categoryIds: Set<Long> = emptySet(),
    val minAmount: Long? = null,
    val maxAmount: Long? = null,
    val includeUncategorized: Boolean = false,
) {
    val activeCount: Int
        get() {
            var count = 0
            if (startDate != null || endDate != null) count++
            if (accountIds.isNotEmpty()) count++
            if (kinds.isNotEmpty()) count++
            if (categoryIds.isNotEmpty() || includeUncategorized) count++
            if (minAmount != null || maxAmount != null) count++
            return count
        }
}
