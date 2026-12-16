package com.hamric.feature.sources.data.cache

import com.google.common.truth.Truth.assertThat
import com.hamric.core.database.dao.SourceDao
import com.hamric.core.database.entity.SourceEntity
import com.hamric.core.model.Source
import com.hamric.feature.sources.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SourceCacheTest {

    private lateinit var fakeDao: FakeSourceDao
    private lateinit var diskCache: SourceDiskCache
    private lateinit var cache: SourceCache

    private val categoryId = "general"
    private val sources = TestDataFactory.createSourceList(3)

    @Before
    fun setup() {
        fakeDao = FakeSourceDao()
        diskCache = SourceDiskCache(fakeDao)
        cache = SourceCache(diskCache)
    }

    @Test
    fun putShouldStoreSourcesInMemoryAndDiskCache() = runTest {
        cache.put(categoryId, sources)

        val (cached, fromCache) = cache.get(categoryId)
        assertThat(cached).isEqualTo(sources)
        assertThat(fromCache).isTrue()
        assertThat(diskCache.get(categoryId)).isEqualTo(sources)
    }

    @Test
    fun getShouldReturnCachedSourcesWhenAvailableInMemory() = runTest {
        cache.put(categoryId, sources)
        fakeDao.clearCategory(categoryId)

        val (result, fromCache) = cache.get(categoryId)

        assertThat(result).isEqualTo(sources)
        assertThat(fromCache).isTrue()
    }

    @Test
    fun getShouldReturnSourcesFromDiskCacheWhenNotInMemory() = runTest {
        diskCache.put(categoryId, sources)

        val (result, fromCache) = cache.get(categoryId)

        assertThat(result).isEqualTo(sources)
        assertThat(fromCache).isTrue()
        assertThat(cache.getFromMemory(categoryId)).isEqualTo(sources)
    }

    @Test
    fun isCachedShouldReturnTrueWhenCategoryIsInMemoryOrDisk() = runTest {
        cache.put(categoryId, sources)
        assertThat(cache.isCached(categoryId)).isTrue()

        diskCache.put("science", sources)
        assertThat(cache.isCached("science")).isTrue()
    }

    @Test
    fun isCachedShouldReturnFalseWhenCategoryIsNotCached() = runTest {
        assertThat(cache.isCached("unknown")).isFalse()
    }

    @Test
    fun shouldUseCacheShouldReturnTrueAfterThreeFailuresWithMemoryCache() = runTest {
        cache.put(categoryId, sources)

        repeat(3) { cache.recordFailure(categoryId) }

        assertThat(cache.shouldUseCache(categoryId)).isTrue()
    }

    @Test
    fun shouldUseCacheShouldReturnFalseBeforeThreeFailures() = runTest {
        cache.put(categoryId, sources)

        repeat(2) { cache.recordFailure(categoryId) }

        assertThat(cache.shouldUseCache(categoryId)).isFalse()
    }

    @Test
    fun shouldUseCacheShouldReturnFalseWhenNoMemoryCache() = runTest {
        repeat(3) { cache.recordFailure(categoryId) }

        assertThat(cache.shouldUseCache(categoryId)).isFalse()
    }

    @Test
    fun resetFailuresShouldClearFailureCount() = runTest {
        cache.put(categoryId, sources)
        repeat(2) { cache.recordFailure(categoryId) }
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(2)

        cache.resetFailures(categoryId)

        assertThat(cache.getFailureCount(categoryId)).isEqualTo(0)
        assertThat(cache.shouldUseCache(categoryId)).isFalse()
    }

    @Test
    fun putShouldResetFailureCountOnSuccessfulFetch() = runTest {
        repeat(2) { cache.recordFailure(categoryId) }
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(2)

        cache.put(categoryId, sources)

        assertThat(cache.getFailureCount(categoryId)).isEqualTo(0)
    }

    @Test
    fun clearAllShouldRemoveAllCachedDataAndFailures() = runTest {
        cache.put(categoryId, sources)
        cache.put("technology", sources)
        cache.recordFailure(categoryId)
        cache.markCacheInUse(categoryId)

        cache.clearAll()

        val (result1, _) = cache.get(categoryId)
        val (result2, _) = cache.get("technology")
        assertThat(result1).isNull()
        assertThat(result2).isNull()
        assertThat(cache.isCached(categoryId)).isFalse()
        assertThat(cache.isCached("technology")).isFalse()
        assertThat(cache.getFailureCount(categoryId)).isEqualTo(0)
        assertThat(cache.isCacheInUse(categoryId)).isFalse()
        assertThat(fakeDao.clearAllCalled).isTrue()
    }

    @Test
    fun clearCategoryShouldRemoveSpecificCategoryFromCache() = runTest {
        cache.put(categoryId, sources)
        cache.put("technology", sources)
        fakeDao.clearedCategories.clear()

        cache.clearCategory(categoryId)

        val (result1, _) = cache.get(categoryId)
        val (result2, _) = cache.get("technology")
        assertThat(result1).isNull()
        assertThat(result2).isEqualTo(sources)
        assertThat(cache.isCached(categoryId)).isFalse()
        assertThat(cache.isCached("technology")).isTrue()
        assertThat(fakeDao.clearedCategories).containsExactly(categoryId)
    }


    @Test
    fun getFailureCountShouldReturnCorrectFailureCount() {
        cache.recordFailure(categoryId)
        cache.recordFailure(categoryId)

        assertThat(cache.getFailureCount(categoryId)).isEqualTo(2)
    }

    @Test
    fun getFailureCountShouldReturnZeroForUnknownCategory() {
        assertThat(cache.getFailureCount("unknown")).isEqualTo(0)
    }

    @Test
    fun markCacheInUseAndNotInUseShouldTrackCacheUsage() {
        assertThat(cache.isCacheInUse(categoryId)).isFalse()

        cache.markCacheInUse(categoryId)
        assertThat(cache.isCacheInUse(categoryId)).isTrue()

        cache.markCacheNotInUse(categoryId)
        assertThat(cache.isCacheInUse(categoryId)).isFalse()
    }

    @Test
    fun getFromDiskShouldReturnSourcesFromDiskCache() = runTest {
        diskCache.put(categoryId, sources)

        val result = cache.getFromDisk(categoryId)

        assertThat(result).isEqualTo(sources)
    }

    @Test
    fun getFromMemoryShouldReturnSourcesFromMemoryCache() = runTest {
        cache.put(categoryId, sources)

        val result = cache.getFromMemory(categoryId)

        assertThat(result).isEqualTo(sources)
    }

    private class FakeSourceDao : SourceDao {
        private val rows = mutableListOf<SourceEntity>()
        val clearedCategories = mutableListOf<String>()
        var clearAllCalled = false

        override suspend fun getSourcesByCategory(categoryId: String): List<SourceEntity> {
            return rows.filter { it.categoryId == categoryId }
        }

        override suspend fun insertSources(sources: List<SourceEntity>) {
            for (item in sources) {
                rows.removeAll { it.id == item.id && it.categoryId == item.categoryId }
                rows.add(item)
            }
        }

        override suspend fun clearCategory(categoryId: String) {
            rows.removeAll { it.categoryId == categoryId }
            clearedCategories.add(categoryId)
        }

        override suspend fun clearAll() {
            rows.clear()
            clearAllCalled = true
        }

        override suspend fun getCountByCategory(categoryId: String): Int {
            return rows.count { it.categoryId == categoryId }
        }

        override suspend fun searchSources(query: String): List<SourceEntity> {
            val q = query.lowercase()
            return rows.filter { entity ->
                entity.name.lowercase().contains(q) ||
                        entity.description?.lowercase()?.contains(q) == true ||
                        entity.category?.lowercase()?.contains(q) == true ||
                        entity.country?.lowercase()?.contains(q) == true ||
                        entity.language?.lowercase()?.contains(q) == true
            }
        }

        override suspend fun getCachedCategories(): List<String> {
            return rows.map { it.categoryId }.distinct()
        }
    }
}
