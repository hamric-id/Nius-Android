package com.hamric.core.database.di

import android.content.Context
import androidx.room.Room
import com.hamric.core.database.NewsDatabase
import com.hamric.core.database.dao.CategoryDao
import com.hamric.core.database.dao.SourceDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideNewsDatabase(
        @ApplicationContext context: Context
    ): NewsDatabase {
        return Room.databaseBuilder(
            context,
            NewsDatabase::class.java,
            "news_cache.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideCategoryDao(database: NewsDatabase): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    fun provideSourceDao(database: NewsDatabase): SourceDao {
        return database.sourceDao()
    }
}
