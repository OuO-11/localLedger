package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.AccountDraft
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.domain.repository.AccountRepository

class UpsertAccountUseCase(
    private val accountRepo: AccountRepository,
) {
    suspend operator fun invoke(draft: AccountDraft): Result<Long> = resultOf {
        val name = draft.name.trim()
        if (name.isEmpty()) {
            throw ValidationError.BlankName()
        }
        val billingDay = draft.billingDay
        if (billingDay != null && billingDay !in 1..31) {
            throw ValidationError.InvalidBillingDay(billingDay)
        }

        val id = draft.id
        val account = Account(
            id = id ?: 0L,
            name = name,
            institution = draft.institution.trim(),
            type = draft.type,
            initialBalance = draft.initialBalance,
            linkedAccountId = draft.linkedAccountId,
            billingDay = billingDay,
            colorHex = draft.colorHex,
            sortOrder = draft.sortOrder,
            isActive = draft.isActive,
        )

        if (id != null) {
            accountRepo.getAccount(id) ?: throw ValidationError.NotFound(id)
            accountRepo.updateAccount(account)
            id
        } else {
            accountRepo.insertAccount(account)
        }
    }
}
