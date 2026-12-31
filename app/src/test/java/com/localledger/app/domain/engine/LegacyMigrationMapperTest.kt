package com.localledger.app.domain.engine

import com.localledger.app.data.migration.LegacyColumnResolver
import com.localledger.app.data.migration.SqliteHeader
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.LegacyCashbookRow
import com.localledger.app.domain.model.LegacyFlow
import com.localledger.app.domain.model.LinkCandidate
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TotalsSummary
import com.localledger.app.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class LegacyMigrationMapperTest {

    @Test
    fun zeroBasedMonthIsAdjustedAndInvalidDatesReturnNull() {
        assertEquals("2024-01-15", LegacyTypeMapper.toIsoDate(2024, 0, 15))
        assertEquals("2024-12-15", LegacyTypeMapper.toIsoDate(2024, 11, 15))
        assertNull(LegacyTypeMapper.toIsoDate(2024, 12, 1))
        assertNull(LegacyTypeMapper.toIsoDate(2024, null, 1))
        assertNull(LegacyTypeMapper.toIsoDate(2024, 1, 30))

        val knownMapping = LegacyTypeMapper.mapCashbookType(3)
        assertEquals(ReviewStatus.NEEDS_REVIEW, LegacyTypeMapper.reviewStatusFor(null, knownMapping))
        assertEquals(ReviewStatus.USER_CONFIRMED, LegacyTypeMapper.reviewStatusFor("2024-01-15", knownMapping))
    }

    @Test
    fun allCashbookTypesMapCorrectly() {
        val m0 = LegacyTypeMapper.mapCashbookType(0)
        assertEquals(TxType.INCOME, m0.txType)
        assertEquals(LegacyFlow.IN, m0.flow)
        assertTrue(m0.includeInTotals)

        val m1 = LegacyTypeMapper.mapCashbookType(1)
        assertEquals(TxType.SAVING, m1.txType)
        assertEquals(LegacyFlow.MOVE, m1.flow)
        assertTrue(m1.includeInTotals)

        for (code in listOf(2, 3)) {
            val m = LegacyTypeMapper.mapCashbookType(code)
            assertEquals(TxType.EXPENSE, m.txType)
            assertEquals(SplitRole.NONE, m.splitRole)
            assertTrue(m.includeInTotals)
        }

        for (code in listOf(5, 6)) {
            val m = LegacyTypeMapper.mapCashbookType(code)
            assertEquals(TxType.TRANSFER, m.txType)
            assertEquals(LegacyFlow.MOVE, m.flow)
            assertFalse(m.includeInTotals)
        }

        val m7 = LegacyTypeMapper.mapCashbookType(7)
        assertEquals(TxType.DEBT_LEND, m7.txType)
        assertEquals(SplitRole.ADVANCE_PAY, m7.splitRole)
        assertEquals(SettlementStatus.UNSETTLED, m7.settlementStatus)
        assertFalse(m7.includeInTotals)

        assertEquals(TxType.DEBT_BORROW, LegacyTypeMapper.mapCashbookType(8).txType)
        assertEquals(TxType.DEBT_REPAY, LegacyTypeMapper.mapCashbookType(9).txType)

        val m10 = LegacyTypeMapper.mapCashbookType(10)
        assertEquals(TxType.DEBT_COLLECT, m10.txType)
        assertEquals(SplitRole.SETTLEMENT_IN, m10.splitRole)
        assertFalse(m10.includeInTotals)

        val m11 = LegacyTypeMapper.mapCashbookType(11)
        assertEquals(TxType.EXPENSE, m11.txType)
        assertFalse(m11.includeInTotals)
        assertEquals("[결제취소] ", m11.descriptionPrefix)

        val m4 = LegacyTypeMapper.mapCashbookType(4)
        assertFalse(m4.isKnown)
        assertEquals(ReviewStatus.NEEDS_REVIEW, LegacyTypeMapper.reviewStatusFor("2024-01-15", m4))
    }

    @Test
    fun assetAndCategoryTypesMapCorrectly() {
        assertEquals(AccountType.CASH, LegacyTypeMapper.mapAssetType(0))
        assertEquals(AccountType.BANK_PAY, LegacyTypeMapper.mapAssetType(1))
        assertEquals(AccountType.CHECK_CARD, LegacyTypeMapper.mapAssetType(2))
        assertEquals(AccountType.CREDIT_CARD, LegacyTypeMapper.mapAssetType(3))
        assertNull(LegacyTypeMapper.mapAssetType(99))

        assertEquals(CategoryType.INCOME, LegacyTypeMapper.mapCategoryType(0))
        assertEquals(CategoryType.SAVING, LegacyTypeMapper.mapCategoryType(1))
        assertEquals(CategoryType.EXPENSE, LegacyTypeMapper.mapCategoryType(2))
        assertEquals(CategoryType.TRANSFER, LegacyTypeMapper.mapCategoryType(3))
        assertEquals(CategoryType.DEBT, LegacyTypeMapper.mapCategoryType(4))
        assertNull(LegacyTypeMapper.mapCategoryType(99))
    }

    @Test
    fun mergeDescriptionPreservesMemoAndLowCategoryWithoutDuplication() {
        assertEquals(
            "점심 / 회사 동료와",
            LegacyTypeMapper.mergeDescription("점심", "회사 동료와", null),
        )
        assertEquals(
            "점심",
            LegacyTypeMapper.mergeDescription("점심", "점심", ""),
        )
        assertEquals(
            "점심 / 메모 / (한식)",
            LegacyTypeMapper.mergeDescription("점심", "메모", "한식"),
        )
        assertEquals(
            "[결제취소] 환불 메모",
            LegacyTypeMapper.mergeDescription("", "환불 메모", null, "[결제취소] "),
        )
    }

    @Test
    fun parseLongAndNormalizeTimeHandleLegacyFormats() {
        assertEquals(1000L, LegacyTypeMapper.parseLong("1000.0"))
        assertEquals(1500L, LegacyTypeMapper.parseLong(" 1500 "))
        assertNull(LegacyTypeMapper.parseLong("abc"))

        assertEquals("09:05", LegacyTypeMapper.normalizeTime("9:5"))
        assertEquals("14:30:15", LegacyTypeMapper.normalizeTime("14:30:15"))
        assertEquals("08:45", LegacyTypeMapper.normalizeTime("0845"))
        assertEquals("07:09", LegacyTypeMapper.normalizeTime(null, hour = 7, minute = 9))
        assertNull(LegacyTypeMapper.normalizeTime("25:00"))
    }

    @Test
    fun linkSettlementsPrefersExactAmountMatchForSameFanId() {
        val advances = listOf(
            LinkCandidate(key = 1L, fanId = "f1", amount = 5_000L, date = "2024-01-01"),
            LinkCandidate(key = 2L, fanId = "f1", amount = 10_000L, date = "2024-01-02"),
            LinkCandidate(key = 3L, fanId = null, amount = 10_000L, date = "2024-01-01"),
        )
        val settlements = listOf(
            LinkCandidate(key = 10L, fanId = "f1", amount = 10_000L, date = "2024-01-05"),
            LinkCandidate(key = 11L, fanId = "", amount = 10_000L, date = "2024-01-06"),
        )

        val links = LegacyTypeMapper.linkSettlements(advances, settlements)
        assertEquals(1, links.size)
        assertEquals(2L, links[10L])
    }

    @Test
    fun sourceMonthlyTotalsAggregatesOnlyCodesZeroOneTwoThreeWithMonthOffset() {
        val rows = listOf(
            LegacyCashbookRow(1, 2024, 0, 10, null, 0, 1, "신한", null, 100_000L, null, "급여", null, null, null),
            LegacyCashbookRow(2, 2024, 0, 11, null, 1, 1, "신한", "적금", 20_000L, null, "적금", null, null, null),
            LegacyCashbookRow(3, 2024, 0, 12, null, 2, 0, "현금", null, 5_000L, null, "커피", null, null, null),
            LegacyCashbookRow(4, 2024, 0, 13, null, 3, 1, "신한", null, 15_000L, null, "식사", null, null, null),
            LegacyCashbookRow(5, 2024, 0, 14, null, 5, 1, "신한", "토스", 50_000L, null, "이체", null, null, null),
            LegacyCashbookRow(6, 2024, 0, 15, null, 7, 1, "신한", null, 10_000L, null, "대납", null, null, null),
            LegacyCashbookRow(7, 2024, 11, 20, null, 3, 1, "신한", null, 7_000L, null, "간식", null, null, null),
        )

        val totals = LegacyTypeMapper.sourceMonthlyTotals(rows)
        assertEquals(
            TotalsSummary(expense = 20_000L, income = 100_000L, saving = 20_000L),
            totals["2024-01"],
        )
        assertEquals(
            TotalsSummary(expense = 7_000L, income = 0L, saving = 0L),
            totals["2024-12"],
        )
    }

    @Test
    fun merchantNormalizerHeaderAndColumnResolverWork() {
        assertEquals("스타벅스", MerchantKeyNormalizer.normalize("스타벅스 강남점"))
        assertEquals("김밥천국", MerchantKeyNormalizer.normalize("김밥천국 123호점"))

        val validHeader = "SQLite format 3\u0000extra".toByteArray(StandardCharsets.US_ASCII)
        assertTrue(SqliteHeader.isValid(validHeader))
        assertFalse(SqliteHeader.isValid("NOT A SQLITE FILE".toByteArray(StandardCharsets.US_ASCII)))

        assertEquals(
            "Money",
            LegacyColumnResolver.resolve(listOf("ID", "Money", "Memo"), LegacyColumnResolver.Cashbook.MONEY),
        )
    }
}
