package pl.adrianboron.licznikkalorii.domain

import java.time.LocalTime

/** Pora posiłku w dzienniku, w kolejności wyświetlania. [shortLabel] mieści się w wąskim przycisku. */
enum class MealType(val label: String, val shortLabel: String) {
    BREAKFAST("Śniadanie", "Śniad."),
    LUNCH("Obiad", "Obiad"),
    DINNER("Kolacja", "Kolacja"),
    SNACK("Przekąska", "Przek."),
    ;

    companion object {
        /** Pora posiłku podpowiadana o danej godzinie: do 11 śniadanie, do 16 obiad, do 21 kolacja. */
        fun forTime(time: LocalTime): MealType = when (time.hour) {
            in 4..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..20 -> DINNER
            else -> SNACK
        }
    }
}
