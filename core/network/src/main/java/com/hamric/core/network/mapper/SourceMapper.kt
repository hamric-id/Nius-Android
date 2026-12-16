package com.hamric.core.network.mapper

import com.hamric.core.model.Source
import com.hamric.core.network.response.SourceResponse

fun SourceResponse.toDomainModel(): Source = Source(
    id = id,
    name = name,
    description = description,
    url = url,
    category = category,
    language = language,
    country = country
)

fun List<SourceResponse>.toDomainModels(): List<Source> = map { it.toDomainModel() }
