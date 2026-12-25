package pl.adrianboron.licznikkalorii

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.repository.BarcodeResult
import pl.adrianboron.licznikkalorii.ui.addproduct.NewProductForm
import pl.adrianboron.licznikkalorii.ui.scanner.ManualProduct
import pl.adrianboron.licznikkalorii.ui.scanner.ScannerProblem
import pl.adrianboron.licznikkalorii.ui.scanner.ScannerViewModel
import pl.adrianboron.licznikkalorii.ui.screens.CameraAccess
import pl.adrianboron.licznikkalorii.ui.screens.accessAfterDenial

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerTest {
    private val lookups = mutableListOf<String>()
    private var answer: suspend (String) -> BarcodeResult = { BarcodeResult.Found(7, downloaded = true) }

    private fun viewModel() = ScannerViewModel { code ->
        lookups += code
        answer(code)
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `found product opens details`() = runTest {
        val vm = viewModel()

        vm.onScanned("5900820000011")

        assertEquals(7L, vm.found.first())
        assertEquals(listOf("5900820000011"), lookups)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `camera repeats are ignored while loading`() = runTest {
        val response = CompletableDeferred<BarcodeResult>()
        answer = { response.await() }
        val vm = viewModel()

        vm.onScanned("5900820000011")
        vm.onScanned("5900820000011")
        vm.onScanned("5449000000996")

        assertTrue(vm.state.value.isLoading)
        assertEquals(1, lookups.size)
        response.complete(BarcodeResult.Found(1, downloaded = true))
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun `code seen again after product is found opens it only once`() = runTest {
        val vm = viewModel()
        val opened = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.found.collect { opened += it } }

        repeat(3) { vm.onScanned("5900820000011") }

        assertEquals(listOf(7L), opened)
        assertEquals(1, lookups.size)
    }

    @Test
    fun `closing the first permission question does not look like a permanent block`() {
        // Zamknięte bez odpowiedzi (albo zablokowane już wcześniej): jest jeszcze przycisk „Zezwól”.
        assertEquals(CameraAccess.DENIED, accessAfterDenial(rationaleBefore = false, rationaleAfter = false, askedByButton = false))
        assertEquals(CameraAccess.BLOCKED, accessAfterDenial(rationaleBefore = false, rationaleAfter = false, askedByButton = true))
        // Pierwsza i druga prawdziwa odmowa.
        assertEquals(CameraAccess.DENIED, accessAfterDenial(rationaleBefore = false, rationaleAfter = true, askedByButton = false))
        assertEquals(CameraAccess.BLOCKED, accessAfterDenial(rationaleBefore = true, rationaleAfter = false, askedByButton = false))
    }

    @Test
    fun `not found shows dialog and dismissed code is not searched again`() = runTest {
        answer = { BarcodeResult.NotFound }
        val vm = viewModel()

        vm.onScanned("5900000000000")
        assertEquals(ScannerProblem.NotFound("5900000000000"), vm.state.value.problem)
        assertEquals(ManualProduct("5900000000000"), vm.manualProduct())

        vm.dismissProblem()
        vm.onScanned("5900000000000")
        assertNull(vm.state.value.problem)
        assertEquals(1, lookups.size)

        vm.onScanned("5900000000017")
        assertEquals(2, lookups.size)
    }

    @Test
    fun `missing nutrition prefills name and brand`() = runTest {
        answer = { BarcodeResult.MissingNutrition("Herbata", "Lipton") }
        val vm = viewModel()

        vm.onScanned("5900000000001")

        assertEquals(ManualProduct("5900000000001", "Herbata", "Lipton"), vm.manualProduct())
        assertFalse(vm.state.value.problem!!.canRetry)
    }

    @Test
    fun `network error can be retried`() = runTest {
        answer = { BarcodeResult.NoInternet }
        val vm = viewModel()
        vm.onScanned("5900820000011")
        assertTrue(vm.state.value.problem!!.canRetry)
        assertNull(vm.manualProduct())

        answer = { BarcodeResult.Found(3, downloaded = true) }
        vm.retry()

        assertEquals(3L, vm.found.first())
        assertNull(vm.state.value.problem)
        assertEquals(listOf("5900820000011", "5900820000011"), lookups)
    }

    @Test
    fun `manual entry validates code`() = runTest {
        val vm = viewModel()
        vm.openManualEntry()

        vm.onManualCodeChange("12a34")
        assertEquals("1234", vm.state.value.manualEntry!!.code)
        vm.submitManualEntry()
        assertNotNull(vm.state.value.manualEntry!!.error)
        assertTrue(lookups.isEmpty())

        vm.onManualCodeChange("5900820000011")
        assertNull(vm.state.value.manualEntry!!.error)
        vm.submitManualEntry()
        assertNull(vm.state.value.manualEntry)
        assertEquals(listOf("5900820000011"), lookups)
    }

    @Test
    fun `camera is ignored while manual entry is open`() = runTest {
        val vm = viewModel()
        vm.openManualEntry()

        vm.onScanned("5900820000011")

        assertTrue(lookups.isEmpty())
    }

    @Test
    fun `new product from scanner keeps barcode`() {
        val form = NewProductForm(barcode = "5900000000000", name = "Herbata", kcal = "1")

        assertEquals("5900000000000", form.toProduct()!!.barcode)
        assertNull(NewProductForm(name = "Herbata", kcal = "1").toProduct()!!.barcode)
    }
}
