package com.localledger.app.data.local

object DatabaseTriggers {
    val ALL: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS trg_tx_amount_insert
        BEFORE INSERT ON transactions
        WHEN NEW.amount <= 0
        BEGIN
            SELECT RAISE(ABORT, 'transactions.amount must be > 0');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_tx_amount_update
        BEFORE UPDATE OF amount ON transactions
        WHEN NEW.amount <= 0
        BEGIN
            SELECT RAISE(ABORT, 'transactions.amount must be > 0');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_budget_amount_insert
        BEFORE INSERT ON budgets
        WHEN NEW.amount < 0
        BEGIN
            SELECT RAISE(ABORT, 'budgets.amount must be >= 0');
        END
        """.trimIndent(),
        """
        CREATE TRIGGER IF NOT EXISTS trg_budget_amount_update
        BEFORE UPDATE OF amount ON budgets
        WHEN NEW.amount < 0
        BEGIN
            SELECT RAISE(ABORT, 'budgets.amount must be >= 0');
        END
        """.trimIndent(),
    )
}
