package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Helper Formats
fun Double.fmt(): String = "₹%.2f".format(this)

fun Double.fmtKg(): String {
    var s = "%.3f".format(this)
    while (s.endsWith("0")) s = s.substring(0, s.length - 1)
    if (s.endsWith(".")) s = s.substring(0, s.length - 1)
    return "$s kg"
}

fun getTodayDate(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

fun getFormattedTime(): String {
    return SimpleDateFormat("hh:mm a", Locale.US).format(Date())
}

fun getTime24(): Int {
    val calendar = Calendar.getInstance()
    val hours = calendar.get(Calendar.HOUR_OF_DAY)
    val minutes = calendar.get(Calendar.MINUTE)
    return hours * 100 + minutes
}

@Composable
fun DateSelector(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val calendar = Calendar.getInstance()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    try {
        val date = sdf.parse(value)
        if (date != null) calendar.time = date
    } catch (e: Exception) {}

    val datePickerDialog = android.app.DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val selected = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
            }
            onValueChange(sdf.format(selected.time))
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { datePickerDialog.show() }) {
                Icon(Icons.Default.DateRange, contentDescription = "Select Date")
            }
        },
        modifier = modifier.clickable { datePickerDialog.show() }
    )
}

// Custom dropdown field for simple text suggestions
@Composable
fun VegSuggestionTextField(
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    label: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val filteredSuggestions = suggestions.filter { it.contains(value, ignoreCase = true) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth()
        )
        if (expanded && filteredSuggestions.isNotEmpty() && value.isNotBlank()) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = false)
            ) {
                filteredSuggestions.forEach { suggestion ->
                    DropdownMenuItem(
                        text = { Text(suggestion) },
                        onClick = {
                            onValueChange(suggestion)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

// Representing row state for dynamic billing
class BillRowState(
    vegName: String = "",
    kg: String = "",
    amt: String = ""
) {
    var vegName by mutableStateOf(vegName)
    var kg by mutableStateOf(kg)
    var amt by mutableStateOf(amt)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VegTrackerApp(viewModel: VegViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stocks by viewModel.stocks.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val wastes by viewModel.wastes.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf("stock") }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Customer Billing State
    var custName1 by remember { mutableStateOf("") }
    var custName2 by remember { mutableStateOf("") }

    val billRows1 = remember { mutableStateListOf(BillRowState()) }
    val billRows2 = remember { mutableStateListOf(BillRowState()) }

    var activeBillSlot by remember { mutableIntStateOf(1) }

    // Dialog state for receipt preview
    var showReceiptDialog by remember { mutableStateOf(false) }
    var pendingPurchaseToSave by remember { mutableStateOf<PurchaseEntity?>(null) }
    var pendingPurchaseItems by remember { mutableStateOf<List<BillItem>>(emptyList()) }
    var pendingPurchaseSlot by remember { mutableIntStateOf(1) }

    // Modals
    var editingStock by remember { mutableStateOf<StockEntity?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(modifier = Modifier.height(16.dp))
                // Brand Header in Drawer
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VegGreenDark)
                        .padding(24.dp)
                ) {
                    Column {
                        Text(
                            text = "🚛 காய்கறி கடை",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tata Ace · Sales Manager",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                
                val items = listOf(
                    Triple("stock", "📦 Stock கணக்கு", Icons.Default.ShoppingCart),
                    Triple("bill", "🧾 Customer Bill", Icons.Default.Receipt),
                    Triple("profit", "💰 Customer லாபம்", Icons.Default.AttachMoney),
                    Triple("history", "📜 Customer History", Icons.Default.History),
                    Triple("expense", "💸 செலவு & Waste", Icons.Default.MoneyOff),
                    Triple("summary", "📊 முழு Summary", Icons.Default.Assessment)
                )

                items.forEach { (tabId, label, icon) ->
                    NavigationDrawerItem(
                        icon = { Icon(icon, contentDescription = null, tint = if (currentTab == tabId) VegGreenDark else Color.Gray) },
                        label = { Text(text = label, fontWeight = if (currentTab == tabId) FontWeight.Bold else FontWeight.Normal) },
                        selected = currentTab == tabId,
                        onClick = {
                            currentTab = tabId
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Tata Ace Vegetables",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Sales & Profit Tracker",
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White)
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = VegGreenDark
                        )
                    )
                    
                    // Quick billing bar
                    Button(
                        onClick = { currentTab = "bill" },
                        colors = ButtonDefaults.buttonColors(containerColor = VegOrange),
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text(
                            text = "🧾 Customer Bill பண்ண இங்க Click பண்ணுங்க",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(VegBg)
            ) {
                when (currentTab) {
                    "stock" -> StockScreen(
                        stocks = stocks,
                        onAddStock = { name, buy, sell, qty, date ->
                            viewModel.addStock(name, buy, sell, qty, date)
                            Toast.makeText(context, "Stock சேர்க்கப்பட்டது!", Toast.LENGTH_SHORT).show()
                        },
                        onDeleteStock = { id -> viewModel.deleteStock(id) },
                        onEditStock = { editingStock = it },
                        onClearAll = { viewModel.clearAllStocks() }
                    )
                    "bill" -> BillScreen(
                        stocks = stocks,
                        activeSlot = activeBillSlot,
                        onSlotChanged = { activeBillSlot = it },
                        custName1 = custName1,
                        onCustName1Changed = { custName1 = it },
                        custName2 = custName2,
                        onCustName2Changed = { custName2 = it },
                        billRows1 = billRows1,
                        billRows2 = billRows2,
                        onOpenReceipt = { slot, items, custName, total, cost, profit ->
                            pendingPurchaseItems = items
                            pendingPurchaseSlot = slot
                            pendingPurchaseToSave = PurchaseEntity(
                                customerName = custName,
                                date = getTodayDate(),
                                time = getFormattedTime(),
                                time24 = getTime24(),
                                totalAmount = total,
                                totalCost = cost,
                                profit = profit,
                                itemsJson = ""
                            )
                            showReceiptDialog = true
                        },
                        onClearBill = { slot ->
                            if (slot == 1) {
                                billRows1.clear()
                                billRows1.add(BillRowState())
                                custName1 = ""
                            } else {
                                billRows2.clear()
                                billRows2.add(BillRowState())
                                custName2 = ""
                            }
                        }
                    )
                    "profit" -> ProfitScreen(purchases = purchases)
                    "history" -> HistoryScreen(
                        purchases = purchases,
                        onDelete = { viewModel.deletePurchase(it) },
                        onClearAll = { viewModel.clearAllPurchases() }
                    )
                    "expense" -> ExpenseScreen(
                        expenses = expenses,
                        wastes = wastes,
                        stocks = stocks,
                        onAddExpense = { desc, amt, date -> viewModel.addExpense(desc, amt, date) },
                        onDeleteExpense = { viewModel.deleteExpense(it) },
                        onEditExpense = { editingExpense = it },
                        onClearExpenses = { viewModel.clearAllExpenses() },
                        onAddWaste = { veg, kg, price, date -> viewModel.addWaste(veg, kg, price, date) },
                        onDeleteWaste = { viewModel.deleteWaste(it) },
                        onClearWastes = { viewModel.clearAllWastes() }
                    )
                    "summary" -> SummaryScreen(
                        stocks = stocks,
                        purchases = purchases,
                        expenses = expenses,
                        wastes = wastes
                    )
                }
            }
        }
    }

    // Modal: Stock Edit
    editingStock?.let { stock ->
        Dialog(onDismissRequest = { editingStock = null }) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "✏️ Stock திருத்தம்",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = VegGreenDark
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    var name by remember { mutableStateOf(stock.name) }
                    var buy by remember { mutableStateOf(stock.buyPrice.toString()) }
                    var sell by remember { mutableStateOf(stock.sellPrice.toString()) }
                    var qty by remember { mutableStateOf(stock.qty.toString()) }
                    var date by remember { mutableStateOf(stock.date) }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("காய்கறி பெயர்") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = buy,
                            onValueChange = { buy = it },
                            label = { Text("வாங்கிய விலை") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sell,
                            onValueChange = { sell = it },
                            label = { Text("விற்கும் விலை") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("அளவு (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி", value = date, onValueChange = { date = it })
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { editingStock = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ரத்து")
                        }
                        Button(
                            onClick = {
                                val b = buy.toDoubleOrNull() ?: 0.0
                                val s = sell.toDoubleOrNull() ?: 0.0
                                val q = qty.toDoubleOrNull() ?: 0.0
                                if (name.isNotBlank() && b > 0 && s > 0 && q > 0) {
                                    viewModel.updateStock(stock.id, name, b, s, q, stock.origQty, date)
                                    editingStock = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("சேமி")
                        }
                    }
                }
            }
        }
    }

    // Modal: Expense Edit
    editingExpense?.let { expense ->
        Dialog(onDismissRequest = { editingExpense = null }) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "✏️ செலவு திருத்தம்",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = VegGreenDark
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    var desc by remember { mutableStateOf(expense.desc) }
                    var amt by remember { mutableStateOf(expense.amt.toString()) }
                    var date by remember { mutableStateOf(expense.date) }

                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("செலவு விவரம்") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amt,
                        onValueChange = { amt = it },
                        label = { Text("தொகை (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி", value = date, onValueChange = { date = it })
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { editingExpense = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ரத்து")
                        }
                        Button(
                            onClick = {
                                val a = amt.toDoubleOrNull() ?: 0.0
                                if (desc.isNotBlank() && a > 0) {
                                    viewModel.updateExpense(expense.id, desc, a, date)
                                    editingExpense = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("சேமி")
                        }
                    }
                }
            }
        }
    }

    // Dialog: Receipt Preview & Save Controls
    if (showReceiptDialog) {
        pendingPurchaseToSave?.let { purchase ->
            Dialog(onDismissRequest = { showReceiptDialog = false }) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp).fillMaxHeight(0.9f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Receipt Mock
                        Text("🚛", fontSize = 32.sp)
                        Text("காய்கறி கடை", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = VegGreenDark)
                        Text(purchase.date + " " + purchase.time, fontSize = 11.sp, color = Color.Gray)
                        if (purchase.customerName != "பெயரில்லை") {
                            Text("👤 " + purchase.customerName, fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        }
                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = Color.LightGray)

                        // Items list inside receipt
                        Box(modifier = Modifier.weight(1f, fill = false)) {
                            LazyColumn {
                                items(pendingPurchaseItems) { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.name, fontSize = 12.sp, modifier = Modifier.weight(2f))
                                        Text(if (item.kg > 0) item.kg.fmtKg() else "-", fontSize = 12.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                                        Text(item.sell.fmt() + "/kg", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                                        Text(item.amt.fmt(), fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                                    }
                                }
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = Color.LightGray)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("மொத்தம்", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text(purchase.totalAmount.fmt(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = VegGreenDark)
                        }
                        Text("நன்றி! மீண்டும் வாங்க 🙏", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))

                        Spacer(modifier = Modifier.height(16.dp))

                        // Sharing helper
                        val shareBillText = {
                            val lines = mutableListOf<String>()
                            lines.add("🚛 *காய்கறி கடை*")
                            lines.add("📅 " + purchase.date + " " + purchase.time)
                            lines.add("👤 " + purchase.customerName)
                            lines.add("──────────────")
                            pendingPurchaseItems.forEach { item ->
                                lines.add("🥬 ${item.name}${if (item.kg > 0) " (" + item.kg.fmtKg() + ")" else ""}: ${item.amt.fmt()}")
                            }
                            lines.add("──────────────")
                            lines.add("💰 *மொத்தம்: ${purchase.totalAmount.fmt()}*")
                            lines.add("நன்றி! மீண்டும் வாங்க 🙏")
                            lines.joinToString("\n")
                        }

                        // Actions
                        Button(
                            onClick = {
                                viewModel.savePurchase(
                                    customerName = purchase.customerName,
                                    date = purchase.date,
                                    time = purchase.time,
                                    time24 = purchase.time24,
                                    items = pendingPurchaseItems,
                                    total = purchase.totalAmount,
                                    totalCost = purchase.totalCost,
                                    profit = purchase.profit
                                )
                                showReceiptDialog = false
                                val txt = shareBillText()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, txt)
                                    `package` = "com.whatsapp"
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, txt)
                                    }, "Share Bill"))
                                }
                                // Reset slots
                                if (pendingPurchaseSlot == 1) {
                                    billRows1.clear()
                                    billRows1.add(BillRowState())
                                    custName1 = ""
                                } else {
                                    billRows2.clear()
                                    billRows2.add(BillRowState())
                                    custName2 = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier.fillMaxWidth().testTag("save_whatsapp")
                        ) {
                            Text("💾 Save + WhatsApp அனுப்பு", color = Color.White)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.savePurchase(
                                        customerName = purchase.customerName,
                                        date = purchase.date,
                                        time = purchase.time,
                                        time24 = purchase.time24,
                                        items = pendingPurchaseItems,
                                        total = purchase.totalAmount,
                                        totalCost = purchase.totalCost,
                                        profit = purchase.profit
                                    )
                                    showReceiptDialog = false
                                    val txt = shareBillText()
                                    val clip = ClipData.newPlainText("Veg Bill", txt)
                                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                                    Toast.makeText(context, "Saved & Copied to Clipboard!", Toast.LENGTH_SHORT).show()
                                    
                                    if (pendingPurchaseSlot == 1) {
                                        billRows1.clear()
                                        billRows1.add(BillRowState())
                                        custName1 = ""
                                    } else {
                                        billRows2.clear()
                                        billRows2.add(BillRowState())
                                        custName2 = ""
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("save_copy")
                            ) {
                                Text("💾 Save + Copy", fontSize = 11.sp)
                            }

                            Button(
                                onClick = {
                                    viewModel.savePurchase(
                                        customerName = purchase.customerName,
                                        date = purchase.date,
                                        time = purchase.time,
                                        time24 = purchase.time24,
                                        items = pendingPurchaseItems,
                                        total = purchase.totalAmount,
                                        totalCost = purchase.totalCost,
                                        profit = purchase.profit
                                    )
                                    showReceiptDialog = false
                                    Toast.makeText(context, "Saved successfully!", Toast.LENGTH_SHORT).show()
                                    
                                    if (pendingPurchaseSlot == 1) {
                                        billRows1.clear()
                                        billRows1.add(BillRowState())
                                        custName1 = ""
                                    } else {
                                        billRows2.clear()
                                        billRows2.add(BillRowState())
                                        custName2 = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                                modifier = Modifier.weight(1f).testTag("save_only")
                            ) {
                                Text("💾 Save மட்டும்", fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showReceiptDialog = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("மூடு")
                            }
                            Button(
                                onClick = {
                                    showReceiptDialog = false
                                    if (pendingPurchaseSlot == 1) {
                                        billRows1.clear()
                                        billRows1.add(BillRowState())
                                        custName1 = ""
                                    } else {
                                        billRows2.clear()
                                        billRows2.add(BillRowState())
                                        custName2 = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VegOrange),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text("🆕 புது Bill")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================
// STOCK SCREEN
// ============================================
@Composable
fun StockScreen(
    stocks: List<StockEntity>,
    onAddStock: (String, Double, Double, Double, String) -> Unit,
    onDeleteStock: (Long) -> Unit,
    onEditStock: (StockEntity) -> Unit,
    onClearAll: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var buyPrice by remember { mutableStateOf("") }
    var sellPrice by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(getTodayDate()) }

    // Stats
    val totalBuy = stocks.sumOf { it.buyPrice * it.qty }
    val totalSell = stocks.sumOf { it.sellPrice * it.qty }
    val totalProfit = totalSell - totalBuy
    val totalOrigKg = stocks.sumOf { it.origQty }
    val totalRemainKg = stocks.sumOf { it.qty }

    val vegSuggestions = remember(stocks) { stocks.map { it.name }.distinct() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stats Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(label = "மொத்த முதலீடு", value = totalBuy.fmt(), modifier = Modifier.weight(1f))
                    StatCard(label = "விற்பனை மதிப்பு", value = totalSell.fmt(), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = if (totalProfit >= 0) "Stock லாபம் 🎉" else "Stock நஷ்டம் ⚠️",
                        value = "${if (totalProfit >= 0) "+" else ""}${totalProfit.fmt()}",
                        colorType = if (totalProfit >= 0) "green" else "red",
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(label = "மொத்த kg (வாங்கியது)", value = totalOrigKg.fmtKg(), modifier = Modifier.weight(1f))
                }
                StatCard(label = "மீதமுள்ள kg", value = totalRemainKg.fmtKg(), colorType = "orange", modifier = Modifier.fillMaxWidth())
            }
        }

        // Add Stock Form
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("➕ Stock சேர்க்க / Update", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    VegSuggestionTextField(
                        value = name,
                        onValueChange = { name = it },
                        suggestions = vegSuggestions,
                        label = "காய்கறி பெயர்"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = buyPrice,
                            onValueChange = { buyPrice = it },
                            label = { Text("வாங்கிய விலை (₹/kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sellPrice,
                            onValueChange = { sellPrice = it },
                            label = { Text("விற்கும் விலை (₹/kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("அளவு (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி", value = date, onValueChange = { date = it })
                    
                    // Live preview calculation
                    val b = buyPrice.toDoubleOrNull() ?: 0.0
                    val s = sellPrice.toDoubleOrNull() ?: 0.0
                    val q = qty.toDoubleOrNull() ?: 0.0
                    if (b > 0 && s > 0 && q > 0) {
                        val pr = (s - b) * q
                        val pct = ((s - b) / b * 100)
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (pr >= 0) Color(0xFFE8F5E9) else Color(0xFFFFEBEE))
                                .border(1.dp, if (pr >= 0) VegGreenLight else Color.Red, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (pr >= 0) {
                                    "🎉 இந்த batch-ல் ${pr.fmt()} லாபம் (%.1f%%)".format(pct)
                                } else {
                                    "⚠️ நஷ்டம்: ${pr.fmt()}"
                                },
                                fontSize = 12.sp,
                                color = if (pr >= 0) VegGreenDark else Color.Red,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank() && b > 0 && s > 0 && q > 0) {
                                onAddStock(name, b, s, q, date)
                                name = ""
                                buyPrice = ""
                                sellPrice = ""
                                qty = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("✅ Stock சேர்க்க", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Stocks list
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📋 Stock பட்டியல்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        Text("${stocks.size} பொருட்கள்", fontSize = 11.sp, color = Color.Gray)
                    }
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    if (stocks.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("🥬", fontSize = 38.sp)
                                Text("Stock இல்லை", fontSize = 13.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text("மேலே சேர்க்கலாம்", fontSize = 11.sp, color = Color.LightGray)
                            }
                        }
                    } else {
                        stocks.forEach { s ->
                            val pr = (s.sellPrice - s.buyPrice) * s.qty
                            val pct = if (s.origQty > 0) (s.qty / s.origQty * 100).toInt() else 100
                            val remainColor = if (pct <= 20) Color.Red else if (pct <= 50) VegOrange else VegGreenMid
                            val remainIcon = if (pct <= 20) "🔴" else if (pct <= 50) "🟡" else "🟢"

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .border(1.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(2f)) {
                                    Text("🥬 ${s.name}", fontWeight = FontWeight.ExtraBold, color = VegGreenDark, fontSize = 13.sp)
                                    Text("வாங்கிய: ${s.buyPrice.fmt()}/kg | விற்கும்: ${s.sellPrice.fmt()}/kg", fontSize = 11.sp, color = Color.Gray)
                                    Text("மொத்த: ${s.origQty.fmtKg()} | தேதி: ${s.date}", fontSize = 10.sp, color = Color.Gray)
                                }
                                Column(modifier = Modifier.weight(1.5f), horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$remainIcon ${s.qty.fmtKg()}",
                                        color = remainColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${if (pr >= 0) "+" else ""}${pr.fmt()}",
                                        color = if (pr >= 0) VegGreenMid else Color.Red,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                }
                                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onEditStock(s) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = VegOrange, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteStock(s.id) }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clear All Stocks
        if (stocks.isNotEmpty()) {
            item {
                Button(
                    onClick = { onClearAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("🗑️ Stock எல்லாம் Clear பண்ணு", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

// ============================================
// STAT CARD
// ============================================
@Composable
fun StatCard(
    label: String,
    value: String,
    colorType: String = "normal", // green, red, orange, normal
    modifier: Modifier = Modifier
) {
    val (borderColor, bgColor, valueColor) = when (colorType) {
        "green" -> Triple(Color(0xFF81C784), Color(0xFFE8F5E9), Color(0xFF2E7D32))
        "red" -> Triple(Color(0xFFEF9A9A), Color(0xFFFFEBEE), Color(0xFFC62828))
        "orange" -> Triple(Color(0xFFFFCC80), Color(0xFFFFF3E0), Color(0xFFE65100))
        else -> Triple(OrganicBorder, OrganicCardItemBg, VegGreenDark)
    }

    Card(
        modifier = modifier.border(1.5.dp, borderColor, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
        }
    }
}

// ============================================
// BILL SCREEN
// ============================================
@Composable
fun BillScreen(
    stocks: List<StockEntity>,
    activeSlot: Int,
    onSlotChanged: (Int) -> Unit,
    custName1: String,
    onCustName1Changed: (String) -> Unit,
    custName2: String,
    onCustName2Changed: (String) -> Unit,
    billRows1: MutableList<BillRowState>,
    billRows2: MutableList<BillRowState>,
    onOpenReceipt: (Int, List<BillItem>, String, Double, Double, Double) -> Unit,
    onClearBill: (Int) -> Unit
) {
    val activeRows = if (activeSlot == 1) billRows1 else billRows2
    val activeCustName = if (activeSlot == 1) custName1 else custName2
    val onCustNameChanged = if (activeSlot == 1) onCustName1Changed else onCustName2Changed

    val availableVegNames = remember(stocks) { stocks.filter { it.qty > 0 }.map { it.name }.distinct() }

    // Helpers to find buy and sell prices based on selected vegetable name
    val getLatestPrices = { name: String ->
        val item = stocks.lastOrNull { it.name.lowercase().trim() == name.lowercase().trim() && it.qty > 0 }
        Pair(item?.buyPrice ?: 0.0, item?.sellPrice ?: 0.0)
    }

    // Recalculates total values for active list
    var grandTotal by remember { mutableStateOf(0.0) }
    var totalCost by remember { mutableStateOf(0.0) }

    LaunchedEffect(activeRows, stocks, activeSlot, activeRows.map { it.vegName + "_" + it.kg + "_" + it.amt }) {
        var runningTotal = 0.0
        var runningCost = 0.0
        activeRows.forEach { row ->
            val amtVal = row.amt.toDoubleOrNull() ?: 0.0
            val kgVal = row.kg.toDoubleOrNull() ?: 0.0
            val (buy, sell) = getLatestPrices(row.vegName)
            if (amtVal > 0.0) {
                runningTotal += amtVal
                runningCost += if (kgVal > 0.0) kgVal * buy else (amtVal / (if (sell > 0) sell else 1.0)) * buy
            }
        }
        grandTotal = runningTotal
        totalCost = runningCost
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Toggle slots
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSlotChanged(1) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (activeSlot == 1) VegGreenDark else OrganicCardItemBg),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("👤 Customer 1", color = if (activeSlot == 1) OrganicOnPrimary else OrganicTextSecondary)
                }
                Button(
                    onClick = { onSlotChanged(2) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (activeSlot == 2) VegGreenDark else OrganicCardItemBg),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("👤 Customer 2", color = if (activeSlot == 2) OrganicOnPrimary else OrganicTextSecondary)
                }
            }
        }

        // Customer Info Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("👤 Customer $activeSlot பெயர்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = activeCustName,
                        onValueChange = onCustNameChanged,
                        placeholder = { Text("Customer பெயர் (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Bill entry section
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🥬 வாங்கிய பொருட்கள் — Customer $activeSlot", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    // Columns labels
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("பொருள்", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1.8f))
                        Text("kg", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("தொகை(₹)", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.width(36.dp))
                    }

                    // Billing rows
                    activeRows.forEachIndexed { index, rowState ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Veg autocomplete Dropdown
                            var isDropOpen by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.weight(1.8f)) {
                                OutlinedTextField(
                                    value = rowState.vegName,
                                    onValueChange = {
                                        rowState.vegName = it
                                        isDropOpen = true
                                        // Auto amount calculation if values change
                                        val (b, s) = getLatestPrices(it)
                                        val k = rowState.kg.toDoubleOrNull() ?: 0.0
                                        if (s > 0 && k > 0) {
                                            rowState.amt = "%.2f".format(k * s)
                                        }
                                    },
                                    placeholder = { Text("தக்காளி...", fontSize = 11.sp) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (isDropOpen && availableVegNames.isNotEmpty() && rowState.vegName.isNotBlank()) {
                                    val match = availableVegNames.filter { it.contains(rowState.vegName, ignoreCase = true) }
                                    if (match.isNotEmpty()) {
                                        DropdownMenu(
                                            expanded = isDropOpen,
                                            onDismissRequest = { isDropOpen = false },
                                            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                                        ) {
                                            match.forEach { veg ->
                                                DropdownMenuItem(
                                                    text = { Text(veg) },
                                                    onClick = {
                                                        rowState.vegName = veg
                                                        isDropOpen = false
                                                        val (b, s) = getLatestPrices(veg)
                                                        val k = rowState.kg.toDoubleOrNull() ?: 0.0
                                                        if (s > 0 && k > 0) {
                                                            rowState.amt = "%.2f".format(k * s)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // kg weight input
                            OutlinedTextField(
                                value = rowState.kg,
                                onValueChange = {
                                    rowState.kg = it
                                    val (b, s) = getLatestPrices(rowState.vegName)
                                    val k = it.toDoubleOrNull() ?: 0.0
                                    if (s > 0 && k > 0) {
                                        rowState.amt = "%.2f".format(k * s)
                                    }
                                },
                                placeholder = { Text("kg", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )

                            // amount input (manual override is allowed)
                            OutlinedTextField(
                                value = rowState.amt,
                                onValueChange = { rowState.amt = it },
                                placeholder = { Text("₹", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.2f)
                            )

                            // Remove button
                            IconButton(
                                onClick = {
                                    if (activeRows.size == 1) {
                                        activeRows[0] = BillRowState()
                                    } else {
                                        activeRows.removeAt(index)
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove Item", tint = Color.Red, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { activeRows.add(BillRowState()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Text("＋ இன்னொரு காய்கறி", color = Color.Black, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    // Summary Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE8F5E9))
                            .border(1.5.dp, VegGreenLight, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            activeRows.forEach { row ->
                                val amtVal = row.amt.toDoubleOrNull() ?: 0.0
                                val kgVal = row.kg.toDoubleOrNull() ?: 0.0
                                if (amtVal > 0.0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "🥬 ${row.vegName}${if (kgVal > 0) " (" + kgVal.fmtKg() + ")" else ""}",
                                            fontSize = 11.sp,
                                            color = Color.DarkGray
                                        )
                                        Text(amtVal.fmt(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = VegGreenMid)
                                    }
                                }
                            }
                            Divider(modifier = Modifier.padding(vertical = 6.dp), color = VegGreenLight)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("மொத்தம் செலுத்த வேண்டியது", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(grandTotal.fmt(), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = VegGreenDark)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val validItems = activeRows.filter { (it.amt.toDoubleOrNull() ?: 0.0) > 0.0 }
                            if (validItems.isEmpty()) {
                                return@Button
                            }

                            val purchaseItems = validItems.map { r ->
                                val amtVal = r.amt.toDoubleOrNull() ?: 0.0
                                val kgVal = r.kg.toDoubleOrNull() ?: 0.0
                                val (b, s) = getLatestPrices(r.vegName)
                                val costVal = if (kgVal > 0.0) kgVal * b else (amtVal / (if (s > 0) s else 1.0)) * b
                                BillItem(
                                    name = r.vegName.ifBlank { "பொருள்" },
                                    kg = kgVal,
                                    amt = amtVal,
                                    sell = if (s > 0) s else (if (kgVal > 0) amtVal / kgVal else amtVal),
                                    cost = Math.round(costVal * 100.0) / 100.0,
                                    profit = Math.round((amtVal - costVal) * 100.0) / 100.0
                                )
                            }

                            val sumTotal = purchaseItems.sumOf { it.amt }
                            val sumCost = purchaseItems.sumOf { it.cost }
                            val sumProfit = sumTotal - sumCost

                            onOpenReceipt(
                                activeSlot,
                                purchaseItems,
                                activeCustName,
                                sumTotal,
                                sumCost,
                                sumProfit
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegOrange),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("view_receipt")
                    ) {
                        Text("🧾 Customer $activeSlot Bill பார்க்க & Share", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onClearBill(activeSlot) },
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text("🗑️ Customer $activeSlot Bill Clear", color = Color.Red)
                    }
                }
            }
        }
    }
}

// ============================================
// PROFIT SCREEN
// ============================================
@Composable
fun ProfitScreen(purchases: List<PurchaseEntity>) {
    var fromDate by remember { mutableStateOf(getTodayDate()) }
    var toDate by remember { mutableStateOf(getTodayDate()) }
    var activeShift by remember { mutableStateOf("all") } // all, morning, evening

    // Date/Shift Filter
    val filteredPurchases = purchases.filter { p ->
        val dateOk = (fromDate.isBlank() || p.date >= fromDate) && (toDate.isBlank() || p.date <= toDate)
        val shiftOk = when (activeShift) {
            "morning" -> p.time24 in 600..1359
            "evening" -> p.time24 in 1400..2159
            else -> true
        }
        dateOk && shiftOk
    }

    val totalSales = filteredPurchases.sumOf { it.totalAmount }
    val totalCost = filteredPurchases.sumOf { it.totalCost }
    val totalProfit = totalSales - totalCost

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Date and shift filter selection
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📅 தேதி & Shift தேர்வு", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateSelector(label = "From", value = fromDate, onValueChange = { fromDate = it }, modifier = Modifier.weight(1f))
                        DateSelector(label = "To", value = toDate, onValueChange = { toDate = it }, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            fromDate = getTodayDate()
                            toDate = getTodayDate()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Text("இன்று மட்டும்", fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { activeShift = "all" },
                            colors = ButtonDefaults.buttonColors(containerColor = if (activeShift == "all") VegGreenDark else OrganicCardItemBg),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text("📊 All Shifts", fontSize = 10.sp, color = if (activeShift == "all") OrganicOnPrimary else OrganicTextSecondary)
                        }
                        Button(
                            onClick = { activeShift = "morning" },
                            colors = ButtonDefaults.buttonColors(containerColor = if (activeShift == "morning") VegGreenDark else OrganicCardItemBg),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text("🌅 Morning\n6AM–2PM", fontSize = 8.sp, color = if (activeShift == "morning") OrganicOnPrimary else OrganicTextSecondary, textAlign = TextAlign.Center)
                        }
                        Button(
                            onClick = { activeShift = "evening" },
                            colors = ButtonDefaults.buttonColors(containerColor = if (activeShift == "evening") VegGreenDark else OrganicCardItemBg),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text("🌙 Evening\n2PM–10PM", fontSize = 8.sp, color = if (activeShift == "evening") OrganicOnPrimary else OrganicTextSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        // Summary Card
        item {
            Card(
                border = BorderStroke(1.5.dp, VegGreenLight),
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val shiftLabel = when (activeShift) {
                        "morning" -> "🌅 Morning Shift"
                        "evening" -> "🌙 Evening Shift"
                        else -> "📊 All Shifts"
                    }
                    Text("💰 $shiftLabel — Customer லாபம்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 12.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("மொத்த விற்பனை", color = Color.Gray, fontSize = 12.sp)
                        Text(totalSales.fmt(), color = VegGreenMid, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("வாங்கிய செலவு", color = Color.Gray, fontSize = 12.sp)
                        Text("- " + totalCost.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Divider(modifier = Modifier.padding(vertical = 6.dp), color = VegBg)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("மொத்த லாபம்", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${if (totalProfit >= 0) "+" else ""}${totalProfit.fmt()}", color = if (totalProfit >= 0) VegGreenMid else Color.Red, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
            }
        }

        // Detail lists grouped by date
        val grouped = filteredPurchases.groupBy { it.date }
        if (grouped.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Data இல்லை", color = Color.Gray, fontSize = 13.sp)
                }
            }
        } else {
            grouped.forEach { (date, list) ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = VegCardBg),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("📅 $date", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                            Divider(modifier = Modifier.padding(vertical = 8.dp), color = VegBg)

                            list.forEach { p ->
                                val shiftColor = if (p.time24 in 600..1359) VegOrange else Color(0xFF512DA8)
                                val shiftIcon = if (p.time24 in 600..1359) "🌅" else "🌙"

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .background(VegBg, RoundedCornerShape(8.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("👤 ${p.customerName}", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = VegGreenDark)
                                            Text("$shiftIcon ${p.time}", fontSize = 10.sp, color = shiftColor, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = "${p.profit.fmt()} லாபம்",
                                            color = if (p.profit >= 0) VegGreenMid else Color.Red,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    p.getItems().forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 2.dp, bottom = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("🥬 ${item.name}${if (item.kg > 0) " (" + item.kg.fmtKg() + ")" else ""}", fontSize = 11.sp, color = Color.Gray)
                                            Row {
                                                Text(item.amt.fmt(), color = VegGreenMid, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                if (item.cost > 0) {
                                                    Text(" -${item.cost.fmt()}=${(item.amt - item.cost).fmt()}", color = Color.Gray, fontSize = 9.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================
// HISTORY SCREEN
// ============================================
@Composable
fun HistoryScreen(
    purchases: List<PurchaseEntity>,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    val context = LocalContext.current
    var searchKey by remember { mutableStateOf("") }
    var searchDate by remember { mutableStateOf("") }
    var isAmountVisible by remember { mutableStateOf(false) }

    val filtered = purchases.filter { p ->
        val nameOk = searchKey.isBlank() || p.customerName.contains(searchKey, ignoreCase = true)
        val dateOk = searchDate.isBlank() || p.date == searchDate
        nameOk && dateOk
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Search controls
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🔍 தேடல்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    OutlinedTextField(
                        value = searchKey,
                        onValueChange = { searchKey = it },
                        placeholder = { Text("Customer பெயர்...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி வடிகட்டி", value = searchDate, onValueChange = { searchDate = it })
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { isAmountVisible = !isAmountVisible },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAmountVisible) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                        ),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text(
                            text = if (isAmountVisible) "🙈 தொகை மறை" else "👁 தொகை பார்க்க",
                            color = if (isAmountVisible) Color.Red else VegGreenDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // List
        if (filtered.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📜", fontSize = 38.sp)
                        Text("History இல்லை", fontSize = 13.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text("Bill save பண்ணும்போது இங்க வரும்", fontSize = 11.sp, color = Color.LightGray)
                    }
                }
            }
        } else {
            items(filtered) { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = VegCardBg),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("👤 ${p.customerName}", fontWeight = FontWeight.ExtraBold, color = VegGreenDark, fontSize = 13.sp)
                                Text("📅 ${p.date} ${p.time}", fontSize = 10.sp, color = Color.Gray)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (isAmountVisible) p.totalAmount.fmt() else "₹ ••••",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = VegGreenMid
                                )
                                IconButton(onClick = { onDelete(p.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 8.dp), color = VegBg)

                        // items
                        p.getItems().forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("🥬 ${item.name}${if (item.kg > 0) " (" + item.kg.fmtKg() + ")" else ""}", fontSize = 12.sp)
                                Text(if (isAmountVisible) item.amt.fmt() else "••••", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        // Re-share button
                        Button(
                            onClick = {
                                val lines = mutableListOf<String>()
                                lines.add("🚛 *காய்கறி கடை*")
                                lines.add("📅 " + p.date + " " + p.time)
                                lines.add("👤 " + p.customerName)
                                lines.add("──────────────")
                                p.getItems().forEach { item ->
                                    lines.add("🥬 ${item.name}${if (item.kg > 0) " (" + item.kg.fmtKg() + ")" else ""}: ${item.amt.fmt()}")
                                }
                                lines.add("──────────────")
                                lines.add("💰 *மொத்தம்: ${p.totalAmount.fmt()}*")
                                lines.add("நன்றி! மீண்டும் வாங்க 🙏")
                                val txt = lines.joinToString("\n")

                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, txt)
                                    `package` = "com.whatsapp"
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, txt)
                                    }, "Share Bill"))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        ) {
                            Text("WhatsApp அனுப்பு", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Clear All history
        if (filtered.isNotEmpty()) {
            item {
                Button(
                    onClick = { onClearAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("🗑️ History எல்லாம் Clear பண்ணு", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

// ============================================
// EXPENSE SCREEN
// ============================================
@Composable
fun ExpenseScreen(
    expenses: List<ExpenseEntity>,
    wastes: List<WasteEntity>,
    stocks: List<StockEntity>,
    onAddExpense: (String, Double, String) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onClearExpenses: () -> Unit,
    onAddWaste: (String, Double, Double, String) -> Unit,
    onDeleteWaste: (Long) -> Unit,
    onClearWastes: () -> Unit
) {
    var expDesc by remember { mutableStateOf("") }
    var expAmt by remember { mutableStateOf("") }
    var expDate by remember { mutableStateOf(getTodayDate()) }

    var wasteVeg by remember { mutableStateOf("") }
    var wasteKg by remember { mutableStateOf("") }
    var wastePrice by remember { mutableStateOf("") }
    var wasteDate by remember { mutableStateOf(getTodayDate()) }

    val vegSuggestions = remember(stocks) { stocks.map { it.name }.distinct() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Add Expense Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("💸 செலவு சேர்க்க", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    OutlinedTextField(
                        value = expDesc,
                        onValueChange = { expDesc = it },
                        label = { Text("செலவு விவரம்") },
                        placeholder = { Text("பெட்ரோல், கூலி, பை...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = expAmt,
                        onValueChange = { expAmt = it },
                        label = { Text("தொகை (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி", value = expDate, onValueChange = { expDate = it })

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val amt = expAmt.toDoubleOrNull() ?: 0.0
                            if (expDesc.isNotBlank() && amt > 0) {
                                onAddExpense(expDesc, amt, expDate)
                                expDesc = ""
                                expAmt = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text("✅ செலவு சேர்க்க", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Add Waste Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🗑️ Waste சேர்க்க", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    VegSuggestionTextField(
                        value = wasteVeg,
                        onValueChange = { wasteVeg = it },
                        suggestions = vegSuggestions,
                        label = "காய்கறி"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wasteKg,
                            onValueChange = { wasteKg = it },
                            label = { Text("Waste (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = wastePrice,
                            onValueChange = { wastePrice = it },
                            label = { Text("விலை (₹/kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DateSelector(label = "தேதி", value = wasteDate, onValueChange = { wasteDate = it })

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val kg = wasteKg.toDoubleOrNull() ?: 0.0
                            val pr = wastePrice.toDoubleOrNull() ?: 0.0
                            if (wasteVeg.isNotBlank() && kg > 0 && pr > 0) {
                                onAddWaste(wasteVeg, kg, pr, wasteDate)
                                wasteVeg = ""
                                wasteKg = ""
                                wastePrice = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text("✅ Waste சேர்க்க", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Expenses list
        item {
            val totalExps = expenses.sumOf { it.amt }
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💸 செலவு பட்டியல்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        if (expenses.isNotEmpty()) {
                            Text("மொத்தம்: ${totalExps.fmt()}", fontWeight = FontWeight.Bold, color = Color.Red, fontSize = 12.sp)
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    if (expenses.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            Text("செலவு இல்லை", color = Color.Gray, fontSize = 11.sp)
                        }
                    } else {
                        expenses.forEach { e ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(VegBg, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(2f)) {
                                    Text("💸 " + e.desc, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(e.date, fontSize = 10.sp, color = Color.Gray)
                                }
                                Row(
                                    modifier = Modifier.weight(1.5f),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("- " + e.amt.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    IconButton(onClick = { onEditExpense(e) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = VegOrange, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onDeleteExpense(e.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Wastes list
        item {
            val totalLoss = wastes.sumOf { it.loss }
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🗑️ Waste பட்டியல்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        if (wastes.isNotEmpty()) {
                            Text("மொத்த நஷ்டம்: ${totalLoss.fmt()}", fontWeight = FontWeight.Bold, color = Color.Red, fontSize = 12.sp)
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    if (wastes.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            Text("Waste இல்லை", color = Color.Gray, fontSize = 11.sp)
                        }
                    } else {
                        wastes.forEach { w ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(VegBg, RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(2f)) {
                                    Text("🗑️ " + w.veg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("அளவு: ${w.kg.fmtKg()} | விலை: ${w.price.fmt()}/kg", fontSize = 10.sp, color = Color.Gray)
                                    Text(w.date, fontSize = 10.sp, color = Color.Gray)
                                }
                                Row(
                                    modifier = Modifier.weight(1.5f),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("- " + w.loss.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    IconButton(onClick = { onDeleteWaste(w.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (expenses.isNotEmpty()) {
                    Button(
                        onClick = { onClearExpenses() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🗑️ செலவு Clear", fontSize = 11.sp)
                    }
                }
                if (wastes.isNotEmpty()) {
                    Button(
                        onClick = { onClearWastes() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("🗑️ Waste Clear", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ============================================
// SUMMARY SCREEN
// ============================================
@Composable
fun SummaryScreen(
    stocks: List<StockEntity>,
    purchases: List<PurchaseEntity>,
    expenses: List<ExpenseEntity>,
    wastes: List<WasteEntity>
) {
    val context = LocalContext.current
    var fromDate by remember { mutableStateOf(getTodayDate()) }
    var toDate by remember { mutableStateOf(getTodayDate()) }

    val fp = purchases.filter { (fromDate.isBlank() || it.date >= fromDate) && (toDate.isBlank() || it.date <= toDate) }
    val fe = expenses.filter { (fromDate.isBlank() || it.date >= fromDate) && (toDate.isBlank() || it.date <= toDate) }
    val fw = wastes.filter { (fromDate.isBlank() || it.date >= fromDate) && (toDate.isBlank() || it.date <= toDate) }

    // Aggregate stocks
    val stockSummaryMap = remember(stocks) {
        val map = mutableMapOf<String, Triple<Double, Double, Pair<Double, Double>>>()
        stocks.forEach { s ->
            val existing = map[s.name] ?: Triple(0.0, 0.0, Pair(s.buyPrice, s.sellPrice))
            map[s.name] = Triple(
                existing.first + s.qty,
                existing.second + (s.qty * s.buyPrice),
                Pair(s.buyPrice, s.sellPrice)
            )
        }
        map
    }

    val stockTotalBuy = stockSummaryMap.values.sumOf { it.second }
    val stockTotalSell = stockSummaryMap.entries.sumOf { entry -> entry.value.first * entry.value.third.second }
    val stockTotalProfit = stockTotalSell - stockTotalBuy

    // Financial calculations
    val totalSales = fp.sumOf { it.totalAmount }
    val totalCost = fp.sumOf { it.totalCost }
    val grossProfit = totalSales - totalCost
    val totalExps = fe.sumOf { it.amt }
    val totalWaste = fw.sumOf { it.loss }
    val netProfit = grossProfit - totalExps - totalWaste

    // Build plain text report helper
    val buildSummaryText = {
        val lines = mutableListOf<String>()
        lines.add("🚛 TATA ACE VEGETABLES - FULL SUMMARY")
        lines.add("Generated: " + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
        if (fromDate.isNotBlank() || toDate.isNotBlank()) {
            lines.add("Period: " + (fromDate.ifBlank { "Start" }) + " to " + (toDate.ifBlank { "Today" }))
        }
        lines.add("======================================")

        lines.add("\n📦 STOCK DETAILS:")
        lines.add("--------------------------------------")
        stockSummaryMap.forEach { (name, info) ->
            val sellVal = info.first * info.third.second
            val pr = sellVal - info.second
            lines.add("$name:")
            lines.add("  Qty: ${info.first.fmtKg()} | Buy: ${info.third.first.fmt()}/kg | Sell: ${info.third.second.fmt()}/kg")
            lines.add("  Profit: ${if (pr >= 0) "+" else ""}${pr.fmt()}")
        }
        lines.add("Total Stock Profit: ${if (stockTotalProfit >= 0) "+" else ""}${stockTotalProfit.fmt()}")

        lines.add("\n💰 SALES SUMMARY:")
        lines.add("--------------------------------------")
        val byDate = fp.groupBy { it.date }
        byDate.forEach { (date, list) ->
            lines.add("\n📅 $date")
            list.forEach { p ->
                lines.add("  👤 ${p.customerName} - ${p.totalAmount.fmt()} (Profit: ${p.profit.fmt()})")
                p.getItems().forEach { item ->
                    lines.add("     🥬 ${item.name}${if (item.kg > 0) " (" + item.kg.fmtKg() + ")" else ""}: ${item.amt.fmt()}${if (item.cost > 0) " [Cost:" + item.cost.fmt() + "]" else ""}")
                }
            }
        }
        lines.add("\nTotal Sales: ${totalSales.fmt()}")
        lines.add("Cost: -${totalCost.fmt()}")
        lines.add("Gross Profit: ${if (grossProfit >= 0) "+" else ""}${grossProfit.fmt()}")

        if (fe.isNotEmpty()) {
            lines.add("\n💸 EXPENSES:")
            lines.add("--------------------------------------")
            fe.forEach { e -> lines.add("  ${e.date} | ${e.desc}: -${e.amt.fmt()}") }
            lines.add("Total Expenses: -${totalExps.fmt()}")
        }

        if (fw.isNotEmpty()) {
            lines.add("\n🗑️ WASTE:")
            lines.add("--------------------------------------")
            fw.forEach { w -> lines.add("  ${w.date} | ${w.veg} ${w.kg.fmtKg()}: -${w.loss.fmt()}") }
            lines.add("Total Waste Loss: -${totalWaste.fmt()}")
        }

        lines.add("\n======================================")
        lines.add("NET PROFIT: ${if (netProfit >= 0) "+" else ""}${netProfit.fmt()}")
        lines.add("======================================")
        lines.add("நன்றி! 🙏")
        lines.joinToString("\n")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Date chooser
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📅 தேதி தேர்வு", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateSelector(label = "From", value = fromDate, onValueChange = { fromDate = it }, modifier = Modifier.weight(1f))
                        DateSelector(label = "To", value = toDate, onValueChange = { toDate = it }, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            fromDate = getTodayDate()
                            toDate = getTodayDate()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VegGreenMid),
                        modifier = Modifier.fillMaxWidth().height(36.dp)
                    ) {
                        Text("இன்று மட்டும்")
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val txt = buildSummaryText()
                                val clip = ClipData.newPlainText("Summary report", txt)
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                                Toast.makeText(context, "Text Report Copied!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text("📄 Text Copy", fontSize = 11.sp, color = Color.White)
                        }

                        Button(
                            onClick = {
                                val txt = buildSummaryText()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, txt)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Summary via"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Text("🖨️ PDF / Share", fontSize = 11.sp, color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val txt = buildSummaryText()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, txt)
                                `package` = "com.whatsapp"
                            }
                            try {
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, txt)
                                }, "Share Bill"))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text("📲 WhatsApp-ல் Share", color = Color.White)
                    }
                }
            }
        }

        // Potential Stock profits card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📦 Stock Summary", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    // Table header
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Text("காய்கறி", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1.8f))
                        Text("மீதம்", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text("விற்கும்", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text("லாபம்", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                    }

                    stockSummaryMap.forEach { (name, info) ->
                        val sellVal = info.first * info.third.second
                        val pr = sellVal - info.second
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text("🥬 $name", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f))
                            Text(info.first.fmtKg(), fontSize = 11.sp, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                            Text(info.third.second.fmt(), fontSize = 11.sp, color = Color.Gray, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                            Text(
                                text = "${if (pr >= 0) "+" else ""}${pr.fmt()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (pr >= 0) VegGreenMid else Color.Red,
                                modifier = Modifier.weight(1.2f),
                                textAlign = TextAlign.End
                            )
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 8.dp), color = VegBg)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("மொத்த Stock லாபம்", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = "${if (stockTotalProfit >= 0) "+" else ""}${stockTotalProfit.fmt()}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = if (stockTotalProfit >= 0) VegGreenMid else Color.Red
                        )
                    }
                }
            }
        }

        // Financial report cards
        item {
            Card(
                border = BorderStroke(1.5.dp, VegGreenLight),
                colors = CardDefaults.cardColors(containerColor = VegCardBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val periodLabel = if (fromDate.isNotBlank() && toDate.isNotBlank()) " ($fromDate → $toDate)" else ""
                    Text("💰 நிதி சுருக்கம்$periodLabel", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("மொத்த விற்பனை", color = Color.Gray, fontSize = 12.sp)
                        Text(totalSales.fmt(), color = VegGreenMid, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("வாங்கிய செலவு", color = Color.Gray, fontSize = 12.sp)
                        Text("- " + totalCost.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Divider(modifier = Modifier.padding(vertical = 4.dp), color = VegBg)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Gross லாபம்", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("${if (grossProfit >= 0) "+" else ""}${grossProfit.fmt()}", color = if (grossProfit >= 0) VegGreenMid else Color.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("பிற செலவு", color = Color.Gray, fontSize = 12.sp)
                        Text("- " + totalExps.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Waste நஷ்டம்", color = Color.Gray, fontSize = 12.sp)
                        Text("- " + totalWaste.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Divider(modifier = Modifier.padding(vertical = 6.dp), color = VegGreenLight)
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("நிகர லாபம் (Net)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(
                            text = "${if (netProfit >= 0) "+" else ""}${netProfit.fmt()}",
                            color = if (netProfit >= 0) VegGreenMid else Color.Red,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }

        // Expenses breakdown
        if (fe.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VegCardBg),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("💸 செலவு விவரம்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                        fe.forEach { e ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(e.desc, fontSize = 12.sp)
                                Text("- " + e.amt.fmt(), color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = VegBg)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("மொத்தம்", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("- " + totalExps.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Wastes breakdown
        if (fw.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VegCardBg),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("🗑️ Waste விவரம்", fontWeight = FontWeight.Bold, color = VegGreenDark, fontSize = 13.sp)
                        Divider(modifier = Modifier.padding(vertical = 10.dp), color = VegBg)

                        fw.forEach { w ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("🥬 ${w.veg} (${w.kg.fmtKg()})", fontSize = 12.sp)
                                Text("- " + w.loss.fmt(), color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = VegBg)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("மொத்த நஷ்டம்", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("- " + totalWaste.fmt(), color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
