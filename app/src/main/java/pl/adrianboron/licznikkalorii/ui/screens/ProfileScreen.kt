package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.adrianboron.licznikkalorii.domain.ActivityLevel
import pl.adrianboron.licznikkalorii.domain.Sex
import pl.adrianboron.licznikkalorii.ui.profile.ProfileForm
import pl.adrianboron.licznikkalorii.ui.profile.ProfileUiState
import pl.adrianboron.licznikkalorii.ui.profile.ProfileViewModel
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 7. Profil i dzienny cel. */
@Composable
fun ProfileScreen(viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    ProfileContent(
        state = state,
        snackbarHostState = snackbarHostState,
        actions = ProfileActions(
            onWeightChange = viewModel::onWeightChange,
            onHeightChange = viewModel::onHeightChange,
            onAgeChange = viewModel::onAgeChange,
            onSexChange = viewModel::onSexChange,
            onActivityChange = viewModel::onActivityChange,
            onGoalChange = viewModel::onGoalChange,
            onUseCalculatedGoal = viewModel::onUseCalculatedGoal,
            onSave = viewModel::save,
        ),
    )
}

internal class ProfileActions(
    val onWeightChange: (String) -> Unit = {},
    val onHeightChange: (String) -> Unit = {},
    val onAgeChange: (String) -> Unit = {},
    val onSexChange: (Sex) -> Unit = {},
    val onActivityChange: (ActivityLevel) -> Unit = {},
    val onGoalChange: (String) -> Unit = {},
    val onUseCalculatedGoal: () -> Unit = {},
    val onSave: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileContent(
    state: ProfileUiState,
    actions: ProfileActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Profil") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val form = state.form
        // Błąd pola widać po próbie zapisu.
        fun errorOf(message: String?) = message.takeIf { state.showErrors }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Twoje dane")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    value = form.weight,
                    onValueChange = actions.onWeightChange,
                    label = "Waga",
                    suffix = "kg",
                    error = errorOf(form.weightError),
                    decimal = true,
                    modifier = Modifier.weight(1f),
                )
                NumberField(
                    value = form.height,
                    onValueChange = actions.onHeightChange,
                    label = "Wzrost",
                    suffix = "cm",
                    error = errorOf(form.heightError),
                    decimal = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    value = form.age,
                    onValueChange = actions.onAgeChange,
                    label = "Wiek",
                    suffix = "lat",
                    error = errorOf(form.ageError),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
            }

            SexSelector(selected = form.sex, onSelect = actions.onSexChange, error = errorOf(form.sexError))
            ActivityDropdown(selected = form.activity, onSelect = actions.onActivityChange)

            HorizontalDivider(Modifier.padding(vertical = 4.dp))

            SectionTitle("Dzienny cel")
            GoalField(form = form, error = errorOf(form.goalError), actions = actions)

            Button(
                onClick = actions.onSave,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Zapisz")
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String,
    error: String?,
    modifier: Modifier = Modifier,
    decimal: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text ->
            val allowed = if (decimal) text.filter { it.isDigit() || it == ',' || it == '.' } else text.filter(Char::isDigit)
            onValueChange(allowed.take(6))
        },
        label = { Text(label) },
        suffix = { Text(suffix) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        modifier = modifier,
    )
}

@Composable
private fun SexSelector(selected: Sex?, onSelect: (Sex) -> Unit, error: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Płeć",
            style = MaterialTheme.typography.labelLarge,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Sex.entries.forEachIndexed { index, sex ->
                SegmentedButton(
                    selected = sex == selected,
                    onClick = { onSelect(sex) },
                    shape = SegmentedButtonDefaults.itemShape(index, Sex.entries.size),
                ) {
                    Text(sex.label)
                }
            }
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityDropdown(selected: ActivityLevel, onSelect: (ActivityLevel) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Aktywność") },
            supportingText = { Text(selected.description) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ActivityLevel.entries.forEach { level ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(level.label)
                            Text(
                                level.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onSelect(level)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Composable
private fun GoalField(form: ProfileForm, error: String?, actions: ProfileActions) {
    Column {
        OutlinedTextField(
            value = form.goalText,
            onValueChange = { actions.onGoalChange(it.take(5)) },
            label = { Text("Cel (kcal)") },
            suffix = { Text("kcal") },
            placeholder = { Text("Uzupełnij dane powyżej") },
            isError = error != null,
            supportingText = {
                Text(
                    when {
                        error != null -> error
                        form.goalIsManual -> "Ustawiony ręcznie"
                        form.calculatedGoalKcal != null -> "Wyliczony z Twoich danych, możesz zmienić"
                        else -> "Wyliczy się po uzupełnieniu danych"
                    },
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        if (form.goalIsManual) {
            val calculated = form.calculatedGoalKcal
            TextButton(onClick = actions.onUseCalculatedGoal, enabled = calculated != null) {
                Text(if (calculated != null) "Użyj wyliczonego ($calculated kcal)" else "Użyj wyliczonego")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    LicznikKaloriiTheme {
        ProfileContent(
            state = ProfileUiState(
                form = ProfileForm(weight = "72", height = "180", age = "21", sex = Sex.MALE),
                isLoading = false,
            ),
            actions = ProfileActions(),
        )
    }
}
