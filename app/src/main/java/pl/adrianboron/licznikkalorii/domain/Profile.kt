package pl.adrianboron.licznikkalorii.domain

import kotlin.math.roundToInt

enum class Sex(val label: String) {
    FEMALE("Kobieta"),
    MALE("Mężczyzna"),
}

/** Poziom aktywności i jego współczynnik do wzoru na całkowite zapotrzebowanie. */
enum class ActivityLevel(val label: String, val description: String, val factor: Double) {
    SEDENTARY("Siedząca", "praca przy biurku, brak ćwiczeń", 1.2),
    LIGHT("Lekka", "ćwiczenia 1–3 razy w tygodniu", 1.375),
    MODERATE("Umiarkowana", "ćwiczenia 3–5 razy w tygodniu", 1.55),
    HIGH("Duża", "ćwiczenia 6–7 razy w tygodniu", 1.725),
    VERY_HIGH("Bardzo duża", "praca fizyczna albo trening 2 razy dziennie", 1.9),
}

/**
 * Dane użytkownika. [goalOverrideKcal] jest ustawiony, gdy użytkownik wpisał
 * cel ręcznie; inaczej cel wylicza się z pozostałych pól.
 */
data class Profile(
    val weightKg: Double,
    val heightCm: Double,
    val age: Int,
    val sex: Sex,
    val activity: ActivityLevel,
    val goalOverrideKcal: Int? = null,
) {
    /** Cel wyliczony z danych, bez ręcznej zmiany. */
    val calculatedGoalKcal: Int get() = CalorieCalculator.dailyNeed(weightKg, heightCm, age, sex, activity)

    /** Cel, który pokazuje dziennik: ręczny, jeśli jest, inaczej wyliczony. */
    val dailyGoalKcal: Int get() = goalOverrideKcal ?: calculatedGoalKcal
}

object CalorieCalculator {
    /**
     * Podstawowa przemiana materii ze wzoru Mifflina-St Jeora, w kcal:
     * 10 × waga [kg] + 6,25 × wzrost [cm] − 5 × wiek + 5 (mężczyźni) albo − 161 (kobiety).
     */
    fun basalMetabolicRate(weightKg: Double, heightCm: Double, age: Int, sex: Sex): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * age
        return base + when (sex) {
            Sex.MALE -> 5.0
            Sex.FEMALE -> -161.0
        }
    }

    /** Dzienne zapotrzebowanie: podstawowa przemiana × współczynnik aktywności, zaokrąglone do 1 kcal. */
    fun dailyNeed(weightKg: Double, heightCm: Double, age: Int, sex: Sex, activity: ActivityLevel): Int =
        (basalMetabolicRate(weightKg, heightCm, age, sex) * activity.factor).roundToInt()
}

/** Dzienne cele makroskładników w gramach. */
data class MacroGoals(val protein: Int, val fat: Int, val carbs: Int) {
    companion object {
        /** Udział kalorii: białko 20%, tłuszcze 30%, węglowodany 50%. */
        const val PROTEIN_SHARE = 0.20
        const val FAT_SHARE = 0.30
        const val CARBS_SHARE = 0.50

        private const val KCAL_PER_G_PROTEIN = 4.0
        private const val KCAL_PER_G_FAT = 9.0
        private const val KCAL_PER_G_CARBS = 4.0

        /** Rozkłada cel kalorii na gramy makroskładników. */
        fun forGoal(goalKcal: Int) = MacroGoals(
            protein = (goalKcal * PROTEIN_SHARE / KCAL_PER_G_PROTEIN).roundToInt(),
            fat = (goalKcal * FAT_SHARE / KCAL_PER_G_FAT).roundToInt(),
            carbs = (goalKcal * CARBS_SHARE / KCAL_PER_G_CARBS).roundToInt(),
        )
    }
}
