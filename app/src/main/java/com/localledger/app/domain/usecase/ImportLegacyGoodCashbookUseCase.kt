package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.MigrationSummary
import com.localledger.app.domain.repository.LegacyImportGateway

class ImportLegacyGoodCashbookUseCase(
    private val gateway: LegacyImportGateway,
) {
    suspend operator fun invoke(sourceUri: String): Result<MigrationSummary> = resultOf {
        gateway.importLegacyDb(sourceUri)
    }
}
