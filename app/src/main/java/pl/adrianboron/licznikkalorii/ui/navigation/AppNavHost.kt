package pl.adrianboron.licznikkalorii.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import pl.adrianboron.licznikkalorii.ui.screens.AddProductScreen
import pl.adrianboron.licznikkalorii.ui.screens.DiaryScreen
import pl.adrianboron.licznikkalorii.ui.screens.MealsScreen
import pl.adrianboron.licznikkalorii.ui.screens.NewMealScreen
import pl.adrianboron.licznikkalorii.ui.screens.ProductDetailsScreen
import pl.adrianboron.licznikkalorii.ui.screens.ProfileScreen
import pl.adrianboron.licznikkalorii.ui.screens.ScannerScreen

@Composable
fun AppNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = Route.Diary,
        modifier = modifier,
    ) {
        composable<Route.Diary> {
            DiaryScreen(
                onAddClick = { navController.navigate(Route.AddProduct()) },
                onSetGoalClick = {
                    // Jak kliknięcie zakładki Profil w dolnym pasku.
                    navController.navigate(Route.Profile) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }

        composable<Route.AddProduct> { entry ->
            val pickIngredient = entry.toRoute<Route.AddProduct>().pickIngredient
            AddProductScreen(
                pickIngredient = pickIngredient,
                onBack = { navController.popBackStack() },
                onScanClick = { navController.navigate(Route.Scanner) },
                onProductClick = { productId ->
                    if (pickIngredient) {
                        // Wybrany składnik wraca do ekranu Nowy posiłek.
                        navController.popBackStack()
                    } else {
                        navController.navigate(Route.ProductDetails(productId))
                    }
                },
            )
        }

        composable<Route.Scanner> {
            ScannerScreen(
                onBack = { navController.popBackStack() },
                onProductFound = { productId ->
                    navController.navigate(Route.ProductDetails(productId)) {
                        // Po odczytaniu kodu wstecz wraca do listy produktów, a nie do skanera.
                        popUpTo<Route.Scanner> { inclusive = true }
                    }
                },
            )
        }

        composable<Route.ProductDetails> { entry ->
            ProductDetailsScreen(
                productId = entry.toRoute<Route.ProductDetails>().productId,
                onBack = { navController.popBackStack() },
                onAddedToDiary = { navController.popBackStack(Route.Diary, inclusive = false) },
            )
        }

        composable<Route.Meals> {
            MealsScreen(onNewMealClick = { navController.navigate(Route.NewMeal()) })
        }

        composable<Route.NewMeal> { entry ->
            NewMealScreen(
                mealId = entry.toRoute<Route.NewMeal>().mealId,
                onClose = { navController.popBackStack() },
                onAddIngredientClick = { navController.navigate(Route.AddProduct(pickIngredient = true)) },
            )
        }

        composable<Route.Profile> {
            ProfileScreen()
        }
    }
}
