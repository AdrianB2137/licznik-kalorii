package pl.adrianboron.licznikkalorii.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.adrianboron.licznikkalorii.ui.components.BackButton
import pl.adrianboron.licznikkalorii.ui.scanner.BarcodeCamera
import pl.adrianboron.licznikkalorii.ui.scanner.ManualEntry
import pl.adrianboron.licznikkalorii.ui.scanner.ManualProduct
import pl.adrianboron.licznikkalorii.ui.scanner.ScannerProblem
import pl.adrianboron.licznikkalorii.ui.scanner.ScannerUiState
import pl.adrianboron.licznikkalorii.ui.scanner.ScannerViewModel
import pl.adrianboron.licznikkalorii.ui.scanner.hasBackFlash
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** Stan uprawnienia do aparatu widziany przez ekran. */
internal enum class CameraAccess { GRANTED, DENIED, BLOCKED }

/**
 * Stan po odmowie. [rationaleBefore] i [rationaleAfter] to wynik
 * `shouldShowRequestPermissionRationale` przed pytaniem i po nim.
 *
 * Zamknięcie pytania bez odpowiedzi wygląda dla aplikacji tak samo jak trwała
 * blokada, dlatego po pytaniu zadanym automatycznie dajemy jeszcze przycisk
 * „Zezwól”. Ustawienia pokazujemy, gdy i on nic nie da ([askedByButton]).
 */
internal fun accessAfterDenial(rationaleBefore: Boolean, rationaleAfter: Boolean, askedByButton: Boolean): CameraAccess =
    if (!rationaleAfter && (rationaleBefore || askedByButton)) CameraAccess.BLOCKED else CameraAccess.DENIED

/**
 * 3. Skaner kodu kreskowego. Po odczytaniu kodu wywołuje [onProductFound];
 * gdy produktu nie ma w bazie, [onAddManually] otwiera formularz nowego produktu.
 */
@Composable
fun ScannerScreen(
    onBack: () -> Unit,
    onProductFound: (productId: Long) -> Unit,
    onAddManually: (ManualProduct) -> Unit,
    viewModel: ScannerViewModel = viewModel(factory = ScannerViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.found.collect(onProductFound) }

    var access by remember { mutableStateOf(if (context.hasCameraPermission()) CameraAccess.GRANTED else CameraAccess.DENIED) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    var askedByButton by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        access = if (granted) {
            CameraAccess.GRANTED
        } else {
            accessAfterDenial(rationaleBefore, context.shouldExplainCamera(), askedByButton)
        }
    }
    fun askForCamera(byButton: Boolean) {
        rationaleBefore = context.shouldExplainCamera()
        askedByButton = byButton
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(Unit) {
        if (access != CameraAccess.GRANTED && !asked) {
            asked = true
            askForCamera(byButton = false)
        }
    }
    // Uprawnienie mogło zostać nadane w ustawieniach systemu.
    LifecycleResumeEffect(Unit) {
        if (context.hasCameraPermission()) access = CameraAccess.GRANTED
        onPauseOrDispose { }
    }

    val hasFlash = remember { context.hasBackFlash() }
    var torchOn by rememberSaveable { mutableStateOf(false) }

    ScannerContent(
        state = state,
        cameraActive = access == CameraAccess.GRANTED,
        showTorch = access == CameraAccess.GRANTED && hasFlash,
        torchOn = torchOn,
        onTorchToggle = { torchOn = !torchOn },
        onBack = onBack,
        camera = { modifier ->
            when (access) {
                CameraAccess.GRANTED -> BarcodeCamera(torchOn = torchOn, onBarcode = viewModel::onScanned, modifier = modifier)
                CameraAccess.DENIED -> NoCameraMessage(
                    text = "Aby skanować kody, aplikacja potrzebuje dostępu do aparatu.",
                    button = "Zezwól na aparat",
                    onClick = { askForCamera(byButton = true) },
                )
                CameraAccess.BLOCKED -> NoCameraMessage(
                    text = "Dostęp do aparatu jest wyłączony. Włącz go w ustawieniach albo wpisz kod ręcznie.",
                    button = "Otwórz ustawienia",
                    onClick = { context.openAppSettings() },
                )
            }
        },
        onManualClick = viewModel::openManualEntry,
        onManualCodeChange = viewModel::onManualCodeChange,
        onManualSubmit = viewModel::submitManualEntry,
        onManualDismiss = viewModel::closeManualEntry,
        onRetry = viewModel::retry,
        onAddManually = {
            viewModel.manualProduct()?.let(onAddManually)
            viewModel.dismissProblem()
        },
        onProblemDismiss = viewModel::dismissProblem,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScannerContent(
    state: ScannerUiState,
    cameraActive: Boolean,
    showTorch: Boolean,
    torchOn: Boolean,
    onTorchToggle: () -> Unit,
    onBack: () -> Unit,
    camera: @Composable (Modifier) -> Unit,
    onManualClick: () -> Unit,
    onManualCodeChange: (String) -> Unit,
    onManualSubmit: () -> Unit,
    onManualDismiss: () -> Unit,
    onRetry: () -> Unit,
    onAddManually: () -> Unit,
    onProblemDismiss: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Skanuj kod kreskowy") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (showTorch) {
                        IconButton(onClick = onTorchToggle) {
                            if (torchOn) {
                                Icon(Icons.Filled.FlashlightOn, "Wyłącz latarkę")
                            } else {
                                Icon(Icons.Filled.FlashlightOff, "Włącz latarkę")
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.height(4.dp))
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().background(CameraBackground),
                contentAlignment = Alignment.Center,
            ) {
                camera(Modifier.fillMaxSize())
                // Bez dostępu do aparatu w tym miejscu jest komunikat z prośbą o zgodę.
                if (cameraActive) ScanFrame(text = if (state.isLoading) "Pobieram dane produktu…" else "Nakieruj aparat na kod kreskowy")
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Kod się nie skanuje?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onManualClick, enabled = !state.isLoading) {
                    Text("Wpisz kod ręcznie")
                }
            }
        }
    }

    state.manualEntry?.let { entry ->
        ManualEntryDialog(entry, onManualCodeChange, onManualSubmit, onManualDismiss)
    }
    state.problem?.let { problem ->
        ProblemDialog(problem, onRetry = onRetry, onAddManually = onAddManually, onDismiss = onProblemDismiss)
    }
}

