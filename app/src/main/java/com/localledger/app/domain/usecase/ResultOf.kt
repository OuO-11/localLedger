package com.localledger.app.domain.usecase

import com.localledger.app.domain.model.ValidationError
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException

internal inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (ce: CancellationException) {
    throw ce
} catch (e: Exception) {
    Result.failure(e)
}

internal object Validators {
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun requireIsoDate(value: String) {
        if (!ISO_DATE_REGEX.matches(value)) {
            throw ValidationError.InvalidDate(value)
        }
        try {
            LocalDate.parse(value)
        } catch (_: Exception) {
            throw ValidationError.InvalidDate(value)
        }
    }
}
