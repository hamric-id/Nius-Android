package com.hamric.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hamric.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(items: List<CategoryEntity>)

    @Query(
        """
        UPDATE categories
        SET sourceIds = :sourceIds,
            updatedAt = :updatedAt
        WHERE name = :name
        """
    )
    suspend fun updateSourceInfo(
        name: String,
        sourceIds: List<String>,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE categories
        SET previewImageUrl = COALESCE(NULLIF(TRIM(:previewImageUrl), ''), previewImageUrl),
            updatedAt = :updatedAt
        WHERE name = :name
        """
    )
    suspend fun updatePreviewImage(
        name: String,
        previewImageUrl: String?,
        updatedAt: Long
    )
}