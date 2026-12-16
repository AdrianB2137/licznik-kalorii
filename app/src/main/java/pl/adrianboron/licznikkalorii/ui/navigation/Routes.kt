package pl.adrianboron.licznikkalorii.ui.navigation

import kotlinx.serialization.Serializable

/** Ekrany aplikacji. Numery w komentarzach odpowiadają wireframe'om z README. */
sealed interface Route {

    /** 1. Dziennik (ekran główny). */
    @Serializable
    data object Diary : Route

    /** 2. Dodaj produkt. Przy [pickIngredient] = true ekran służy do wyboru składnika posiłku. */
    @Serializable
    data class AddProduct(val pickIngredient: Boolean = false) : Route

    /** 3. Skaner kodu kreskowego. */
    @Serializable
    data object Scanner : Route

    /** 4. Szczegóły produktu. */
    @Serializable
    data class ProductDetails(val productId: Long) : Route

    /** 5. Moje posiłki. */
    @Serializable
    data object Meals : Route

    /** 6. Nowy posiłek; z [mealId] edycja istniejącego. */
    @Serializable
    data class NewMeal(val mealId: Long? = null) : Route

    /** 7. Profil i dzienny cel. */
    @Serializable
    data object Profile : Route
}
