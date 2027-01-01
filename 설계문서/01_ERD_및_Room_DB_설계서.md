---
title: "01. ERD 및 Room DB 설계서"
created: 2026-12-31 22:32
tags:
  - design
  - erd
  - room-db
  - sqlite
  - project/local-ledger
status: active
---

# 01. ERD 및 Room DB 설계서

상위 문서: [[README]] | 기능 명세: [[설계/02_상세_기능_명세서]] | 내부 인터페이스: [[설계/03_내부_인터페이스_및_패키지_명세서]]

---

## 1. 전체 ERD (Entity-Relationship Diagram)

```mermaid
erDiagram
    ACCOUNTS ||--o{ ACCOUNTS : linked_account_id
    ACCOUNTS ||--o{ TRANSACTIONS : from_account_id
    ACCOUNTS ||--o{ TRANSACTIONS : to_account_id
    ACCOUNTS ||--o{ IMPORT_BATCHES : account_id
    ACCOUNTS ||--o{ RAW_IMPORT_ITEMS : account_id

    CATEGORIES ||--o{ TRANSACTIONS : category_id
    CATEGORIES ||--o{ BUDGETS : category_id
    CATEGORIES ||--o{ MERCHANT_CATEGORY_STATS : category_id

    TRANSACTIONS ||--o{ TRANSACTIONS : parent_id
    TRANSACTIONS ||--o| TRANSACTIONS : settled_by_tx_id

    IMPORT_BATCHES ||--o{ RAW_IMPORT_ITEMS : batch_id
    RAW_IMPORT_ITEMS ||--o| TRANSACTIONS : source_raw_out_id
    RAW_IMPORT_ITEMS ||--o| TRANSACTIONS : source_raw_in_id

    ACCOUNTS {
        INTEGER id PK
        TEXT name
        TEXT institution
        TEXT type
        INTEGER initial_balance
        INTEGER linked_account_id FK
        INTEGER billing_day
        TEXT color_hex
        INTEGER sort_order
        INTEGER is_active
    }

    CATEGORIES {
        INTEGER id PK
        TEXT tx_type
        TEXT name
        INTEGER sort_order
    }

    TRANSACTIONS {
        INTEGER id PK
        INTEGER parent_id FK
        TEXT split_role
        TEXT tx_type
        TEXT tx_date
        TEXT tx_time
        INTEGER amount
        INTEGER from_account_id FK
        INTEGER to_account_id FK
        INTEGER category_id FK
        TEXT counterparty_name
        TEXT settlement_status
        INTEGER settled_by_tx_id FK
        TEXT merchant_raw
        TEXT description
        INTEGER include_in_totals
        INTEGER source_raw_out_id FK
        INTEGER source_raw_in_id FK
        TEXT review_status
        TEXT updated_at
    }

    BUDGETS {
        INTEGER id PK
        INTEGER year
        INTEGER month
        INTEGER category_id FK
        INTEGER amount
    }

    DAILY_MEMOS {
        TEXT memo_date PK
        TEXT content
        TEXT updated_at
    }

    MERCHANT_CATEGORY_STATS {
        INTEGER id PK
        TEXT merchant_key
        INTEGER category_id FK
        INTEGER hit_count
        TEXT last_used_at
    }

    IMPORT_BATCHES {
        INTEGER id PK
        INTEGER account_id FK
        TEXT source_type
        INTEGER file_count
        TEXT range_start
        TEXT range_end
        TEXT created_at
    }

    RAW_IMPORT_ITEMS {
        INTEGER id PK
        INTEGER batch_id FK
        INTEGER account_id FK
        TEXT tx_date
        TEXT tx_time
        TEXT direction
        INTEGER amount
        INTEGER balance_after
        TEXT merchant_raw
        INTEGER seq_order
        TEXT dedup_status
        TEXT fingerprint
    }
```

---

## 2. 테이블별 상세 컬럼 명세 (Room `@Entity` 기준)

