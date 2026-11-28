package com.aquantro.expensetracker

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aquantro.expensetracker.data.ExpenseEntity
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ExpenseTrackerApp() }
    }
}

private val categories = listOf(
    "Food", "Transport", "Shopping", "Bills", "Health",
    "Entertainment", "Education", "Salary", "Business", "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerApp(vm: ExpenseViewModel = viewModel()) {
    val context = LocalContext.current
    val transactions by vm.transactions.collectAsState()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var darkMode by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var budget by remember { mutableStateOf(prefs.getFloat("monthly_budget", 10000f).toString()) }
    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("ALL") }
    var selectedTab by remember { mutableStateOf("Overview") }
    var editing by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ExpenseEntity?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val exportCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = buildCsv(transactions)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
            scope.launch { snackbar.showSnackbar("CSV exported successfully") }
        }
    }
    val backup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = toJson(transactions)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
            scope.launch { snackbar.showSnackbar("Backup created successfully") }
        }
    }
    val restore = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read file")
                vm.restore(fromJson(text))
            }.onSuccess {
                scope.launch { snackbar.showSnackbar("Backup restored") }
            }.onFailure {
                scope.launch { snackbar.showSnackbar("Invalid backup file") }
            }
        }
    }

    val now = Calendar.getInstance()
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val monthItems = transactions.filter { it.dateMillis >= monthStart }
    val income = monthItems.filter { it.type == "INCOME" }.sumOf { it.amount }
    val expense = monthItems.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    val filtered = transactions.filter {
        (selectedType == "ALL" || it.type == selectedType) &&
        (search.isBlank() || it.title.contains(search, true) || it.category.contains(search, true) || it.note.contains(search, true))
    }
    val budgetValue = budget.toDoubleOrNull() ?: 0.0
    val overBudget = budgetValue > 0 && expense > budgetValue

    MaterialTheme(colorScheme = if (darkMode) darkColorScheme() else lightColorScheme()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                FloatingActionButton(onClick = { editing = null; showAdd = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add transaction")
                }
            },
            topBar = {
                TopAppBar(
                    title = { Text("Expense Tracker", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = {
                            darkMode = !darkMode
                            prefs.edit().putBoolean("dark", darkMode).apply()
                        }) {
                            Icon(if (darkMode) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Toggle theme")
                        }
                        IconButton(onClick = { exportCsv.launch("transactions.csv") }) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export CSV")
                        }
                        IconButton(onClick = { backup.launch("expense_backup.json") }) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Backup")
                        }
                    }
                )
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Overview", "Transactions", "Budget").forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab) }
                        )
                    }
                    TextButton(onClick = { restore.launch(arrayOf("application/json", "text/*")) }) {
                        Text("Restore")
                    }
                }

                when (selectedTab) {
                    "Overview" -> {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SummaryCard(income, expense, income - expense)
                            }
                            item {
                                Text("This month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                if (overBudget) {
                                    Text("Budget alert: you are over your monthly budget.", color = MaterialTheme.colorScheme.error)
                                } else {
                                    Text("You have used ${if (budgetValue > 0) (expense / budgetValue * 100).toInt().coerceAtMost(999) else 0}% of your budget.")
                                }
                            }
                            item {
                                Text("Weekly spending", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                SpendingChart(transactions, weekly = true)
                            }
                            item {
                                Text("Monthly spending", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                SpendingChart(transactions, weekly = false)
                            }
                            item {
                                Text("Recent transactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            items(transactions.take(5), key = { it.id }) { item ->
                                TransactionRow(item, onEdit = { editing = item; showAdd = true }, onDelete = { pendingDelete = item })
                            }
                        }
                    }
                    "Transactions" -> {
                        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            OutlinedTextField(
                                value = search, onValueChange = { search = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Search transactions") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                                listOf("ALL", "INCOME", "EXPENSE").forEach {
                                    FilterChip(selected = selectedType == it, onClick = { selectedType = it }, label = { Text(it) })
                                }
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(filtered, key = { it.id }) { item ->
                                    TransactionRow(item, onEdit = { editing = item; showAdd = true }, onDelete = { pendingDelete = item })
                                }
                            }
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Monthly budget", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Set a spending limit for the current month.")
                            OutlinedTextField(
                                value = budget, onValueChange = { budget = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Budget amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(onClick = {
                                prefs.edit().putFloat("monthly_budget", budget.toFloatOrNull() ?: 0f).apply()
                                scope.launch { snackbar.showSnackbar("Budget saved") }
                            }) { Text("Save budget") }
                            LinearProgressIndicator(
                                progress = { if (budgetValue > 0) (expense / budgetValue).toFloat().coerceIn(0f, 1f) else 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Spent: ${money(expense)} / ${money(budgetValue)}")
                            if (overBudget) Text("You exceeded your budget by ${money(expense - budgetValue)}", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddEditDialog(
            initial = editing,
            onDismiss = { showAdd = false; editing = null },
            onSave = { vm.save(it); showAdd = false; editing = null }
        )
    }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete transaction?") },
            text = { Text("This transaction will be permanently deleted from this device.") },
            confirmButton = {
                TextButton(onClick = { pendingDelete?.let(vm::delete); pendingDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SummaryCard(income: Double, expense: Double, balance: Double) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("Current balance", color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(money(balance), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Income")
                    Text("+ ${money(income)}", color = Color(0xFF16864A), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Expenses")
                    Text("- ${money(expense)}", color = Color(0xFFD34A4A), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(item: ExpenseEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text(item.category.take(1), fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(item.title, fontWeight = FontWeight.SemiBold)
                Text("${item.category} • ${dateText(item.dateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                (if (item.type == "INCOME") "+" else "-") + money(item.amount),
                color = if (item.type == "INCOME") Color(0xFF16864A) else Color(0xFFD34A4A),
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
        }
    }
}

@Composable
private fun AddEditDialog(initial: ExpenseEntity?, onDismiss: () -> Unit, onSave: (ExpenseEntity) -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amount by remember { mutableStateOf(initial?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: "EXPENSE") }
    var category by remember { mutableStateOf(initial?.category ?: "Food") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var expanded by remember { mutableStateOf(false) }
    val isValid = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add transaction" else "Edit transaction") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE"; if (category == "Salary") category = "Food" }, label = { Text("Expense") })
                    FilterChip(selected = type == "INCOME", onClick = { type = "INCOME"; category = "Salary" }, label = { Text("Income") })
                }
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text("Category: $category") }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.filter { type == "INCOME" || it != "Salary" }.forEach {
                            DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false })
                        }
                    }
                }
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") })
            }
        },
        confirmButton = {
            TextButton(enabled = isValid, onClick = {
                onSave(ExpenseEntity(
                    id = initial?.id ?: 0,
                    title = title.trim(),
                    amount = amount.toDouble(),
                    type = type,
                    category = category,
                    note = note.trim(),
                    dateMillis = initial?.dateMillis ?: System.currentTimeMillis()
                ))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SpendingChart(items: List<ExpenseEntity>, weekly: Boolean) {
    val now = Calendar.getInstance()
    val values = if (weekly) {
        (6 downTo 0).map { offset ->
            val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val start = day.clone() as Calendar
            start.set(Calendar.HOUR_OF_DAY, 0); start.set(Calendar.MINUTE, 0); start.set(Calendar.SECOND, 0); start.set(Calendar.MILLISECOND, 0)
            val end = day.clone() as Calendar
            end.set(Calendar.HOUR_OF_DAY, 23); end.set(Calendar.MINUTE, 59); end.set(Calendar.SECOND, 59); end.set(Calendar.MILLISECOND, 999)
            items.filter { it.type == "EXPENSE" && it.dateMillis in start.timeInMillis..end.timeInMillis }.sumOf { it.amount }
        }
    } else {
        (5 downTo 0).map { offset ->
            val month = Calendar.getInstance().apply { add(Calendar.MONTH, -offset) }
            val start = Calendar.getInstance().apply {
                set(month.get(Calendar.YEAR), month.get(Calendar.MONTH), 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
            }
            val end = Calendar.getInstance().apply {
                set(month.get(Calendar.YEAR), month.get(Calendar.MONTH), month.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59)
            }
            items.filter { it.type == "EXPENSE" && it.dateMillis in start.timeInMillis..end.timeInMillis }.sumOf { it.amount }
        }
    }
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val chartColor = MaterialTheme.colorScheme.primary
    Column {
        Canvas(Modifier.fillMaxWidth().height(130.dp).padding(vertical = 8.dp)) {
            val stepX = size.width / (values.size + 1)
            val points = values.mapIndexed { index, value ->
                Offset(stepX * (index + 1), size.height - (value / max).toFloat() * (size.height - 12f))
            }
            for (i in 0 until points.lastIndex) {
                drawLine(chartColor, points[i], points[i + 1], strokeWidth = 5f, cap = StrokeCap.Round)
            }
            points.forEach { drawCircle(chartColor, radius = 6f, center = it) }
        }
        Text(if (weekly) "Last 7 days" else "Last 6 months", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun money(value: Double): String =
    "₹" + String.format(Locale("en", "IN"), "%,.2f", value)

private fun dateText(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))

private fun buildCsv(items: List<ExpenseEntity>): String {
    val header = "id,title,amount,type,category,note,date\n"
    return header + items.joinToString("\n") {
        listOf(it.id.toString(), it.title, it.amount.toString(), it.type, it.category, it.note, dateText(it.dateMillis))
            .joinToString(",") { value -> "\"${value.replace("\"", "\"\"")}\"" }
    }
}

private fun toJson(items: List<ExpenseEntity>): String {
    val array = JSONArray()
    items.forEach {
        array.put(JSONObject().apply {
            put("id", it.id); put("title", it.title); put("amount", it.amount)
            put("type", it.type); put("category", it.category); put("note", it.note)
            put("dateMillis", it.dateMillis)
        })
    }
    return JSONObject().put("formatVersion", 1).put("transactions", array).toString(2)
}

private fun fromJson(text: String): List<ExpenseEntity> {
    val array = JSONObject(text).getJSONArray("transactions")
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            add(ExpenseEntity(
                title = obj.getString("title"),
                amount = obj.getDouble("amount"),
                type = obj.getString("type"),
                category = obj.getString("category"),
                note = obj.optString("note", ""),
                dateMillis = obj.getLong("dateMillis")
            ))
        }
    }
}
