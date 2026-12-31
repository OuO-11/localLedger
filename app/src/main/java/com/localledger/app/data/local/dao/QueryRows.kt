package com.localledger.app.data.local.dao

import androidx.room.ColumnInfo

data class MonthlyTotalsRow(
    @ColumnInfo(name = "expense_sum")
    val expenseSum: Long,
    @ColumnInfo(name = "income_sum")
    val incomeSum: Long,
    @ColumnInfo(name = "saving_sum")
    val savingSum: Long,
)

data class YearMonthTotalsRow(
    @ColumnInfo(name = "ym")
    val ym: String,
    @ColumnInfo(name = "expense_sum")
    val expenseSum: Long,
    @ColumnInfo(name = "income_sum")
    val incomeSum: Long,
    @ColumnInfo(name = "saving_sum")
    val savingSum: Long,
)

data class AccountBalanceRow(
    @ColumnInfo(name = "id")
    val id: Long,
    @ColumnInfo(name = "current_balance")
    val currentBalance: Long,
)

data class CategoryTotalRow(
    @ColumnInfo(name = "category_id")
    val categoryId: Long?,
    @ColumnInfo(name = "total")
    val total: Long,
)
