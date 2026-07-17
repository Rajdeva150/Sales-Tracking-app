package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@Entity(tableName = "stocks")
data class StockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val buyPrice: Double,
    val sellPrice: Double,
    val qty: Double, // current remaining quantity (kg)
    val origQty: Double, // original added quantity (kg)
    val date: String // YYYY-MM-DD
)

data class BillItem(
    val name: String,
    val kg: Double,
    val amt: Double,
    val sell: Double,
    val cost: Double,
    val profit: Double
)

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val date: String, // YYYY-MM-DD
    val time: String, // HH:MM AM/PM
    val time24: Int, // numeric HHMM e.g. 1430
    val totalAmount: Double,
    val totalCost: Double,
    val profit: Double,
    val itemsJson: String // List<BillItem> serialized
) {
    fun getItems(): List<BillItem> {
        return JsonUtils.fromJson(itemsJson)
    }
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val desc: String,
    val amt: Double,
    val date: String // YYYY-MM-DD
)

@Entity(tableName = "wastes")
data class WasteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val veg: String,
    val kg: Double,
    val price: Double,
    val loss: Double,
    val date: String // YYYY-MM-DD
)

object JsonUtils {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val billItemListType = Types.newParameterizedType(List::class.java, BillItem::class.java)
    private val adapter = moshi.adapter<List<BillItem>>(billItemListType)

    fun toJson(items: List<BillItem>): String {
        return try {
            adapter.toJson(items)
        } catch (e: Exception) {
            "[]"
        }
    }

    fun fromJson(json: String): List<BillItem> {
        return try {
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
