package com.balance.ledger.ui.people

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.balance.ledger.R
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.PersonSummary
import com.balance.ledger.domain.Currencies
import com.balance.ledger.domain.Money
import com.balance.ledger.ui.components.*
import com.balance.ledger.ui.theme.BalanceTheme
import com.balance.ledger.ui.theme.tabular
import com.balance.ledger.util.Dates
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private sealed interface QuickAdd {
    data object None : QuickAdd
    data object PickPerson : QuickAdd
    data class Entry(val personId: Long, val name: String, val currency: String) : QuickAdd
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    onOpenPerson: (Long) -> Unit,
    vm: PeopleViewModel = viewModel(factory = PeopleViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var quickAdd by remember { mutableStateOf<QuickAdd>(QuickAdd.None) }
    var showNewPerson by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bg = MaterialTheme.colorScheme.background
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    val pendingImport by vm.pendingImport.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.message.value = null }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = bg,
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp).offset(x = (-6).dp),
                        )
                        Text("Balance")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context).startScan()
                            .addOnSuccessListener { vm.onScanned(it.rawValue) }
                            .addOnFailureListener { vm.message.value = "Scanner unavailable: ${it.message}" }
                    }) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Scan QR")
                    }
                    IconButton(onClick = { showNewPerson = true }) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Add person")
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = bg, scrolledContainerColor = bg),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { quickAdd = QuickAdd.PickPerson },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New entry") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "summary") { SummaryCard(state.totals) }

            if (state.all.isNotEmpty()) {
                item(key = "search") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.height(4.dp))
                        SearchField(state.query, vm::setQuery, "Search people")
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PeopleFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = state.filter == f,
                                    onClick = { vm.setFilter(f) },
                                    label = { Text(f.label) },
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            when {
                state.loading -> Unit
                state.all.isEmpty() -> item(key = "empty") {
                    EmptyState(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "No one here yet",
                        message = "Tap New entry to record money you gave or got. Balances are calculated for you.",
                    )
                }
                state.visible.isEmpty() -> item(key = "no-match") {
                    EmptyState(Icons.Outlined.SearchOff, "No matches", "Try a different name or filter.")
                }
                else -> items(state.visible, key = { it.person.id }) { s ->
                    PersonRow(s, onClick = { onOpenPerson(s.person.id) }, modifier = Modifier.animateItem())
                }
            }
        }
    }

    when (val q = quickAdd) {
        QuickAdd.None -> Unit
        QuickAdd.PickPerson -> PersonPickerSheet(
            people = state.all,
            onDismiss = { quickAdd = QuickAdd.None },
            onPick = { quickAdd = QuickAdd.Entry(it.person.id, it.person.name, it.person.currency) },
            onCreate = { name ->
                scope.launch {
                    val id = vm.createPerson(name, null, state.defaultCurrency)
                    quickAdd = QuickAdd.Entry(id, name, state.defaultCurrency)
                }
            },
        )
        is QuickAdd.Entry -> EntryEditorSheet(
            personName = q.name,
            currency = Currencies.of(q.currency),
            initial = null,
            initialType = EntryType.GAVE,
            onDismiss = { quickAdd = QuickAdd.None },
            onSave = { type, amount, note, date ->
                vm.addEntry(q.personId, type, amount, note, date)
                quickAdd = QuickAdd.None
            },
        )
    }

    pendingImport?.let { shared ->
        val cur = com.balance.ledger.domain.Currencies.of(shared.currency)
        // Their gave is our got: net > 0 means we owe them.
        val net = shared.entries.sumOf { if (it.gave) it.amountMinor else -it.amountMinor }
        AlertDialog(
            onDismissRequest = { vm.pendingImport.value = null },
            title = { Text("Add ${shared.entries.size} entries from ${shared.senderName}?") },
            text = {
                Text(
                    when {
                        net > 0 -> "These entries say you owe ${shared.senderName} ${com.balance.ledger.domain.Money.format(net, cur)}."
                        net < 0 -> "These entries say ${shared.senderName} owes you ${com.balance.ledger.domain.Money.format(-net, cur)}."
                        else -> "These entries are all settled."
                    } + " They go to ${shared.senderName} (${cur.code}); entries you already have are skipped.",
                )
            },
            confirmButton = { TextButton(onClick = { vm.confirmImport(onOpenPerson) }) { Text("Add") } },
            dismissButton = { TextButton(onClick = { vm.pendingImport.value = null }) { Text("Cancel") } },
        )
    }

    if (showNewPerson) {
        PersonEditorDialog(
            initial = null,
            defaultCurrency = state.defaultCurrency,
            onDismiss = { showNewPerson = false },
            onSave = { name, phone, currency ->
                showNewPerson = false
                scope.launch {
                    val id = vm.createPerson(name, phone, currency)
                    onOpenPerson(id)
                }
            },
        )
    }
}

