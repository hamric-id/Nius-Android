package com.hamric.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hamric.core.database.entity.SourceEntity

@Dao
interface SourceDao {

    @Query("SELECT * FROM sources WHERE categoryId = :categoryId")
    suspend fun getSourcesByCategory(categoryId: String): List<SourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(sources: List<SourceEntity>)

    @Query("DELETE FROM sources WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query("DELETE FROM sources")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM sources WHERE categoryId = :categoryId")
    suspend fun getCountByCategory(categoryId: String): Int

    @Query(
        """
        SELECT * FROM sources
        WHERE name LIKE '%' || :query || '%'
           OR description LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
           OR country LIKE '%' || :query || '%'
           OR language LIKE '%' || :query || '%'
        """
    )
    suspend fun searchSources(query: String): List<SourceEntity>

    @Query("SELECT DISTINCT categoryId FROM sources")
    suspend fun getCachedCategories(): List<String>
}
