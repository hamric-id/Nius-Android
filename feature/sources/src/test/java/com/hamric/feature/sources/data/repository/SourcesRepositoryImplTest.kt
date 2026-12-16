package com.hamric.feature.sources.data.repository

import com.google.common.truth.Truth.assertThat
import com.hamric.core.database.dao.SourceDao
import com.hamric.core.database.entity.SourceEntity
import com.hamric.core.model.Source
import com.hamric.core.network.api.NewsApi
import com.hamric.core.network.response.ArticlesResponse
import com.hamric.core.network.response.SourceResponse
import com.hamric.core.network.response.SourcesResponse
import com.hamric.feature.sources.data.cache.SourceCache
import com.hamric.feature.sources.data.cache.SourceDiskCache
import com.hamric.feature.sources.utils.CoroutineTestRule
import com.hamric.feature.sources.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SourcesRepositoryImplTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeApi: FakeNewsApiForSources
    private lateinit var fakeDao: FakeSourceDaoForSources
    private lateinit var diskCache: SourceDiskCache
    private lateinit var cache: SourceCache
    private lateinit var repository: SourcesRepositoryImpl

    private val categoryId = "general"

    @Before
    fun setup() {
        fakeApi = FakeNewsApiForSources()
        fakeDao = FakeSourceDaoForSources()
        diskCache = SourceDiskCache(fakeDao)
        cache = SourceCache(diskCache)
        repository = SourcesRepositoryImpl(
            api = fakeApi,
            cache = cache
        )
    }

    @Test
    fun getSourcesByCategoryShouldReturnSourcesWhenApiCallIsSuccessful() = runTest {
        fakeApi.sourcesResponse = createSuccessfulSourcesResponse()

        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isSuccess).isTrue()
        val sources = result.getOrNull()
        assertThat(sources).isNotNull()
        assertThat(sources).hasSize(5)
        assertThat(sources?.first()?.name).isEqualTo("BBC News")

        assertThat(cache.isCached(categoryId)).isTrue()
        val (cached, fromCache) = cache.get(categoryId)
        assertThat(cached).hasSize(5)
        assertThat(fromCache).isTrue()
        assertThat(fakeApi.getSourcesCalls).containsExactly(categoryId)
    }

    @Test
    fun getSourcesByCategoryShouldCacheSourcesAfterSuccessfulApiCall() = runTest {
        fakeApi.sourcesResponse = createSuccessfulSourcesResponse()

        repository.getSourcesByCategory(categoryId)
        advanceUntilIdle()

        assertThat(cache.isCached(categoryId)).isTrue()
        val (cached, _) = cache.get(categoryId)
        assertThat(cached).hasSize(5)
        assertThat(diskCache.get(categoryId)).hasSize(5)
    }

    @Test
    fun getSourcesByCategoryShouldResetFailureCountOnSuccessfulApiCall() = runTest {
        cache.recordFailure(categoryId)
        cache.recordFailure(categoryId)
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(2)

        fakeApi.sourcesResponse = createSuccessfulSourcesResponse()

        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isSuccess).isTrue()
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(0)
    }

    @Test
    fun getSourcesByCategoryShouldRecordFailureWhenApiReturnsError() = runTest {
        fakeApi.sourcesResponse = SourcesResponse(
            status = "error",
            sources = emptyList()
        )

        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isFailure).isTrue()
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(1)
        assertThat(fakeApi.getSourcesCalls).containsExactly(categoryId)
    }

    @Test
    fun getSourcesByCategoryShouldUseCacheAfterThreeFailures() = runTest {
        val cachedSources = TestDataFactory.createSourceList(3)
        cache.put(categoryId, cachedSources)

        fakeApi.sourcesResponse = SourcesResponse(
            status = "error",
            sources = emptyList()
        )

        repository.getSourcesByCategory(categoryId)
        repository.getSourcesByCategory(categoryId)
        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo(cachedSources)
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(3)
        assertThat(cache.isCacheInUse(categoryId)).isTrue()
        assertThat(fakeApi.getSourcesCalls).hasSize(3)
    }

    @Test
    fun getSourcesByCategoryShouldReturnErrorWhenCacheNotAvailableAfterThreeFailures() = runTest {
        fakeApi.sourcesResponse = SourcesResponse(
            status = "error",
            sources = emptyList()
        )

        repository.getSourcesByCategory(categoryId)
        repository.getSourcesByCategory(categoryId)
        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message)
            .contains("0 attempts remaining before using cached data")
    }

    @Test
    fun getSourcesByCategoryShouldHandleExceptionAndRecordFailure() = runTest {
        fakeApi.exceptionToThrow = RuntimeException("Network error")

        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isFailure).isTrue()
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(1)
        assertThat(fakeApi.getSourcesCalls).containsExactly(categoryId)
    }

    @Test
    fun getSourcesByCategoryShouldShowRemainingAttemptsCountInErrorMessage() = runTest {
        fakeApi.sourcesResponse = SourcesResponse(
            status = "error",
            sources = emptyList()
        )

        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).contains("2 attempts remaining")
    }

    @Test
    fun getSourcesByCategoryShouldShowZeroAttemptsRemainingOnThirdFailure() = runTest {
        fakeApi.sourcesResponse = SourcesResponse(
            status = "error",
            sources = emptyList()
        )

        repository.getSourcesByCategory(categoryId)
        repository.getSourcesByCategory(categoryId)
        val result = repository.getSourcesByCategory(categoryId)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message)
            .contains("0 attempts remaining before using cached data")
    }

    @Test
    fun refreshSourcesShouldClearCacheAndFetchFreshData() = runTest {
        val staleSources = listOf(
            Source(
                id = "old-source",
                name = "Old Source",
                description = "Stale",
                url = "https://old.example.com",
                category = categoryId,
                language = "en",
                country = "us"
            )
        )
        cache.put(categoryId, staleSources)
        assertThat(cache.isCached(categoryId)).isTrue()

        fakeApi.sourcesResponse = createSuccessfulSourcesResponse()

        val result = repository.refreshSources(categoryId)

        assertThat(result.isSuccess).isTrue()
        val freshSources = result.getOrNull()
        assertThat(freshSources).hasSize(5)
        assertThat(freshSources?.first()?.name).isEqualTo("BBC News")

        val (cached, _) = cache.get(categoryId)
        assertThat(cached).isEqualTo(freshSources)
        assertThat(cache.isCacheInUse(categoryId)).isFalse()
        assertThat(fakeApi.getSourcesCalls).containsExactly(categoryId)
    }

    private fun createSuccessfulSourcesResponse(): SourcesResponse {
        val items = (1..5).map { index ->
            SourceResponse(
                id = "source-$index",
                name = if (index == 1) "BBC News" else "Source $index",
                description = "Description $index",
                url = "https://source$index.example.com",
                category = categoryId,
                language = "en",
                country = "us"
            )
        }
        return SourcesResponse(
            status = "ok",
            sources = items
        )
    }

    private class FakeNewsApiForSources : NewsApi {
        val getSourcesCalls = mutableListOf<String>()
        var sourcesResponse: SourcesResponse = SourcesResponse(status = "ok", sources = emptyList())
        var exceptionToThrow: Throwable? = null

        override suspend fun getSources(language: String, category: String?): SourcesResponse {
            if (category != null) {
                getSourcesCalls.add(category)
            }
            exceptionToThrow?.let { throw it }
            return sourcesResponse
        }

        override suspend fun getArticles(
            sourceIDs: String,
            searchKeyword: String?,
            sortBy: String?,
            language: String,
            page: Int,
            pageSize: Int
        ): ArticlesResponse {
            throw UnsupportedOperationException("Not used in SourcesRepositoryImplTest")
        }
    }

    private class FakeSourceDaoForSources : SourceDao {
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
