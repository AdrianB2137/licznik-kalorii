package pl.adrianboron.licznikkalorii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.adrianboron.licznikkalorii.domain.ActivityLevel
import pl.adrianboron.licznikkalorii.domain.CalorieCalculator
import pl.adrianboron.licznikkalorii.domain.Profile
import pl.adrianboron.licznikkalorii.domain.Sex
import pl.adrianboron.licznikkalorii.ui.profile.ProfileForm

class ProfileGoalTest {
    private val validForm = ProfileForm(weight = "72", height = "180", age = "21", sex = Sex.MALE)

    @Test
    fun `basal metabolic rate follows Mifflin-St Jeor`() {
        // 10·72 + 6,25·180 − 5·21 + 5
        assertEquals(1745.0, CalorieCalculator.basalMetabolicRate(72.0, 180.0, 21, Sex.MALE), 1e-9)
        // 10·60 + 6,25·165 − 5·30 − 161
        assertEquals(1320.25, CalorieCalculator.basalMetabolicRate(60.0, 165.0, 30, Sex.FEMALE), 1e-9)
    }

    @Test
    fun `daily need multiplies by activity factor and rounds`() {
        assertEquals(2094, CalorieCalculator.dailyNeed(72.0, 180.0, 21, Sex.MALE, ActivityLevel.SEDENTARY))
        assertEquals(2705, CalorieCalculator.dailyNeed(72.0, 180.0, 21, Sex.MALE, ActivityLevel.MODERATE))
        assertEquals(3316, CalorieCalculator.dailyNeed(72.0, 180.0, 21, Sex.MALE, ActivityLevel.VERY_HIGH))
        assertEquals(1584, CalorieCalculator.dailyNeed(60.0, 165.0, 30, Sex.FEMALE, ActivityLevel.SEDENTARY))
    }

    @Test
    fun `manual goal overrides calculated one`() {
        val profile = Profile(72.0, 180.0, 21, Sex.MALE, ActivityLevel.MODERATE)

        assertEquals(2705, profile.dailyGoalKcal)
        assertEquals(2200, profile.copy(goalOverrideKcal = 2200).dailyGoalKcal)
    }

    @Test
    fun `form calculates goal live from valid data`() {
        assertEquals("2705", validForm.goalText)
        assertEquals("2094", validForm.copy(activity = ActivityLevel.SEDENTARY).goalText)
        assertEquals("", validForm.copy(age = "").goalText)
    }

    @Test
    fun `form accepts decimal comma`() {
        val form = validForm.copy(weight = "72,5")

        assertEquals(72.5, form.weightKg!!, 1e-9)
        assertTrue(form.isValid)
    }

    @Test
    fun `form rejects missing and out of range values`() {
        val empty = ProfileForm()
        assertFalse(empty.isValid)
        assertNotNull(empty.weightError)
        assertNotNull(empty.heightError)
        assertNotNull(empty.ageError)
        assertNotNull(empty.sexError)
        assertNull(empty.toProfile())

        assertNotNull(validForm.copy(weight = "20").weightError)
        assertNotNull(validForm.copy(height = "300").heightError)
        assertNotNull(validForm.copy(age = "10").ageError)
        assertNotNull(validForm.copy(weight = "7,,2").weightError)
        assertNotNull(validForm.withManualGoal("500").goalError)
        assertNotNull(validForm.withManualGoal("").goalError)
    }

    @Test
    fun `manual goal is kept until user goes back to calculated`() {
        val manual = validForm.withManualGoal("2200")

        assertEquals("2200", manual.copy(weight = "90").goalText)
        assertEquals(2200, manual.toProfile()!!.goalOverrideKcal)
        assertEquals("2705", manual.withCalculatedGoal().goalText)
        assertNull(manual.withCalculatedGoal().toProfile()!!.goalOverrideKcal)
    }

    @Test
    fun `manual goal equal to calculated is not stored as override`() {
        assertNull(validForm.withManualGoal("2705").toProfile()!!.goalOverrideKcal)
    }

    @Test
    fun `saved profile is loaded back into the form`() {
        val profile = Profile(72.5, 180.0, 21, Sex.FEMALE, ActivityLevel.HIGH, goalOverrideKcal = 1900)

        val form = ProfileForm.from(profile)

        assertEquals("72,5", form.weight)
        assertEquals("180", form.height)
        assertEquals("1900", form.goalText)
        assertEquals(profile, form.toProfile())
    }
}
