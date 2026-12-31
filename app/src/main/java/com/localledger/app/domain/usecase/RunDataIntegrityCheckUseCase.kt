package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.IntegrityChecker
import com.localledger.app.domain.model.IntegrityReport
import com.localledger.app.domain.repository.StatsRepository
import com.localledger.app.domain.repository.TransactionRepository

class RunDataIntegrityCheckUseCase(
    private val txRepo: TransactionRepository,
    private val statsRepo: StatsRepository,
) {
    suspend operator fun invoke(): Result<IntegrityReport> = resultOf {
        val transactions = txRepo.getAll()
        val dbMonthlyTotals = statsRepo.monthlyTotalsFromDb()
        IntegrityChecker.check(
            transactions = transactions,
            dbMonthlyTotals = dbMonthlyTotals,
        )
    }
}
