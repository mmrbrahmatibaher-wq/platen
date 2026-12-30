package com.mahdi.platen.domain

/** Notes are unlimited. The old studio flag is ignored so saved settings still load. */
object NoteLimits {
    fun canCreate(existing: Int, studio: Boolean = true): Boolean = true
    fun remaining(existing: Int, studio: Boolean = true): Int = Int.MAX_VALUE
}

sealed interface CreateResult {
    data class Created(val id: Long) : CreateResult
    data object LimitReached : CreateResult
}
