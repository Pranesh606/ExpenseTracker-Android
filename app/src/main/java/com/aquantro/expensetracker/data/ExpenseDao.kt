package com.aquantro.expensetracker.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Insert
    suspend fun insert(item: ExpenseEntity): Long

    @Update
    suspend fun update(item: ExpenseEntity)

    @Delete
    suspend fun delete(item: ExpenseEntity)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()

    @Insert
    suspend fun insertAll(items: List<ExpenseEntity>)
}
