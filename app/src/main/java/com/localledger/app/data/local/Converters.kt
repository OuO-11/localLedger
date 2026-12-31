package com.localledger.app.data.local

import androidx.room.TypeConverter
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.CategoryType
import com.localledger.app.domain.model.DedupStatus
import com.localledger.app.domain.model.Direction
import com.localledger.app.domain.model.ImportSourceType
import com.localledger.app.domain.model.ReviewStatus
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType

class Converters {
    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType = CategoryType.valueOf(value)

    @TypeConverter
    fun fromTxType(value: TxType): String = value.name

    @TypeConverter
    fun toTxType(value: String): TxType = TxType.valueOf(value)

    @TypeConverter
    fun fromSplitRole(value: SplitRole): String = value.name

    @TypeConverter
    fun toSplitRole(value: String): SplitRole = SplitRole.valueOf(value)

    @TypeConverter
    fun fromSettlementStatus(value: SettlementStatus): String = value.name

    @TypeConverter
    fun toSettlementStatus(value: String): SettlementStatus = SettlementStatus.valueOf(value)

    @TypeConverter
    fun fromReviewStatus(value: ReviewStatus): String = value.name

    @TypeConverter
    fun toReviewStatus(value: String): ReviewStatus = ReviewStatus.valueOf(value)

    @TypeConverter
    fun fromImportSourceType(value: ImportSourceType): String = value.name

    @TypeConverter
    fun toImportSourceType(value: String): ImportSourceType = ImportSourceType.valueOf(value)

    @TypeConverter
    fun fromDirection(value: Direction): String = value.name

    @TypeConverter
    fun toDirection(value: String): Direction = Direction.valueOf(value)

    @TypeConverter
    fun fromDedupStatus(value: DedupStatus): String = value.name

    @TypeConverter
    fun toDedupStatus(value: String): DedupStatus = DedupStatus.valueOf(value)
}
