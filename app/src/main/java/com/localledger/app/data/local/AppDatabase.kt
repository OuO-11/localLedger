package com.localledger.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.localledger.app.data.local.dao.AccountDao
import com.localledger.app.data.local.dao.BudgetDao
import com.localledger.app.data.local.dao.CategoryDao
import com.localledger.app.data.local.dao.DailyMemoDao
import com.localledger.app.data.local.dao.ImportDao
import com.localledger.app.data.local.dao.StatsDao
import com.localledger.app.data.local.dao.TransactionDao
import com.localledger.app.data.local.entity.AccountEntity
import com.localledger.app.data.local.entity.BudgetEntity
import com.localledger.app.data.local.entity.CategoryEntity
import com.localledger.app.data.local.entity.DailyMemoEntity
import com.localledger.app.data.local.entity.ImportBatchEntity
import com.localledger.app.data.local.entity.MerchantCategoryStatEntity
import com.localledger.app.data.local.entity.RawImportItemEntity
import com.localledger.app.data.local.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        DailyMemoEntity::class,
        MerchantCategoryStatEntity::class,
        ImportBatchEntity::class,
        RawImportItemEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun dailyMemoDao(): DailyMemoDao
    abstract fun statsDao(): StatsDao
    abstract fun importDao(): ImportDao

    companion object {
        const val NAME = "local_ledger.db"

        fun build(context: Context): AppDatabase = Room
            .databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                NAME,
            )
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        DatabaseTriggers.ALL.forEach(db::execSQL)
                    }
                },
            )
            .build()
    }
}
