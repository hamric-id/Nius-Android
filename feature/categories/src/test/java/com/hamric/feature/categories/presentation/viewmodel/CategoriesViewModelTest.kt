package com.hamric.feature.categories.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Category
import com.hamric.feature.categories.domain.repository.CategoryRepository
import com.hamric.feature.categories.domain.usecase.ObserveCategoriesUseCase
import com.hamric.feature.categories.domain.usecase.SyncCategoriesPreviewsUseCase
import com.hamric.feature.categories.utils.CoroutineTestRule
import com.hamric.feature.categories.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeRepository: FakeCategoryRepository
    private lateinit var observeCategoriesUseCase: ObserveCategoriesUseCase
    private lateinit var syncCategoryPreviewsUseCase: SyncCategoriesPreviewsUseCase

    @Before
    fun setup() {
        fakeRepository = FakeCategoryRepository()
        observeCategoriesUseCase = ObserveCategoriesUseCase(fakeRepository)
        syncCategoryPreviewsUseCase = SyncCategoriesPreviewsUseCase(fakeRepository)
    }

    private fun createViewModel(): CategoriesViewModel {
        return CategoriesViewModel(
            observeCategoriesUseCase = observeCategoriesUseCase,
            syncCategoryPreviewsUseCase = syncCategoryPreviewsUseCase
        )
    }

    @Test
    fun `initial state should be Loading before emissions or sync completion`() {
        val viewModel = createViewModel()

        val initialState = viewModel.uiState.value

        assertThat(initialState.isLoading).isTrue()
        assertThat(initialState.isRefreshing).isFalse()
        assertThat(initialState.error).isNull()
        assertThat(initialState.categories).isEmpty()
    }

    @Test
    fun `init should observe cached categories and trigger initial sync`() = runTest {
        val expectedCategories = TestDataFactory.createCategoryList(3)
        fakeRepository.categoriesFlow.tryEmit(expectedCategories)

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.error).isNull()
        assertThat(state.categories).isEqualTo(expectedCategories)
        assertThat(fakeRepository.syncCalls).containsExactly(false)
    }

    @Test
    fun `should show empty state when cache is empty and sync succeeds with no items`() = runTest {
        fakeRepository.categoriesFlow.tryEmit(emptyList())

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.error).isNull()
        assertThat(state.categories).isEmpty()
    }

    @Test
    fun `should update state to Error when cache is empty and sync fails`() = runTest {
        val errorMessage = "Failed to load categories"
        fakeRepository.syncResult = Result.failure(RuntimeException(errorMessage))

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.error).isEqualTo(errorMessage)
        assertThat(state.categories).isEmpty()
    }

    @Test
    fun `should keep cached categories and suppress error when sync fails with non-empty cache`() = runTest {
        val cachedCategories = TestDataFactory.createCategoryList(2)
        fakeRepository.categoriesFlow.tryEmit(cachedCategories)
        fakeRepository.syncResult = Result.failure(RuntimeException("Offline"))

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.categories).isEqualTo(cachedCategories)
        assertThat(state.error).isNull()
    }

    @Test
    fun `retry should force refresh and recover from error state`() = runTest {
        val expectedCategories = TestDataFactory.createCategoryList(2)
        fakeRepository.syncResult = Result.failure(RuntimeException("Network error"))

        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.error).isEqualTo("Network error")

        fakeRepository.syncResult = Result.success(Unit)
        fakeRepository.onSyncAction = { forceRefresh ->
            if (forceRefresh) {
                fakeRepository.categoriesFlow.tryEmit(expectedCategories)
            }
        }

        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.isRefreshing).isFalse()
        assertThat(state.error).isNull()
        assertThat(state.categories).isEqualTo(expectedCategories)
        assertThat(fakeRepository.syncCalls).containsExactly(false, true).inOrder()
    }

    @Test
    fun `should emit error when observeCategories flow throws`() = runTest {
        fakeRepository.throwOnObserve = IllegalStateException("Database corrupted")
        fakeRepository.syncResult = Result.failure(IllegalStateException("Database corrupted"))

        val viewModel = createViewModel()
        advanceUntilIdle()

        val errorState = viewModel.uiState.value
        assertThat(errorState.isLoading).isFalse()
        assertThat(errorState.error).isEqualTo("Database corrupted")
    }

    private class FakeCategoryRepository : CategoryRepository {
        val categoriesFlow = MutableSharedFlow<List<Category>>(replay = 1)
        var syncResult: Result<Unit> = Result.success(Unit)
        var throwOnObserve: Throwable? = null
        val syncCalls = mutableListOf<Boolean>()
        var onSyncAction: ((Boolean) -> Unit)? = null

        override suspend fun observeCategories(): Flow<List<Category>> {
            val error = throwOnObserve
            return if (error != null) {
                flow { throw error }
            } else {
                categoriesFlow
            }
        }

        override suspend fun syncCategoriesAndPreviews(forceRefresh: Boolean): Result<Unit> {
            syncCalls.add(forceRefresh)
            onSyncAction?.invoke(forceRefresh)
            return syncResult
        }
    }
}