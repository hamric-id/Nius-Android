package com.hamric.feature.categories.domain.usecase

import com.hamric.feature.categories.domain.repository.CategoryRepository
import javax.inject.Inject

class SyncCategoriesPreviewsUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(forceRefresh: Boolean = false): Result<Unit> {
        return repository.syncCategoriesAndPreviews(forceRefresh = forceRefresh)
    }
}
