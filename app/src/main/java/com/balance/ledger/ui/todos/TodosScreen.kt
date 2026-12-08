package com.balance.ledger.ui.todos

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.balance.ledger.data.Person
import com.balance.ledger.data.Todo
import com.balance.ledger.data.TodoItem
import com.balance.ledger.ui.components.Avatar
import com.balance.ledger.ui.components.EmptyState
import com.balance.ledger.ui.components.SectionLabel
import com.balance.ledger.util.Dates
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class TodoEditor(val todo: Todo?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodosScreen(
    onOpenPerson: (Long) -> Unit,
    vm: TodosViewModel = viewModel(factory = TodosViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editor by remember { mutableStateOf<TodoEditor?>(null) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bg = MaterialTheme.colorScheme.background

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            LargeTopAppBar(
                title = { Text("To-dos") },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = bg, scrolledContainerColor = bg),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editor = TodoEditor(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Filled.Add, contentDescription = "Add to-do") }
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!state.loading && state.pending.isEmpty() && state.done.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        Icons.Outlined.TaskAlt,
                        "Nothing to do",
                        "Add reminders like “Collect Rs 3000 from Devendra” and link them to a person.",
                    )
                }
            }
            if (!state.loading && state.pending.isEmpty() && state.done.isNotEmpty()) {
                item(key = "all-done") {
                    Text(
                        "All caught up 🎉",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp),
                    )
                }
            }
            items(state.pending, key = { it.todo.id }) { item ->
                TodoRow(item, vm::toggle, { editor = TodoEditor(item.todo) }, onOpenPerson, Modifier.animateItem())
            }
            if (state.done.isNotEmpty()) {
                item(key = "done-header") {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showDone = !showDone },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel("Completed (${state.done.size})", Modifier.weight(1f))
                        Icon(
                            if (showDone) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                        )
                    }
                }
                if (showDone) {
                    items(state.done, key = { it.todo.id }) { item ->
                        TodoRow(item, vm::toggle, { editor = TodoEditor(item.todo) }, onOpenPerson, Modifier.animateItem())
                    }
                }
            }
        }
    }

    editor?.let { ed ->
        TodoEditorSheet(
            initial = ed.todo,
            people = state.people,
            onDismiss = { editor = null },
            onSave = { title, description, personId, due, remindAt ->
                vm.save(ed.todo, title, description, personId, due, remindAt)
                editor = null
            },
            onDelete = ed.todo?.let { todo ->
                {
                    editor = null
                    vm.delete(todo)
                    scope.launch {
                        val r = snackbar.showSnackbar("To-do deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) vm.restore(todo)
                    }
                }
            },
        )
    }
}

