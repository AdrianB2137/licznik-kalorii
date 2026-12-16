package pl.adrianboron.licznikkalorii.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import pl.adrianboron.licznikkalorii.ui.addproduct.NewProductForm
import pl.adrianboron.licznikkalorii.ui.details.AddedToDiary
import pl.adrianboron.licznikkalorii.ui.diary.AddedEntry
import pl.adrianboron.licznikkalorii.ui.screens.AddProductScreen
import pl.adrianboron.licznikkalorii.ui.screens.DiaryScreen
import pl.adrianboron.licznikkalorii.ui.screens.MealsScreen
import pl.adrianboron.licznikkalorii.ui.screens.NewMealScreen
import pl.adrianboron.licznikkalorii.ui.screens.ProductDetailsScreen
import pl.adrianboron.licznikkalorii.ui.screens.ProfileScreen
import pl.adrianboron.licznikkalorii.ui.screens.ScannerScreen
import pl.adrianboron.licznikkalorii.ui.screens.StatsScreen

@Composable
fun AppNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = Route.Diary,
        modifier = modifier,
    ) {
        composable<Route.Diary> { entry ->
            // Wpis właśnie dodany na ekranie szczegółów; dziennik pokazuje „Dodano” z „Cofnij”.
            val addedEntryId by entry.savedStateHandle.getStateFlow(ADDED_ENTRY_ID, 0L).collectAsState()
            DiaryScreen(
                onAddClick = { date -> navController.navigate(Route.AddProduct(epochDay = date.toEpochDay())) },
                addedEntry = addedEntryId.takeIf { it != 0L }?.let { id ->
                    AddedEntry(id, entry.savedStateHandle.get<String>(ADDED_ENTRY_NAME).orEmpty())
                },
                onAddedEntryShown = { entry.savedStateHandle[ADDED_ENTRY_ID] = 0L },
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
            val route = entry.toRoute<Route.AddProduct>()
            val pickIngredient = route.pickIngredient
            // Kod, którego skaner nie znalazł; ekran otwiera z nim formularz nowego produktu.
            val scannedBarcode by entry.savedStateHandle.getStateFlow(NEW_PRODUCT_BARCODE, "").collectAsState()
            AddProductScreen(
                newProductPrefill = scannedBarcode.takeIf { it.isNotEmpty() }?.let { barcode ->
                    NewProductForm(
                        barcode = barcode,
                        name = entry.savedStateHandle.get<String>(NEW_PRODUCT_NAME).orEmpty(),
                        brand = entry.savedStateHandle.get<String>(NEW_PRODUCT_BRAND).orEmpty(),
                    )
                },
                onPrefillShown = { entry.savedStateHandle[NEW_PRODUCT_BARCODE] = "" },
                onAddedToDiary = { added -> navController.returnToDiary(added) },
                pickIngredient = pickIngredient,
                onBack = { navController.popBackStack() },
                onScanClick = { navController.navigate(Route.Scanner(route.epochDay, pickIngredient)) },
                onProductClick = { productId ->
                    if (pickIngredient) {
                        navController.returnIngredient(productId)
                    } else {
                        navController.navigate(Route.ProductDetails(productId, route.epochDay))
                    }
                },
            )
        }

        composable<Route.Scanner> { entry ->
            val route = entry.toRoute<Route.Scanner>()
            val epochDay = route.epochDay
            ScannerScreen(
                onBack = { navController.popBackStack() },
                onAddManually = { product ->
                    navController.previousBackStackEntry?.savedStateHandle?.apply {
                        set(NEW_PRODUCT_NAME, product.name)
                        set(NEW_PRODUCT_BRAND, product.brand)
                        set(NEW_PRODUCT_BARCODE, product.barcode)
                    }
                    navController.popBackStack()
                },
                onProductFound = { productId ->
                    if (route.pickIngredient) {
                        navController.returnIngredient(productId)
                        return@ScannerScreen
                    }
                    navController.navigate(Route.ProductDetails(productId, epochDay)) {
                        // Po odczytaniu kodu wstecz wraca do listy produktów, a nie do skanera.
                        popUpTo<Route.Scanner> { inclusive = true }
                    }
                },
            )
        }

        composable<Route.ProductDetails> {
            ProductDetailsScreen(
                onBack = { navController.popBackStack() },
                onAddedToDiary = { added -> navController.returnToDiary(added) },
            )
        }

        composable<Route.Meals> {
            MealsScreen(
                onNewMealClick = { navController.navigate(Route.NewMeal()) },
                onEditMeal = { mealId -> navController.navigate(Route.NewMeal(mealId)) },
            )
        }

        composable<Route.NewMeal> { entry ->
            val pickedProductId by entry.savedStateHandle.getStateFlow(PICKED_PRODUCT_ID, 0L).collectAsState()
            NewMealScreen(
                pickedProductId = pickedProductId.takeIf { it != 0L },
                onPickedProductConsumed = { entry.savedStateHandle[PICKED_PRODUCT_ID] = 0L },
                onClose = { navController.popBackStack() },
                onAddIngredientClick = { navController.navigate(Route.AddProduct(pickIngredient = true)) },
            )
        }

        composable<Route.Stats> {
            StatsScreen()
        }
        composable<Route.Profile> {
            ProfileScreen()
        }
    }
}

private const val ADDED_ENTRY_ID = "added_entry_id"
private const val ADDED_ENTRY_NAME = "added_entry_name"
private const val NEW_PRODUCT_BARCODE = "new_product_barcode"
private const val NEW_PRODUCT_NAME = "new_product_name"
private const val NEW_PRODUCT_BRAND = "new_product_brand"
private const val PICKED_PRODUCT_ID = "picked_product_id"

/**
 * Oddaje produkt wybrany jako składnik do ekranu Nowy posiłek i wraca do niego,
 * zamykając po drodze listę produktów i skaner.
 */
private fun NavController.returnIngredient(productId: Long) {
    getBackStackEntry<Route.NewMeal>().savedStateHandle[PICKED_PRODUCT_ID] = productId
    popBackStack<Route.NewMeal>(inclusive = false)
}

/** Wraca do Dziennika, który pokaże „Dodano” z możliwością cofnięcia. */
private fun NavController.returnToDiary(added: AddedToDiary) {
    getBackStackEntry(Route.Diary).savedStateHandle.apply {
        set(ADDED_ENTRY_NAME, added.name)
        set(ADDED_ENTRY_ID, added.entryId)
    }
    popBackStack(Route.Diary, inclusive = false)
}
