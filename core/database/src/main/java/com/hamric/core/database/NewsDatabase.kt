package com.hamric.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.hamric.core.database.converter.StringListConverter
import com.hamric.core.database.dao.CategoryDao
import com.hamric.core.database.entity.CategoryEntity

@Database(
    entities = [CategoryEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(StringListConverter::class)
abstract class NewsDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
}
