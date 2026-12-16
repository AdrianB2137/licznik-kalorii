package pl.adrianboron.licznikkalorii.domain

/** Pora posiłku w dzienniku, w kolejności wyświetlania. */
enum class MealType(val label: String) {
    BREAKFAST("Śniadanie"),
    LUNCH("Obiad"),
    DINNER("Kolacja"),
    SNACK("Przekąska"),
}
