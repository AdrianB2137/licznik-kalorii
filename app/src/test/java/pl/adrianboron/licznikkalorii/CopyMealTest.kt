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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.diary.DiaryMessage
import pl.adrianboron.licznikkalorii.ui.diary.DiaryViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class CopyMealTest {
    private val productDao = FakeProductDao()
    private val diaryDao = FakeDiaryDao()
    private val diary = DiaryRepository(diaryDao, productDao, FakeMealDao(productDao))
    private val today = LocalDate.of(2026, 12, 16)
    private val yesterday = today.minusDays(1)
    private var oats = 0L
    private var milk = 0L

    /** Profil bez zapisanych danych. */
    private val noProfile = ProfileRepository(
        object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = emptyPreferences()
        },
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            oats = productDao.insert(Product(name = "Płatki", kcal100 = 370.0, protein100 = 13.0, fat100 = 7.0, carbs100 = 60.0))
            milk = productDao.insert(Product(name = "Mleko", kcal100 = 50.0, protein100 = 3.0, fat100 = 2.0, carbs100 = 5.0))
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `polish plural of copied positions`() {
        assertEquals("Skopiowano 1 pozycję", DiaryFormat.copied(1))
        assertEquals("Skopiowano 3 pozycje", DiaryFormat.copied(3))
        assertEquals("Skopiowano 5 pozycji", DiaryFormat.copied(5))
        assertEquals("Skopiowano 12 pozycji", DiaryFormat.copied(12))
        assertEquals("Skopiowano 22 pozycje", DiaryFormat.copied(22))
    }

    @Test
    fun `copies only chosen meal with grams and remembered values`() = runTest {
        diary.addProduct(yesterday, MealType.BREAKFAST, oats, 60.0)
        diary.addProduct(yesterday, MealType.BREAKFAST, milk, 200.0)
        diary.addProduct(yesterday, MealType.DINNER, milk, 100.0)
        // Produkt zmienia się po wczorajszym wpisie: kopia ma mieć wczorajsze wartości.
        productDao.update(productDao.getById(milk)!!.copy(kcal100 = 64.0))

        val ids = diary.copyMeal(from = yesterday, to = today, mealType = MealType.BREAKFAST)

        val copied = diaryDao.entries.value.filter { it.date == today }
        assertEquals(2, ids.size)
        assertEquals(ids, copied.map { it.id })
        assertEquals(listOf("Płatki", "Mleko"), copied.map { it.name })
        assertEquals(listOf(60.0, 200.0), copied.map { it.grams })
        assertEquals(listOf(MealType.BREAKFAST, MealType.BREAKFAST), copied.map { it.mealType })
        assertEquals(50.0, copied[1].kcal100, 0.0)
        assertEquals(5, diaryDao.entries.value.size)
    }

    private fun viewModel() = DiaryViewModel(diary, noProfile, clock = { today })

    @Test
    fun `copy shows count and undo removes copies only`() = runTest {
        diary.addProduct(yesterday, MealType.BREAKFAST, oats, 60.0)
        diary.addProduct(yesterday, MealType.BREAKFAST, milk, 200.0)
        diary.addProduct(today, MealType.BREAKFAST, milk, 30.0)
        val vm = viewModel()
        val messages = mutableListOf<DiaryMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.messages.collect { messages += it } }

        vm.copyFromPreviousDay(MealType.BREAKFAST)

        assertEquals("Skopiowano 2 pozycje", messages.single().text)
        assertEquals(3, diaryDao.entries.value.count { it.date == today })

        messages.single().undo!!.invoke()
        assertEquals(listOf(30.0), diaryDao.entries.value.filter { it.date == today }.map { it.grams })
        assertEquals(2, diaryDao.entries.value.count { it.date == yesterday })
    }

    @Test
    fun `empty previous day gives a message without undo`() = runTest {
        val vm = viewModel()
        val messages = mutableListOf<DiaryMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.messages.collect { messages += it } }

        vm.copyFromPreviousDay(MealType.LUNCH)

        assertEquals("Wczoraj (15 gru) w sekcji Obiad nie było wpisów.", messages.single().text)
        assertNull(messages.single().undo)
        assertEquals(emptyList<Any>(), diaryDao.entries.value)
    }

    @Test
    fun `copies to the day opened in diary`() = runTest {
        diary.addProduct(today.minusDays(5), MealType.SNACK, oats, 40.0)
        val vm = viewModel()
        val messages = mutableListOf<DiaryMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.messages.collect { messages += it } }
        repeat(4) { vm.previousDay() }

        vm.copyFromPreviousDay(MealType.SNACK)

        assertNotNull(diaryDao.entries.value.singleOrNull { it.date == today.minusDays(4) })
        assertEquals("Skopiowano 1 pozycję", messages.single().text)
    }
}
