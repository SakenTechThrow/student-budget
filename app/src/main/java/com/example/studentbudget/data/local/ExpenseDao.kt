package com.example.studentbudget.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.importcsv.importIdentity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY id")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun findById(id: Int): ExpenseEntity?

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restore(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses")
    suspend fun getAll(): List<ExpenseEntity>

    @Insert
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Transaction
    suspend fun importExpenses(expenses: List<Expense>, includeDuplicates: Boolean): Int {
        val selected = if (includeDuplicates) {
            expenses
        } else {
            val seen = getAll().mapTo(HashSet()) { it.toExpense().importIdentity() }
            expenses.filter { seen.add(it.importIdentity()) }
        }
        if (selected.isNotEmpty()) insertAll(selected.map { it.copy(id = 0).toEntity() })
        return selected.size
    }

    @Update
    suspend fun update(expense: ExpenseEntity): Int

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Int): Int
}
