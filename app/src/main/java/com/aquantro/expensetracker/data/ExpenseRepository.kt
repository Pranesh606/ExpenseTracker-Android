package com.aquantro.expensetracker.data

import kotlinx.coroutines.flow.Flow

class ExpenseRepository(private val dao: ExpenseDao) {
    val transactions: Flow<List<ExpenseEntity>> = dao.observeAll()

    suspend fun add(item: ExpenseEntity) = dao.insert(item)
    suspend fun update(item: ExpenseEntity) = dao.update(item)
    suspend fun delete(item: ExpenseEntity) = dao.delete(item)
    suspend fun replaceAll(items: List<ExpenseEntity>) {
        dao.clearAll()
        if (items.isNotEmpty()) dao.insertAll(items)
    }
}
