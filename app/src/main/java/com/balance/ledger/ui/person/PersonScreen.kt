package com.balance.ledger.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.domain.AppCurrency
import com.balance.ledger.domain.Money
import com.balance.ledger.ui.components.*
import com.balance.ledger.ui.theme.BalanceTheme
import com.balance.ledger.ui.theme.tabular
import com.balance.ledger.util.Dates
import com.balance.ledger.util.dial
import com.balance.ledger.util.shareText
import com.balance.ledger.domain.AmountParser
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.outlined.NotificationsActive
import kotlinx.coroutines.launch
import java.time.YearMonth
import kotlin.math.absoluteValue

private data class EditorState(val entry: Entry?, val type: EntryType)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(
    onBack: () -> Unit,
    vm: PersonViewModel = viewModel(factory = PersonViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ledger = BalanceTheme.ledger

    var editor by remember { mutableStateOf<EditorState?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var editPerson by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }
    var shareMenu by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }

    val person = state.person
    if (!state.loading && person == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                title = {
                    if (person != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(person.name, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                person.phone?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { shareMenu = true }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share")
                        }
                        DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Share as text") },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = { shareMenu = false; context.shareText(vm.statement(), "Share statement") },
                            )
                            DropdownMenuItem(
                                text = { Text("Show QR code") },
                                leadingIcon = { Icon(Icons.Outlined.QrCode2, null) },
                                onClick = { shareMenu = false; showQr = true },
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit person") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menuOpen = false; editPerson = true },
                            )
                            person?.phone?.let { phone ->
                                DropdownMenuItem(
                                    text = { Text("Call") },
                                    leadingIcon = { Icon(Icons.Outlined.Call, null) },
                                    onClick = { menuOpen = false; context.dial(phone) },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete person", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; confirmDelete = true },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ActionButton("You gave", Icons.Filled.ArrowUpward, ledger.negativeContainer, ledger.onNegativeContainer, Modifier.weight(1f)) {
                        editor = EditorState(null, EntryType.GAVE)
                    }
                    ActionButton("You got", Icons.Filled.ArrowDownward, ledger.positiveContainer, ledger.onPositiveContainer, Modifier.weight(1f)) {
                        editor = EditorState(null, EntryType.GOT)
                    }
                }
            }
        },
    ) { padding ->
        if (person == null) return@Scaffold
        val grouped = remember(state.rows) { state.rows.groupBy { YearMonth.from(it.entry.date) } }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
        ) {
            item(key = "header") {
                BalanceHeader(
                    name = person.name,
                    balance = state.balance,
                    currency = state.currency,
                    totalGave = state.totalGave,
                    totalGot = state.totalGot,
                    onSettle = { confirmSettle = true },
                    onRemind = { context.shareText(vm.reminder(), "Send reminder") },
                )
            }

            if (state.rows.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        Icons.Outlined.ReceiptLong,
                        "No entries yet",
                        "Use You gave or You got below to record money with ${person.name}.",
                    )
                }
            }

            grouped.forEach { (month, rows) ->
                item(key = "m-$month") {
                    Text(
                        Dates.monthYear(month.atDay(1)).uppercase() + "  ·  ${rows.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, top = 22.dp, bottom = 4.dp),
                    )
                }
                items(rows, key = { it.entry.id }) { row ->
                    EntryRow(row, state.currency, Modifier.animateItem()) {
                        editor = EditorState(row.entry, row.entry.type)
                    }
                }
            }
        }
    }

    editor?.let { ed ->
        EntryEditorSheet(
            personName = person?.name.orEmpty(),
            currency = state.currency,
            initial = ed.entry,
            initialType = ed.type,
            onDismiss = { editor = null },
            onSave = { type, amount, note, date ->
                vm.saveEntry(ed.entry, type, amount, note, date)
                editor = null
            },
            onDelete = ed.entry?.let { entry ->
                {
                    editor = null
                    vm.deleteEntry(entry)
                    scope.launch {
                        val result = snackbar.showSnackbar("Entry deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
                        if (result == SnackbarResult.ActionPerformed) vm.restoreEntry(entry)
                    }
                }
            },
        )
    }

    if (editPerson && person != null) {
        PersonEditorDialog(
            initial = person,
            defaultCurrency = person.currency,
            onDismiss = { editPerson = false },
            onSave = { name, phone, currency ->
                vm.updatePerson(name, phone, currency)
                editPerson = false
            },
        )
    }

    if (confirmDelete && person != null) {
        ConfirmDialog(
            title = "Delete ${person.name}?",
            message = "This permanently deletes ${person.name} and all ${state.rows.size} entries. This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                vm.deletePerson()
            },
        )
    }

    if (showQr && person != null) {
        QrShareDialog(vm, person.name, state.rows.size) { showQr = false }
    }

    if (confirmSettle && person != null) {
        SettleDialog(
            name = person.name,
            balance = state.balance,
            currency = state.currency,
            onDismiss = { confirmSettle = false },
            onSettle = { amount -> confirmSettle = false; vm.settleUp(amount) },
        )
    }
}

