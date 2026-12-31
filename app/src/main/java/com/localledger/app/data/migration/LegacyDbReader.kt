package com.localledger.app.data.migration

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.localledger.app.domain.engine.LegacyTypeMapper
import com.localledger.app.domain.model.LegacyAsset
import com.localledger.app.domain.model.LegacyBudget
import com.localledger.app.domain.model.LegacyCashbookRow
import com.localledger.app.domain.model.LegacyCategory
import com.localledger.app.domain.model.LegacyFan
import com.localledger.app.domain.model.MigrationError

data class LegacyDbSnapshot(
    val assets: List<LegacyAsset>,
    val categories: List<LegacyCategory>,
    val cashbook: List<LegacyCashbookRow>,
    val budgets: List<LegacyBudget>,
    val fans: List<LegacyFan>,
    val skippedPushMessages: Long,
    val warnings: List<String>,
)

object LegacyDbReader {

    fun read(db: SQLiteDatabase): LegacyDbSnapshot {
        val warnings = ArrayList<String>()

        val assetTable = findTableName(db, "ASSET")
            ?: throw MigrationError.MissingTable("ASSET")
        val categoryTable = findTableName(db, "CATEGORY")
            ?: throw MigrationError.MissingTable("CATEGORY")
        val cashbookTable = findTableName(db, "CASHBOOK")
            ?: throw MigrationError.MissingTable("CASHBOOK")

        val assets = readAssets(db, assetTable, warnings)
        val categories = readCategories(db, categoryTable, warnings)
        val cashbook = readCashbook(db, cashbookTable, warnings)

        val budgetTable = findTableName(db, "BUDGET")
        val budgets = if (budgetTable != null) {
            readBudgets(db, budgetTable, warnings)
        } else {
            warnings.add("BUDGET 테이블이 없어 예산 이관을 건너뜁니다.")
            emptyList()
        }

        val fanTable = findTableName(db, "FAN")
        val fans = if (fanTable != null) {
            readFans(db, fanTable, warnings)
        } else {
            warnings.add("FAN 테이블이 없어 상대방 이름 매칭을 건너뜁니다.")
            emptyList()
        }

        val pushTable = findTableName(db, "APP_PUSH_MESSAGE")
        val skippedPushMessages = if (pushTable != null) {
            runCatching {
                db.rawQuery("SELECT COUNT(*) FROM ${quoteIdent(pushTable)}", null).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getLong(0) else 0L
                }
            }.getOrDefault(-1L)
        } else {
            0L
        }

