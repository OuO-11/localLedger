package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.DailyMemo
import com.localledger.app.domain.model.NowProvider
import com.localledger.app.domain.repository.DailyMemoRepository

class UpsertDailyMemoUseCase(
    private val memoRepo: DailyMemoRepository,
    private val nowProvider: NowProvider = NowProvider.System,
) {
    suspend operator fun invoke(date: String, content: String): Result<Unit> = resultOf {
        Validators.requireIsoDate(date)
        if (content.isBlank()) {
            memoRepo.deleteMemo(date)
        } else {
            memoRepo.upsertMemo(
                DailyMemo(
                    memoDate = date,
                    content = content.trimEnd(),
                    updatedAt = nowProvider.now(),
                ),
            )
        }
    }
}
