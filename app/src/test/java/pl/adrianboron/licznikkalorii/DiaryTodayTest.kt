package pl.adrianboron.licznikkalorii

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository
import pl.adrianboron.licznikkalorii.ui.diary.DiaryViewModel

/** Dziennik, gdy aplikacja działa dłużej niż do północy. */
@OptIn(ExperimentalCoroutinesApi::class)
class DiaryTodayTest {
    private val friday = LocalDate.of(2026, 12, 25)
    private val saturday = friday.plusDays(1)
    private var now = friday

    private val noProfile = ProfileRepository(
        object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = emptyPreferences()
        },
    )

    private fun viewModel(): DiaryViewModel {
        val productDao = FakeProductDao()
        return DiaryViewModel(DiaryRepository(FakeDiaryDao(), productDao, FakeMealDao(productDao)), noProfile, clock = { now })
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `diary open on today moves to the new day after midnight`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals("Dzisiaj, 25 gru", vm.state.value.title)

        now = saturday
        vm.refreshToday()

        assertEquals(saturday, vm.state.value.date)
        assertEquals("Dzisiaj, 26 gru", vm.state.value.title)
    }

    @Test
    fun `day chosen by the user stays after midnight`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.previousDay()

        now = saturday
        vm.refreshToday()

        assertEquals(friday.minusDays(1), vm.state.value.date)
        assertEquals("Czwartek, 24 gru", vm.state.value.title)
    }

    @Test
    fun `go to today returns to the current day`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.selectDate(LocalDate.of(2026, 12, 1))
        assertFalse(vm.state.value.isToday)

        now = saturday
        vm.goToToday()

        assertEquals(saturday, vm.state.value.date)
        assertTrue(vm.state.value.isToday)
    }
}
