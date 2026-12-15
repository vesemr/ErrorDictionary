package com.vesemr.errordictionary

import com.vesemr.errordictionary.data.local.ErrorEntity

data class ErrorItem(
    val code: String,
    val category: String,
    val enDefinition: String,
    val trRootCause: String,
    val trSolution: String,
    val codeExample: String,
    val isFavorite: Boolean = false,
    val lastViewedAt: Long = 0L
) {
    // Mevcut Java sınıflarıyla tam geriye dönük uyumluluk için 6 parametreli yapıcı
    constructor(
        code: String,
        category: String,
        enDefinition: String,
        trRootCause: String,
        trSolution: String,
        codeExample: String
    ) : this(code, category, enDefinition, trRootCause, trSolution, codeExample, false, 0L)

    fun toEntity(): ErrorEntity = ErrorEntity(
        code = code,
        category = category,
        enDefinition = enDefinition,
        trRootCause = trRootCause,
        trSolution = trSolution,
        codeExample = codeExample,
        isFavorite = isFavorite,
        lastViewedAt = lastViewedAt
    )
}
