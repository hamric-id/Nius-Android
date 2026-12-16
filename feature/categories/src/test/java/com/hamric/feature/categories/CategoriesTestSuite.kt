package com.hamric.feature.categories

import com.hamric.feature.categories.data.repository.CategoryRepositoryImplTest
import com.hamric.feature.categories.domain.usecase.CategoryUseCasesTest
import com.hamric.feature.categories.presentation.viewmodel.CategoriesViewModelTest
import org.junit.runner.RunWith
import org.junit.runners.Suite

@RunWith(Suite::class)
@Suite.SuiteClasses(
    CategoryRepositoryImplTest::class,
    CategoryUseCasesTest::class,
    CategoriesViewModelTest::class
)
class CategoriesTestSuite