package com.localledger.app.data.local.entity

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.Budget
import com.localledger.app.domain.model.Category
import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.MerchantCategoryStat

fun AccountEntity.toDomain(): Account = Account(
    id = id,
    name = name,
    institution = institution,
    type = type,
    initialBalance = initialBalance,
    linkedAccountId = linkedAccountId,
    billingDay = billingDay,
    colorHex = colorHex,
    sortOrder = sortOrder,
    isActive = isActive,
)

fun Account.toEntity(): AccountEntity = AccountEntity(
    id = id,
    name = name,
    institution = institution,
    type = type,
    initialBalance = initialBalance,
    linkedAccountId = linkedAccountId,
    billingDay = billingDay,
    colorHex = colorHex,
    sortOrder = sortOrder,
    isActive = isActive,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    txType = txType,
    name = name,
    sortOrder = sortOrder,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    txType = txType,
    name = name,
    sortOrder = sortOrder,
)

fun TransactionEntity.toDomain(): LedgerTransaction = LedgerTransaction(
    id = id,
    parentId = parentId,
    splitRole = splitRole,
    txType = txType,
    txDate = txDate,
    txTime = txTime,
    amount = amount,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    counterpartyName = counterpartyName,
    settlementStatus = settlementStatus,
    settledByTxId = settledByTxId,
    merchantRaw = merchantRaw,
    description = description,
    includeInTotals = includeInTotals,
    sourceRawOutId = sourceRawOutId,
    sourceRawInId = sourceRawInId,
    reviewStatus = reviewStatus,
    updatedAt = updatedAt,
)

fun LedgerTransaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    parentId = parentId,
    splitRole = splitRole,
    txType = txType,
    txDate = txDate,
    txTime = txTime,
    amount = amount,
    fromAccountId = fromAccountId,
    toAccountId = toAccountId,
    categoryId = categoryId,
    counterpartyName = counterpartyName,
    settlementStatus = settlementStatus,
    settledByTxId = settledByTxId,
    merchantRaw = merchantRaw,
    description = description,
    includeInTotals = includeInTotals,
    sourceRawOutId = sourceRawOutId,
    sourceRawInId = sourceRawInId,
    reviewStatus = reviewStatus,
    updatedAt = updatedAt,
)

fun BudgetEntity.toDomain(): Budget = Budget(
    id = id,
    year = year,
    month = month,
    categoryId = categoryId,
    amount = amount,
)

fun Budget.toEntity(): BudgetEntity = BudgetEntity(
    id = id,
    year = year,
    month = month,
    categoryId = categoryId,
    amount = amount,
)

fun DailyMemoEntity.toDomain(): DailyMemo = DailyMemo(
    memoDate = memoDate,
    content = content,
    updatedAt = updatedAt,
)

fun DailyMemo.toEntity(): DailyMemoEntity = DailyMemoEntity(
    memoDate = memoDate,
    content = content,
    updatedAt = updatedAt,
)

fun MerchantCategoryStatEntity.toDomain(): MerchantCategoryStat = MerchantCategoryStat(
    id = id,
    merchantKey = merchantKey,
    categoryId = categoryId,
    hitCount = hitCount,
    lastUsedAt = lastUsedAt,
)

fun MerchantCategoryStat.toEntity(): MerchantCategoryStatEntity = MerchantCategoryStatEntity(
    id = id,
    merchantKey = merchantKey,
    categoryId = categoryId,
    hitCount = hitCount,
    lastUsedAt = lastUsedAt,
)
