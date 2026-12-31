package com.localledger.app.domain.usecase

import com.localledger.app.domain.repository.BackupRepository

class ExportLocalBackupUseCase(
    private val backupRepo: BackupRepository,
) {
    suspend operator fun invoke(targetUri: String): Result<Long> = resultOf {
        backupRepo.exportDatabase(targetUri)
    }
}
