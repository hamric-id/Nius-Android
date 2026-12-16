package com.hamric.feature.categories.utils

import com.hamric.core.database.dao.CategoryDao
import com.hamric.core.database.entity.CategoryEntity
import com.hamric.core.model.Category
import com.hamric.core.network.api.NewsApi
import com.hamric.core.network.response.ArticleResponse
import com.hamric.core.network.response.ArticleSourceResponse
import com.hamric.core.network.response.ArticlesResponse
import com.hamric.core.network.response.SourceResponse
import com.hamric.core.network.response.SourcesResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

object TestDataFactory {

    fun createCategoryList(count: Int = 5): List<Category> {
        val categories = listOf(
            "business",
            "entertainment",
            "general",
            "health",
            "science",
            "sports",
            "technology"
        )
        return categories.take(count).map { name ->
            Category(
                name = name,
                previewImageUrl = "https://example.com/images/$name.jpg"
            )
        }
    }

    fun createCategoryEntity(
        name: String = "business",
        sourceIds: List<String> = emptyList(),
        previewImageUrl: String? = null,
        updatedAt: Long = 1_700_000_000_000L
    ): CategoryEntity {
        return CategoryEntity(
            name = name,
            sourceIds = sourceIds,
            previewImageUrl = previewImageUrl,
            updatedAt = updatedAt
        )
    }

    fun createSourceResponse(
        id: String = "bbc-news",
        name: String = "BBC News",
        description: String = "BBC News description",
        url: String = "https://bbc.com",
        category: String = "general",
        language: String = "en",
        country: String = "uk"
    ): SourceResponse {
        return SourceResponse(
            id = id,
            name = name,
            description = description,
            url = url,
            category = category,
            language = language,
            country = country
        )
    }

    fun createSourcesResponse(
        status: String = "ok",
        sources: List<SourceResponse> = listOf(
            createSourceResponse(category = "business", id = "business-1", name = "Business News"),
            createSourceResponse(category = "technology", id = "tech-1", name = "Tech News"),
            createSourceResponse(category = "business", id = "business-2", name = "Business Insider"),
            createSourceResponse(category = "sports", id = "sports-1", name = "Sports News")
        ),
        totalResults: Int = sources.size,
        page: Int = 1,
        totalPages: Int = 1,
        message: String? = null,
        code: String? = null
    ): SourcesResponse {
        return SourcesResponse(
            status = status,
            sources = sources,
            totalResults = totalResults,
            page = page,
            totalPages = totalPages,
            message = message,
            code = code
        )
    }

    fun createArticleResponse(
        sourceId: String? = "business-1",
        sourceName: String = "Business News",
        title: String = "Sample Headline",
        url: String = "https://example.com/article-1",
        urlToImage: String? = "https://example.com/preview-1.jpg",
        publishedAt: String = "2026-12-16T10:00:00Z"
    ): ArticleResponse {
        return ArticleResponse(
            source = ArticleSourceResponse(id = sourceId, name = sourceName),
            author = "Reporter",
            title = title,
            description = "Sample description",
            url = url,
            urlToImage = urlToImage,
            publishedAt = publishedAt,
            content = "Sample content"
        )
    }

    fun createArticlesResponse(
        status: String = "ok",
        articles: List<ArticleResponse> = listOf(createArticleResponse()),
        totalResults: Int = articles.size,
        message: String? = null,
        code: String? = null
    ): ArticlesResponse {
        return ArticlesResponse(
            status = status,
            totalResults = totalResults,
            articles = articles,
            message = message,
            code = code
        )
    }

    class FakeNewsApi : NewsApi {
        var broadSourcesResponse: SourcesResponse =
            TestDataFactory.createSourcesResponse(sources = emptyList())
        val specificSourcesByCategory = mutableMapOf<String, SourcesResponse>()
        val articlesBySource = mutableMapOf<String, ArticlesResponse>()
        var exceptionToThrow: Throwable? = null

        val getSourcesCalls = mutableListOf<Pair<String, String?>>()
        val getArticlesCalls = mutableListOf<String>()

        override suspend fun getSources(
            language: String,
            category: String?
        ): SourcesResponse {
            exceptionToThrow?.let { throw it }
            getSourcesCalls.add(language to category)
            return if (category.isNullOrEmpty()) {
                broadSourcesResponse
            } else {
                specificSourcesByCategory[category]
                    ?: TestDataFactory.createSourcesResponse(sources = emptyList())
            }
        }

        override suspend fun getArticles(
            sourceIDs: String,
            searchKeyword: String?,
            sortBy: String?,
            language: String,
            page: Int,
            pageSize: Int
        ): ArticlesResponse {
            exceptionToThrow?.let { throw it }
            getArticlesCalls.add(sourceIDs)
            return articlesBySource[sourceIDs]
                ?: TestDataFactory.createArticlesResponse(articles = emptyList())
        }
    }



    class FakeCategoryDao : CategoryDao {
        private val rowsFlow = MutableStateFlow<List<CategoryEntity>>(emptyList())

        fun setRows(items: List<CategoryEntity>) {
            rowsFlow.value = items
        }

        override fun observeAll(): Flow<List<CategoryEntity>> = rowsFlow

        override suspend fun getAllOnce(): List<CategoryEntity> = rowsFlow.value

        override suspend fun insertIfAbsent(items: List<CategoryEntity>) {
            val existingByName = rowsFlow.value.associateBy { it.name }.toMutableMap()
            for (item in items) {
                if (!existingByName.containsKey(item.name)) {
                    existingByName[item.name] = item
                }
            }
            rowsFlow.value = existingByName.values.sortedBy { it.name }
        }

        override suspend fun updateSourceInfo(
            name: String,
            sourceIds: List<String>,
            updatedAt: Long
        ) {
            rowsFlow.value = rowsFlow.value.map { row ->
                if (row.name == name) {
                    row.copy(
                        sourceIds = if (sourceIds.isNotEmpty()) sourceIds else row.sourceIds,
                        updatedAt = updatedAt
                    )
                } else {
                    row
                }
            }
        }

        override suspend fun updatePreviewImage(
            name: String,
            previewImageUrl: String?,
            updatedAt: Long
        ) {
            rowsFlow.value = rowsFlow.value.map { row ->
                if (row.name == name) {
                    row.copy(
                        previewImageUrl = previewImageUrl ?: row.previewImageUrl,
                        updatedAt = updatedAt
                    )
                } else {
                    row
                }
            }
        }
    }

}