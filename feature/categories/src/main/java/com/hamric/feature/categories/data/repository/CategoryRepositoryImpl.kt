package com.hamric.feature.categories.data.repository

import android.util.Log
import com.hamric.core.database.dao.CategoryDao
import com.hamric.core.database.entity.CategoryEntity
import com.hamric.core.model.Category
import com.hamric.core.network.api.NewsApi
import com.hamric.core.network.metadata.SocialPreviewExtractor
import com.hamric.core.utility.Logger
import com.hamric.feature.categories.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val newsApi: NewsApi,
    private val categoryDao: CategoryDao,
    private val socialPreviewExtractor: SocialPreviewExtractor
) : CategoryRepository {

    private val defaultCategories = listOf(
        "business",
        "entertainment",
        "general",
        "health",
        "science",
        "sports",
        "technology"
    )

    override suspend fun observeCategories(): Flow<List<Category>> {
        return categoryDao.observeAll().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override suspend fun syncCategoriesAndPreviews(forceRefresh: Boolean): Result<Unit> {
        return runCatching {
            val initialEntities = defaultCategories.map { slug ->
                CategoryEntity(name = slug)
            }
            categoryDao.insertIfAbsent(initialEntities)

            var currentRows = categoryDao.getAllOnce()
            val needsSourceDiscovery = currentRows.any {
                it.sourceIds.isEmpty() || forceRefresh || it.previewImageUrl.isNullOrBlank()
            }

            if (needsSourceDiscovery) {
                val broadSources = newsApi.getSources(language = "en", category = "").sources
                val groupedBroad = broadSources.groupBy { it.category.lowercase() }

                for (row in currentRows) {
                    val matches = groupedBroad[row.name].orEmpty()
                    if (matches.isNotEmpty()) {
                        categoryDao.updateSourceInfo(
                            name = row.name,
                            sourceIds = matches.map { it.id },
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                }

                currentRows = categoryDao.getAllOnce()
                for (row in currentRows) {
                    var attempts = 0
                    var savedIds = row.sourceIds

                    while (savedIds.isEmpty() && attempts < 3) {
                        attempts++
                        val specificSources = newsApi.getSources(
                            language = "en",
                            category = row.name
                        ).sources

                        if (specificSources.isNotEmpty()) {
                            savedIds = specificSources.map { it.id }
                            categoryDao.updateSourceInfo(
                                name = row.name,
                                sourceIds = savedIds,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                    }
                }
            }

            currentRows = categoryDao.getAllOnce()
            for (row in currentRows) {
                if (!forceRefresh && !row.previewImageUrl.isNullOrBlank()) {
                    continue
                }

                if (row.sourceIds.isEmpty()) {
                    Logger.w("CategorySync", "No sourceIds found for category=${row.name}")
                    continue
                }

                var resolvedImageUrl: String? = null

                for (sourceId in row.sourceIds) {
                    val articles = runCatching {
                        newsApi.getArticles(
                            sourceIDs = sourceId,
                            page = 1,
                            pageSize = 10
                        ).articles
                    }.onFailure { e ->
                        Logger.w("CategorySync", "Failed fetching articles for source=$sourceId")
                    }.getOrDefault(emptyList())

                    if (articles.isEmpty()) {
                        continue
                    }

                    for (article in articles) {
                        val directImage = article.urlToImage?.trim()?.takeIf { it.isNotEmpty() }
                        val extractedImage = if (directImage == null && article.url.isNotBlank()) {
                            socialPreviewExtractor.extractImageUrl(article.url)
                        } else {
                            null
                        }
                        val candidate = directImage ?: extractedImage

                        if (!candidate.isNullOrBlank()) {
                            resolvedImageUrl = candidate
                            break
                        }
                    }

                    if (!resolvedImageUrl.isNullOrBlank()) {
                        break
                    }
                }

                Logger.d(
                    "CategorySync",
                    "Category=${row.name}, resolvedImageUrl=$resolvedImageUrl"
                )

                if (!resolvedImageUrl.isNullOrBlank()) {
                    categoryDao.updatePreviewImage(
                        name = row.name,
                        previewImageUrl = resolvedImageUrl,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            }
        }.onFailure { e ->
            Logger.e("CategorySync", "syncCategoriesAndPreviews failed")
        }
    }

    private fun CategoryEntity.toDomainModel(): Category = Category(
        name = name,
        previewImageUrl = previewImageUrl
    )
}
