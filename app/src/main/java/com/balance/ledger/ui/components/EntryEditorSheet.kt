package com.balance.ledger.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.domain.AmountParser
import com.balance.ledger.domain.AppCurrency
import com.balance.ledger.domain.Money
import com.balance.ledger.ui.theme.BalanceTheme
import com.balance.ledger.ui.theme.tabular
import com.balance.ledger.util.Dates
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val ALLOWED = "0123456789.,+-*/×÷%() −"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorSheet(
    personName: String,
    currency: AppCurrency,
    initial: Entry?,
    initialType: EntryType,
    onDismiss: () -> Unit,
    onSave: (type: EntryType, amountMinor: Long, note: String, date: LocalDate) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val ledger = BalanceTheme.ledger

    var type by rememberSaveable { mutableStateOf(initial?.type ?: initialType) }
    var amountText by rememberSaveable { mutableStateOf(initial?.let { Money.toInput(it.amountMinor, currency) } ?: "") }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var date by rememberSaveable(stateSaver = Dates.LocalDateSaver) { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsed = remember(amountText) { AmountParser.parse(amountText) }
    val minor = remember(parsed, currency) { parsed?.let { runCatching { Money.toMinor(it, currency) }.getOrNull() } }
    val valid = minor != null && minor > 0
    val amountFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (initial == null) amountFocus.requestFocus() }

    fun closeThen(action: () -> Unit) {
        focusManager.clearFocus()
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }

    val isGave = type == EntryType.GAVE
    val accent = if (isGave) ledger.negative else ledger.positive

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = if (initial == null) {
                    if (isGave) "You gave $personName" else "You got from $personName"
                } else {
                    "Edit entry"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                EntryType.entries.forEachIndexed { index, t ->
                    val gave = t == EntryType.GAVE
                    SegmentedButton(
                        selected = type == t,
                        onClick = { type = t },
                        shape = SegmentedButtonDefaults.itemShape(index, EntryType.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = if (gave) ledger.negativeContainer else ledger.positiveContainer,
                            activeContentColor = if (gave) ledger.onNegativeContainer else ledger.onPositiveContainer,
                        ),
                        icon = {
                            Icon(
                                if (gave) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    ) { Text(if (gave) "You gave" else "You got") }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { new -> amountText = new.filter { it in ALLOWED } },
                modifier = Modifier.fillMaxWidth().focusRequester(amountFocus),
                textStyle = MaterialTheme.typography.headlineMedium.tabular().copy(color = accent),
                prefix = { Text("${currency.symbol} ", style = MaterialTheme.typography.headlineMedium, color = accent) },
                placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                isError = amountText.isNotBlank() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                supportingText = {
                    when {
                        amountText.isBlank() -> Text("Tip: type 1000+113 and it adds up for you")
                        parsed == null -> Text("Not a valid amount")
                        minor == null || minor <= 0 -> Text("Amount must be more than 0")
                        AmountParser.isExpression(amountText) -> Text("= ${Money.format(minor, currency)}")
                        else -> {}
                    }
                },
            )

            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("+" to "+", "−" to "-", "×" to "×", "÷" to "÷", "%" to "%").forEach { (label, op) ->
                    SuggestionChip(onClick = { amountText += op }, label = { Text(label, style = MaterialTheme.typography.titleMedium) })
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. petrol, futsal, old amount") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            )

            Spacer(Modifier.height(12.dp))
            AssistChip(
                onClick = { showDatePicker = true },
                label = { Text(Dates.friendly(date)) },
                leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = { closeThen(onDelete) },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = {
                        val m = minor ?: return@Button
                        closeThen { onSave(type, m, note.trim(), date) }
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Save", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerMillis(date))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { date = Dates.fromPickerMillis(it) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}
