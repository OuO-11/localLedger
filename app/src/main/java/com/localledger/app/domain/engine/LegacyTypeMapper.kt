package com.localledger.app.domain.engine

import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.CashbookTypeMapping
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.LegacyCashbookRow
import com.localledger.app.domain.model.LegacyFlow
import com.localledger.app.domain.model.LinkCandidate
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object LegacyTypeMapper {

    private val TIME_COLON_REGEX = Regex("^(\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?$")
    private val TIME_COMPACT_REGEX = Regex("^(\\d{2})(\\d{2})$")

    fun mapAssetType(code: Int?): AccountType? = when (code) {
        0 -> AccountType.CASH
        1 -> AccountType.BANK_PAY
        2 -> AccountType.CHECK_CARD
        3 -> AccountType.CREDIT_CARD
        else -> null
    }

    fun mapCategoryType(code: Int?): CategoryType? = when (code) {
        0 -> CategoryType.INCOME
        1 -> CategoryType.SAVING
        2 -> CategoryType.EXPENSE
        3 -> CategoryType.TRANSFER
        4 -> CategoryType.DEBT
        else -> null
    }

    fun mapCashbookType(code: Int?): CashbookTypeMapping = when (code) {
        0 -> CashbookTypeMapping(
            txType = TxType.INCOME,
            splitRole = SplitRole.NONE,
            includeInTotals = true,
            flow = LegacyFlow.IN,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        1 -> CashbookTypeMapping(
            txType = TxType.SAVING,
            splitRole = SplitRole.NONE,
            includeInTotals = true,
            flow = LegacyFlow.MOVE,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        2, 3 -> CashbookTypeMapping(
            txType = TxType.EXPENSE,
            splitRole = SplitRole.NONE,
            includeInTotals = true,
            flow = LegacyFlow.OUT,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        5, 6 -> CashbookTypeMapping(
            txType = TxType.TRANSFER,
            splitRole = SplitRole.NONE,
            includeInTotals = false,
            flow = LegacyFlow.MOVE,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        7 -> CashbookTypeMapping(
            txType = TxType.DEBT_LEND,
            splitRole = SplitRole.ADVANCE_PAY,
            includeInTotals = false,
            flow = LegacyFlow.OUT,
            settlementStatus = SettlementStatus.UNSETTLED,
            isKnown = true,
        )
        8 -> CashbookTypeMapping(
            txType = TxType.DEBT_BORROW,
            splitRole = SplitRole.NONE,
            includeInTotals = false,
            flow = LegacyFlow.IN,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        9 -> CashbookTypeMapping(
            txType = TxType.DEBT_REPAY,
            splitRole = SplitRole.NONE,
            includeInTotals = false,
            flow = LegacyFlow.OUT,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        10 -> CashbookTypeMapping(
            txType = TxType.DEBT_COLLECT,
            splitRole = SplitRole.SETTLEMENT_IN,
            includeInTotals = false,
            flow = LegacyFlow.IN,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
        )
        11 -> CashbookTypeMapping(
            txType = TxType.EXPENSE,
            splitRole = SplitRole.NONE,
            includeInTotals = false,
            flow = LegacyFlow.IN,
            settlementStatus = SettlementStatus.NONE,
            isKnown = true,
            descriptionPrefix = "[결제취소] ",
        )
        else -> CashbookTypeMapping(
            txType = TxType.EXPENSE,
            splitRole = SplitRole.NONE,
            includeInTotals = false,
            flow = LegacyFlow.OUT,
            settlementStatus = SettlementStatus.NONE,
            isKnown = false,
            descriptionPrefix = "[미확인 유형 ${code ?: "null"}] ",
        )
    }

    fun toIsoDate(year: Int?, monthZeroBased: Int?, day: Int?): String? {
        if (year == null || monthZeroBased == null || day == null) return null
        if (year < 1 || monthZeroBased !in 0..11 || day !in 1..31) return null
        val month = monthZeroBased + 1
        return try {
            val date = LocalDate.of(year, month, day)
            String.format(Locale.ROOT, "%04d-%02d-%02d", date.year, date.monthValue, date.dayOfMonth)
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeTime(raw: String?, hour: Int? = null, minute: Int? = null): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            val colonMatch = TIME_COLON_REGEX.matchEntire(trimmed)
            if (colonMatch != null) {
                val h = colonMatch.groupValues[1].toIntOrNull() ?: return null
                val m = colonMatch.groupValues[2].toIntOrNull() ?: return null
                val sStr = colonMatch.groupValues[3]
                if (h !in 0..23 || m !in 0..59) return null
                return if (sStr.isNotEmpty()) {
                    val s = sStr.toIntOrNull() ?: return null
                    if (s !in 0..59) return null
                    String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s)
                } else {
                    String.format(Locale.ROOT, "%02d:%02d", h, m)
                }
            }
            val compactMatch = TIME_COMPACT_REGEX.matchEntire(trimmed)
            if (compactMatch != null) {
                val h = compactMatch.groupValues[1].toIntOrNull() ?: return null
                val m = compactMatch.groupValues[2].toIntOrNull() ?: return null
                if (h !in 0..23 || m !in 0..59) return null
                return String.format(Locale.ROOT, "%02d:%02d", h, m)
            }
        }
        if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            return String.format(Locale.ROOT, "%02d:%02d", hour, minute)
        }
        return null
    }

    fun mergeDescription(
        content: String?,
        memo: String?,
        lowCategory: String?,
        prefix: String = "",
    ): String {
        val cleanContent = content?.trim().orEmpty()
        val cleanMemo = memo?.trim().orEmpty()
        val cleanLow = lowCategory?.trim().orEmpty()

        val parts = ArrayList<String>(3)
        if (cleanContent.isNotEmpty()) {
            parts.add(cleanContent)
        }
        if (cleanMemo.isNotEmpty() && cleanMemo != cleanContent) {
            parts.add(cleanMemo)
        }
        if (cleanLow.isNotEmpty()) {
            parts.add("($cleanLow)")
        }

        val body = parts.joinToString(" / ")
        return (prefix + body).trim()
    }

    fun reviewStatusFor(isoDate: String?, mapping: CashbookTypeMapping): ReviewStatus =
        if (isoDate == null || !mapping.isKnown) ReviewStatus.NEEDS_REVIEW else ReviewStatus.USER_CONFIRMED

    fun categoryTypeFor(txType: TxType): CategoryType = when (txType) {
        TxType.INCOME -> CategoryType.INCOME
        TxType.EXPENSE -> CategoryType.EXPENSE
        TxType.SAVING -> CategoryType.SAVING
        TxType.TRANSFER -> CategoryType.TRANSFER
        TxType.DEBT_LEND,
        TxType.DEBT_COLLECT,
        TxType.DEBT_BORROW,
        TxType.DEBT_REPAY,
        -> CategoryType.DEBT
    }

    fun parseLong(raw: String?): Long? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        trimmed.toLongOrNull()?.let { return it }
        return trimmed.toDoubleOrNull()?.let { if (it.isFinite()) it.roundToLong() else null }
    }

    fun normalizeFanId(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "0" || trimmed == "-1") return null
        return trimmed
    }

    fun linkSettlements(
        advances: List<LinkCandidate>,
        settlements: List<LinkCandidate>,
    ): Map<Long, Long> {
        val dateThenKey = compareBy<LinkCandidate, String?>(nullsLast()) { it.date }.thenBy { it.key }
        val sortedSettlements = settlements.sortedWith(dateThenKey)
        val advancesByFan = advances
            .filter { normalizeFanId(it.fanId) != null }
            .groupBy { normalizeFanId(it.fanId)!! }
            .mapValues { (_, list) -> list.sortedWith(dateThenKey) }

        val usedAdvanceKeys = HashSet<Long>()
        val result = LinkedHashMap<Long, Long>()

        for (settlement in sortedSettlements) {
            val fanKey = normalizeFanId(settlement.fanId) ?: continue
            val candidates = advancesByFan[fanKey]?.filter { it.key !in usedAdvanceKeys }.orEmpty()
            if (candidates.isEmpty()) continue
            val matched = candidates.firstOrNull { it.amount == settlement.amount } ?: candidates.first()
            usedAdvanceKeys.add(matched.key)
            result[settlement.key] = matched.key
        }
        return result
    }

    fun sourceMonthlyTotals(rows: List<LegacyCashbookRow>): Map<String, TotalsSummary> {
        val incomeCodes = setOf(0)
        val savingCodes = setOf(1)
        val expenseCodes = setOf(2, 3)

        val buckets = sortedMapOf<String, TotalsSummary>()
        for (row in rows) {
            val code = row.typeCode ?: continue
            val rawAmount = row.amount ?: continue
            if (rawAmount == 0L) continue
            val amount = abs(rawAmount)
            val isoDate = toIsoDate(row.year, row.monthZeroBased, row.day) ?: continue
            val ym = isoDate.substring(0, 7)

            val delta = when (code) {
                in incomeCodes -> TotalsSummary(income = amount)
                in savingCodes -> TotalsSummary(saving = amount)
                in expenseCodes -> TotalsSummary(expense = amount)
                else -> continue
            }
            buckets[ym] = (buckets[ym] ?: TotalsSummary()) + delta
        }
        return buckets
    }
}
