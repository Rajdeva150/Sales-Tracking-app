package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Stocks
    @Query("SELECT * FROM stocks ORDER BY date DESC, id DESC")
    fun getAllStocksFlow(): Flow<List<StockEntity>>

    @Query("SELECT * FROM stocks")
    suspend fun getAllStocks(): List<StockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStock(stock: StockEntity)

    @Update
    suspend fun updateStock(stock: StockEntity)

    @Query("DELETE FROM stocks WHERE id = :id")
    suspend fun deleteStockById(id: Long)

    @Query("DELETE FROM stocks")
    suspend fun deleteAllStocks()

    // Purchases
    @Query("SELECT * FROM purchases ORDER BY date DESC, id DESC")
    fun getAllPurchasesFlow(): Flow<List<PurchaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deletePurchaseById(id: Long)

    @Query("DELETE FROM purchases")
    suspend fun deleteAllPurchases()

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun getAllExpensesFlow(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    // Wastes
    @Query("SELECT * FROM wastes ORDER BY date DESC, id DESC")
    fun getAllWastesFlow(): Flow<List<WasteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaste(waste: WasteEntity)

    @Query("DELETE FROM wastes WHERE id = :id")
    suspend fun deleteWasteById(id: Long)

    @Query("DELETE FROM wastes")
    suspend fun deleteAllWastes()
}