@Composable
private fun SummaryCard(totals: List<CurrencyTotal>) {
    val ledger = BalanceTheme.ledger
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                SummaryCell(
                    label = "You'll get",
                    values = totals.map { Money.format(it.receive, it.currency) },
                    color = ledger.positive,
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SummaryCell(
                    label = "You'll give",
                    values = totals.map { Money.format(it.pay, it.currency) },
                    color = ledger.negative,
                    modifier = Modifier.weight(1f),
                )
            }
            val nets = totals.map { it.currency to (it.receive - it.pay) }
            if (nets.any { it.second != 0L }) {
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Net",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        nets.joinToString("  ·  ") { (c, n) -> Money.format(n, c, showPlus = true) },
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = balanceColor(nets.sumOf { it.second }.coerceIn(-1, 1)),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCell(label: String, values: List<String>, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        values.forEach {
            Text(
                it,
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PersonRow(s: PersonSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val currency = Currencies.of(s.person.currency)
    val color = balanceColor(s.balance)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.person.name)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = s.lastActivity?.let { "${Dates.friendly(it)} · ${s.entryCount} ${if (s.entryCount == 1) "entry" else "entries"}" }
                        ?: "No entries yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Money.format(s.balance.absoluteValue, currency),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = color,
                )
                Text(balanceShortLabel(s.balance), style = MaterialTheme.typography.labelSmall, color = color)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonPickerSheet(
    people: List<PersonSummary>,
    onDismiss: () -> Unit,
    onPick: (PersonSummary) -> Unit,
    onCreate: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, people) {
        people.filter { query.isBlank() || it.person.name.contains(query.trim(), ignoreCase = true) }
    }
    val exactMatch = people.any { it.person.name.equals(query.trim(), ignoreCase = true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxHeight(0.85f).padding(horizontal = 20.dp).imePadding()) {
            Text("Who is it with?", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            SearchField(query, { query = it }, "Search or type a new name")
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (query.isNotBlank() && !exactMatch) {
                    item(key = "create") {
                        ListItem(
                            headlineContent = { Text("Add “${query.trim()}”") },
                            supportingContent = { Text("Create a new person") },
                            leadingContent = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.clipToRounded().clickableRow { onCreate(query.trim()) },
                        )
                    }
                }
                items(filtered, key = { it.person.id }) { s ->
                    ListItem(
                        headlineContent = { Text(s.person.name) },
                        supportingContent = {
                            Text(
                                "${balanceShortLabel(s.balance)} ${if (s.balance != 0L) Money.format(s.balance.absoluteValue, Currencies.of(s.person.currency)) else ""}".trim(),
                                color = balanceColor(s.balance),
                            )
                        },
                        leadingContent = { Avatar(s.person.name, 40.dp) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.clipToRounded().clickableRow { onPick(s) },
                    )
                }
                if (people.isEmpty() && query.isBlank()) {
                    item(key = "hint") {
                        Text(
                            "Type a name above to add your first person.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
            }
        }
    }
}