### 2.1 `accounts` (자산 · 통장 · 페이 · 카드)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 자산 고유 ID |
| `name` | `TEXT` | `String` | N | - | - | 표시 이름 (예: `신한은행`, `토스`) |
| `institution` | `TEXT` | `String` | N | `''` | - | 금융기관명 |
| `type` | `TEXT` | `AccountType` | N | - | CHECK | `CASH`, `BANK_PAY`, `CHECK_CARD`, `CREDIT_CARD` |
| `initial_balance` | `INTEGER` | `Long` | N | `0` | - | 단순 `+`/`-` 잔액 연산 출발점 (`ASSET.money` 이관) |
| `linked_account_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK accounts.id ON DELETE SET NULL` | 체크/신용카드 연결 결제 통장 |
| `billing_day` | `INTEGER` | `Int?` | Y | `NULL` | - | 신용카드 결제일 (1~31) |
| `color_hex` | `TEXT` | `String` | N | `'#64748B'` | - | 자산 구분 색상 태그 (상표 로고 미사용) |
| `sort_order` | `INTEGER` | `Int` | N | `0` | - | 목록 정렬 순서 |
| `is_active` | `INTEGER` | `Boolean` | N | `1` | - | 활성 여부 (`0` = 숨김) |

### 2.2 `categories` (단일 분류 — 소분류 없음)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 분류 고유 ID |
| `tx_type` | `TEXT` | `CategoryType` | N | - | - | `INCOME`, `EXPENSE`, `SAVING`, `TRANSFER`, `DEBT` |
| `name` | `TEXT` | `String` | N | - | `UNIQUE(tx_type, name)` | 분류명 (예: `식비`, `교통`, `급여`, `정산`) |
| `sort_order` | `INTEGER` | `Int` | N | `0` | - | 정렬 순서 |

### 2.3 `transactions` (부모-자식 분할 지원 가계부 원장)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 거래 고유 ID |
| `parent_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK transactions.id ON DELETE CASCADE` | 분할 세부단의 부모 행 ID |
| `split_role` | `TEXT` | `SplitRole` | N | `'NONE'` | - | `NONE`, `PARENT_TOTAL`, `MY_EXPENSE`, `ADVANCE_PAY`, `SETTLEMENT_IN` |
| `tx_type` | `TEXT` | `TxType` | N | - | - | `INCOME`, `EXPENSE`, `TRANSFER`, `SAVING`, `DEBT_LEND`, `DEBT_COLLECT`, `DEBT_BORROW`, `DEBT_REPAY` |
| `tx_date` | `TEXT` | `String?` | Y | `NULL` | - | `YYYY-MM-DD` (날짜 헤더 잘림 미확정 건만 `NULL`) |
| `tx_time` | `TEXT` | `String?` | Y | `NULL` | - | `HH:MM` 또는 `HH:MM:SS` |
| `amount` | `INTEGER` | `Long` | N | - | `CHECK (amount > 0)` | 거래 금액 (원 단위 양수 정수) |
| `from_account_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK accounts.id ON DELETE SET NULL` | 출금 자산 |
| `to_account_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK accounts.id ON DELETE SET NULL` | 입금 자산 |
| `category_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK categories.id ON DELETE SET NULL` | 분류 ID |
| `counterparty_name` | `TEXT` | `String` | N | `''` | - | 대납 상대방 본명 석 자 (입금 자동 매칭용) |
| `settlement_status` | `TEXT` | `SettlementStatus` | N | `'NONE'` | - | `NONE`, `UNSETTLED`(`대납·미정산`), `SETTLED`(`대납·정산완료`) |
| `settled_by_tx_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK transactions.id ON DELETE SET NULL` | 정산 연결된 `SETTLEMENT_IN` 거래 ID |
| `merchant_raw` | `TEXT` | `String` | N | `''` | - | 원본 적요/상호 (자동 분류 사전 및 매칭용) |
| `description` | `TEXT` | `String` | N | `''` | - | 단일 내용 필드 (건별 메모 통합) |
| `include_in_totals` | `INTEGER` | `Boolean` | N | `1` | - | 지출/수입/저축 합계 반영 여부 (`0` = 제외) |
| `source_raw_out_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK raw_import_items.id ON DELETE SET NULL` | 원본 출금 추출 행 ID |
| `source_raw_in_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK raw_import_items.id ON DELETE SET NULL` | 원본 입금 추출 행 ID |
| `review_status` | `TEXT` | `ReviewStatus` | N | `'USER_CONFIRMED'` | - | `AUTO_OK`, `NEEDS_REVIEW`, `USER_CONFIRMED` |
| `updated_at` | `TEXT` | `String` | N | - | - | ISO-8601 로컬 수정 시각 |

