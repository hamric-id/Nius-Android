package com.hamric.feature.sources.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.hamric.core.database.dao.SourceDao
import com.hamric.core.database.entity.SourceEntity
import com.hamric.core.model.Source
import com.hamric.feature.sources.data.cache.SourceCache
import com.hamric.feature.sources.data.cache.SourceDiskCache
import com.hamric.feature.sources.domain.repository.SourcesRepository
import com.hamric.feature.sources.domain.usecase.GetSourcesByCategoryUseCase
import com.hamric.feature.sources.utils.CoroutineTestRule
import com.hamric.feature.sources.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SourcesViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeRepository: FakeSourcesRepository
    private lateinit var getSourcesByCategoryUseCase: GetSourcesByCategoryUseCase
    private lateinit var fakeDao: FakeSourceDao
    private lateinit var diskCache: SourceDiskCache
    private lateinit var cache: SourceCache
    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: SourcesViewModel

    private val categoryId = "general"

    @Before
    fun setup() {
        fakeRepository = FakeSourcesRepository()
        getSourcesByCategoryUseCase = GetSourcesByCategoryUseCase(fakeRepository)
        fakeDao = FakeSourceDao()
        diskCache = SourceDiskCache(fakeDao)
        cache = SourceCache(diskCache)
        savedStateHandle = SavedStateHandle()
        viewModel = SourcesViewModel(
            getSourcesByCategoryUseCase = getSourcesByCategoryUseCase,
            cache = cache,
            savedStateHandle = savedStateHandle
        )
    }

    @Test
    fun initialStateShouldBeLoading() = runTest {
        val initialState = viewModel.uiState.first()

        assertThat(initialState.isLoading).isTrue()
        assertThat(initialState.error).isNull()
        assertThat(initialState.sources).isEmpty()
        assertThat(initialState.isUsingCache).isFalse()
        assertThat(initialState.isFromDiskCache).isFalse()
    }

    @Test
    fun loadSourcesShouldUpdateStateToSuccessWithSourcesWhenUseCaseSucceeds() = runTest {
        val expectedSources = TestDataFactory.createSourceList(3)
        fakeRepository.nextResult = Result.success(expectedSources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()

        val finalState = viewModel.uiState.first { !it.isLoading }
        assertThat(finalState.isLoading).isFalse()
        assertThat(finalState.error).isNull()
        assertThat(finalState.sources).isEqualTo(expectedSources)
        assertThat(finalState.isUsingCache).isFalse()
        assertThat(finalState.isFromDiskCache).isFalse()
        assertThat(fakeRepository.invocations).containsExactly(categoryId)
    }

    @Test
    fun loadSourcesShouldUpdateSearchQueryAfterLoading() = runTest {
        val expectedSources = listOf(
            TestDataFactory.createSource(name = "BBC News", description = "World"),
            TestDataFactory.createSource(name = "CNN", description = "News"),
            TestDataFactory.createSource(name = "Wired", description = "Tech")
        )
        fakeRepository.nextResult = Result.success(expectedSources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.updateSearchQuery("BBC")

        val state = viewModel.uiState.first { !it.isLoading }
        assertThat(state.searchQuery).isEqualTo("BBC")
        assertThat(state.filteredSources).hasSize(1)
        assertThat(state.filteredSources.first().name).isEqualTo("BBC News")
    }

    @Test
    fun loadSourcesShouldNotReloadSameCategoryWithoutForceRefresh() = runTest {
        val sources = TestDataFactory.createSourceList(3)
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.loadSources(categoryId, forceRefresh = false)
        advanceUntilIdle()

        assertThat(fakeRepository.invocations).hasSize(1)
    }

    @Test
    fun updateSearchQueryShouldFilterSourcesByName() = runTest {
        val sources = listOf(
            TestDataFactory.createSource(name = "BBC News", description = "World"),
            TestDataFactory.createSource(name = "CNN", description = "US"),
            TestDataFactory.createSource(name = "Reuters", description = "Markets"),
            TestDataFactory.createSource(name = "Ars Technica", description = "Tech")
        )
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.updateSearchQuery("BBC")

        val state = viewModel.uiState.value
        assertThat(state.searchQuery).isEqualTo("BBC")
        assertThat(state.filteredSources).hasSize(1)
        assertThat(state.filteredSources[0].name).contains("BBC")
    }

    @Test
    fun updateSearchQueryShouldFilterSourcesByDescription() = runTest {
        val sources = listOf(
            TestDataFactory.createSource(name = "Source 1", description = "Tech news"),
            TestDataFactory.createSource(name = "Source 2", description = "Sports news"),
            TestDataFactory.createSource(name = "Source 3", description = "Business news")
        )
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.updateSearchQuery("tech")

        val state = viewModel.uiState.value
        assertThat(state.filteredSources).hasSize(1)
        assertThat(state.filteredSources[0].description).contains("Tech")
    }

    @Test
    fun clearSearchShouldResetSearchQueryAndShowAllSources() = runTest {
        val sources = listOf(
            TestDataFactory.createSource(name = "BBC News", description = "World"),
            TestDataFactory.createSource(name = "CNN", description = "US"),
            TestDataFactory.createSource(name = "Reuters", description = "Markets"),
            TestDataFactory.createSource(name = "Ars Technica", description = "Tech")
        )
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.updateSearchQuery("BBC")
        assertThat(viewModel.uiState.value.searchQuery).isEqualTo("BBC")
        assertThat(viewModel.uiState.value.filteredSources).hasSize(1)

        viewModel.clearSearch()

        val state = viewModel.uiState.value
        assertThat(state.searchQuery).isEmpty()
        assertThat(state.filteredSources).hasSize(4)
    }

    @Test
    fun refreshShouldForceReloadSources() = runTest {
        val sources = TestDataFactory.createSourceList(3)
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.refresh()
        advanceUntilIdle()

        assertThat(fakeRepository.invocations).hasSize(2)
    }

    @Test
    fun retryShouldReloadSources() = runTest {
        val sources = TestDataFactory.createSourceList(3)
        fakeRepository.nextResult = Result.success(sources)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        viewModel.retry()
        advanceUntilIdle()

        assertThat(fakeRepository.invocations).hasSize(2)
    }

    @Test
    fun loadSourcesShouldUpdateStateToErrorWhenUseCaseFails() = runTest {
        val errorMessage = "Failed to load sources"
        fakeRepository.nextResult = Result.failure(Exception(errorMessage))

        viewModel.loadSources(categoryId)
        advanceUntilIdle()

        val finalState = viewModel.uiState.first { !it.isLoading }
        assertThat(finalState.isLoading).isFalse()
        assertThat(finalState.error).contains(errorMessage)
        assertThat(finalState.sources).isEmpty()
        assertThat(finalState.isUsingCache).isFalse()
        assertThat(fakeRepository.invocations).containsExactly(categoryId)
    }

    @Test
    fun loadSourcesShouldShowCacheStatusWhenCacheIsInUse() = runTest {
        val cachedSources = TestDataFactory.createSourceList(3)
        fakeRepository.nextResult = Result.success(cachedSources)
        cache.markCacheInUse(categoryId)

        viewModel.loadSources(categoryId)
        advanceUntilIdle()

        val finalState = viewModel.uiState.first { !it.isLoading }
        assertThat(finalState.isLoading).isFalse()
        assertThat(finalState.isUsingCache).isTrue()
        assertThat(finalState.isFromDiskCache).isTrue()
        assertThat(finalState.sources).isEqualTo(cachedSources)
    }

    @Test
    fun loadSourcesShouldNotSaveSearchQueryToSavedStateHandleOnFailure() = runTest {
        fakeRepository.nextResult = Result.failure(Exception("Network error"))

        viewModel.loadSources(categoryId)
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading }

        val savedSearch = savedStateHandle.get<String>("search_query")
        assertThat(savedSearch).isNull()
    }

    @Test
    fun searchQueryShouldBeRestoredFromSavedStateHandleOnViewModelCreation() = runTest {
        savedStateHandle.set("search_query", "BBC")

        val restoredViewModel = SourcesViewModel(
            getSourcesByCategoryUseCase = getSourcesByCategoryUseCase,
            cache = cache,
            savedStateHandle = savedStateHandle
        )

        val state = restoredViewModel.uiState.first()
        assertThat(state.searchQuery).isEqualTo("BBC")
    }

    private class FakeSourcesRepository : SourcesRepository {
        val invocations = mutableListOf<String>()
        var nextResult: Result<List<Source>> = Result.success(emptyList())

        override suspend fun getSourcesByCategory(categoryId: String): Result<List<Source>> {
            invocations.add(categoryId)
            return nextResult
        }
    }

    private class FakeSourceDao : SourceDao {
        private val rows = mutableListOf<SourceEntity>()

        override suspend fun getSourcesByCategory(categoryId: String): List<SourceEntity> =
            rows.filter { it.categoryId == categoryId }

        override suspend fun insertSources(sources: List<SourceEntity>) {
            for (item in sources) {
                rows.removeAll { it.id == item.id && it.categoryId == item.categoryId }
                rows.add(item)
            }
        }

        override suspend fun clearCategory(categoryId: String) {
            rows.removeAll { it.categoryId == categoryId }
        }

        override suspend fun clearAll() {
            rows.clear()
        }

        override suspend fun getCountByCategory(categoryId: String): Int =
            rows.count { it.categoryId == categoryId }

        override suspend fun searchSources(query: String): List<SourceEntity> {
            val q = query.lowercase()
            return rows.filter {
                it.name.lowercase().contains(q) ||
                        it.description?.lowercase()?.contains(q) == true ||
                        it.category?.lowercase()?.contains(q) == true ||
                        it.country?.lowercase()?.contains(q) == true ||
                        it.language?.lowercase()?.contains(q) == true
            }
        }

        override suspend fun getCachedCategories(): List<String> =
            rows.map { it.categoryId }.distinct()
    }
}
