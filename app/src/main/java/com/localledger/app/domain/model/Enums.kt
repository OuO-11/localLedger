package com.localledger.app.domain.model

enum class AccountType {
    CASH,
    BANK_PAY,
    CHECK_CARD,
    CREDIT_CARD,
}

enum class CategoryType {
    INCOME,
    EXPENSE,
    SAVING,
    TRANSFER,
    DEBT,
}

enum class TxType {
    INCOME,
    EXPENSE,
    TRANSFER,
    SAVING,
    DEBT_LEND,
    DEBT_COLLECT,
    DEBT_BORROW,
    DEBT_REPAY,
}

enum class SplitRole {
    NONE,
    PARENT_TOTAL,
    MY_EXPENSE,
    ADVANCE_PAY,
    SETTLEMENT_IN,
}

enum class SettlementStatus {
    NONE,
    UNSETTLED,
    SETTLED,
}

enum class ReviewStatus {
    AUTO_OK,
    NEEDS_REVIEW,
    USER_CONFIRMED,
}

enum class ImportSourceType {
    EXCEL,
    PDF,
    IMAGE,
}

enum class Direction {
    IN,
    OUT,
}

enum class DedupStatus {
    UNIQUE,
    DUPLICATE,
    NEEDS_REVIEW,
}

enum class SettledHandlingMode {
    CONVERT_TO_INCOME,
    DELETE_ALL,
}

enum class FilterKind {
    EXPENSE,
    INCOME,
    TRANSFER,
    SAVING,
    ADVANCE_UNSETTLED,
    ADVANCE_SETTLED,
    SETTLEMENT_IN,
}

enum class AssetGroupKind {
    CASH,
    BANK_PAY,
    CARD,
}
