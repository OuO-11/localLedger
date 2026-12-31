package com.localledger.app.domain.engine

import java.util.Locale

object MerchantKeyNormalizer {
    private val DIGIT_REGEX = Regex("\\d+")
    private val NON_LETTER_SPACE_REGEX = Regex("[^\\p{L}\\s]")
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun normalize(raw: String): String {
        val cleaned = raw
            .lowercase(Locale.ROOT)
            .replace(DIGIT_REGEX, " ")
            .replace(NON_LETTER_SPACE_REGEX, " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        val tokens = cleaned.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""

        val kept = if (tokens.size >= 2) {
            tokens.filterIndexed { index, token ->
                !(index > 0 && token.endsWith("점"))
            }
        } else {
            tokens
        }
        return (if (kept.isEmpty()) tokens else kept).joinToString("")
    }
}
