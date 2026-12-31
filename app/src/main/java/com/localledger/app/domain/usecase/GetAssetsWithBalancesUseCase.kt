package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.AccountBalanceCalculator
import com.localledger.app.domain.model.AccountBalance
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.AssetGroup
import com.localledger.app.domain.model.AssetGroupKind
import com.localledger.app.domain.model.AssetOverview
import com.localledger.app.domain.repository.AccountRepository
import com.localledger.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetAssetsWithBalancesUseCase(
    private val accountRepo: AccountRepository,
    private val txRepo: TransactionRepository,
) {
    operator fun invoke(): Flow<AssetOverview> = combine(
        accountRepo.observeAccounts(),
        txRepo.observeAll(),
        txRepo.observeUnsettledAdvances(),
    ) { accounts, allTxs, unsettled ->
        val activeAccounts = accounts.filter { it.isActive }
        val balanceMap = AccountBalanceCalculator.balances(activeAccounts, allTxs)
        val groupOrder = listOf(AssetGroupKind.CASH, AssetGroupKind.BANK_PAY, AssetGroupKind.CARD)
        val grouped = activeAccounts.groupBy { account ->
            when (account.type) {
                AccountType.CASH -> AssetGroupKind.CASH
                AccountType.BANK_PAY -> AssetGroupKind.BANK_PAY
                AccountType.CHECK_CARD, AccountType.CREDIT_CARD -> AssetGroupKind.CARD
            }
        }

        val groups = groupOrder.mapNotNull { kind ->
            val items = grouped[kind].orEmpty()
            if (items.isEmpty()) {
                null
            } else {
                val accountBalances = items.map { account ->
                    AccountBalance(
                        account = account,
                        balance = balanceMap[account.id] ?: account.initialBalance,
                    )
                }
                AssetGroup(
                    kind = kind,
                    accounts = accountBalances,
                    subtotal = accountBalances.sumOf { it.balance },
                )
            }
        }

        AssetOverview(
            groups = groups,
            totalBalance = groups.sumOf { it.subtotal },
            unsettled = unsettled,
            unsettledTotal = unsettled.sumOf { it.amount },
        )
    }
}
