package com.hamric.core.database.entity

import androidx.room.Entity
import com.hamric.core.model.Source

@Entity(
    tableName = "sources",
    primaryKeys = ["id", "categoryId"]
)
data class SourceEntity(
    val id: String,
    val categoryId: String,
    val name: String,
    val description: String? = null,
    val url: String? = null,
    val category: String? = null,
    val language: String? = null,
    val country: String? = null
)

fun SourceEntity.toDomain(): Source = Source(
    id = id,
    name = name,
    description = description,
    url = url,
    category = category,
    language = language,
    country = country
)

fun List<SourceEntity>.toDomain(): List<Source> = map { it.toDomain() }

fun Source.toEntity(categoryId: String): SourceEntity = SourceEntity(
    id = id,
    categoryId = categoryId,
    name = name,
    description = description,
    url = url,
    category = category,
    language = language,
    country = country
)
