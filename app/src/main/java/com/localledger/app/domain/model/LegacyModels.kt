package com.localledger.app.domain.model

data class LegacyAsset(
    val legacyId: Long?,
    val name: String,
    val typeCode: Int?,
    val money: Long,
    val linkId: Long?,
    val billingDay: Int?,
    val sortOrder: Int,
)

data class LegacyCategory(
    val legacyId: Long?,
    val typeCode: Int?,
    val name: String,
    val sortOrder: Int,
)

data class LegacyCashbookRow(
    val legacyId: Long?,
    val year: Int?,
    val monthZeroBased: Int?,
    val day: Int?,
    val time: String?,
    val typeCode: Int?,
    val assetCode: Int?,
    val assetName: String?,
    val assetName2: String?,
    val amount: Long?,
    val categoryValue: String?,
    val content: String?,
    val memo: String?,
    val lowCategory: String?,
    val fanId: String?,
)

data class LegacyBudget(
    val year: Int?,
    val month: Int?,
    val categoryValue: String?,
    val amount: Long?,
)

data class LegacyFan(
    val legacyId: String?,
    val name: String?,
)

enum class LegacyFlow {
    IN,
    OUT,
    MOVE,
}

data class CashbookTypeMapping(
    val txType: TxType,
    val splitRole: SplitRole,
    val includeInTotals: Boolean,
    val flow: LegacyFlow,
    val settlementStatus: SettlementStatus,
    val isKnown: Boolean,
    val descriptionPrefix: String = "",
)

data class LinkCandidate(
    val key: Long,
    val fanId: String?,
    val amount: Long,
    val date: String?,
)
