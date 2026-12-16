package com.hamric.core.network.metadata

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SocialPreviewExtractor @Inject constructor() {

    suspend fun extractImageUrl(articleUrl: String): String? = withContext(Dispatchers.IO) {
        if (articleUrl.isBlank()) return@withContext null
        runCatching {
            val doc = Jsoup.connect(articleUrl)
                .userAgent("Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 Chrome/130.0.0.0 Mobile Safari/537.36")
                .timeout(5_000)
                .followRedirects(true)
                .get()

            val ogImage = doc.selectFirst("meta[property=og:image]")
                ?.attr("content")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            if (ogImage != null) return@runCatching ogImage

            doc.selectFirst("meta[name=twitter:image], meta[property=twitter:image]")
                ?.attr("content")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}
