package com.balance.ledger.ui.expenses

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.foundation.background
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.balance.ledger.data.BankTxn
import com.balance.ledger.domain.BankSms
import com.balance.ledger.domain.TxnKind
import com.balance.ledger.domain.Currencies
import com.balance.ledger.domain.Money
import com.balance.ledger.ui.components.Avatar
import com.balance.ledger.ui.components.EmptyState
import com.balance.ledger.ui.theme.BalanceTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val NPR = Currencies.of("NPR")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(vm: ExpensesViewModel = viewModel(factory = ExpensesViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<BankTxn?>(null) }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bg = MaterialTheme.colorScheme.background
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }

    // New bank SMS arrive while the app is closed: pick them up whenever the screen is shown.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.message.value = null } }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            LargeTopAppBar(
                title = { Text("Expenses") },
                actions = { if (scanning) CircularProgressIndicator(Modifier.padding(end = 16.dp).size(22.dp), strokeWidth = 2.dp) },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = bg, scrolledContainerColor = bg),
            )
        },
    ) { padding ->
        if (!state.loading && !state.hasPermission) {
            PermissionCard(Modifier.padding(padding)) { permission.launch(Manifest.permission.READ_SMS) }
            return@Scaffold
        }
        val shown = remember(state.txns, state.kinds, filter) {
            val want = filter.kinds; state.txns.filter { want == null || state.kinds[it.id] in want }
        }
        val byDay = remember(shown) {
            shown.groupBy { Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).toLocalDate() }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { Summary(state, vm::setMonth) }
            item {
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.forEach { f ->
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) }, shape = RoundedCornerShape(18.dp))
                    }
                }
            }
            if (shown.isEmpty() && state.txns.isNotEmpty()) {
                item { Text("Nothing here for ${filter.label.lowercase()}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp, 24.dp)) }
            }
            if (state.txns.isEmpty()) {
                item { EmptyState(Icons.Outlined.ReceiptLong, "No transactions", "Bank SMS for ${state.month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} will show up here.") }
            }
            byDay.forEach { (day, list) ->
                item(key = "d$day") {
                    Text(dayLabel(day).uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp))
                }
                items(list, key = { it.id }) { t -> TxnRow(t, state.kinds[t.id]) { selected = t } }
            }
            if (state.hiddenCount > 0) {
                item {
                    TextButton(onClick = vm::showHidden, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Text("Show ${state.hiddenCount} hidden")
                    }
                }
            }
        }
    }

    selected?.let { t ->
        TxnSheet(
            t = t,
            people = state.people,
            onDismiss = { selected = null },
            onAddToPerson = { p -> vm.addToPerson(t, p); selected = null },
            onHide = {
                vm.hide(t); selected = null
                scope.launch {
                    if (snackbar.showSnackbar("Hidden", actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.undoHide(t)
                }
            },
        )
    }
}

@Composable
private fun PermissionCard(modifier: Modifier, onAllow: () -> Unit) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.Sms, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("Track spending from bank SMS", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Balance reads alerts from your bank (Nabil, Siddhartha, Prabhu and others) to list what you spent and received. " +
                "Personal messages are never read, and nothing leaves your phone. Only the amount, date, bank and remark are saved.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAllow, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("Allow SMS access") }
        Spacer(Modifier.height(8.dp))
        Text(
            "If Android blocks it: App info → ⋮ → Allow restricted settings, then try again.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class Filter(val label: String, val kinds: Set<TxnKind>?) {
    All("All", null),
    Spent("Spent", setOf(TxnKind.SPEND)),
    Received("Received", setOf(TxnKind.INCOME)),
    Moved("Moved", setOf(TxnKind.TRANSFER, TxnKind.WALLET)),
}

@Composable
private fun Summary(state: ExpensesUiState, onMonth: (YearMonth) -> Unit) {
    val ledger = BalanceTheme.ledger
    val months = state.months
    val i = months.indexOf(state.month)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spent in " + state.month.format(DateTimeFormatter.ofPattern("MMMM")), style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.weight(1f))
            IconButton(onClick = { onMonth(months[i + 1]) }, enabled = i in 0 until months.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
            IconButton(onClick = { onMonth(months[i - 1]) }, enabled = i > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
        }
        Text(Money.format(state.spent, NPR), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(buildAnnotatedString {
                append("Received "); withStyle(SpanStyle(color = ledger.positive, fontWeight = FontWeight.Medium)) { append(Money.format(state.received, NPR)) }
            }, style = MaterialTheme.typography.bodyMedium, color = muted)
            if (state.moved > 0) Text(buildAnnotatedString {
                append("Moved "); withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)) { append(Money.format(state.moved, NPR)) }
            }, style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        DailyBars(state, Modifier.padding(top = 20.dp))
    }
}

/** One bar per day of the month: height = money spent that day. */
@Composable
private fun DailyBars(state: ExpensesUiState, modifier: Modifier) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val perDay = remember(state.txns, state.kinds) {
        state.txns.filter { state.kinds[it.id] == TxnKind.SPEND }
            .groupBy { Instant.ofEpochMilli(it.at).atZone(zone).dayOfMonth }
            .mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    }
    val max = (perDay.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val days = state.month.lengthOfMonth()
    val empty = MaterialTheme.colorScheme.surfaceContainerHigh
    val bar = MaterialTheme.colorScheme.outline
    val now = MaterialTheme.colorScheme.primary
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (d in 1..days) {
                val v = perDay[d] ?: 0L
                val isToday = state.month.atDay(d) == today
                Box(
                    Modifier.weight(1f).fillMaxHeight(fraction = (v.toFloat() / max).coerceAtLeast(0.05f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isToday) now else if (v > 0) bar else empty),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Text("1", style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.weight(1f))
            Text("$days", style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
}

@Composable
private fun TxnRow(t: BankTxn, kind: TxnKind?, onClick: () -> Unit) {
    val ledger = BalanceTheme.ledger
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .then(Modifier.padding(0.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val moved = kind == TxnKind.TRANSFER || kind == TxnKind.WALLET
                Surface(shape = CircleShape, color = if (moved) MaterialTheme.colorScheme.surfaceContainerHigh else if (t.credit) ledger.positiveContainer else ledger.negativeContainer, modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (moved) Icons.Filled.SwapHoriz else if (t.credit) Icons.Filled.SouthWest else Icons.Filled.NorthEast, null,
                            tint = if (moved) MaterialTheme.colorScheme.onSurfaceVariant else if (t.credit) ledger.positive else ledger.negative, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(BankSms.label(t.remarks, t.credit), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (kind) {
                        TxnKind.TRANSFER -> KindTag("Transfer")
                        TxnKind.WALLET -> KindTag("Wallet")
                        else -> {}
                    }
                    Text("${t.bank} · ${time(t.at)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                (if (t.credit) "+" else "−") + Money.format(t.amountMinor, NPR),
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    kind == TxnKind.TRANSFER || kind == TxnKind.WALLET -> MaterialTheme.colorScheme.onSurfaceVariant
                    t.credit -> ledger.positive
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TxnSheet(t: BankTxn, people: List<com.balance.ledger.data.Person>, onDismiss: () -> Unit, onAddToPerson: (com.balance.ledger.data.Person) -> Unit, onHide: () -> Unit) {
    var pickPerson by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text((if (t.credit) "Received " else "Spent ") + Money.format(t.amountMinor, NPR), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text("${BankSms.label(t.remarks, t.credit)} · ${t.bank} · ${dayLabel(Instant.ofEpochMilli(t.at).atZone(ZoneId.systemDefault()).toLocalDate())} ${time(t.at)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (t.remarks.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Bank remark: ${t.remarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))
            Button(onClick = { pickPerson = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (t.credit) "Add to a person · they paid you" else "Add to a person · you gave")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onHide, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text("Hide (e.g. transfer between my accounts)")
            }
        }
    }
    if (pickPerson) {
        AlertDialog(
            onDismissRequest = { pickPerson = false },
            title = { Text("Add to which person?") },
            text = {
                if (people.isEmpty()) Text("Add people from the Balance tab first.")
                else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(people, key = { it.id }) { p ->
                        ListItem(
                            headlineContent = { Text(p.name) },
                            supportingContent = if (p.currency != "NPR") ({ Text("Uses ${p.currency}; amount is in NPR") }) else null,
                            leadingContent = { Avatar(p.name, 36.dp) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { pickPerson = false; onAddToPerson(p) },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickPerson = false }) { Text("Cancel") } },
        )
    }
}

private fun time(at: Long) = DateTimeFormatter.ofPattern("h:mm a").format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

private fun dayLabel(d: LocalDate): String = when (d) {
    LocalDate.now() -> "Today"
    LocalDate.now().minusDays(1) -> "Yesterday"
    else -> d.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
}

@Composable
private fun KindTag(text: String) {
    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.padding(end = 6.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
    }
}
