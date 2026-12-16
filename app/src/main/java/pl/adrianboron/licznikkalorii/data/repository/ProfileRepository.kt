package pl.adrianboron.licznikkalorii.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.adrianboron.licznikkalorii.domain.ActivityLevel
import pl.adrianboron.licznikkalorii.domain.Profile
import pl.adrianboron.licznikkalorii.domain.Sex

/** Profil użytkownika zapisany w DataStore. */
class ProfileRepository(private val dataStore: DataStore<Preferences>) {
    /** Zapisany profil albo `null`, dopóki użytkownik go nie uzupełni. */
    val profile: Flow<Profile?> = dataStore.data.map { it.toProfile() }

    suspend fun save(profile: Profile) {
        dataStore.edit { prefs ->
            prefs[WEIGHT] = profile.weightKg
            prefs[HEIGHT] = profile.heightCm
            prefs[AGE] = profile.age
            prefs[SEX] = profile.sex.name
            prefs[ACTIVITY] = profile.activity.name
            val override = profile.goalOverrideKcal
            if (override != null) prefs[GOAL_OVERRIDE] = override else prefs.remove(GOAL_OVERRIDE)
        }
    }

    private fun Preferences.toProfile(): Profile? {
        val sex = this[SEX]?.let { name -> Sex.entries.find { it.name == name } }
        val activity = this[ACTIVITY]?.let { name -> ActivityLevel.entries.find { it.name == name } }
        return Profile(
            weightKg = this[WEIGHT] ?: return null,
            heightCm = this[HEIGHT] ?: return null,
            age = this[AGE] ?: return null,
            sex = sex ?: return null,
            activity = activity ?: return null,
            goalOverrideKcal = this[GOAL_OVERRIDE],
        )
    }

    private companion object {
        val WEIGHT = doublePreferencesKey("weight_kg")
        val HEIGHT = doublePreferencesKey("height_cm")
        val AGE = intPreferencesKey("age")
        val SEX = stringPreferencesKey("sex")
        val ACTIVITY = stringPreferencesKey("activity")
        val GOAL_OVERRIDE = intPreferencesKey("goal_override_kcal")
    }
}
