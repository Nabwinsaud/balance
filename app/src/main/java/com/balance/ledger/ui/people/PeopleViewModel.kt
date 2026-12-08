package com.balance.ledger.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.LedgerRepository
import com.balance.ledger.data.PersonSummary
import com.balance.ledger.data.SettingsRepository
import com.balance.ledger.domain.AppCurrency
import com.balance.ledger.domain.Currencies
import com.balance.ledger.domain.ShareCode
import com.balance.ledger.domain.SharedLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class PeopleFilter(val label: String) { ALL("All"), OWE_ME("Owe me"), I_OWE("I owe"), SETTLED("Settled") }

data class CurrencyTotal(val currency: AppCurrency, val receive: Long, val pay: Long)

data class PeopleUiState(
    val loading: Boolean = true,
    val all: List<PersonSummary> = emptyList(),
    val visible: List<PersonSummary> = emptyList(),
    val totals: List<CurrencyTotal> = emptyList(),
    val query: String = "",
    val filter: PeopleFilter = PeopleFilter.ALL,
    val defaultCurrency: String = SettingsRepository.DEFAULT_CURRENCY,
)

class PeopleViewModel(
    private val ledger: LedgerRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(PeopleFilter.ALL)

    val state: StateFlow<PeopleUiState> = combine(
        ledger.summaries(), query, filter, settings.defaultCurrency,
    ) { people, q, f, defaultCode ->
        val visible = people.filter { s ->
            val matchesQuery = q.isBlank() || s.person.name.contains(q.trim(), ignoreCase = true)
            val matchesFilter = when (f) {
                PeopleFilter.ALL -> true
                PeopleFilter.OWE_ME -> s.balance > 0
                PeopleFilter.I_OWE -> s.balance < 0
                PeopleFilter.SETTLED -> s.balance == 0L
            }
            matchesQuery && matchesFilter
        }
        PeopleUiState(
            loading = false,
            all = people,
            visible = visible,
            totals = totals(people, defaultCode),
            query = q,
            filter = f,
            defaultCurrency = defaultCode,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PeopleUiState())

    /** A scanned QR ledger waiting for the user to confirm. */
    val pendingImport = MutableStateFlow<SharedLedger?>(null)
    val message = MutableStateFlow<String?>(null)

    fun onScanned(raw: String?) {
        val shared = raw?.let(ShareCode::decode)
        if (shared == null) message.value = "That QR code isn't from Balance"
        else if (shared.entries.isEmpty()) message.value = "${shared.senderName} shared no entries"
        else pendingImport.value = shared
    }

    fun confirmImport(onDone: (Long) -> Unit) {
        val shared = pendingImport.value ?: return
        pendingImport.value = null
        viewModelScope.launch {
            runCatching { ledger.importShared(shared) }
                .onSuccess { r ->
                    message.value = when {
                        r.added == 0 -> "Already up to date with ${shared.senderName}"
                        r.skipped > 0 -> "Added ${r.added} entries · ${r.skipped} already there"
                        else -> "Added ${r.added} entries from ${shared.senderName}"
                    }
                    onDone(r.personId)
                }
                .onFailure { message.value = "Import failed: ${it.message}" }
        }
    }

    fun setQuery(value: String) { query.value = value }
    fun setFilter(value: PeopleFilter) { filter.value = value }

    suspend fun createPerson(name: String, phone: String?, currency: String): Long =
        ledger.addPerson(name, phone, currency)

    fun addEntry(personId: Long, type: EntryType, amountMinor: Long, note: String, date: LocalDate) {
        viewModelScope.launch {
            ledger.saveEntry(Entry(personId = personId, type = type, amountMinor = amountMinor, note = note, date = date))
        }
    }

    private fun totals(people: List<PersonSummary>, defaultCode: String): List<CurrencyTotal> {
        val byCurrency = people.groupBy { it.person.currency }
        val codes = (listOf(defaultCode) + byCurrency.keys).distinct()
        return codes.mapNotNull { code ->
            val list = byCurrency[code].orEmpty()
            val receive = list.filter { it.balance > 0 }.sumOf { it.balance }
            val pay = list.filter { it.balance < 0 }.sumOf { -it.balance }
            if (code != defaultCode && receive == 0L && pay == 0L) null
            else CurrencyTotal(Currencies.of(code), receive, pay)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BalanceApp
                PeopleViewModel(app.container.ledger, app.container.settings)
            }
        }
    }
}
