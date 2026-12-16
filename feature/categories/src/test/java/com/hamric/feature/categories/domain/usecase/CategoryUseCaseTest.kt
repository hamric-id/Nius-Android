package com.hamric.feature.categories.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Category
import com.hamric.feature.categories.domain.repository.CategoryRepository
import com.hamric.feature.categories.utils.CoroutineTestRule
import com.hamric.feature.categories.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryUseCasesTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeRepository: FakeCategoryRepository
    private lateinit var observeCategoriesUseCase: ObserveCategoriesUseCase
    private lateinit var syncCategoriesPreviewsUseCase: SyncCategoriesPreviewsUseCase

    @Before
    fun setup() {
        fakeRepository = FakeCategoryRepository()
        observeCategoriesUseCase = ObserveCategoriesUseCase(fakeRepository)
        syncCategoriesPreviewsUseCase = SyncCategoriesPreviewsUseCase(fakeRepository)
    }

    @Test
    fun `observeCategoriesUseCase should emit categories from repository`() = runTest {
        val expectedCategories = TestDataFactory.createCategoryList(3)
        fakeRepository.observedCategories = expectedCategories

        val emitted = observeCategoriesUseCase().collect { list ->
            assertThat(list).isEqualTo(expectedCategories)
        }
        assertThat(emitted).isNotNull()
    }

    @Test
    fun `observeCategoriesUseCase should emit empty list when repository has no categories`() = runTest {
        fakeRepository.observedCategories = emptyList()

        observeCategoriesUseCase().collect { list ->
            assertThat(list).isEmpty()
        }
    }

    @Test
    fun `observeCategoriesUseCase should propagate error when repository flow throws`() = runTest {
        val expectedException = IllegalStateException("DB read error")
        fakeRepository.observeError = expectedException

        var caught: Throwable? = null
        try {
            observeCategoriesUseCase().collect {}
        } catch (e: Throwable) {
            caught = e
        }

        assertThat(caught).isSameInstanceAs(expectedException)
    }

    @Test
    fun `syncCategoriesPreviewsUseCase should pass forceRefresh false by default and return success`() = runTest {
        fakeRepository.syncResult = Result.success(Unit)

        val result = syncCategoriesPreviewsUseCase()

        assertThat(result.isSuccess).isTrue()
        assertThat(fakeRepository.syncCalls).containsExactly(false)
    }

    @Test
    fun `syncCategoriesPreviewsUseCase should pass forceRefresh true when requested`() = runTest {
        fakeRepository.syncResult = Result.success(Unit)

        val result = syncCategoriesPreviewsUseCase(forceRefresh = true)

        assertThat(result.isSuccess).isTrue()
        assertThat(fakeRepository.syncCalls).containsExactly(true)
    }

    @Test
    fun `syncCategoriesPreviewsUseCase should propagate failure from repository`() = runTest {
        val exception = RuntimeException("Sync failed")
        fakeRepository.syncResult = Result.failure(exception)

        val result = syncCategoriesPreviewsUseCase(forceRefresh = false)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isSameInstanceAs(exception)
    }

    private class FakeCategoryRepository : CategoryRepository {
        var observedCategories: List<Category> = emptyList()
        var observeError: Throwable? = null
        var syncResult: Result<Unit> = Result.success(Unit)
        val syncCalls = mutableListOf<Boolean>()

        override suspend fun observeCategories(): Flow<List<Category>> {
            val error = observeError
            return if (error != null) {
                flow { throw error }
            } else {
                flowOf(observedCategories)
            }
        }

        override suspend fun syncCategoriesAndPreviews(forceRefresh: Boolean): Result<Unit> {
            syncCalls.add(forceRefresh)
            return syncResult
        }
    }
}
