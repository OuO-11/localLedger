package com.localledger.app.domain.usecase

import com.localledger.app.domain.engine.AccountBalanceCalculator
import com.localledger.app.domain.engine.IntegrityChecker
import com.localledger.app.domain.model.Account
import com.localledger.app.domain.model.AccountType
import com.localledger.app.domain.model.AdvanceRow
import com.localledger.app.domain.model.DeleteError
import com.localledger.app.domain.model.IntegrityIssue
import com.localledger.app.domain.model.LedgerTransaction
import com.localledger.app.domain.model.ManualTxDraft
import com.localledger.app.domain.model.SettledHandlingMode
import com.localledger.app.domain.model.SettlementError
import com.localledger.app.domain.model.SettlementStatus
import com.localledger.app.domain.model.SplitRole
import com.localledger.app.domain.model.TxType
import com.localledger.app.domain.model.ValidationError
import com.localledger.app.testing.FakeAccountRepository
import com.localledger.app.testing.FakeTransactionRepository
import com.localledger.app.testing.FixedNow
import com.localledger.app.testing.SnapshotTransactionRunner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeleteAndRollbackTest {

    private lateinit var txRepo: FakeTransactionRepository
    private lateinit var accountRepo: FakeAccountRepository
    private lateinit var runner: SnapshotTransactionRunner
    private lateinit var saveManual: SaveManualTransactionUseCase
    private lateinit var deleteTx: DeleteTransactionUseCase
    private lateinit var unsplitTx: UnsplitExpenseUseCase
    private lateinit var settleAdvance: SettleAdvanceManuallyUseCase
    private lateinit var account1: Account
    private lateinit var account2: Account

    @Before
    fun setUp() = runBlocking {
        txRepo = FakeTransactionRepository()
        accountRepo = FakeAccountRepository()
        runner = SnapshotTransactionRunner(txRepo)
        val now = FixedNow()
        saveManual = SaveManualTransactionUseCase(runner, txRepo, now)
        deleteTx = DeleteTransactionUseCase(runner, txRepo, now)
        unsplitTx = UnsplitExpenseUseCase(runner, txRepo, now)
        settleAdvance = SettleAdvanceManuallyUseCase(runner, txRepo, accountRepo, now)

        val id1 = accountRepo.insertAccount(
            Account(name = "신한은행", type = AccountType.BANK_PAY, initialBalance = 100_000L),
        )
        val id2 = accountRepo.insertAccount(
            Account(name = "토스", type = AccountType.BANK_PAY, initialBalance = 0L),
        )
        account1 = accountRepo.getAccount(id1)!!
        account2 = accountRepo.getAccount(id2)!!
    }

    private suspend fun createSplitExpense(): Long = saveManual(
        ManualTxDraft(
            txType = TxType.EXPENSE,
            txDate = "2027-01-01",
            amount = 30_000L,
            fromAccountId = account1.id,
            description = "모임 식사",
            splitRows = listOf(
                AdvanceRow("김명수", 10_000L),
                AdvanceRow("김철수", 10_000L),
            ),
        ),
    ).getOrThrow()

    private suspend fun settleFirstAdvance(parentId: Long): Pair<Long, Long> {
        val advance = txRepo.getChildren(parentId)
            .first { it.splitRole == SplitRole.ADVANCE_PAY && it.counterpartyName == "김명수" }
        val settlementId = settleAdvance(advance.id, account2.id, "2027-01-03").getOrThrow()
        return advance.id to settlementId
    }

    @Test
    fun deleteUnsettledParentRemovesParentAndChildren() = runBlocking {
        val parentId = createSplitExpense()
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)

        deleteTx(parentId).getOrThrow()

        assertTrue(txRepo.getAll().isEmpty())
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)
    }

    @Test
    fun deleteSettledParentRequiresModeAndConvertToIncomePreservesDepositBalance() = runBlocking {
        val parentId = createSplitExpense()
        val (_, settlementId) = settleFirstAdvance(parentId)
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)

        val beforeCount = txRepo.getAll().size
        val missingModeError = deleteTx(parentId, settledMode = null).exceptionOrNull()
        assertTrue(missingModeError is DeleteError.SettledModeRequired)
        assertEquals(beforeCount, txRepo.getAll().size)

        deleteTx(parentId, settledMode = SettledHandlingMode.CONVERT_TO_INCOME).getOrThrow()

        val remaining = txRepo.getAll()
        assertEquals(1, remaining.size)
        val converted = remaining.first()
        assertEquals(settlementId, converted.id)
        assertEquals(TxType.INCOME, converted.txType)
        assertEquals(SplitRole.NONE, converted.splitRole)
        assertTrue(converted.includeInTotals)
        assertEquals(10_000L, AccountBalanceCalculator.balanceOf(account2, remaining))
        assertTrue(IntegrityChecker.check(remaining).isClean)
    }

    @Test
    fun deleteSettledParentWithDeleteAllRemovesEverything() = runBlocking {
        val parentId = createSplitExpense()
        settleFirstAdvance(parentId)

        deleteTx(parentId, settledMode = SettledHandlingMode.DELETE_ALL).getOrThrow()

        assertTrue(txRepo.getAll().isEmpty())
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)
    }

    @Test
    fun unsplitRestoresParentToRegularExpenseAndHandlesSettledModes() = runBlocking {
        val unsettledParentId = createSplitExpense()
        unsplitTx(unsettledParentId).getOrThrow()

        assertTrue(txRepo.getChildren(unsettledParentId).isEmpty())
        val restored = txRepo.getById(unsettledParentId)!!
        assertEquals(SplitRole.NONE, restored.splitRole)
        assertEquals(TxType.EXPENSE, restored.txType)
        assertTrue(restored.includeInTotals)
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)

        val settledParentId = createSplitExpense()
        val (_, settlementId) = settleFirstAdvance(settledParentId)

        val modeErr = unsplitTx(settledParentId, settledMode = null).exceptionOrNull()
        assertTrue(modeErr is DeleteError.SettledModeRequired)

        unsplitTx(settledParentId, settledMode = SettledHandlingMode.CONVERT_TO_INCOME).getOrThrow()
        assertTrue(txRepo.getChildren(settledParentId).isEmpty())
        assertEquals(TxType.INCOME, txRepo.getById(settlementId)!!.txType)
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)

        val settledParentId2 = createSplitExpense()
        val (_, settlementId2) = settleFirstAdvance(settledParentId2)
        unsplitTx(settledParentId2, settledMode = SettledHandlingMode.DELETE_ALL).getOrThrow()
        assertNull(txRepo.getById(settlementId2))
        assertEquals(SplitRole.NONE, txRepo.getById(settledParentId2)!!.splitRole)
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)
    }

    @Test
    fun deleteSettlementInRollsBackTargetAdvanceOnly() = runBlocking {
        val parentId = createSplitExpense()
        val (kimMsId, settlementId) = settleFirstAdvance(parentId)
        val kimCsId = txRepo.getChildren(parentId)
            .first { it.splitRole == SplitRole.ADVANCE_PAY && it.counterpartyName == "김철수" }
            .id

        deleteTx(settlementId).getOrThrow()

        val rolledBack = txRepo.getById(kimMsId)!!
        assertEquals(SettlementStatus.UNSETTLED, rolledBack.settlementStatus)
        assertNull(rolledBack.settledByTxId)

        val untouched = txRepo.getById(kimCsId)!!
        assertEquals(SettlementStatus.UNSETTLED, untouched.settlementStatus)
        assertNull(untouched.settledByTxId)
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)
    }

    @Test
    fun deletingChildRowsDirectlyIsBlocked() = runBlocking {
        val parentId = createSplitExpense()
        val children = txRepo.getChildren(parentId)
        val myExpense = children.first { it.splitRole == SplitRole.MY_EXPENSE }
        val advance = children.first { it.splitRole == SplitRole.ADVANCE_PAY }

        assertTrue(deleteTx(myExpense.id).exceptionOrNull() is DeleteError.ChildImmutable)
        assertTrue(deleteTx(advance.id).exceptionOrNull() is DeleteError.ChildImmutable)
        assertEquals(4, txRepo.getAll().size)
    }

    @Test
    fun revisingSplitKeepsSettledLinkAndEditedDetails() = runBlocking {
        val parentId = createSplitExpense()
        val (settledId, settlementId) = settleFirstAdvance(parentId)
        val other = txRepo.getChildren(parentId).first { it.counterpartyName == "김철수" }
        val revision = SplitExpenseUseCase(runner, txRepo, FixedNow())
        val update = UpdateTransactionUseCase(runner, txRepo, FixedNow())
        update(other.id, null, "개별 내용").getOrThrow()
        revision(parentId, listOf(
            AdvanceRow("김명수", 10_000L, settledId),
            AdvanceRow("김철수", 8_000L, other.id),
            AdvanceRow("박민수", 12_000L),
        )).getOrThrow()
        val children = txRepo.getChildren(parentId)
        assertEquals(3, children.size)
        assertEquals(30_000L, children.sumOf { it.amount })
        assertTrue(children.none { it.splitRole == SplitRole.MY_EXPENSE })
        assertEquals(settlementId, txRepo.getById(settledId)!!.settledByTxId)
        assertEquals("개별 내용", txRepo.getById(other.id)!!.description)
        assertEquals(70_000L, AccountBalanceCalculator.balanceOf(account1, txRepo.getAll()))
        assertTrue(IntegrityChecker.check(txRepo.getAll()).isClean)

        val before = txRepo.getAll()
        assertTrue(revision(parentId, listOf(AdvanceRow("김명수", 9_000L, settledId))).isFailure)
        assertTrue(revision(parentId, listOf(AdvanceRow("김철수", 8_000L, other.id))).isFailure)
        assertEquals(before, txRepo.getAll())
    }

    @Test
    fun validationAndSettlementGuardsWork() = runBlocking {
        val parentId = createSplitExpense()
        val children = txRepo.getChildren(parentId)
        val myExpense = children.first { it.splitRole == SplitRole.MY_EXPENSE }
        val (advanceId, _) = settleFirstAdvance(parentId)

        assertTrue(settleAdvance(advanceId, account2.id, "2027-01-04").exceptionOrNull() is SettlementError.AlreadySettled)
        assertTrue(settleAdvance(myExpense.id, account2.id, "2027-01-04").exceptionOrNull() is SettlementError.NotAdvance)

        val zeroErr = saveManual(
            ManualTxDraft(TxType.EXPENSE, "2027-01-01", amount = 0L, fromAccountId = account1.id),
        ).exceptionOrNull()
        assertTrue(zeroErr is ValidationError.InvalidAmount)

        val negErr = saveManual(
            ManualTxDraft(TxType.EXPENSE, "2027-01-01", amount = -1_000L, fromAccountId = account1.id),
        ).exceptionOrNull()
        assertTrue(negErr is ValidationError.InvalidAmount)
    }

    @Test
    fun integrityCheckerDetectsBrokenStates() {
        val now = "2027-01-01T12:00:00"
        val brokenTxs = listOf(
            LedgerTransaction(
                id = 1L,
                splitRole = SplitRole.PARENT_TOTAL,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 30_000L,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 2L,
                parentId = 1L,
                splitRole = SplitRole.MY_EXPENSE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 10_000L,
                includeInTotals = true,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 3L,
                parentId = 999L,
                splitRole = SplitRole.ADVANCE_PAY,
                txType = TxType.DEBT_LEND,
                txDate = "2027-01-01",
                amount = 5_000L,
                settlementStatus = SettlementStatus.SETTLED,
                settledByTxId = 888L,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 4L,
                splitRole = SplitRole.NONE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 0L,
                includeInTotals = true,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 5L,
                splitRole = SplitRole.ADVANCE_PAY,
                txType = TxType.DEBT_LEND,
                txDate = "2027-01-01",
                amount = 3_000L,
                includeInTotals = false,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 6L,
                splitRole = SplitRole.NONE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 4_000L,
                includeInTotals = true,
                updatedAt = now,
            ),
            LedgerTransaction(
                id = 7L,
                parentId = 6L,
                splitRole = SplitRole.MY_EXPENSE,
                txType = TxType.EXPENSE,
                txDate = "2027-01-01",
                amount = 4_000L,
                includeInTotals = true,
                updatedAt = now,
            ),
        )

        val report = IntegrityChecker.check(brokenTxs)
        assertTrue(report.issues.any { it is IntegrityIssue.NonPositiveAmount })
        assertTrue(report.issues.any { it is IntegrityIssue.ParentChildSumMismatch })
        assertTrue(report.issues.any { it is IntegrityIssue.OrphanChild })
        assertTrue(report.issues.any { it is IntegrityIssue.BrokenSettlementLink })
        assertTrue(report.issues.any { it is IntegrityIssue.ChildWithoutParent })
        assertTrue(report.issues.any { it is IntegrityIssue.InvalidParentRole })
    }
}
