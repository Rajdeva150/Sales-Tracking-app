package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    val allStocks: Flow<List<StockEntity>> = appDao.getAllStocksFlow()
    val allPurchases: Flow<List<PurchaseEntity>> = appDao.getAllPurchasesFlow()
    val allExpenses: Flow<List<ExpenseEntity>> = appDao.getAllExpensesFlow()
    val allWastes: Flow<List<WasteEntity>> = appDao.getAllWastesFlow()

    suspend fun getAllStocksList(): List<StockEntity> = appDao.getAllStocks()

    suspend fun insertStock(stock: StockEntity) = appDao.insertStock(stock)
    suspend fun updateStock(stock: StockEntity) = appDao.updateStock(stock)
    suspend fun deleteStockById(id: Long) = appDao.deleteStockById(id)
    suspend fun deleteAllStocks() = appDao.deleteAllStocks()

    suspend fun insertPurchase(purchase: PurchaseEntity) = appDao.insertPurchase(purchase)
    suspend fun deletePurchaseById(id: Long) = appDao.deletePurchaseById(id)
    suspend fun deleteAllPurchases() = appDao.deleteAllPurchases()

    suspend fun insertExpense(expense: ExpenseEntity) = appDao.insertExpense(expense)
    suspend fun updateExpense(expense: ExpenseEntity) = appDao.updateExpense(expense)
    suspend fun deleteExpenseById(id: Long) = appDao.deleteExpenseById(id)
    suspend fun deleteAllExpenses() = appDao.deleteAllExpenses()

    suspend fun insertWaste(waste: WasteEntity) = appDao.insertWaste(waste)
    suspend fun deleteWasteById(id: Long) = appDao.deleteWasteById(id)
    suspend fun deleteAllWastes() = appDao.deleteAllWastes()
}
