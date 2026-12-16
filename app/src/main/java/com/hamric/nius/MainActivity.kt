package com.hamric.nius

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hamric.feature.categories.presentation.ui.CategoriesScreen
import com.hamric.feature.sources.presentation.ui.SourcesScreen
import com.hamric.nius.ui.theme.NiusTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NiusTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White
                ) {
                    MyNewsNavigation()
                }
            }
        }
    }
}

@Composable
fun MyNewsNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "categories"
    ) {
        composable("categories") {
            CategoriesScreen(
                onCategoryClick = { category ->
                    navController.navigate("sources/${category.name}")
                }
            )
        }

        composable(
            route = "sources/{category}",
            arguments = listOf(
                navArgument("category") { type = NavType.StringType },
            )
        ) { backStackEntry ->
            val category= backStackEntry.arguments?.getString("category") ?: ""

            SourcesScreen(
                category = category,
                onSourceClick = { source ->
                    navController.navigate("articles/${source.id}/${source.name}")
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
