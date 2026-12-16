package com.hamric.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val name: String,
    val sourceIds: List<String> = emptyList(),
    val previewImageUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
