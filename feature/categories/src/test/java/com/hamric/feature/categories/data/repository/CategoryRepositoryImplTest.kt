package com.hamric.feature.categories.data.repository

import com.google.common.truth.Truth.assertThat
import com.hamric.core.network.metadata.SocialPreviewExtractor
import com.hamric.feature.categories.utils.CoroutineTestRule
import com.hamric.feature.categories.utils.TestDataFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryRepositoryImplTest {

    @get:Rule
    val coroutineTestRule = CoroutineTestRule()

    private lateinit var fakeApi: TestDataFactory.FakeNewsApi
    private lateinit var fakeDao: TestDataFactory.FakeCategoryDao
    private lateinit var repository: CategoryRepositoryImpl

    private val allDefaultCategories = listOf(
        "business",
        "entertainment",
        "general",
        "health",
        "science",
        "sports",
        "technology"
    )

    @Before
    fun setup() {
        fakeApi = TestDataFactory.FakeNewsApi()
        fakeDao = TestDataFactory.FakeCategoryDao()
        repository = CategoryRepositoryImpl(
            newsApi = fakeApi,
            categoryDao = fakeDao,
            socialPreviewExtractor = SocialPreviewExtractor()
        )
    }

    @Test
    fun `observeCategories should map CategoryEntity list to domain Category list`() = runTest {
        fakeDao.setRows(
            listOf(
                TestDataFactory.createCategoryEntity(
                    name = "business",
                    sourceIds = listOf("b1"),
                    previewImageUrl = "https://example.com/business.jpg"
                ),
                TestDataFactory.createCategoryEntity(
                    name = "technology",
                    sourceIds = listOf("t1"),
                    previewImageUrl = null
                )
            )
        )

        val categories = repository.observeCategories().first()

        assertThat(categories).hasSize(2)
        assertThat(categories[0].name).isEqualTo("business")
        assertThat(categories[0].previewImageUrl).isEqualTo("https://example.com/business.jpg")
        assertThat(categories[1].name).isEqualTo("technology")
        assertThat(categories[1].previewImageUrl).isNull()
    }

    @Test
    fun `syncCategoriesAndPreviews should seed 7 default categories and save direct article image`() = runTest {
        fakeApi.broadSourcesResponse = TestDataFactory.createSourcesResponse(
            sources = listOf(
                TestDataFactory.createSourceResponse(id = "business-1", category = "business")
            )
        )
        fakeApi.articlesBySource["business-1"] = TestDataFactory.createArticlesResponse(
            articles = listOf(
                TestDataFactory.createArticleResponse(
                    sourceId = "business-1",
                    url = "https://example.com/story",
                    urlToImage = "https://example.com/direct-image.jpg"
                )
            )
        )

        val result = repository.syncCategoriesAndPreviews(forceRefresh = false)

        assertThat(result.isSuccess).isTrue()
        assertThat(fakeDao.getAllOnce()).hasSize(7)

        val businessRow = fakeDao.getAllOnce().first { it.name == "business" }
        assertThat(businessRow.sourceIds).containsExactly("business-1")
        assertThat(businessRow.previewImageUrl).isEqualTo("https://example.com/direct-image.jpg")
    }

    @Test
    fun `syncCategoriesAndPreviews should skip network calls when sources and previews already cached`() = runTest {
        fakeDao.setRows(
            allDefaultCategories.mapIndexed { index, slug ->
                TestDataFactory.createCategoryEntity(
                    name = slug,
                    sourceIds = listOf("$slug-source-${index + 1}"),
                    previewImageUrl = "https://example.com/$slug.jpg"
                )
            }
        )

        val result = repository.syncCategoriesAndPreviews(forceRefresh = false)

        assertThat(result.isSuccess).isTrue()
        assertThat(fakeApi.getSourcesCalls).isEmpty()
        assertThat(fakeApi.getArticlesCalls).isEmpty()
    }

    @Test
    fun `syncCategoriesAndPreviews should return failure when API throws exception`() = runTest {
        fakeApi.exceptionToThrow = RuntimeException("No internet connection")

        val result = repository.syncCategoriesAndPreviews(forceRefresh = false)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()?.message).isEqualTo("No internet connection")
    }
}
