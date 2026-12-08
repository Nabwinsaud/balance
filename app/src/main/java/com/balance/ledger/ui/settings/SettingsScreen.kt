package com.balance.ledger.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.balance.ledger.data.ReminderSound
import com.balance.ledger.data.ThemeMode
import com.balance.ledger.domain.Currencies
import com.balance.ledger.ui.components.CurrencyPickerDialog
import com.balance.ledger.ui.components.SectionLabel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var pickCurrency by remember { mutableStateOf(false) }
    var pickTheme by remember { mutableStateOf(false) }
    var pickSound by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bg = MaterialTheme.colorScheme.background
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(vm::exportCsv)
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let(vm::backup)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::pickRestore)
    }
    val pendingRestore by vm.pendingRestore.collectAsStateWithLifecycle()
    val pendingCsv by vm.pendingCsv.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }

    val currency = Currencies.of(state.defaultCurrency)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            LargeTopAppBar(
                title = { Text("Settings") },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = bg, scrolledContainerColor = bg),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item { SectionLabel("Preferences") }
            item {
                SettingsGroup {
                    SettingRow(Icons.Outlined.Payments, "Default currency", "${currency.symbol} · ${currency.name}") { pickCurrency = true }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingRow(Icons.Outlined.DarkMode, "Theme", state.themeMode.label()) { pickTheme = true }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingRow(Icons.Outlined.Alarm, "Reminder sound", "${state.reminderSound.label} · rings until you stop it") { pickSound = true }
                }
            }
            item { SectionLabel("Security") }
            item {
                val activity = androidx.compose.ui.platform.LocalContext.current as androidx.fragment.app.FragmentActivity
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("App lock") },
                        supportingContent = { Text("Fingerprint, face or phone PIN to open Balance. Also hides it in Recents and blocks screenshots.") },
                        leadingContent = { Icon(Icons.Outlined.Fingerprint, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = { Switch(checked = state.appLock, onCheckedChange = null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.clickable {
                            val turnOn = !state.appLock
                            if (turnOn && !com.balance.ledger.util.AppLock.available(activity)) {
                                vm.say("Set up a fingerprint or screen lock in phone Settings first")
                            } else {
                                // Confirm it's really you, both to turn on and to turn off.
                                com.balance.ledger.util.AppLock.prompt(
                                    activity,
                                    if (turnOn) "Turn on App lock" else "Turn off App lock",
                                    onSuccess = { vm.setAppLock(turnOn) },
                                )
                            }
                        },
                    )
                }
            }
            item { SectionLabel("Data") }
            item {
                SettingsGroup {
                    SettingRow(Icons.Outlined.Backup, "Back up", "Save all people, entries and to-dos to a file") {
                        backupLauncher.launch("balance-backup-${LocalDate.now()}.db")
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingRow(Icons.Outlined.Restore, "Restore", "From a backup (.db) or a CSV export") {
                        restoreLauncher.launch(arrayOf("*/*"))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingRow(Icons.Outlined.FileDownload, "Export to CSV", "Save every entry as a spreadsheet file") {
                        exportLauncher.launch("balance-${LocalDate.now()}.csv")
                    }
                }
            }
            item { SectionLabel("About") }
            item {
                SettingsGroup {
                    SettingRow(Icons.Outlined.Info, "Balance ${com.balance.ledger.BuildConfig.VERSION_NAME}", "Your data stays on this phone. Use Back up to keep a copy.", null)
                }
            }
        }
    }

    pendingCsv?.let { csv ->
        val people = csv.rows.map { it.person }.distinct()
        AlertDialog(
            onDismissRequest = vm::cancelCsv,
            title = { Text("Add ${csv.rows.size} entries from this CSV?") },
            text = {
                Text(
                    "For ${people.take(3).joinToString()}${if (people.size > 3) " and ${people.size - 3} more" else ""}. " +
                        "Your current data stays as it is; entries already in Balance are skipped." +
                        (if (csv.badLines > 0) "\n\n${csv.badLines} line(s) couldn't be read and will be left out." else "") +
                        "\n\nCSV files don't include to-dos.",
                )
            },
            confirmButton = { TextButton(onClick = { vm.confirmCsv() }) { Text("Add") } },
            dismissButton = { TextButton(onClick = vm::cancelCsv) { Text("Cancel") } },
        )
    }

    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = vm::cancelRestore,
            title = { Text("Restore this backup?") },
            text = { Text("All current people, entries and to-dos will be replaced by the backup. A copy of your current data is kept on the phone first. Balance will restart.") },
            confirmButton = { TextButton(onClick = { vm.confirmRestore() }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = vm::cancelRestore) { Text("Cancel") } },
        )
    }

    if (pickCurrency) {
        CurrencyPickerDialog(state.defaultCurrency, onDismiss = { pickCurrency = false }) {
            vm.setCurrency(it.code)
            pickCurrency = false
        }
    }

    if (pickSound) {
        val context = androidx.compose.ui.platform.LocalContext.current
        var playing by remember { mutableStateOf<android.media.Ringtone?>(null) }
        var previewKey by remember { mutableStateOf(0) }
        fun preview(sound: ReminderSound) {
            playing?.stop()
            playing = previewRingtone(context, sound)?.also { it.play() }
            previewKey++
        }
        // Stop the preview after a few seconds, and whenever the dialog closes.
        LaunchedEffect(previewKey) {
            kotlinx.coroutines.delay(4_000)
            playing?.stop()
        }
        DisposableEffect(Unit) { onDispose { playing?.stop() } }
        AlertDialog(
            onDismissRequest = { pickSound = false },
            title = { Text("Reminder sound") },
            text = {
                Column {
                    Text("Tap to hear it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    ReminderSound.entries.forEach { sound ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { vm.setReminderSound(sound); preview(sound) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = state.reminderSound == sound, onClick = { vm.setReminderSound(sound); preview(sound) })
                            Text(sound.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.Outlined.VolumeUp, contentDescription = "Play ${sound.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickSound = false }) { Text("Done") } },
        )
    }

    if (pickTheme) {
        AlertDialog(
            onDismissRequest = { pickTheme = false },
            title = { Text("Theme") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { vm.setTheme(mode); pickTheme = false }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = state.themeMode == mode, onClick = { vm.setTheme(mode); pickTheme = false })
                            Text(mode.label(), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickTheme = false }) { Text("Close") } },
        )
    }
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> "Follow system"
    ThemeMode.DARK -> "Dark"
    ThemeMode.LIGHT -> "Light"
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(content = content)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

/** The phone's default sound for this choice, played on the alarm stream like the real reminder. */
private fun previewRingtone(context: android.content.Context, sound: ReminderSound): android.media.Ringtone? {
    val type = when (sound) {
        ReminderSound.ALARM -> android.media.RingtoneManager.TYPE_ALARM
        ReminderSound.RINGTONE -> android.media.RingtoneManager.TYPE_RINGTONE
        ReminderSound.NOTIFICATION -> android.media.RingtoneManager.TYPE_NOTIFICATION
    }
    return android.media.RingtoneManager.getRingtone(context, android.media.RingtoneManager.getDefaultUri(type))?.apply {
        audioAttributes = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build()
    }
}
