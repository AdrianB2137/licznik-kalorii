package pl.adrianboron.licznikkalorii.ui.profile

import pl.adrianboron.licznikkalorii.domain.ActivityLevel
import pl.adrianboron.licznikkalorii.domain.CalorieCalculator
import pl.adrianboron.licznikkalorii.domain.Profile
import pl.adrianboron.licznikkalorii.domain.Sex

/**
 * Stan formularza profilu: pola tekstowe tak, jak je wpisał użytkownik.
 *
 * Dopóki [goalIsManual] jest `false`, pole celu pokazuje wartość wyliczoną
 * z pozostałych pól i zmienia się razem z nimi. Gdy użytkownik wpisze cel
 * sam, zostaje on taki, jaki jest, aż do [ProfileForm.withCalculatedGoal].
 */
data class ProfileForm(
    val weight: String = "",
    val height: String = "",
    val age: String = "",
    val sex: Sex? = null,
    val activity: ActivityLevel = ActivityLevel.MODERATE,
    val manualGoal: String = "",
    val goalIsManual: Boolean = false,
) {
    val weightKg: Double? get() = weight.toDecimal()?.takeIf { it in WEIGHT_RANGE }
    val heightCm: Double? get() = height.toDecimal()?.takeIf { it in HEIGHT_RANGE }
    val ageYears: Int? get() = age.trim().toIntOrNull()?.takeIf { it in AGE_RANGE }

    val weightError: String? get() = if (weightKg == null) "Podaj wagę od 30 do 300 kg" else null
    val heightError: String? get() = if (heightCm == null) "Podaj wzrost od 100 do 250 cm" else null
    val ageError: String? get() = if (ageYears == null) "Podaj wiek od 15 do 100 lat" else null
    val sexError: String? get() = if (sex == null) "Wybierz płeć" else null
    val goalError: String?
        get() = when {
            !goalIsManual -> null
            goalKcal == null -> "Podaj cel od 1000 do 6000 kcal"
            else -> null
        }

    /** Cel wyliczony z danych albo `null`, gdy dane są niepełne lub błędne. */
    val calculatedGoalKcal: Int?
        get() {
            val w = weightKg ?: return null
            val h = heightCm ?: return null
            val a = ageYears ?: return null
            val s = sex ?: return null
            return CalorieCalculator.dailyNeed(w, h, a, s, activity)
        }

    /** Tekst w polu celu. */
    val goalText: String get() = if (goalIsManual) manualGoal else calculatedGoalKcal?.toString().orEmpty()

    /** Cel do zapisania: ręczny albo wyliczony. */
    val goalKcal: Int?
        get() = if (goalIsManual) {
            manualGoal.trim().toIntOrNull()?.takeIf { it in GOAL_RANGE }
        } else {
            calculatedGoalKcal
        }

    val isValid: Boolean
        get() = listOf(weightError, heightError, ageError, sexError, goalError).all { it == null }

    fun withManualGoal(text: String) = copy(manualGoal = text.filter(Char::isDigit), goalIsManual = true)

    fun withCalculatedGoal() = copy(manualGoal = "", goalIsManual = false)

    /**
     * Profil do zapisania albo `null`, gdy formularz ma błędy. Cel wpisany
     * ręcznie, ale równy wyliczonemu, nie jest traktowany jako ręczny, więc
     * dalej będzie się zmieniał razem z danymi.
     */
    fun toProfile(): Profile? {
        if (!isValid) return null
        val goal = goalKcal
        return Profile(
            weightKg = weightKg!!,
            heightCm = heightCm!!,
            age = ageYears!!,
            sex = sex!!,
            activity = activity,
            goalOverrideKcal = goal.takeIf { goalIsManual && it != calculatedGoalKcal },
        )
    }

    companion object {
        val WEIGHT_RANGE = 30.0..300.0
        val HEIGHT_RANGE = 100.0..250.0
        val AGE_RANGE = 15..100
        val GOAL_RANGE = 1000..6000

        fun from(profile: Profile) = ProfileForm(
            weight = profile.weightKg.toPlainString(),
            height = profile.heightCm.toPlainString(),
            age = profile.age.toString(),
            sex = profile.sex,
            activity = profile.activity,
            manualGoal = profile.goalOverrideKcal?.toString().orEmpty(),
            goalIsManual = profile.goalOverrideKcal != null,
        )

        /** Liczba z przecinkiem albo kropką, np. "72,5". */
        private fun String.toDecimal(): Double? = trim().replace(',', '.').toDoubleOrNull()

        /** 72.0 -> "72", 72.5 -> "72,5". */
        private fun Double.toPlainString(): String =
            if (this % 1.0 == 0.0) toLong().toString() else toString().replace('.', ',')
    }
}
