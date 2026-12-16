package com.hamric.feature.categories.domain.repository

import com.hamric.core.model.Category
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    suspend fun observeCategories(): Flow<List<Category>>
    suspend fun syncCategoriesAndPreviews(forceRefresh: Boolean = false): Result<Unit>
}