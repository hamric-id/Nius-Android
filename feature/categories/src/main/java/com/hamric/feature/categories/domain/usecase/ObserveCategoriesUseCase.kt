package com.hamric.feature.categories.domain.usecase

import com.hamric.core.model.Category
import com.hamric.feature.categories.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveCategoriesUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(): Flow<List<Category>> = repository.observeCategories()
}