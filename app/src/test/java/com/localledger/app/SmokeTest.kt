package com.localledger.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {

    @Test
    fun basicArithmeticWorks() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun mainTabsMatchDesignSpec() {
        assertEquals(
            listOf("가계부", "통계", "자산", "설정"),
            MainTab.entries.map { it.label },
        )
    }
}
