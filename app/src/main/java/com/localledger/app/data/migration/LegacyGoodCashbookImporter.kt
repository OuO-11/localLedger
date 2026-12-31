package com.localledger.app.data.migration

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import com.localledger.app.data.local.AppDatabase
import com.localledger.app.data.local.entity.AccountEntity
import com.localledger.app.data.local.entity.BudgetEntity
import com.localledger.app.data.local.entity.CategoryEntity
import com.localledger.app.data.local.entity.MerchantCategoryStatEntity
import com.localledger.app.data.local.entity.TransactionEntity
import com.localledger.app.domain.engine.LegacyTypeMapper
import com.localledger.app.domain.engine.MerchantKeyNormalizer
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.LegacyFlow
import com.localledger.app.domain.model.LinkCandidate
import com.localledger.app.domain.model.MigrationError
import com.localledger.app.domain.model.MigrationSummary
import com.localledger.app.domain.model.MonthlyCheck
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.repository.LegacyImportGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

class LegacyGoodCashbookImporter(
    context: Context,
    private val db: AppDatabase,
    private val nowProvider: NowProvider = NowProvider.System,
) : LegacyImportGateway {

    private val appContext = context.applicationContext

    override suspend fun importLegacyDb(sourceUri: String): MigrationSummary = withContext(Dispatchers.IO) {
        val accountDao = db.accountDao()
        val categoryDao = db.categoryDao()
        val txDao = db.transactionDao()
        val budgetDao = db.budgetDao()
        val statsDao = db.statsDao()

        if (txDao.count() > 0 || accountDao.count() > 0) {
            throw MigrationError.TargetNotEmpty()
        }

        val tempFile = File.createTempFile("legacy_import_", ".db", appContext.cacheDir)
        var legacyDb: SQLiteDatabase? = null

        try {
            val inputStream = appContext.contentResolver.openInputStream(Uri.parse(sourceUri))
                ?: throw MigrationError.CannotOpenSource()

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (!hasValidSqliteHeader(tempFile)) {
                throw MigrationError.InvalidSqliteFile()
            }

            legacyDb = SQLiteDatabase.openDatabase(
                tempFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )

            val snapshot = LegacyDbReader.read(legacyDb)
            val nullDateCount = snapshot.cashbook.count {
                LegacyTypeMapper.toIsoDate(it.year, it.monthZeroBased, it.day) == null
            }
            if (snapshot.cashbook.isNotEmpty() && nullDateCount * 2 > snapshot.cashbook.size) {
                throw MigrationError.UnreadableDates(nullDateCount, snapshot.cashbook.size)
            }

            val warnings = ArrayList<String>(snapshot.warnings)
            val now = nowProvider.now()

            db.withTransaction {
                val categoryByLegacyId = HashMap<Long, Long>()
                val categoryByTypeAndName = HashMap<Pair<CategoryType, String>, Long>()
                val categoriesByName = HashMap<String, MutableList<Long>>()
                var categoriesImported = 0

                for (legacyCategory in snapshot.categories) {
                    val cleanName = legacyCategory.name.trim()
                    if (cleanName.isEmpty()) continue
                    val mappedType = LegacyTypeMapper.mapCategoryType(legacyCategory.typeCode)
                    val categoryType = mappedType ?: run {
                        warnings.add("미확인 분류 유형(${legacyCategory.typeCode}): '$cleanName' -> EXPENSE")
                        CategoryType.EXPENSE
                    }
                    val existing = categoryDao.findByTypeAndName(categoryType, cleanName)
                    val categoryId = existing?.id ?: categoryDao.insert(
                        CategoryEntity(
                            txType = categoryType,
                            name = cleanName,
                            sortOrder = legacyCategory.sortOrder,
                        ),
                    ).also { categoriesImported++ }

                    legacyCategory.legacyId?.let { categoryByLegacyId[it] = categoryId }
                    categoryByTypeAndName[categoryType to cleanName] = categoryId
                    categoriesByName.getOrPut(cleanName) { ArrayList() }.add(categoryId)
                }

                val accountByLegacyId = HashMap<Long, Long>()
                val accountByName = HashMap<String, Long>()
                var accountsImported = 0
                var autoCreatedAccounts = 0

                val pendingLinks = ArrayList<Pair<Long, Long>>()
                for ((index, legacyAsset) in snapshot.assets.withIndex()) {
                    val cleanName = legacyAsset.name.trim()
                    if (cleanName.isEmpty()) continue
                    val duplicateId = accountByName[cleanName]
                    if (duplicateId != null) {
                        warnings.add("중복 자산 이름 '$cleanName' 발견 -> 첫 번째 자산(id=$duplicateId)으로 매핑")
                        legacyAsset.legacyId?.let { accountByLegacyId[it] = duplicateId }
                        continue
                    }

                    val mappedType = LegacyTypeMapper.mapAssetType(legacyAsset.typeCode)
                    val accountType = mappedType ?: run {
                        warnings.add("미확인 자산 유형(${legacyAsset.typeCode}): '$cleanName' -> BANK_PAY")
                        AccountType.BANK_PAY
                    }
                    val billingDay = if (
                        accountType == AccountType.CREDIT_CARD &&
                        legacyAsset.billingDay != null &&
                        legacyAsset.billingDay in 1..31
                    ) {
                        legacyAsset.billingDay
                    } else {
                        null
                    }

                    val accountId = accountDao.insert(
                        AccountEntity(
                            name = cleanName,
                            institution = "",
                            type = accountType,
                            initialBalance = legacyAsset.money,
                            linkedAccountId = null,
                            billingDay = billingDay,
                            colorHex = "#64748B",
                            sortOrder = legacyAsset.sortOrder.takeIf { it >= 0 } ?: index,
                            isActive = true,
                        ),
                    )
                    accountsImported++
                    accountByName[cleanName] = accountId
                    legacyAsset.legacyId?.let { accountByLegacyId[it] = accountId }
                    val linkId = legacyAsset.linkId
                    if (linkId != null && linkId > 0L) {
                        pendingLinks.add(accountId to linkId)
                    }
                }

                for ((accountId, legacyLinkId) in pendingLinks) {
                    val targetId = accountByLegacyId[legacyLinkId]
                    if (targetId != null && targetId != accountId) {
                        accountDao.updateLink(accountId, targetId)
                    }
                }

                val accountLookup = HashMap(accountByName)
                val categoryLookupByType = HashMap(categoryByTypeAndName)
                val categoryLookupByName = HashMap(categoriesByName)

                val fanNameById = HashMap<String, String>()
                for (fan in snapshot.fans) {
                    val fanKey = LegacyTypeMapper.normalizeFanId(fan.legacyId) ?: continue
                    val fanName = fan.name?.trim().orEmpty()
                    if (fanName.isNotEmpty()) {
                        fanNameById[fanKey] = fanName
                    }
                }

                val indexedCashbook = snapshot.cashbook.map { row ->
                    row to LegacyTypeMapper.toIsoDate(row.year, row.monthZeroBased, row.day)
                }.sortedWith(
                    compareBy<Pair<com.localledger.app.domain.model.LegacyCashbookRow, String?>, String?>(
                        nullsLast(),
                    ) { it.second }.thenBy(nullsLast()) { it.first.legacyId },
                )

                var migratedCashbookRows = 0
                var synthesizedParentRows = 0
                var skippedZeroAmountRows = 0
                var needsReviewRows = 0

                val advanceCandidates = ArrayList<LinkCandidate>()
                val settlementCandidates = ArrayList<LinkCandidate>()

                data class StatAccumulator(var count: Int, var lastDate: String?)
                val merchantStats = LinkedHashMap<Pair<String, Long>, StatAccumulator>()

                for ((row, isoDate) in indexedCashbook) {
                    val mapping = LegacyTypeMapper.mapCashbookType(row.typeCode)
                    val rawAmount = row.amount
                    if (rawAmount == null || rawAmount == 0L) {
                        skippedZeroAmountRows++
                        continue
                    }

                    val isNegative = rawAmount < 0L
                    val amount = abs(rawAmount)
                    val prefix = if (isNegative) {
                        warnings.add("원본 음수 금액(${rawAmount})을 양수로 보정했습니다 (legacyId=${row.legacyId}).")
                        "[원본 음수] ${mapping.descriptionPrefix}"
                    } else {
                        mapping.descriptionPrefix
                    }

                    val reviewStatus = if (isNegative) {
                        ReviewStatus.NEEDS_REVIEW
                    } else {
                        LegacyTypeMapper.reviewStatusFor(isoDate, mapping)
                    }
                    if (reviewStatus == ReviewStatus.NEEDS_REVIEW) {
                        needsReviewRows++
                    }

                    val fromAccountId: Long?
                    val toAccountId: Long?
                    when (mapping.flow) {
                        LegacyFlow.IN -> {
                            fromAccountId = null
                            val resolved = resolveAccountId(
                                accountDao = accountDao,
                                accountByName = accountLookup,
                                rawName = row.assetName,
                                assetCode = row.assetCode,
                                warnings = warnings,
                            )
                            toAccountId = resolved.first
                            if (resolved.second) autoCreatedAccounts++
                        }

                        LegacyFlow.OUT -> {
                            val resolved = resolveAccountId(
                                accountDao = accountDao,
                                accountByName = accountLookup,
                                rawName = row.assetName,
                                assetCode = row.assetCode,
                                warnings = warnings,
                            )
                            fromAccountId = resolved.first
                            if (resolved.second) autoCreatedAccounts++
                            toAccountId = null
                        }

                        LegacyFlow.MOVE -> {
                            val resolvedFrom = resolveAccountId(
                                accountDao = accountDao,
                                accountByName = accountLookup,
                                rawName = row.assetName,
                                assetCode = row.assetCode,
                                warnings = warnings,
                            )
                            fromAccountId = resolvedFrom.first
                            if (resolvedFrom.second) autoCreatedAccounts++

                            val resolvedTo = resolveAccountId(
                                accountDao = accountDao,
                                accountByName = accountLookup,
                                rawName = row.assetName2,
                                assetCode = row.assetCode,
                                warnings = warnings,
                            )
                            toAccountId = resolvedTo.first
                            if (resolvedTo.second) autoCreatedAccounts++
                        }
                    }

                    val resolvedCategory = resolveCategoryId(
                        categoryDao = categoryDao,
                        categoryByLegacyId = categoryByLegacyId,
                        categoryByTypeAndName = categoryLookupByType,
                        categoriesByName = categoryLookupByName,
                        rawValue = row.categoryValue,
                        txType = mapping.txType,
                        createIfMissing = true,
                        warnings = warnings,
                    )
                    val categoryId = resolvedCategory.first
                    if (resolvedCategory.second) categoriesImported++

                    val description = LegacyTypeMapper.mergeDescription(
                        content = row.content,
                        memo = row.memo,
                        lowCategory = row.lowCategory,
                        prefix = prefix,
                    )
                    val merchantRaw = row.content?.trim().orEmpty()
                    val fanKey = LegacyTypeMapper.normalizeFanId(row.fanId)
                    val counterpartyName = if (
                        mapping.splitRole == SplitRole.ADVANCE_PAY ||
                        mapping.splitRole == SplitRole.SETTLEMENT_IN
                    ) {
                        fanKey?.let { fanNameById[it] }.orEmpty()
                    } else {
                        ""
                    }

                    if (mapping.splitRole == SplitRole.ADVANCE_PAY) {
                        val parentId = txDao.insert(
                            TransactionEntity(
                                parentId = null,
                                splitRole = SplitRole.PARENT_TOTAL,
                                txType = TxType.EXPENSE,
                                txDate = isoDate,
                                txTime = row.time,
                                amount = amount,
                                fromAccountId = fromAccountId,
                                toAccountId = null,
                                categoryId = categoryId,
                                counterpartyName = "",
                                settlementStatus = SettlementStatus.NONE,
                                settledByTxId = null,
                                merchantRaw = merchantRaw,
                                description = description,
                                includeInTotals = false,
                                reviewStatus = reviewStatus,
                                updatedAt = now,
                            ),
                        )
                        synthesizedParentRows++

                        val childId = txDao.insert(
                            TransactionEntity(
                                parentId = parentId,
                                splitRole = SplitRole.ADVANCE_PAY,
                                txType = TxType.DEBT_LEND,
                                txDate = isoDate,
                                txTime = row.time,
                                amount = amount,
                                fromAccountId = fromAccountId,
                                toAccountId = null,
                                categoryId = categoryId,
                                counterpartyName = counterpartyName,
                                settlementStatus = SettlementStatus.UNSETTLED,
                                settledByTxId = null,
                                merchantRaw = merchantRaw,
                                description = description,
                                includeInTotals = false,
                                reviewStatus = reviewStatus,
                                updatedAt = now,
                            ),
                        )
                        advanceCandidates.add(
                            LinkCandidate(
                                key = childId,
                                fanId = fanKey,
                                amount = amount,
                                date = isoDate,
                            ),
                        )
                    } else {
                        val txId = txDao.insert(
                            TransactionEntity(
                                parentId = null,
                                splitRole = mapping.splitRole,
                                txType = mapping.txType,
                                txDate = isoDate,
                                txTime = row.time,
                                amount = amount,
                                fromAccountId = fromAccountId,
                                toAccountId = toAccountId,
                                categoryId = categoryId,
                                counterpartyName = counterpartyName,
                                settlementStatus = mapping.settlementStatus,
                                settledByTxId = null,
                                merchantRaw = merchantRaw,
                                description = description,
                                includeInTotals = mapping.includeInTotals,
                                reviewStatus = reviewStatus,
                                updatedAt = now,
                            ),
                        )
                        if (mapping.splitRole == SplitRole.SETTLEMENT_IN) {
                            settlementCandidates.add(
                                LinkCandidate(
                                    key = txId,
                                    fanId = fanKey,
                                    amount = amount,
                                    date = isoDate,
                                ),
                            )
                        }
                    }

                    migratedCashbookRows++

                    if (categoryId != null) {
                        val merchantKey = MerchantKeyNormalizer.normalize(
                            merchantRaw.ifBlank { description },
                        )
                        if (merchantKey.isNotEmpty()) {
                            val acc = merchantStats.getOrPut(merchantKey to categoryId) {
                                StatAccumulator(count = 0, lastDate = null)
                            }
                            acc.count++
                            if (isoDate != null && (acc.lastDate == null || isoDate > acc.lastDate!!)) {
                                acc.lastDate = isoDate
                            }
                        }
                    }
                }

                val links = LegacyTypeMapper.linkSettlements(advanceCandidates, settlementCandidates)
                for ((settlementId, advanceId) in links) {
                    txDao.markSettled(advanceId = advanceId, settlementId = settlementId, now = now)
                }
                val settledLinks = links.size
                val unsettledAdvances = advanceCandidates.size - settledLinks

                var budgetsImported = 0
                for (legacyBudget in snapshot.budgets) {
                    val amount = legacyBudget.amount
                    if (amount == null || amount < 0L) continue

                    val year: Int
                    val month: Int
                    if (legacyBudget.year == null || legacyBudget.year <= 0) {
                        year = 0
                        month = 0
                    } else {
                        val zeroMonth = legacyBudget.month
                        if (zeroMonth == null || zeroMonth !in 0..11) {
                            warnings.add("예산 월 값($zeroMonth)이 유효하지 않아 건너뜁니다.")
                            continue
                        }
                        year = legacyBudget.year
                        month = zeroMonth + 1
                    }

                    val rawCategory = legacyBudget.categoryValue?.trim().orEmpty()
                    val categoryId = if (rawCategory.isEmpty()) {
                        null
                    } else {
                        resolveCategoryId(
                            categoryDao = categoryDao,
                            categoryByLegacyId = categoryByLegacyId,
                            categoryByTypeAndName = categoryLookupByType,
                            categoriesByName = categoryLookupByName,
                            rawValue = rawCategory,
                            txType = TxType.EXPENSE,
                            createIfMissing = false,
                            warnings = warnings,
                        ).first ?: run {
                            warnings.add("예산 분류 '$rawCategory'를 찾을 수 없어 건너뜁니다.")
                            continue
                        }
                    }

                    val existingBudget = budgetDao.find(year, month, categoryId)
                    if (existingBudget != null) {
                        budgetDao.update(existingBudget.copy(amount = amount))
                    } else {
                        budgetDao.insert(
                            BudgetEntity(
                                year = year,
                                month = month,
                                categoryId = categoryId,
                                amount = amount,
                            ),
                        )
                    }
                    budgetsImported++
                }

                val statEntities = merchantStats.entries.map { (keyPair, acc) ->
                    MerchantCategoryStatEntity(
                        merchantKey = keyPair.first,
                        categoryId = keyPair.second,
                        hitCount = acc.count,
                        lastUsedAt = acc.lastDate ?: now,
                    )
                }
                val seededMerchantStats = if (statEntities.isNotEmpty()) {
                    statsDao.insertMerchantStats(statEntities).count { it != -1L }
                } else {
                    0
                }

                val sourceMonthly = LegacyTypeMapper.sourceMonthlyTotals(snapshot.cashbook)
                val migratedMonthly = statsDao.allMonthTotals().associate { row ->
                    row.ym to TotalsSummary(
                        expense = row.expenseSum,
                        income = row.incomeSum,
                        saving = row.savingSum,
                    )
                }
                val allMonths = (sourceMonthly.keys + migratedMonthly.keys).toSortedSet()
                val monthlyChecks = allMonths.map { ym ->
                    MonthlyCheck(
                        yearMonth = ym,
                        source = sourceMonthly[ym] ?: TotalsSummary(),
                        migrated = migratedMonthly[ym] ?: TotalsSummary(),
                    )
                }

                val summary = MigrationSummary(
                    sourceCashbookRows = snapshot.cashbook.size,
                    migratedCashbookRows = migratedCashbookRows,
                    synthesizedParentRows = synthesizedParentRows,
                    skippedZeroAmountRows = skippedZeroAmountRows,
                    accountsImported = accountsImported,
                    autoCreatedAccounts = autoCreatedAccounts,
                    categoriesImported = categoriesImported,
                    budgetsImported = budgetsImported,
                    fanRows = snapshot.fans.size,
                    settledLinks = settledLinks,
                    unsettledAdvances = unsettledAdvances,
                    skippedPushMessages = snapshot.skippedPushMessages,
                    seededMerchantStats = seededMerchantStats,
                    needsReviewRows = needsReviewRows,
                    monthlyChecks = monthlyChecks,
                    warnings = warnings,
                )

                if (!summary.isVerified) {
                    throw MigrationError.VerificationFailed(summary)
                }
                summary
            }
        } finally {
            runCatching { legacyDb?.close() }
            deleteTempFamily(tempFile)
        }
    }

    private suspend fun resolveAccountId(
        accountDao: com.localledger.app.data.local.dao.AccountDao,
        accountByName: MutableMap<String, Long>,
        rawName: String?,
        assetCode: Int?,
        warnings: MutableList<String>,
    ): Pair<Long?, Boolean> {
        val cleanName = rawName?.trim().orEmpty()
        if (cleanName.isEmpty()) return null to false
        accountByName[cleanName]?.let { return it to false }
        val fallbackType = LegacyTypeMapper.mapAssetType(assetCode) ?: AccountType.BANK_PAY
        val createdId = accountDao.insert(
            AccountEntity(
                name = cleanName,
                institution = "",
                type = fallbackType,
                initialBalance = 0L,
                isActive = false,
            ),
        )
        accountByName[cleanName] = createdId
        warnings.add("원본 거래에만 존재하는 자산 '$cleanName'을 비활성 계좌로 자동 생성했습니다.")
        return createdId to true
    }

    private suspend fun resolveCategoryId(
        categoryDao: com.localledger.app.data.local.dao.CategoryDao,
        categoryByLegacyId: Map<Long, Long>,
        categoryByTypeAndName: MutableMap<Pair<CategoryType, String>, Long>,
        categoriesByName: MutableMap<String, MutableList<Long>>,
        rawValue: String?,
        txType: TxType,
        createIfMissing: Boolean,
        warnings: MutableList<String>,
    ): Pair<Long?, Boolean> {
        val clean = rawValue?.trim().orEmpty()
        if (clean.isEmpty()) return null to false

        val numericId = LegacyTypeMapper.parseLong(clean)
        if (numericId != null) {
            categoryByLegacyId[numericId]?.let { return it to false }
        }

        val expectedType = LegacyTypeMapper.categoryTypeFor(txType)
        categoryByTypeAndName[expectedType to clean]?.let { return it to false }
        categoriesByName[clean]?.firstOrNull()?.let { return it to false }

        if (!createIfMissing) return null to false

        val existing = categoryDao.findByTypeAndName(expectedType, clean)
        val created = existing == null
        val categoryId = existing?.id ?: categoryDao.insert(
            CategoryEntity(
                txType = expectedType,
                name = clean,
                sortOrder = 999,
            ),
        ).also {
            warnings.add("미등록 분류 '$clean'($expectedType)를 자동 생성했습니다.")
        }
        categoryByTypeAndName[expectedType to clean] = categoryId
        categoriesByName.getOrPut(clean) { ArrayList() }.add(categoryId)
        return categoryId to created
    }

    private fun hasValidSqliteHeader(file: File): Boolean {
        val header = ByteArray(SqliteHeader.SIZE)
        FileInputStream(file).use { input ->
            var offset = 0
            while (offset < SqliteHeader.SIZE) {
                val read = input.read(header, offset, SqliteHeader.SIZE - offset)
                if (read <= 0) break
                offset += read
            }
            if (offset < SqliteHeader.SIZE) return false
        }
        return SqliteHeader.isValid(header)
    }

    private fun deleteTempFamily(tempFile: File) {
        val siblings = listOf(
            tempFile,
            File("${tempFile.absolutePath}-journal"),
            File("${tempFile.absolutePath}-wal"),
            File("${tempFile.absolutePath}-shm"),
        )
        for (file in siblings) {
            if (file.exists()) {
                runCatching { file.delete() }
            }
        }
    }
}
