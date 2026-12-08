package com.balance.ledger.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.BankTxn
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.ExpenseRepository
import com.balance.ledger.data.LedgerRepository
import com.balance.ledger.data.Person
import com.balance.ledger.domain.BankSms
import com.balance.ledger.domain.TxnKind
import com.balance.ledger.domain.TxnKinds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class ExpensesUiState(
    val loading: Boolean = true,
    val hasPermission: Boolean = false,
    val month: YearMonth = YearMonth.now(),
    val spent: Long = 0,
    val received: Long = 0,
    /** Money only moved between your accounts or into/out of wallets; not counted above. */
    val moved: Long = 0,
    val kinds: Map<Long, TxnKind> = emptyMap(),
    /** This month's transactions, newest first. */
    val txns: List<BankTxn> = emptyList(),
    val months: List<YearMonth> = emptyList(),
    val hiddenCount: Int = 0,
    val people: List<Person> = emptyList(),
)

class ExpensesViewModel(
    private val expenses: ExpenseRepository,
    private val ledger: LedgerRepository,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    private val permission = MutableStateFlow(expenses.hasPermission())
    val scanning = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)

    val state: StateFlow<ExpensesUiState> = combine(
        expenses.visible(), expenses.hiddenCount(), ledger.allPeople(), month, permission,
    ) { all, hidden, people, m, perm ->
        val zone = ZoneId.systemDefault()
        fun ym(t: BankTxn) = YearMonth.from(Instant.ofEpochMilli(t.at).atZone(zone))
        val inMonth = all.filter { ym(it) == m }
        // Classify across all visible txns so a transfer that crosses midnight at month end still pairs.
        val kinds = TxnKinds.classify(all)
        ExpensesUiState(
            loading = false,
            hasPermission = perm,
            month = m,
            spent = inMonth.filter { kinds[it.id] == TxnKind.SPEND }.sumOf { it.amountMinor },
            received = inMonth.filter { kinds[it.id] == TxnKind.INCOME }.sumOf { it.amountMinor },
            moved = inMonth.filter { kinds[it.id] == TxnKind.TRANSFER || kinds[it.id] == TxnKind.WALLET }.filter { !it.credit }.sumOf { it.amountMinor },
            kinds = kinds,
            txns = inMonth,
            months = (all.map(::ym) + YearMonth.now()).distinct().sortedDescending(),
            hiddenCount = hidden,
            people = people,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpensesUiState())

    fun refresh() {
        permission.value = expenses.hasPermission()
        if (!permission.value || scanning.value) return
        viewModelScope.launch {
            scanning.value = true
            runCatching { expenses.scan() }
                .onSuccess { if (it > 0) message.value = "Added $it transactions from your bank SMS" }
                .onFailure { message.value = "Couldn't read SMS: ${it.message}" }
            scanning.value = false
        }
    }

    fun setMonth(m: YearMonth) { month.value = m }
    fun hide(t: BankTxn) = viewModelScope.launch { expenses.setHidden(t.id, true) }
    fun undoHide(t: BankTxn) = viewModelScope.launch { expenses.setHidden(t.id, false) }
    fun showHidden() = viewModelScope.launch { expenses.unhideAll() }

    /** Records a bank transaction in a person's ledger: money out = you gave, money in = you got. */
    fun addToPerson(t: BankTxn, person: Person) = viewModelScope.launch {
        runCatching {
            ledger.saveEntry(
                Entry(
                    personId = person.id,
                    type = if (t.credit) EntryType.GOT else EntryType.GAVE,
                    amountMinor = t.amountMinor,
                    note = "${BankSms.label(t.remarks, t.credit)} · ${t.bank}",
                    date = Instant.ofEpochMilli(t.at).atZone(ZoneId.systemDefault()).toLocalDate(),
                ),
            )
        }.onSuccess { message.value = "Added to ${person.name}" }
            .onFailure { message.value = "Couldn't add: ${it.message}" }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BalanceApp
                ExpensesViewModel(app.container.expenses, app.container.ledger)
            }
        }
    }
}
