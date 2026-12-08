package com.balance.ledger.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.LedgerRepository
import com.balance.ledger.data.Person
import com.balance.ledger.data.SettingsRepository
import com.balance.ledger.domain.AppCurrency
import com.balance.ledger.domain.Currencies
import com.balance.ledger.domain.Money
import com.balance.ledger.domain.ShareCode
import com.balance.ledger.domain.SharedEntry
import com.balance.ledger.domain.SharedLedger
import com.balance.ledger.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.absoluteValue

data class LedgerRow(val entry: Entry, val runningBalance: Long)

data class PersonUiState(
    val loading: Boolean = true,
    val person: Person? = null,
    val currency: AppCurrency = Currencies.of(SettingsRepository.DEFAULT_CURRENCY),
    val balance: Long = 0,
    val totalGave: Long = 0,
    val totalGot: Long = 0,
    /** Newest first. */
    val rows: List<LedgerRow> = emptyList(),
)

class PersonViewModel(
    private val personId: Long,
    private val ledger: LedgerRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    val myName: StateFlow<String> = settings.myName.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    fun setMyName(name: String) { viewModelScope.launch { settings.setMyName(name) } }

    /** QR text with every entry for this person, signed with [senderName]. */
    fun shareCode(senderName: String): String {
        val s = state.value
        return ShareCode.encode(
            SharedLedger(
                senderName = senderName.trim(),
                currency = s.currency.code,
                entries = s.rows.asReversed().map { SharedEntry(it.entry.date, it.entry.type == EntryType.GAVE, it.entry.amountMinor, it.entry.note) },
            ),
        )
    }

    val state: StateFlow<PersonUiState> = combine(ledger.person(personId), ledger.entries(personId)) { person, entries ->
        var running = 0L
        var gave = 0L
        var got = 0L
        val rows = entries.map { e ->
            if (e.type == EntryType.GAVE) {
                running += e.amountMinor
                gave += e.amountMinor
            } else {
                running -= e.amountMinor
                got += e.amountMinor
            }
            LedgerRow(e, running)
        }.reversed()
        PersonUiState(
            loading = false,
            person = person,
            currency = Currencies.of(person?.currency ?: SettingsRepository.DEFAULT_CURRENCY),
            balance = running,
            totalGave = gave,
            totalGot = got,
            rows = rows,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PersonUiState())

    fun saveEntry(existing: Entry?, type: EntryType, amountMinor: Long, note: String, date: LocalDate) {
        viewModelScope.launch {
            val base = existing ?: Entry(personId = personId, type = type, amountMinor = amountMinor, date = date)
            ledger.saveEntry(base.copy(type = type, amountMinor = amountMinor, note = note, date = date))
        }
    }

    fun deleteEntry(entry: Entry) {
        viewModelScope.launch { ledger.deleteEntry(entry) }
    }

    fun restoreEntry(entry: Entry) {
        viewModelScope.launch { ledger.saveEntry(entry) }
    }

    /** Records a payment that clears [amountMinor] of the balance (all of it by default). */
    fun settleUp(amountMinor: Long = state.value.balance.absoluteValue) {
        val balance = state.value.balance
        if (balance == 0L || amountMinor <= 0L) return
        val amount = amountMinor.coerceAtMost(balance.absoluteValue)
        viewModelScope.launch {
            ledger.saveEntry(
                Entry(
                    personId = personId,
                    type = if (balance > 0) EntryType.GOT else EntryType.GAVE,
                    amountMinor = amount,
                    note = if (amount == balance.absoluteValue) "Settled up" else "Paid back part",
                    date = LocalDate.now(),
                ),
            )
        }
    }

    fun updatePerson(name: String, phone: String?, currency: String) {
        val p = state.value.person ?: return
        viewModelScope.launch { ledger.updatePerson(p.copy(name = name, phone = phone, currency = currency)) }
    }

    fun deletePerson() {
        val p = state.value.person ?: return
        viewModelScope.launch { ledger.deletePerson(p) }
    }

    fun reminder(): String {
        val s = state.value
        val p = s.person ?: return ""
        return "Hi ${p.name}, just a friendly reminder: ${Money.format(s.balance.absoluteValue, s.currency)} is still pending between us. Thanks!"
    }

    fun statement(): String {
        val s = state.value
        val p = s.person ?: return ""
        val c = s.currency
        val headline = when {
            s.balance > 0 -> "${p.name} owes you ${Money.format(s.balance, c)}"
            s.balance < 0 -> "You owe ${p.name} ${Money.format(-s.balance, c)}"
            else -> "All settled up with ${p.name}"
        }
        return buildString {
            appendLine("Statement · ${p.name}")
            appendLine(headline)
            appendLine("────────────────")
            s.rows.asReversed().forEach { r ->
                val e = r.entry
                val verb = if (e.type == EntryType.GAVE) "Gave" else "Got"
                append("${Dates.full(e.date)}  $verb ${Money.format(e.amountMinor, c)}")
                if (e.note.isNotBlank()) append("  (${e.note})")
                appendLine()
            }
            appendLine("────────────────")
            appendLine("Total given: ${Money.format(s.totalGave, c)}")
            appendLine("Total received: ${Money.format(s.totalGot, c)}")
            append("Balance: ${Money.format(s.balance, c)}")
        }
    }

    companion object {
        const val ARG_ID = "id"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BalanceApp
                val id = requireNotNull(createSavedStateHandle().get<Long>(ARG_ID))
                PersonViewModel(id, app.container.ledger, app.container.settings)
            }
        }
    }
}
