package com.localledger.app.data.migration

import java.nio.charset.StandardCharsets

object SqliteHeader {
    private val MAGIC: ByteArray = "SQLite format 3\u0000".toByteArray(StandardCharsets.US_ASCII)
    const val SIZE: Int = 16

    fun isValid(bytes: ByteArray): Boolean {
        if (bytes.size < SIZE) return false
        for (i in 0 until SIZE) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return true
    }
}
