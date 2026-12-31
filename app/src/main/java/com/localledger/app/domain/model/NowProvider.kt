package com.localledger.app.domain.model

import java.time.LocalDateTime

fun interface NowProvider {
    fun now(): String

    companion object {
        val System: NowProvider = NowProvider {
            LocalDateTime.now().withNano(0).toString()
        }
    }
}
