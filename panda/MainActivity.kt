package com.panda.attendance

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

private val PandaInk = Color(0xFF202124)
private val PandaGreen = Color(0xFF23845D)
private val PandaBg = Color(0xFFF4F6F5)

data class WorkEntry(
    val date: String,
    val type: String,
    val dayRate: Double,
    val overtime: Double,
    val allowance: Double,
    val note: String
) {
    val pay: Double get() = dayRate * when(type) { "全天" -> 1.0; "半天" -> 0.5; else -> 0.0 } + overtime + allowance
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PandaLedger(this) }
    }
}

private fun loadEntries(context: Context): List<WorkEntry> {
    val raw = context.getSharedPreferences("panda_work", Context.MODE_PRIVATE).getString("entries", "[]") ?: "[]"
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            WorkEntry(o.getString("date"), o.getString("type"), o.optDouble("dayRate"),
                o.optDouble("overtime"), o.optDouble("allowance"), o.optString("note"))
        }
    }.getOrDefault(emptyList())
}

private fun saveEntries(context: Context, entries: List<WorkEntry>) {
    val array = JSONArray()
    entries.forEach { e ->
        array.put(JSONObject().put("date", e.date).put("type", e.type).put("dayRate", e.dayRate)
            .put("overtime", e.overtime).put("allowance", e.allowance).put("note", e.note))
    }
    context.getSharedPreferences("panda_work", Context.MODE_PRIVATE).edit().putString("entries", array.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PandaLedger(context: Context) {
    val entries = remember { mutableStateListOf<WorkEntry>().also { it.addAll(loadEntries(context)) } }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WorkEntry?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val month = YearMonth.now()
    val monthly = entries.filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) == month }.getOrDefault(false) }
    val totalPay = monthly.sumOf { it.pay }
    val fullDays = monthly.count { it.type == "全天" }
    val halfDays = monthly.count { it.type == "半天" }
    MaterialTheme(colorScheme = lightColorScheme(primary = PandaGreen, background = PandaBg, surface = Color.White)) {
        Scaffold(
            containerColor = PandaBg,
            topBar = { TopAppBar(title = {
                Column {
                    Text("🐼 熊猫记工记账", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("每天记一笔，工资自动算", fontSize = 11.sp, color = Color.Gray)
                }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = PandaBg)) },
            floatingActionButton = {
                FloatingActionButton(onClick = { editing = null; showEditor = true }, containerColor = PandaGreen, contentColor = Color.White) {
                    Icon(Icons.Default.Add, contentDescription = "新增记工")
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Text("📊") }, label = { Text("本月战报") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Text("📒") }, label = { Text("记工明细") })
                }
            }
        ) { padding ->
            if (tab == 0) {
                Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = PandaInk)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text(month.toString() + " 工资战报", color = Color.LightGray)
                            Spacer(Modifier.height(10.dp))
                            Text("¥" + "%.2f".format(totalPay), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                            Text("本月累计应得工资", color = Color.LightGray, fontSize = 12.sp)
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SummaryMetric("出勤天数", (fullDays + halfDays).toString())
                                SummaryMetric("全天", fullDays.toString())
                                SummaryMetric("半天", halfDays.toString())
                                SummaryMetric("记录笔数", monthly.size.toString())
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("每日记工", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { tab = 1 }) { Text("查看全部") }
                    }
                    if (monthly.isEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("今天干了多少活？", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Text("点右下角 +，记录出勤、加班和补贴", color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(monthly.sortedByDescending { it.date }) { entry ->
                                EntryCard(entry, onEdit = { editing = entry; showEditor = true }, onDelete = {
                                    entries.remove(entry); saveEntries(context, entries)
                                })
                            }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                    Text("全部记工记录", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("按日期倒序排列，可修改或删除", color = Color.Gray, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    if (entries.isEmpty()) {
                        Text("还没有记录，点击 + 开始记工。", color = Color.Gray)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(entries.sortedByDescending { it.date }) { entry ->
                                EntryCard(entry, onEdit = { editing = entry; showEditor = true }, onDelete = {
                                    entries.remove(entry); saveEntries(context, entries)
                                })
                            }
                        }
                    }
                }
            }
        }
        if (showEditor) {
            WorkEditor(editing, onDismiss = { showEditor = false }, onSave = { item ->
                if (editing != null) {
                    val index = entries.indexOfFirst { it.date == editing!!.date }
                    if (index >= 0) entries[index] = item else entries.add(item)
                } else {
                    val index = entries.indexOfFirst { it.date == item.date }
                    if (index >= 0) entries[index] = item else entries.add(item)
                }
                saveEntries(context, entries)
                showEditor = false
            })
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.LightGray, fontSize = 10.sp)
    }
}

@Composable
private fun EntryCard(entry: WorkEntry, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.date + " · " + entry.type, fontWeight = FontWeight.Bold)
                Text("日薪 ¥%.2f  加班 ¥%.2f  补贴 ¥%.2f".format(entry.dayRate, entry.overtime, entry.allowance), color = Color.Gray, fontSize = 11.sp)
                if (entry.note.isNotBlank()) Text(entry.note, color = Color.Gray, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("¥%.2f".format(entry.pay), color = PandaGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Row {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑", tint = Color.Gray) }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除", tint = Color.Gray) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkEditor(old: WorkEntry?, onDismiss: () -> Unit, onSave: (WorkEntry) -> Unit) {
    var date by remember { mutableStateOf(old?.date ?: LocalDate.now().toString()) }
    var type by remember { mutableStateOf(old?.type ?: "全天") }
    var rate by remember { mutableStateOf(old?.dayRate?.toString() ?: "") }
    var overtime by remember { mutableStateOf(old?.overtime?.toString() ?: "0") }
    var allowance by remember { mutableStateOf(old?.allowance?.toString() ?: "0") }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (old == null) "新增记工" else "修改记工") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text("日期 YYYY-MM-DD") }, singleLine = true)
                Text("出勤类型", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("全天", "半天", "休息").forEach { option ->
                        FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option) })
                    }
                }
                AmountField("日薪（元）", rate) { rate = it }
                AmountField("加班费（元）", overtime) { overtime = it }
                AmountField("补贴（元）", allowance) { allowance = it }
                OutlinedTextField(note, { note = it }, label = { Text("备注（可选）") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = Color.Red, fontSize = 12.sp)
                val preview = (rate.toDoubleOrNull() ?: 0.0) * when(type) { "全天" -> 1.0; "半天" -> 0.5; else -> 0.0 } + (overtime.toDoubleOrNull() ?: 0.0) + (allowance.toDoubleOrNull() ?: 0.0)
                Text("本日预计：¥%.2f".format(preview), color = PandaGreen, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = { TextButton(onClick = {
            val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull()
            val r = rate.toDoubleOrNull()
            val o = overtime.toDoubleOrNull()
            val a = allowance.toDoubleOrNull()
            if (parsedDate == null || r == null || r < 0 || o == null || o < 0 || a == null || a < 0) {
                error = "请检查日期和金额，金额不能为负数"
            } else onSave(WorkEntry(date, type, r, o, a, note))
        }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun AmountField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