/** Settle all of it, or record a part payment (e.g. paid back 300 of 750). */
@Composable
private fun SettleDialog(name: String, balance: Long, currency: AppCurrency, onDismiss: () -> Unit, onSettle: (Long) -> Unit) {
    val full = balance.absoluteValue
    var text by remember { mutableStateOf(Money.toInput(full, currency)) }
    val amount = AmountParser.parse(text)?.let { Money.toMinor(it, currency) }
    val valid = amount != null && amount in 1..full
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settle up") },
        text = {
            Column {
                Text(
                    if (balance > 0) "How much did $name pay back?" else "How much did you pay $name?",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    prefix = { Text(currency.symbol + " ") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                    isError = text.isNotBlank() && !valid,
                    supportingText = {
                        Text(
                            when {
                                amount != null && amount > full -> "More than the ${Money.format(full, currency)} balance"
                                amount == full -> "Clears the full balance"
                                valid -> "${Money.format(full - amount!!, currency)} will still be pending"
                                else -> "Total pending: ${Money.format(full, currency)}"
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSettle(amount!!) }) { Text("Record") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun BalanceHeader(
    name: String,
    balance: Long,
    currency: AppCurrency,
    totalGave: Long,
    totalGot: Long,
    onSettle: () -> Unit,
    onRemind: () -> Unit,
) {
    val ledger = BalanceTheme.ledger
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Text(
            when {
                balance > 0 -> "$name owes you"
                balance < 0 -> "You owe $name"
                else -> "All settled up"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
        Text(
            Money.format(balance.absoluteValue, currency),
            style = MaterialTheme.typography.displaySmall.tabular(),
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = if (balance == 0L) MaterialTheme.colorScheme.onSurface else balanceColor(balance),
        )
        if (totalGave + totalGot > 0) {
            Spacer(Modifier.height(16.dp))
            // Share of money you gave vs got back.
            Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (totalGave > 0) Box(Modifier.weight(totalGave.toFloat()).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(ledger.negative))
                if (totalGot > 0) Box(Modifier.weight(totalGot.toFloat()).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(ledger.positive))
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Column(Modifier.weight(1f)) {
                    Text("You gave", style = MaterialTheme.typography.labelMedium, color = muted)
                    Text(Money.format(totalGave, currency), style = MaterialTheme.typography.titleMedium.tabular(), color = ledger.negative)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("You got", style = MaterialTheme.typography.labelMedium, color = muted)
                    Text(Money.format(totalGot, currency), style = MaterialTheme.typography.titleMedium.tabular(), color = ledger.positive)
                }
            }
        }
        if (balance != 0L) {
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSettle, shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Settle up")
                }
                // Only makes sense to nudge someone who owes you.
                if (balance > 0) OutlinedButton(onClick = onRemind, shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Remind")
                }
            }
        }
    }
}

@Composable
private fun EntryRow(row: LedgerRow, currency: AppCurrency, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ledger = BalanceTheme.ledger
    val e = row.entry
    val gave = e.type == EntryType.GAVE
    val accent = if (gave) ledger.negative else ledger.positive
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (gave) ledger.negativeContainer else ledger.positiveContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (gave) Icons.Filled.NorthEast else Icons.Filled.SouthWest,
                contentDescription = if (gave) "Gave" else "Got",
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.note.ifBlank { if (gave) "You gave" else "You got" },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                Dates.friendly(e.date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Money.format(e.amountMinor, currency),
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = accent,
            )
            Text(
                "after: ${Money.format(row.runningBalance, currency)}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QrShareDialog(vm: PersonViewModel, personName: String, entryCount: Int, onDismiss: () -> Unit) {
    val saved by vm.myName.collectAsStateWithLifecycle()
    var name by remember(saved) { mutableStateOf(saved) }
    val qr = remember(name, entryCount) { if (name.isBlank()) null else com.balance.ledger.util.qrBitmap(vm.shareCode(name)) }
    AlertDialog(
        onDismissRequest = { vm.setMyName(name); onDismiss() },
        title = { Text("Scan in Balance") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    supportingText = { Text("$personName will see you under this name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                when {
                    name.isBlank() -> Text("Enter your name to make the code", style = MaterialTheme.typography.bodyMedium)
                    qr == null -> Text("Too many entries for one QR code. Use Share as text instead.", style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        androidx.compose.foundation.Image(
                            bitmap = qr.asImageBitmap(),
                            contentDescription = "QR code with $entryCount entries",
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        )
                        Text(
                            "$personName opens Balance → Scan to add all $entryCount entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { vm.setMyName(name); onDismiss() }) { Text("Done") } },
    )
}
