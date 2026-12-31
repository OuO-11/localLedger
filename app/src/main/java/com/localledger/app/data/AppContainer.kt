package com.localledger.app.data

import android.content.Context
import com.localledger.app.data.local.AppDatabase
import com.localledger.app.data.local.ThemePreferences
import com.localledger.app.data.migration.LegacyGoodCashbookImporter
import com.localledger.app.data.repository.RoomAccountRepository
import com.localledger.app.data.repository.RoomBackupRepository
import com.localledger.app.data.repository.RoomBudgetRepository
import com.localledger.app.data.repository.RoomCategoryRepository
import com.localledger.app.data.repository.RoomDailyMemoRepository
import com.localledger.app.data.repository.RoomStatsRepository
import com.localledger.app.data.repository.RoomTransactionRepository
import com.localledger.app.data.repository.RoomTransactionRunner
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.usecase.DeleteTransactionUseCase
import com.localledger.app.domain.usecase.ExportLocalBackupUseCase
import com.localledger.app.domain.usecase.GetAssetsWithBalancesUseCase
import com.localledger.app.domain.usecase.GetLedgerByMonthUseCase
import com.localledger.app.domain.usecase.GetMonthlyBudgetsUseCase
import com.localledger.app.domain.usecase.GetMonthlyStatsUseCase
import com.localledger.app.domain.usecase.ImportLegacyGoodCashbookUseCase
import com.localledger.app.domain.usecase.RunDataIntegrityCheckUseCase
import com.localledger.app.domain.usecase.SaveManualTransactionUseCase
import com.localledger.app.domain.usecase.SearchAndFilterTransactionsUseCase
import com.localledger.app.domain.usecase.SettleAdvanceManuallyUseCase
import com.localledger.app.domain.usecase.SplitExpenseUseCase
import com.localledger.app.domain.usecase.UnsplitExpenseUseCase
import com.localledger.app.domain.usecase.UpdateThemePreferenceUseCase
import com.localledger.app.domain.usecase.UpdateTransactionUseCase
import com.localledger.app.domain.usecase.UpsertAccountUseCase
import com.localledger.app.domain.usecase.UpsertBudgetUseCase
import com.localledger.app.domain.usecase.UpsertCategoryUseCase
import com.localledger.app.domain.usecase.UpsertDailyMemoUseCase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val nowProvider: NowProvider = NowProvider.System

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val transactionRunner by lazy { RoomTransactionRunner(database) }

    val transactionRepository by lazy { RoomTransactionRepository(database.transactionDao()) }
    val accountRepository by lazy { RoomAccountRepository(database.accountDao()) }
    val categoryRepository by lazy { RoomCategoryRepository(database.categoryDao()) }
    val budgetRepository by lazy { RoomBudgetRepository(database.budgetDao()) }
    val dailyMemoRepository by lazy { RoomDailyMemoRepository(database.dailyMemoDao()) }
    val statsRepository by lazy { RoomStatsRepository(database.statsDao()) }
    val themePreferences by lazy { ThemePreferences(appContext) }
    val backupRepository by lazy { RoomBackupRepository(appContext, database) }
    val legacyImporter by lazy { LegacyGoodCashbookImporter(appContext, database, nowProvider) }

    val getLedgerByMonthUseCase by lazy {
        GetLedgerByMonthUseCase(transactionRepository, accountRepository, categoryRepository, dailyMemoRepository)
    }
    val searchAndFilterTransactionsUseCase by lazy {
        SearchAndFilterTransactionsUseCase(transactionRepository, accountRepository, categoryRepository, dailyMemoRepository)
    }
    val saveManualTransactionUseCase by lazy {
        SaveManualTransactionUseCase(transactionRunner, transactionRepository, nowProvider)
    }
    val updateTransactionUseCase by lazy {
        UpdateTransactionUseCase(transactionRunner, transactionRepository, nowProvider)
    }
    val deleteTransactionUseCase by lazy {
        DeleteTransactionUseCase(transactionRunner, transactionRepository, nowProvider)
    }
    val unsplitExpenseUseCase by lazy {
        UnsplitExpenseUseCase(transactionRunner, transactionRepository, nowProvider)
    }
    val splitExpenseUseCase by lazy {
        SplitExpenseUseCase(transactionRunner, transactionRepository, nowProvider)
    }
    val settleAdvanceManuallyUseCase by lazy {
        SettleAdvanceManuallyUseCase(transactionRunner, transactionRepository, accountRepository, nowProvider)
    }
    val upsertDailyMemoUseCase by lazy {
        UpsertDailyMemoUseCase(dailyMemoRepository, nowProvider)
    }
    val getAssetsWithBalancesUseCase by lazy {
        GetAssetsWithBalancesUseCase(accountRepository, transactionRepository)
    }
    val getMonthlyStatsUseCase by lazy {
        GetMonthlyStatsUseCase(transactionRepository, categoryRepository)
    }
    val getMonthlyBudgetsUseCase by lazy {
        GetMonthlyBudgetsUseCase(budgetRepository, transactionRepository, categoryRepository)
    }
    val upsertBudgetUseCase by lazy { UpsertBudgetUseCase(budgetRepository) }
    val upsertAccountUseCase by lazy { UpsertAccountUseCase(accountRepository) }
    val upsertCategoryUseCase by lazy { UpsertCategoryUseCase(categoryRepository) }
    val updateThemePreferenceUseCase by lazy { UpdateThemePreferenceUseCase(themePreferences) }
    val runDataIntegrityCheckUseCase by lazy {
        RunDataIntegrityCheckUseCase(transactionRepository, statsRepository)
    }
    val exportLocalBackupUseCase by lazy { ExportLocalBackupUseCase(backupRepository) }
    val importLegacyGoodCashbookUseCase by lazy { ImportLegacyGoodCashbookUseCase(legacyImporter) }
}
