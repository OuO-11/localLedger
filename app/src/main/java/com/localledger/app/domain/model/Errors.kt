package com.localledger.app.domain.model

sealed class SplitError(message: String) : Exception(message) {
    class EmptyRows : SplitError("대납할 항목을 1개 이상 입력해 주세요.")

    class InvalidRow(
        val index: Int,
        val reason: String,
    ) : SplitError("유효하지 않은 대납 행입니다 (index=$index): $reason")

    class ExceedsTotal(
        val total: Long,
        val advanceSum: Long,
    ) : SplitError("대납 합계($advanceSum)가 총액($total)을 초과했습니다.")

    class NotSplittable(
        val txId: Long,
        val reason: String,
    ) : SplitError("분할할 수 없는 거래입니다 (id=$txId): $reason")

    class NotSplit(
        val txId: Long,
    ) : SplitError("대납 분할된 부모 거래가 아닙니다 (id=$txId).")
}

sealed class DeleteError(message: String) : Exception(message) {
    class ChildImmutable(
        val txId: Long,
    ) : DeleteError("세부단 거래는 개별 삭제할 수 없습니다 (id=$txId).")

    class SettledModeRequired(
        val parentId: Long,
        val settledCount: Int,
    ) : DeleteError("정산완료된 대납 건(${settledCount}건) 처리 방식을 선택해야 합니다 (parentId=$parentId).")
}

sealed class SettlementError(message: String) : Exception(message) {
    class AlreadySettled(
        val txId: Long,
    ) : SettlementError("이미 정산완료된 대납 건입니다 (id=$txId).")

    class NotAdvance(
        val txId: Long,
    ) : SettlementError("대납 세부단 거래가 아닙니다 (id=$txId).")
}

sealed class ValidationError(message: String) : Exception(message) {
    class NotFound(
        val id: Long,
    ) : ValidationError("대상을 찾을 수 없습니다 (id=$id).")

    class InvalidAmount(
        val amount: Long,
    ) : ValidationError("금액은 0보다 커야 합니다 (amount=$amount).")

    class InvalidDate(
        val value: String,
    ) : ValidationError("유효하지 않은 날짜 형식입니다: $value")

    class BlankName : ValidationError("이름은 비어 있을 수 없습니다.")

    class UnsupportedType(
        val type: TxType,
    ) : ValidationError("지원하지 않는 거래 유형입니다: $type")

    class MissingAccount : ValidationError("출금 또는 입금 자산을 지정해 주세요.")

    class SameAccount : ValidationError("출금 자산과 입금 자산은 같을 수 없습니다.")

    class SplitNotAllowed : ValidationError("지출 거래에서만 대납 분할을 설정할 수 있습니다.")

    class InvalidBillingDay(
        val day: Int,
    ) : ValidationError("결제일은 1~31 사이여야 합니다 (day=$day).")
}

sealed class CategoryError(message: String) : Exception(message) {
    class DuplicateCategory(
        val type: CategoryType,
        val name: String,
    ) : CategoryError("이미 존재하는 분류입니다 ($type / $name).")
}

sealed class MigrationError(message: String) : Exception(message) {
    class CannotOpenSource : MigrationError("선택한 백업 파일을 열 수 없습니다.")

    class InvalidSqliteFile : MigrationError("표준 SQLite 3 파일이 아닙니다.")

    class MissingTable(
        val tableName: String,
    ) : MigrationError("필수 테이블을 찾을 수 없습니다: $tableName")

    class MissingColumn(
        val tableName: String,
        val candidates: List<String>,
    ) : MigrationError("필수 컬럼을 찾을 수 없습니다 ($tableName): ${candidates.joinToString(", ")}")

    class UnreadableDates(
        val nullCount: Int,
        val total: Int,
    ) : MigrationError("날짜를 해석할 수 없는 행이 너무 많습니다 ($nullCount / $total).")

    class TargetNotEmpty : MigrationError("기존 데이터가 있는 상태에서는 이관할 수 없습니다.")

    class VerificationFailed(
        val summary: MigrationSummary,
    ) : MigrationError("이관 후 자동 검산에 실패하여 롤백되었습니다.")
}
