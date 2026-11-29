package com.dragon.reminder.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dragon.reminder.data.ClientRepository
import com.dragon.reminder.data.ReminderRepository
import com.dragon.reminder.domain.MoneySummary
import com.dragon.reminder.domain.Stats
import com.dragon.reminder.domain.Categorized
import com.dragon.reminder.domain.Categorizer
import com.dragon.reminder.domain.DateFilter
import com.dragon.reminder.domain.ReminderType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(
    val lists: Categorized = Categorized(),
    val clientNames: Map<Long, String> = emptyMap(),
    val money: MoneySummary = MoneySummary(),
    val now: Long = System.currentTimeMillis(),
    val loaded: Boolean = false,
)

class HomeViewModel(
    private val repo: ReminderRepository,
    private val clients: ClientRepository,
) : ViewModel() {
    val query = MutableStateFlow("")
    val typeFilter = MutableStateFlow<ReminderType?>(null)
    val dateFilter = MutableStateFlow<DateFilter>(DateFilter.All)

    /** Re-evaluates "today / overdue" buckets as time passes. */
    private val clock = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(20_000)
        }
    }

    private val data = combine(repo.observeAll(), clients.observeAll()) { reminders, cl ->
        reminders to cl.associate { it.id to it.name }
    }

    val state: StateFlow<HomeState> = combine(
        data, query, typeFilter, dateFilter, clock,
    ) { (all, names), q, type, date, now ->
        HomeState(
            lists = Categorizer.categorize(all, now, q, type, date, clientNames = names),
            clientNames = names,
            money = Stats.money(all, now),
            now = now,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun markCompleted(id: Long) = viewModelScope.launch { repo.markCompleted(id) }
    fun delete(id: Long) = viewModelScope.launch { repo.delete(id) }
    fun postponeTo(id: Long, at: Long) = viewModelScope.launch { repo.postponeTo(id, at) }
    fun markCollected(id: Long, amount: Double) = viewModelScope.launch { repo.markCollected(id, amount) }
}
