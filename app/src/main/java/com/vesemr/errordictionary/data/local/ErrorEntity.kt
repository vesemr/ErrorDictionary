package com.vesemr.errordictionary.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vesemr.errordictionary.ErrorItem

@Entity(
    tableName = "errors",
    indices = [
        Index(value = ["category"]),
        Index(value = ["is_favorite"]),
        Index(value = ["last_viewed_at"])
    ]
)
data class ErrorEntity(
    @PrimaryKey
    @ColumnInfo(name = "code")
    val code: String,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "en_definition")
    val enDefinition: String,

    @ColumnInfo(name = "tr_root_cause")
    val trRootCause: String,

    @ColumnInfo(name = "tr_solution")
    val trSolution: String,

    @ColumnInfo(name = "code_example")
    val codeExample: String,

    @ColumnInfo(name = "is_favorite", defaultValue = "0")
    val isFavorite: Boolean = false,

    @ColumnInfo(name = "last_viewed_at", defaultValue = "0")
    val lastViewedAt: Long = 0L
) {
    fun toErrorItem(): ErrorItem = ErrorItem(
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