### 2.4 `budgets` (월별 · 분류별 예산)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 예산 고유 ID |
| `year` | `INTEGER` | `Int` | N | `0` | `UNIQUE(year, month, category_id)` | 연도 (`0` = 기본 월 공통) |
| `month` | `INTEGER` | `Int` | N | `0` | - | 월 (`1~12`, `0` = 기본 공통) |
| `category_id` | `INTEGER` | `Long?` | Y | `NULL` | `FK categories.id ON DELETE CASCADE` | 대상 분류 (`NULL` = 전체 예산) |
| `amount` | `INTEGER` | `Long` | N | `0` | `CHECK (amount >= 0)` | 예산 금액 |

### 2.5 `daily_memos` (일별 메모)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `memo_date` | `TEXT` | `String` | N | - | `PK` | `YYYY-MM-DD` |
| `content` | `TEXT` | `String` | N | `''` | - | 하루 메모 본문 |
| `updated_at` | `TEXT` | `String` | N | - | - | 최종 수정 시각 |

### 2.6 `merchant_category_stats` (로컬 빈도 기반 자동 분류 사전)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 통계 행 ID |
| `merchant_key` | `TEXT` | `String` | N | - | `UNIQUE(merchant_key, category_id)` | 지점명·숫자 제거 정규화 키워드 |
| `category_id` | `INTEGER` | `Long` | N | - | `FK categories.id ON DELETE CASCADE` | 선택된 분류 ID |
| `hit_count` | `INTEGER` | `Int` | N | `1` | - | 누적 선택 횟수 |
| `last_used_at` | `TEXT` | `String` | N | - | - | 최근 선택 시각 |

### 2.7 `import_batches` (자동입력 배치 이력)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 배치 ID |
| `account_id` | `INTEGER` | `Long` | N | - | `FK accounts.id ON DELETE CASCADE` | 업로드 대상 자산 ID |
| `source_type` | `TEXT` | `ImportSourceType` | N | - | - | `EXCEL`, `PDF`, `IMAGE` |
| `file_count` | `INTEGER` | `Int` | N | `1` | - | 파일/캡처 장수 |
| `range_start` | `TEXT` | `String?` | Y | `NULL` | - | 완료 리포트 반영 시작일 |
| `range_end` | `TEXT` | `String?` | Y | `NULL` | - | 완료 리포트 반영 종료일 |
| `created_at` | `TEXT` | `String` | N | - | - | 실행 시각 |

### 2.8 `raw_import_items` (원본 추출 내역 — 중복·병합 추적용)

| 컬럼명 | SQLite 타입 | Kotlin 타입 | Null | 기본값 | 제약조건 | 설명 |
| --- | --- | --- | :---: | --- | --- | --- |
| `id` | `INTEGER` | `Long` | N | auto | `PK AUTOINCREMENT` | 원본 행 ID |
| `batch_id` | `INTEGER` | `Long` | N | - | `FK import_batches.id ON DELETE CASCADE` | 소속 배치 ID |
| `account_id` | `INTEGER` | `Long` | N | - | `FK accounts.id ON DELETE CASCADE` | 출처 자산 ID |
| `tx_date` | `TEXT` | `String?` | Y | `NULL` | - | 추출 거래일 (`NULL` = 날짜 잘림) |
| `tx_time` | `TEXT` | `String?` | Y | `NULL` | - | 추출 거래시각 |
| `direction` | `TEXT` | `Direction` | N | - | - | `IN`, `OUT` |
| `amount` | `INTEGER` | `Long` | N | - | - | 추출 금액 |
| `balance_after` | `INTEGER` | `Long?` | Y | `NULL` | - | **중복 제거 내부 보조값 전용** (잔액 대사 미사용) |
| `merchant_raw` | `TEXT` | `String` | N | `''` | - | 원본 적요 |
| `seq_order` | `INTEGER` | `Int` | N | `0` | - | 파일/캡처 내 표시 순서 (Sequence Overlap 매칭용) |
| `dedup_status` | `TEXT` | `DedupStatus` | N | `'UNIQUE'` | - | `UNIQUE`, `DUPLICATE`, `NEEDS_REVIEW` |
| `fingerprint` | `TEXT` | `String` | N | `''` | - | 중복 판별 해시 |

