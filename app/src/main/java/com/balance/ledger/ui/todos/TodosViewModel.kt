package com.balance.ledger.ui.todos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.balance.ledger.BalanceApp
import com.balance.ledger.data.LedgerRepository
import com.balance.ledger.data.Person
import com.balance.ledger.data.Todo
import com.balance.ledger.data.TodoItem
import com.balance.ledger.data.TodoRepository
import com.balance.ledger.reminders.Reminders
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodosUiState(
    val loading: Boolean = true,
    val pending: List<TodoItem> = emptyList(),
    val done: List<TodoItem> = emptyList(),
    val people: List<Person> = emptyList(),
)

class TodosViewModel(
    private val todos: TodoRepository,
    ledger: LedgerRepository,
    private val app: BalanceApp,
) : ViewModel() {

    val state: StateFlow<TodosUiState> = combine(todos.observe(), ledger.allPeople()) { items, people ->
        val (done, pending) = items.partition { it.todo.done }
        TodosUiState(loading = false, pending = pending, done = done, people = people)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodosUiState())

    fun save(existing: Todo?, title: String, description: String, personId: Long?, dueDate: LocalDate?, remindAt: Long?) {
        viewModelScope.launch {
            val base = existing ?: Todo(title = title)
            val saved = todos.save(base.copy(title = title.trim(), description = description.trim(), personId = personId, dueDate = dueDate, remindAt = remindAt))
            Reminders.schedule(app, saved)
        }
    }

    fun toggle(todo: Todo) {
        viewModelScope.launch {
            val done = !todo.done
            Reminders.schedule(app, todos.save(todo.copy(done = done, completedAt = if (done) System.currentTimeMillis() else null)))
        }
    }

    fun delete(todo: Todo) {
        viewModelScope.launch {
            todos.delete(todo)
            Reminders.cancel(app, todo.id)
        }
    }

    fun restore(todo: Todo) {
        viewModelScope.launch { Reminders.schedule(app, todos.save(todo)) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as BalanceApp
                TodosViewModel(app.container.todos, app.container.ledger, app)
            }
        }
    }
}
