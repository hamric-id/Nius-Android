package com.hamric.feature.articles.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import androidx.paging.PagingData
import com.google.common.truth.Truth.assertThat
import com.hamric.core.model.Article
import com.hamric.feature.articles.domain.repository.ArticleRepository
import com.hamric.feature.articles.domain.usecase.GetArticlesBySourceUseCase
import com.hamric.feature.articles.utils.CoroutineTestRule
import com.hamric.feature.articles.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArticlesViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeRepository: FakeArticleRepository
    private lateinit var getArticlesBySourceUseCase: GetArticlesBySourceUseCase
    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: ArticlesViewModel

    private val sourceId = "bbc-news"
    private val searchKeyword = "tesla"

    @Before
    fun setup() {
        fakeRepository = FakeArticleRepository()
        getArticlesBySourceUseCase = GetArticlesBySourceUseCase(fakeRepository)
        savedStateHandle = SavedStateHandle()
        viewModel = ArticlesViewModel(
            getArticlesBySourceUseCase = getArticlesBySourceUseCase,
            savedStateHandle = savedStateHandle
        )
    }

    @Test
    fun initialStateShouldBeLoading() = runTest {
        val initialState = viewModel.uiState.first()
        assertThat(initialState.isLoading).isTrue()
        assertThat(initialState.isInitialLoad).isTrue()
        assertThat(initialState.error).isNull()
        assertThat(initialState.articles).isEmpty()
        assertThat(initialState.searchQuery).isEmpty()
        assertThat(initialState.sortBy).isEqualTo("publishedAt")
    }

    @Test
    fun loadArticlesShouldUpdateStateToSuccessAndSetArticles() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(3)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        val finalState = viewModel.uiState.first { !it.isLoading }

        assertThat(finalState.isLoading).isFalse()
        assertThat(finalState.isInitialLoad).isFalse()
        assertThat(finalState.error).isNull()
        assertThat(viewModel.articles.value).isNotNull()
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt")
        )
    }

    @Test
    fun loadArticlesShouldHandleSearchKeyword() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId, searchKeyword = searchKeyword)
        advanceUntilIdle()
        val finalState = viewModel.uiState.first { !it.isLoading }

        assertThat(finalState.searchQuery).isEqualTo(searchKeyword)
        assertThat(viewModel.articles.value).isNotNull()
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = searchKeyword, sortBy = "publishedAt")
        )
    }

    @Test
    fun loadArticlesShouldHandleSortByChange() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId, sortBy = "popularity")
        advanceUntilIdle()
        val finalState = viewModel.uiState.first { !it.isLoading }

        assertThat(finalState.sortBy).isEqualTo("popularity")
        assertThat(viewModel.articles.value).isNotNull()
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "popularity")
        )
    }

    @Test
    fun searchArticlesShouldTriggerLoadWithSearchKeyword() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.searchArticles(searchKeyword)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.searchQuery).isEqualTo(searchKeyword)
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt"),
            RequestCall(sourceId = sourceId, searchKeyword = searchKeyword, sortBy = "publishedAt")
        ).inOrder()
    }

    @Test
    fun clearSearchShouldResetSearchQueryAndReload() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(3)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.searchArticles(searchKeyword)
        advanceUntilIdle()
        viewModel.clearSearch()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.searchQuery).isEmpty()
        assertThat(fakeRepository.calls.count {
            it == RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt")
        }).isEqualTo(2)
    }

    @Test
    fun refreshShouldReloadWithCurrentFilters() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.refresh()
        advanceUntilIdle()

        assertThat(fakeRepository.calls).hasSize(2)
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt"),
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt")
        )
    }

    @Test
    fun retryShouldReloadWithCurrentFilters() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertThat(fakeRepository.calls).hasSize(2)
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt"),
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt")
        )
    }

    @Test
    fun loadArticlesShouldUpdateStateToErrorWhenUseCaseThrows() = runTest {
        val errorMessage = "Failed to load articles"
        fakeRepository.flowProvider = { _, _, _ ->
            throw RuntimeException(errorMessage)
        }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        val finalState = viewModel.uiState.first { !it.isLoading }

        assertThat(finalState.isLoading).isFalse()
        assertThat(finalState.error).contains(errorMessage)
        assertThat(viewModel.articles.value).isNull()
    }


    @Test
    fun loadArticlesShouldNotReloadIfSameParameters() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.loadArticles(sourceId)
        advanceUntilIdle()

        assertThat(fakeRepository.calls).hasSize(1)
    }

    @Test
    fun searchArticlesWithEmptyQueryShouldLoadSourceArticles() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.searchArticles("")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.searchQuery).isEmpty()
        assertThat(fakeRepository.calls).hasSize(2)
    }

    @Test
    fun updateSortByShouldChangeSortAndReload() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.updateSortBy("popularity")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.sortBy).isEqualTo("popularity")
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt"),
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "popularity")
        ).inOrder()
    }

    @Test
    fun clearSortFilterShouldResetSortToPublishedAt() = runTest {
        val expectedArticles = TestDataFactory.createArticleList(2)
        fakeRepository.flowProvider = { _, _, _ -> flowOf(PagingData.from(expectedArticles)) }

        viewModel.loadArticles(sourceId)
        advanceUntilIdle()
        viewModel.updateSortBy("popularity")
        advanceUntilIdle()
        viewModel.clearSortFilter()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.sortBy).isEqualTo("publishedAt")
        assertThat(fakeRepository.calls).containsExactly(
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt"),
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "popularity"),
            RequestCall(sourceId = sourceId, searchKeyword = null, sortBy = "publishedAt")
        ).inOrder()
    }

    private data class RequestCall(
        val sourceId: String,
        val searchKeyword: String?,
        val sortBy: String
    )

    private class FakeArticleRepository : ArticleRepository {
        val calls = mutableListOf<RequestCall>()
        var flowProvider: (String, String?, String) -> Flow<PagingData<Article>> = { _, _, _ ->
            flowOf(PagingData.empty())
        }

        override fun getArticlesBySource(
            sourceId: String,
            searchKeyword: String?,
            sortBy: String
        ): Flow<PagingData<Article>> {
            calls.add(RequestCall(sourceId, searchKeyword, sortBy))
            return flowProvider(sourceId, searchKeyword, sortBy)
        }
    }
}