---

## 3. 회계 · 데이터 정합성 불변식 (Invariants)

1. **금액 양수 원칙**: 모든 `transactions.amount`는 항상 `> 0`인 원 단위 정수이며, 증가/감소 방향은 `tx_type`, `from_account_id`, `to_account_id`로만 판별한다.
2. **부모 총액 행 보존**: 대납 분할 시 원본 행은 `split_role = 'PARENT_TOTAL'`, `include_in_totals = 0`으로 전환한다. 지출 합계에서는 제외되지만 **출금 자산 잔액에서는 부모 행 1건만 차감**한다.
3. **세부단 이중 차감 방지**: `MY_EXPENSE`와 `ADVANCE_PAY` 자식 행은 항상 `parent_id NOT NULL`이며, **자산 잔액 계산 쿼리에서 반드시 제외**한다. 지출 합계(`include_in_totals = 1`)에는 `MY_EXPENSE`만 포함한다.
4. **분할 합계 일치**: 모든 부모 행에 대해 `SUM(children.amount) == parent.amount`가 항상 성립해야 한다.
5. **정산 입금 비집계 & 잔액 반영**: `SETTLEMENT_IN`은 `include_in_totals = 0`(수입 합계 미반영)이지만 입금 자산(`to_account_id`) 잔액에는 `+`로 반영한다. 연결 시 대상 `ADVANCE_PAY` 행의 `settlement_status`를 `SETTLED`로, `settled_by_tx_id`를 해당 입금 행 ID로 갱신한다.
6. **날짜 잘림 추측 금지**: 최상단 날짜 헤더가 잘려 날짜가 불분명한 원본은 `tx_date = NULL` + `review_status = 'NEEDS_REVIEW'`로 저장하여 유저 확정 전에는 임의 날짜로 기록하지 않는다.

---

## 4. 핵심 집계 SQL 및 인덱스 설계

### 4.1 월별 지출 · 수입 · 저축 합계
```sql
SELECT
  COALESCE(SUM(CASE WHEN tx_type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS expense_sum,
  COALESCE(SUM(CASE WHEN tx_type = 'INCOME'  THEN amount ELSE 0 END), 0) AS income_sum,
  COALESCE(SUM(CASE WHEN tx_type = 'SAVING'  THEN amount ELSE 0 END), 0) AS saving_sum
FROM transactions
WHERE tx_date LIKE :ymPrefix || '%'
  AND include_in_totals = 1;
```

### 4.2 자산별 단순 `+`/`-` 잔액 연산
```sql
SELECT
  a.id,
  a.initial_balance
    + COALESCE(SUM(CASE WHEN t.to_account_id = a.id   THEN t.amount ELSE 0 END), 0)
    - COALESCE(SUM(CASE WHEN t.from_account_id = a.id THEN t.amount ELSE 0 END), 0) AS current_balance
FROM accounts a
LEFT JOIN transactions t
  ON (t.from_account_id = a.id OR t.to_account_id = a.id)
 AND t.split_role NOT IN ('MY_EXPENSE', 'ADVANCE_PAY')
GROUP BY a.id;
```

### 4.3 `대납·미정산` 대기열 조회
```sql
SELECT * FROM transactions
WHERE split_role = 'ADVANCE_PAY'
  AND settlement_status = 'UNSETTLED'
ORDER BY tx_date DESC, id DESC;
```

### 4.4 필수 인덱스 (5종)
- `idx_tx_date` ON `transactions(tx_date DESC, tx_time DESC)`
- `idx_tx_parent` ON `transactions(parent_id)`
- `idx_tx_settlement` ON `transactions(split_role, settlement_status)`
- `idx_raw_fingerprint` ON `raw_import_items(account_id, fingerprint)`
- `idx_stats_merchant` ON `merchant_category_stats(merchant_key, hit_count DESC)`

---

## 관련 문서

- [[아키텍처/02_좋은가계부_DB_이관_명세]]
- [[아키텍처/03_기술_스택_및_MVP_로드맵]]
- [[설계/02_상세_기능_명세서]]
- [[설계/03_내부_인터페이스_및_패키지_명세서]]