        return LegacyDbSnapshot(
            assets = assets,
            categories = categories,
            cashbook = cashbook,
            budgets = budgets,
            fans = fans,
            skippedPushMessages = skippedPushMessages,
            warnings = warnings,
        )
    }

    private fun readAssets(
        db: SQLiteDatabase,
        table: String,
        warnings: MutableList<String>,
    ): List<LegacyAsset> {
        val cols = listColumns(db, table)
        val idCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Asset.ID)
        val nameCol = requireColumn(table, cols, LegacyColumnResolver.Asset.NAME)
        val typeCol = requireColumn(table, cols, LegacyColumnResolver.Asset.TYPE)
        val moneyCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Asset.MONEY)
        val linkCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Asset.LINK)
        val dayCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Asset.DAY)
        val sortCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Asset.SORT)

        warnings.add(
            "ASSET 컬럼: id=${idCol ?: "(없음)"}, name=$nameCol, type=$typeCol, " +
                "money=${moneyCol ?: "(없음)"}, link=${linkCol ?: "(없음)"}, " +
                "day=${dayCol ?: "(없음)"}, sort=${sortCol ?: "(없음)"}",
        )

        val rows = ArrayList<LegacyAsset>()
        db.rawQuery("SELECT * FROM ${quoteIdent(table)}", null).use { cursor ->
            val idIdx = indexOf(cursor, idCol)
            val nameIdx = indexOf(cursor, nameCol)
            val typeIdx = indexOf(cursor, typeCol)
            val moneyIdx = indexOf(cursor, moneyCol)
            val linkIdx = indexOf(cursor, linkCol)
            val dayIdx = indexOf(cursor, dayCol)
            val sortIdx = indexOf(cursor, sortCol)

            var rowIndex = 0
            while (cursor.moveToNext()) {
                rows.add(
                    LegacyAsset(
                        legacyId = getLongOrNull(cursor, idIdx),
                        name = getStringOrNull(cursor, nameIdx)?.trim().orEmpty(),
                        typeCode = getLongOrNull(cursor, typeIdx)?.toInt(),
                        money = getLongOrNull(cursor, moneyIdx) ?: 0L,
                        linkId = getLongOrNull(cursor, linkIdx),
                        billingDay = getLongOrNull(cursor, dayIdx)?.toInt(),
                        sortOrder = getLongOrNull(cursor, sortIdx)?.toInt() ?: rowIndex,
                    ),
                )
                rowIndex++
            }
        }
        return rows
    }

    private fun readCategories(
        db: SQLiteDatabase,
        table: String,
        warnings: MutableList<String>,
    ): List<LegacyCategory> {
        val cols = listColumns(db, table)
        val idCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Category.ID)
        val typeCol = requireColumn(table, cols, LegacyColumnResolver.Category.TYPE)
        val nameCol = requireColumn(table, cols, LegacyColumnResolver.Category.NAME)
        val sortCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Category.SORT)

        warnings.add(
            "CATEGORY 컬럼: id=${idCol ?: "(없음)"}, type=$typeCol, name=$nameCol, sort=${sortCol ?: "(없음)"}",
        )

        val rows = ArrayList<LegacyCategory>()
        db.rawQuery("SELECT * FROM ${quoteIdent(table)}", null).use { cursor ->
            val idIdx = indexOf(cursor, idCol)
            val typeIdx = indexOf(cursor, typeCol)
            val nameIdx = indexOf(cursor, nameCol)
            val sortIdx = indexOf(cursor, sortCol)

            var rowIndex = 0
            while (cursor.moveToNext()) {
                rows.add(
                    LegacyCategory(
                        legacyId = getLongOrNull(cursor, idIdx),
                        typeCode = getLongOrNull(cursor, typeIdx)?.toInt(),
                        name = getStringOrNull(cursor, nameIdx)?.trim().orEmpty(),
                        sortOrder = getLongOrNull(cursor, sortIdx)?.toInt() ?: rowIndex,
                    ),
                )
                rowIndex++
            }
        }
        return rows
    }

    private fun readCashbook(
        db: SQLiteDatabase,
        table: String,
        warnings: MutableList<String>,
    ): List<LegacyCashbookRow> {
        val cols = listColumns(db, table)
        val idCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.ID)
        val yearCol = requireColumn(table, cols, LegacyColumnResolver.Cashbook.YEAR)
        val monthCol = requireColumn(table, cols, LegacyColumnResolver.Cashbook.MONTH)
        val dayCol = requireColumn(table, cols, LegacyColumnResolver.Cashbook.DAY)
        val timeCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.TIME)
        val hourCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.HOUR)
        val minuteCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.MINUTE)
        val typeCol = requireColumn(table, cols, LegacyColumnResolver.Cashbook.TYPE)
        val assetCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.ASSET)
        val nameCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.NAME)
        val name2Col = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.NAME2)
        val moneyCol = requireColumn(table, cols, LegacyColumnResolver.Cashbook.MONEY)
        val categoryCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.CATEGORY)
        val contentCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.CONTENT)
        val memoCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.MEMO)
        val lowCategoryCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.LOWCATEGORY)
        val fanIdCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Cashbook.FANID)

        warnings.add(
            "CASHBOOK 컬럼: id=${idCol ?: "(없음)"}, date=$yearCol/$monthCol/$dayCol, " +
                "time=${timeCol ?: "(없음)"}, hour=${hourCol ?: "(없음)"}, minute=${minuteCol ?: "(없음)"}, " +
                "type=$typeCol, asset=${assetCol ?: "(없음)"}, name=${nameCol ?: "(없음)"}, " +
                "name2=${name2Col ?: "(없음)"}, amount=$moneyCol, category=${categoryCol ?: "(없음)"}, " +
                "content=${contentCol ?: "(없음)"}, memo=${memoCol ?: "(없음)"}, " +
                "lowcategory=${lowCategoryCol ?: "(없음)"}, fanid=${fanIdCol ?: "(없음)"}",
        )

        val rows = ArrayList<LegacyCashbookRow>()
        db.rawQuery("SELECT * FROM ${quoteIdent(table)}", null).use { cursor ->
            val idIdx = indexOf(cursor, idCol)
            val yearIdx = indexOf(cursor, yearCol)
            val monthIdx = indexOf(cursor, monthCol)
            val dayIdx = indexOf(cursor, dayCol)
            val timeIdx = indexOf(cursor, timeCol)
            val hourIdx = indexOf(cursor, hourCol)
            val minuteIdx = indexOf(cursor, minuteCol)
            val typeIdx = indexOf(cursor, typeCol)
            val assetIdx = indexOf(cursor, assetCol)
            val nameIdx = indexOf(cursor, nameCol)
            val name2Idx = indexOf(cursor, name2Col)
            val moneyIdx = indexOf(cursor, moneyCol)
            val categoryIdx = indexOf(cursor, categoryCol)
            val contentIdx = indexOf(cursor, contentCol)
            val memoIdx = indexOf(cursor, memoCol)
            val lowCategoryIdx = indexOf(cursor, lowCategoryCol)
            val fanIdIdx = indexOf(cursor, fanIdCol)

            while (cursor.moveToNext()) {
                val rawTime = getStringOrNull(cursor, timeIdx)
                val hour = getLongOrNull(cursor, hourIdx)?.toInt()
                val minute = getLongOrNull(cursor, minuteIdx)?.toInt()
                val normalizedTime = LegacyTypeMapper.normalizeTime(rawTime, hour, minute)

                rows.add(
                    LegacyCashbookRow(
                        legacyId = getLongOrNull(cursor, idIdx),
                        year = getLongOrNull(cursor, yearIdx)?.toInt(),
                        monthZeroBased = getLongOrNull(cursor, monthIdx)?.toInt(),
                        day = getLongOrNull(cursor, dayIdx)?.toInt(),
                        time = normalizedTime,
                        typeCode = getLongOrNull(cursor, typeIdx)?.toInt(),
                        assetCode = getLongOrNull(cursor, assetIdx)?.toInt(),
                        assetName = getStringOrNull(cursor, nameIdx),
                        assetName2 = getStringOrNull(cursor, name2Idx),
                        amount = getLongOrNull(cursor, moneyIdx),
                        categoryValue = getStringOrNull(cursor, categoryIdx),
                        content = getStringOrNull(cursor, contentIdx),
                        memo = getStringOrNull(cursor, memoIdx),
                        lowCategory = getStringOrNull(cursor, lowCategoryIdx),
                        fanId = getStringOrNull(cursor, fanIdIdx),
                    ),
                )
            }
        }
        return rows
    }

    private fun readBudgets(
        db: SQLiteDatabase,
        table: String,
        warnings: MutableList<String>,
    ): List<LegacyBudget> {
        val cols = listColumns(db, table)
        val yearCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Budget.YEAR)
        val monthCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Budget.MONTH)
        val categoryCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Budget.CATEGORY)
        val moneyCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Budget.MONEY)

        warnings.add(
            "BUDGET 컬럼: year=${yearCol ?: "(없음)"}, month=${monthCol ?: "(없음)"}, " +
                "category=${categoryCol ?: "(없음)"}, amount=${moneyCol ?: "(없음)"}",
        )

        val rows = ArrayList<LegacyBudget>()
        db.rawQuery("SELECT * FROM ${quoteIdent(table)}", null).use { cursor ->
            val yearIdx = indexOf(cursor, yearCol)
            val monthIdx = indexOf(cursor, monthCol)
            val categoryIdx = indexOf(cursor, categoryCol)
            val moneyIdx = indexOf(cursor, moneyCol)

            while (cursor.moveToNext()) {
                rows.add(
                    LegacyBudget(
                        year = getLongOrNull(cursor, yearIdx)?.toInt(),
                        month = getLongOrNull(cursor, monthIdx)?.toInt(),
                        categoryValue = getStringOrNull(cursor, categoryIdx),
                        amount = getLongOrNull(cursor, moneyIdx),
                    ),
                )
            }
        }
        return rows
    }

    private fun readFans(
        db: SQLiteDatabase,
        table: String,
        warnings: MutableList<String>,
    ): List<LegacyFan> {
        val cols = listColumns(db, table)
        val idCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Fan.ID)
        val nameCol = LegacyColumnResolver.resolve(cols, LegacyColumnResolver.Fan.NAME)

        warnings.add("FAN 컬럼: id=${idCol ?: "(없음)"}, name=${nameCol ?: "(없음)"}")

        val rows = ArrayList<LegacyFan>()
        db.rawQuery("SELECT * FROM ${quoteIdent(table)}", null).use { cursor ->
            val idIdx = indexOf(cursor, idCol)
            val nameIdx = indexOf(cursor, nameCol)

            while (cursor.moveToNext()) {
                rows.add(
                    LegacyFan(
                        legacyId = getStringOrNull(cursor, idIdx),
                        name = getStringOrNull(cursor, nameIdx),
                    ),
                )
            }
        }
        return rows
    }

    private fun findTableName(db: SQLiteDatabase, expectedName: String): String? =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ? COLLATE NOCASE LIMIT 1",
            arrayOf(expectedName),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun listColumns(db: SQLiteDatabase, table: String): List<String> {
        val cols = ArrayList<String>()
        db.rawQuery("PRAGMA table_info(${quoteIdent(table)})", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.let { cols.add(it) }
                }
            }
        }
        return cols
    }

    private fun requireColumn(
        table: String,
        available: Collection<String>,
        candidates: List<String>,
    ): String = LegacyColumnResolver.resolve(available, candidates)
        ?: throw MigrationError.MissingColumn(table, candidates)

    private fun indexOf(cursor: Cursor, columnName: String?): Int =
        if (columnName == null) -1 else cursor.getColumnIndex(columnName)

    private fun getStringOrNull(cursor: Cursor, index: Int): String? {
        if (index < 0 || cursor.isNull(index)) return null
        return cursor.getString(index)
    }

    private fun getLongOrNull(cursor: Cursor, index: Int): Long? =
        LegacyTypeMapper.parseLong(getStringOrNull(cursor, index))

    private fun quoteIdent(name: String): String =
        "\"${name.replace("\"", "\"\"")}\""
}
