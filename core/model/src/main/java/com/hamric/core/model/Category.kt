package com.hamric.core.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Category(
    val name: String,
    val sourcesCount: Int = 0,
    val previewImageUrl: String? = null
) : Parcelable