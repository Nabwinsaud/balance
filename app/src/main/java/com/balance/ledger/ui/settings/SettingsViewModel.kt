package com.balance.ledger.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.Intent
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.Backup
import com.balance.ledger.domain.CsvParse
import java.io.File
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.LedgerRepository
import com.balance.ledger.data.SettingsRepository
import com.balance.ledger.data.ReminderSound
import com.balance.ledger.data.ThemeMode
import com.balance.ledger.domain.Currencies
import com.balance.ledger.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val defaultCurrency: String = SettingsRepository.DEFAULT_CURRENCY,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reminderSound: ReminderSound = ReminderSound.ALARM,
    val appLock: Boolean = false,
)

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val ledger: LedgerRepository,
    private val resolver: ContentResolver,
    private val app: BalanceApp,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(settings.defaultCurrency, settings.themeMode, settings.reminderSound, settings.appLock) { c, t, r, l ->
        SettingsUiState(c, t, r, l)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setCurrency(code: String) = viewModelScope.launch { settings.setDefaultCurrency(code) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setThemeMode(mode) }
    fun setAppLock(on: Boolean) = viewModelScope.launch { settings.setAppLock(on) }
    fun say(text: String) { _message.value = text }
    fun setReminderSound(sound: ReminderSound) = viewModelScope.launch { settings.setReminderSound(sound) }
    fun messageShown() { _message.value = null }

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val rows = ledger.exportRows()
                resolver.openOutputStream(uri)?.bufferedWriter()?.use { w ->
                    w.write("date,person,type,amount,currency,note\n")
                    rows.forEach { r ->
                        val e = r.entry
                        val amount = Money.toInput(e.amountMinor, Currencies.of(r.currency))
                        val type = if (e.type == EntryType.GAVE) "gave" else "got"
                        w.write("${e.date},${csv(r.personName)},$type,$amount,${r.currency},${csv(e.note)}\n")
                    }
                } ?: error("Could not open file")
                rows.size
            }
        }
        _message.value = result.fold({ "Exported $it entries" }, { "Export failed: ${it.message}" })
    }

    fun backup(uri: Uri) = viewModelScope.launch {
        val result = runCatching { withContext(Dispatchers.IO) { Backup.write(app, app.container, uri) } }
        _message.value = result.fold({ "Backup saved" }, { "Backup failed: ${it.message}" })
    }

    /** A validated backup waiting for the user to confirm the restore. */
    private val _pendingRestore = MutableStateFlow<File?>(null)
    val pendingRestore: StateFlow<File?> = _pendingRestore.asStateFlow()

    /** A parsed CSV export waiting for the user to confirm adding it. */
    private val _pendingCsv = MutableStateFlow<CsvParse?>(null)
    val pendingCsv: StateFlow<CsvParse?> = _pendingCsv.asStateFlow()

    fun pickRestore(uri: Uri) = viewModelScope.launch {
        runCatching { withContext(Dispatchers.IO) { Backup.inspect(app, uri) } }
            .onSuccess {
                when (it) {
                    is Backup.Picked.Database -> _pendingRestore.value = it.file
                    is Backup.Picked.Csv -> _pendingCsv.value = it.parse
                }
            }
            .onFailure { _message.value = it.message ?: "Couldn't read that file" }
    }

    fun cancelCsv() { _pendingCsv.value = null }

    fun confirmCsv() = viewModelScope.launch {
        val parse = _pendingCsv.value ?: return@launch
        _pendingCsv.value = null
        runCatching { withContext(Dispatchers.IO) { ledger.importCsv(parse.rows) } }
            .onSuccess { (added, skipped) ->
                _message.value = when {
                    added == 0 -> "Nothing new: all ${parse.rows.size} entries are already in Balance"
                    skipped > 0 -> "Added $added entries · $skipped were already there"
                    else -> "Added $added entries"
                }
            }
            .onFailure { _message.value = "Import failed, nothing was changed: ${it.message}" }
    }

    fun cancelRestore() {
        _pendingRestore.value?.delete()
        _pendingRestore.value = null
    }

    fun confirmRestore() = viewModelScope.launch {
        val file = _pendingRestore.value ?: return@launch
        _pendingRestore.value = null
        val result = runCatching { withContext(Dispatchers.IO) { Backup.restore(app, app.container, file) } }
        result.onFailure { _message.value = "Restore failed: ${it.message}" }
        result.onSuccess {
            // The database connection is closed; restart so everything reopens on the restored file.
            app.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                app.startActivity(it)
            }
            Runtime.getRuntime().exit(0)
        }
    }

    private fun csv(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\"" else value

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BalanceApp
                SettingsViewModel(app.container.settings, app.container.ledger, app.container.contentResolver, app)
            }
        }
    }
}