/** Ramka skanowania z czerwoną linią, rysowana na podglądzie aparatu. */
@Composable
private fun ScanFrame(text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Box(
            modifier = Modifier
                .size(width = 260.dp, height = 150.dp)
                .border(3.dp, Color.White, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(2.dp).background(ScanLine))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NoCameraMessage(text: String, button: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Outlined.NoPhotography, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
        Text(text, color = Color.White, textAlign = TextAlign.Center)
        Button(onClick = onClick) { Text(button) }
    }
}

@Composable
private fun ManualEntryDialog(
    entry: ManualEntry,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wpisz kod EAN") },
        text = {
            OutlinedTextField(
                value = entry.code,
                onValueChange = onCodeChange,
                label = { Text("Kod kreskowy") },
                supportingText = { Text(entry.error ?: "Cyfry spod kodu kreskowego") },
                isError = entry.error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            )
        },
        confirmButton = { TextButton(onClick = onSubmit) { Text("Szukaj") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Composable
private fun ProblemDialog(
    problem: ScannerProblem,
    onRetry: () -> Unit,
    onAddManually: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (title, text) = when (problem) {
        is ScannerProblem.NotFound -> "Nie znaleziono" to
            "Produktu o kodzie ${problem.barcode} nie ma w bazie Open Food Facts. Możesz dodać go ręcznie z wartościami z etykiety."
        is ScannerProblem.MissingNutrition -> "Brak wartości odżywczych" to
            "Open Food Facts zna „${problem.name}”, ale bez kalorii. Dodaj go ręcznie z wartościami z etykiety."
        is ScannerProblem.NoInternet -> "Brak internetu" to
            "Nie udało się pobrać produktu o kodzie ${problem.barcode}. Sprawdź połączenie i spróbuj ponownie."
        is ScannerProblem.ServerError -> "Błąd serwera" to
            "Open Food Facts nie odpowiada poprawnie (${problem.message}). Spróbuj ponownie za chwilę."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            if (problem.canRetry) {
                TextButton(onClick = onRetry) { Text("Spróbuj ponownie") }
            } else {
                TextButton(onClick = onAddManually) { Text("Dodaj ręcznie") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

private val CameraBackground = Color(0xFF262626)
private val ScanLine = Color(0xFFFF6B6B)

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.shouldExplainCamera(): Boolean =
    findActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == true

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Preview(showBackground = true)
@Composable
private fun ScannerScreenPreview() {
    LicznikKaloriiTheme {
        ScannerContent(
            state = ScannerUiState(isLoading = true),
            cameraActive = true,
            showTorch = true,
            torchOn = false,
            onTorchToggle = {},
            onBack = {},
            camera = {},
            onManualClick = {},
            onManualCodeChange = {},
            onManualSubmit = {},
            onManualDismiss = {},
            onRetry = {},
            onAddManually = {},
            onProblemDismiss = {},
        )
    }
}
