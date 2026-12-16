package com.hamric.feature.categories.presentation.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.hamric.core.designsystem.components.EmptyState
import com.hamric.core.designsystem.components.ErrorState
import com.hamric.core.designsystem.components.LoadingIndicator
import com.hamric.core.designsystem.ui.theme.MyNewsTheme
import com.hamric.core.model.Category
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoriesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleCategories = listOf(
        Category(name = "business", previewImageUrl = "https://example.com/business.jpg"),
        Category(name = "technology", previewImageUrl = "https://example.com/technology.jpg"),
        Category(name = "sports", previewImageUrl = "https://example.com/sports.jpg"),
        Category(name = "entertainment", previewImageUrl = "https://example.com/entertainment.jpg"),
        Category(name = "science", previewImageUrl = "https://example.com/science.jpg"),
        Category(name = "health", previewImageUrl = "https://example.com/health.jpg")
    )

    private var clickedCategory: Category? = null

    @Before
    fun setup() {
        clickedCategory = null
    }

    private fun String.toDisplayTitle(): String = replaceFirstChar {
        if (it.isLowerCase()) it.titlecase() else it.toString()
    }

    @Test
    fun categoriesScreenDisplaysTitleCorrectly() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoriesScreenPreviewContent()
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("News Categories").assertIsDisplayed()
    }

    @Test
    fun categoriesScreenDisplaysAllCategories() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        sampleCategories.forEach { category ->
            composeTestRule.onNodeWithText(category.name.toDisplayTitle()).assertIsDisplayed()
        }
    }

    @Test
    fun categoriesScreenShowsCorrectNumberOfItems() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        sampleCategories.forEach { category ->
            composeTestRule.onAllNodesWithText(category.name.toDisplayTitle()).assertCountEquals(1)
        }
    }

    @Test
    fun clickingOnACategoryTriggersOnCategoryClick() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = { category ->
                        clickedCategory = category
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Business").assertIsDisplayed()
        composeTestRule.onNodeWithText("Business").performClick()

        assertThat(clickedCategory?.name).isEqualTo("business")
    }

    @Test
    fun clickingOnDifferentCategoriesTriggersDifferentCallbacks() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = { category ->
                        clickedCategory = category
                    }
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Technology").performClick()
        assertThat(clickedCategory?.name).isEqualTo("technology")

        composeTestRule.onNodeWithText("Sports").performClick()
        assertThat(clickedCategory?.name).isEqualTo("sports")
    }


    @Test
    fun loadingStateDisplaysLoadingIndicator() {
        composeTestRule.setContent {
            MyNewsTheme {
                LoadingIndicator()
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("loading_indicator").assertIsDisplayed()
    }

    @Test
    fun errorStateDisplaysErrorMessageAndRetryButton() {
        val errorMessage = "Failed to load categories"
        var retryCalled = false

        composeTestRule.setContent {
            MyNewsTheme {
                ErrorState(
                    message = errorMessage,
                    onRetry = { retryCalled = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("❌ $errorMessage").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retry").assertIsDisplayed().performClick()

        assertThat(retryCalled).isTrue()
    }

    @Test
    fun emptyStateDisplaysEmptyMessage() {
        val emptyMessage = "No categories available"

        composeTestRule.setContent {
            MyNewsTheme {
                EmptyState(message = emptyMessage)
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("📭 $emptyMessage").assertIsDisplayed()
    }


    @Test
    fun categoryListIsScrollable() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Health").performScrollTo()
        composeTestRule.onNodeWithText("Health").assertIsDisplayed()
    }

    @Test
    fun allCategoriesAreVisibleAfterScrolling() {
        composeTestRule.setContent {
            MyNewsTheme {
                CategoryList(
                    categories = sampleCategories,
                    onCategoryClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Health").performScrollTo()
        composeTestRule.onNodeWithText("Health").assertIsDisplayed()

        composeTestRule.onNodeWithText("Business").performScrollTo()
        composeTestRule.onNodeWithText("Business").assertIsDisplayed()
    }
}
