package com.aquantro.expensetracker

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aquantro.expensetracker.data.ExpenseDatabase
import com.aquantro.expensetracker.data.ExpenseEntity
import com.aquantro.expensetracker.data.ExpenseRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ExpenseRepository(
        ExpenseDatabase.getDatabase(application).expenseDao()
    )

    val transactions = repository.transactions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    fun save(item: ExpenseEntity) = viewModelScope.launch {
        if (item.id == 0L) repository.add(item) else repository.update(item)
    }

    fun delete(item: ExpenseEntity) = viewModelScope.launch { repository.delete(item) }

    fun restore(items: List<ExpenseEntity>) = viewModelScope.launch {
        repository.replaceAll(items)
    }
}