@Composable
private fun TodoRow(
    item: TodoItem,
    onToggle: (Todo) -> Unit,
    onClick: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todo = item.todo
    val today = LocalDate.now()
    val overdue = !todo.done && todo.dueDate != null && todo.dueDate.isBefore(today)
    val checkColor by animateColorAsState(
        if (todo.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "check",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onToggle(todo) }) {
                Icon(
                    if (todo.done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (todo.done) "Mark not done" else "Mark done",
                    tint = checkColor,
                )
            }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    todo.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (todo.done) TextDecoration.LineThrough else null,
                    color = if (todo.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val ringing = todo.remindAt?.takeIf { !todo.done && it > System.currentTimeMillis() }
                if (item.personName != null || todo.dueDate != null || ringing != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.personName != null && todo.personId != null) {
                            MetaLabel(Icons.Outlined.Person, item.personName, MaterialTheme.colorScheme.primary) {
                                onOpenPerson(todo.personId)
                            }
                        }
                        ringing?.let { MetaLabel(Icons.Outlined.Alarm, reminderLabel(it), MaterialTheme.colorScheme.primary) }
                        todo.dueDate?.let { due ->
                            MetaLabel(
                                Icons.Outlined.Event,
                                if (overdue) "Overdue · ${Dates.friendly(due)}" else Dates.friendly(due),
                                if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = if (onClick != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoEditorSheet(
    initial: Todo?,
    people: List<Person>,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, personId: Long?, due: LocalDate?, remindAt: Long?) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var description by rememberSaveable { mutableStateOf(initial?.description ?: "") }
    var personId by rememberSaveable { mutableStateOf(initial?.personId) }
    var due by rememberSaveable(stateSaver = Dates.NullableLocalDateSaver) { mutableStateOf(initial?.dueDate) }
    var remindTime by rememberSaveable {
        mutableStateOf(initial?.remindAt?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toSecondOfDay() })
    }
    var pickTime by remember { mutableStateOf(false) }
    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    var pickDate by remember { mutableStateOf(false) }
    var pickPerson by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val personName = people.firstOrNull { it.id == personId }?.name

    LaunchedEffect(Unit) { if (initial == null) focus.requestFocus() }

    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 20.dp),
        ) {
            Text(if (initial == null) "New to-do" else "Edit to-do", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text("Title") },
                placeholder = { Text("What needs doing?") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Description (optional)") },
                placeholder = { Text("Details, amounts, steps…") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 3,
                maxLines = 8,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InputChip(
                    selected = personId != null,
                    onClick = { pickPerson = true },
                    label = { Text(personName ?: "Link person") },
                    leadingIcon = { Icon(Icons.Outlined.Person, null, Modifier.size(18.dp)) },
                    trailingIcon = if (personId != null) {
                        { Icon(Icons.Outlined.Close, "Remove person", Modifier.size(18.dp).clickable { personId = null }) }
                    } else null,
                )
                InputChip(
                    selected = due != null,
                    onClick = { pickDate = true },
                    label = { Text(due?.let { Dates.friendly(it) } ?: "Due date") },
                    leadingIcon = { Icon(Icons.Outlined.Event, null, Modifier.size(18.dp)) },
                    trailingIcon = if (due != null) {
                        { Icon(Icons.Outlined.Close, "Clear date", Modifier.size(18.dp).clickable { due = null }) }
                    } else null,
                )
            }
            Spacer(Modifier.height(8.dp))
            val remindAt = remindTime?.let { reminderMillis(due, it) }
            InputChip(
                selected = remindTime != null,
                onClick = {
                    if (android.os.Build.VERSION.SDK_INT >= 33) notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    pickTime = true
                },
                label = { Text(remindAt?.let { "Rings " + reminderLabel(it) } ?: "Remind me") },
                leadingIcon = { Icon(Icons.Outlined.Alarm, null, Modifier.size(18.dp)) },
                trailingIcon = if (remindTime != null) {
                    { Icon(Icons.Outlined.Close, "Remove reminder", Modifier.size(18.dp).clickable { remindTime = null }) }
                } else null,
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = { closeThen(onDelete) },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Outlined.Delete, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Button(
                    onClick = { closeThen { onSave(title, description, personId, due, remindTime?.let { reminderMillis(due, it) }) } },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Save", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    if (pickDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerMillis(due ?: LocalDate.now()))
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { due = Dates.fromPickerMillis(it) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = st) }
    }

    if (pickTime) {
        val now = java.time.LocalTime.now().plusMinutes(5)
        val start = remindTime?.let { java.time.LocalTime.ofSecondOfDay(it.toLong()) } ?: now
        val st = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text(if (due != null) "Ring on ${Dates.friendly(due!!)} at" else "Ring at") },
            text = { TimePicker(state = st) },
            confirmButton = {
                TextButton(onClick = {
                    remindTime = st.hour * 3600 + st.minute * 60
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        )
    }

    if (pickPerson) {
        AlertDialog(
            onDismissRequest = { pickPerson = false },
            title = { Text("Link a person") },
            text = {
                if (people.isEmpty()) {
                    Text("Add people from the Balance tab first.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(people, key = { it.id }) { p ->
                            ListItem(
                                headlineContent = { Text(p.name) },
                                leadingContent = { Avatar(p.name, 36.dp) },
                                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                    personId = p.id
                                    pickPerson = false
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickPerson = false }) { Text("Close") } },
        )
    }
}

/**
 * The moment a reminder rings: the due date at that time; without a due date, today
 * (or tomorrow if that time has already passed today).
 */
internal fun reminderMillis(due: LocalDate?, secondOfDay: Int): Long {
    val zone = java.time.ZoneId.systemDefault()
    val time = java.time.LocalTime.ofSecondOfDay(secondOfDay.toLong())
    var at = (due ?: LocalDate.now()).atTime(time).atZone(zone)
    if (due == null && at.toInstant().toEpochMilli() <= System.currentTimeMillis()) at = at.plusDays(1)
    return at.toInstant().toEpochMilli()
}

private fun reminderLabel(millis: Long): String {
    val at = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    val time = java.time.format.DateTimeFormatter.ofPattern("h:mm a").format(at)
    return if (at.toLocalDate() == LocalDate.now()) time else "${Dates.friendly(at.toLocalDate())} $time"
}
