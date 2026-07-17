package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class VegViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AppRepository

    init {
        val appDao = AppDatabase.getDatabase(application).appDao()
        repository = AppRepository(appDao)
    }

    val stocks = repository.allStocks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val purchases = repository.allPurchases.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val expenses = repository.allExpenses.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val wastes = repository.allWastes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Stock Actions
    fun addStock(name: String, buyPrice: Double, sellPrice: Double, qty: Double, date: String) {
        viewModelScope.launch {
            val entity = StockEntity(
                name = name,
                buyPrice = buyPrice,
                sellPrice = sellPrice,
                qty = qty,
                origQty = qty,
                date = date
            )
            repository.insertStock(entity)
        }
    }

    fun updateStock(id: Long, name: String, buyPrice: Double, sellPrice: Double, qty: Double, origQty: Double, date: String) {
        viewModelScope.launch {
            val entity = StockEntity(
                id = id,
                name = name,
                buyPrice = buyPrice,
                sellPrice = sellPrice,
                qty = qty,
                origQty = origQty,
                date = date
            )
            repository.updateStock(entity)
        }
    }

    fun deleteStock(id: Long) {
        viewModelScope.launch {
            repository.deleteStockById(id)
        }
    }

    fun clearAllStocks() {
        viewModelScope.launch {
            repository.deleteAllStocks()
        }
    }

    // Expense Actions
    fun addExpense(desc: String, amt: Double, date: String) {
        viewModelScope.launch {
            val entity = ExpenseEntity(desc = desc, amt = amt, date = date)
            repository.insertExpense(entity)
        }
    }

    fun updateExpense(id: Long, desc: String, amt: Double, date: String) {
        viewModelScope.launch {
            val entity = ExpenseEntity(id = id, desc = desc, amt = amt, date = date)
            repository.updateExpense(entity)
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteExpenseById(id)
        }
    }

    fun clearAllExpenses() {
        viewModelScope.launch {
            repository.deleteAllExpenses()
        }
    }

    // Waste Actions
    fun addWaste(veg: String, kg: Double, price: Double, date: String) {
        viewModelScope.launch {
            val loss = kg * price
            val entity = WasteEntity(veg = veg, kg = kg, price = price, loss = loss, date = date)
            repository.insertWaste(entity)
        }
    }

    fun deleteWaste(id: Long) {
        viewModelScope.launch {
            repository.deleteWasteById(id)
        }
    }

    fun clearAllWastes() {
        viewModelScope.launch {
            repository.deleteAllWastes()
        }
    }

    // Purchase / Billing Actions
    fun savePurchase(
        customerName: String,
        date: String,
        time: String,
        time24: Int,
        items: List<BillItem>,
        total: Double,
        totalCost: Double,
        profit: Double
    ) {
        viewModelScope.launch {
            // Deduct stock quantities FIFO
            val currentStocks = repository.getAllStocksList()
            for (soldItem in items) {
                if (soldItem.kg <= 0.0) continue
                var remaining = soldItem.kg
                // Find matching stocks sorted by oldest first
                val matchingStocks = currentStocks.filter { 
                    it.name.lowercase().trim() == soldItem.name.lowercase().trim() && it.qty > 0 
                }.sortedWith(compareBy({ it.date }, { it.id }))
                
                for (stock in matchingStocks) {
                    if (remaining <= 0.0) break
                    val deduct = minOf(stock.qty, remaining)
                    val updatedQty = Math.round((stock.qty - deduct) * 1000.0) / 1000.0
                    remaining = Math.round((remaining - deduct) * 1000.0) / 1000.0
                    
                    // Update stock in repository
                    repository.updateStock(stock.copy(qty = updatedQty))
                }
            }

            // Insert purchase
            val itemsJson = JsonUtils.toJson(items)
            val purchase = PurchaseEntity(
                customerName = customerName.ifBlank { "பெயரில்லை" },
                date = date,
                time = time,
                time24 = time24,
                totalAmount = total,
                totalCost = totalCost,
                profit = profit,
                itemsJson = itemsJson
            )
            repository.insertPurchase(purchase)
        }
    }

    fun deletePurchase(id: Long) {
        viewModelScope.launch {
            repository.deletePurchaseById(id)
        }
    }

    fun clearAllPurchases() {
        viewModelScope.launch {
            repository.deleteAllPurchases()
        }
    }
}
