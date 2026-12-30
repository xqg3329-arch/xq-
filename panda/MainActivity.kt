package com.panda.attendance

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val Blue = Color(0xFF2478F2)
private val Pale = Color(0xFFEAF3FF)
private val Page = Color(0xFFF4F8FF)
private val Ink = Color(0xFF17243A)
private val Muted = Color(0xFF7B8798)
private val Green = Color(0xFF15966A)

data class WorkEntry(
    val date: String, val project: String, val mode: String, val dayRate: Double,
    val morning: String, val morningHours: Double, val afternoon: String, val afternoonHours: Double,
    val overtimeHours: Double, val overtimeRate: Double, val allowance: Double,
    val customPay: Double, val useCustom: Boolean, val note: String, val photo: String
) {
    val hours: Double get() = (if (morning == "上班") morningHours else if (morning == "半天") 4.5 else 0.0) +
        (if (afternoon == "上班") afternoonHours else if (afternoon == "半天") 4.5 else 0.0)
    val days: Double get() = hours / 9.0
    val pay: Double get() = if (useCustom) customPay else dayRate * days + overtimeHours * overtimeRate + allowance
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PandaApp(this) }
    }
}

private fun loadEntries(context: Context): List<WorkEntry> {
    val raw = context.getSharedPreferences("panda_work", 0).getString("entries", "[]") ?: "[]"
    return runCatching {
        val a = JSONArray(raw)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val oldType = o.optString("type", "全天")
            WorkEntry(
                o.optString("date", LocalDate.now().toString()), o.optString("project", ""),
                o.optString("mode", "点工"), o.optDouble("dayRate", 0.0),
                o.optString("morning", if (oldType == "休息") "休息" else "上班"), o.optDouble("morningHours", 4.5),
                o.optString("afternoon", if (oldType == "全天") "上班" else "休息"), o.optDouble("afternoonHours", 4.5),
                o.optDouble("overtimeHours", 0.0), o.optDouble("overtimeRate", 0.0),
                o.optDouble("allowance", 0.0), o.optDouble("customPay", 0.0),
                o.optBoolean("useCustom", false), o.optString("note", ""), o.optString("photo", "")
            )
        }
    }.getOrDefault(emptyList())
}

private fun saveEntries(context: Context, entries: List<WorkEntry>) {
    val a = JSONArray()
    entries.forEach { e ->
        a.put(JSONObject().put("date", e.date).put("project", e.project).put("mode", e.mode)
            .put("dayRate", e.dayRate).put("morning", e.morning).put("morningHours", e.morningHours)
            .put("afternoon", e.afternoon).put("afternoonHours", e.afternoonHours)
            .put("overtimeHours", e.overtimeHours).put("overtimeRate", e.overtimeRate)
            .put("allowance", e.allowance).put("customPay", e.customPay).put("useCustom", e.useCustom)
            .put("note", e.note).put("photo", e.photo))
    }
    context.getSharedPreferences("panda_work", 0).edit().putString("entries", a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PandaApp(context: Context) {
    val entries = remember { mutableStateListOf<WorkEntry>().also { it.addAll(loadEntries(context)) } }
    var page by remember { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WorkEntry?>(null) }
    var hidden by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var defaultRate by remember { mutableStateOf(context.getSharedPreferences("panda_work", 0).getString("rate", "") ?: "") }
    val monthly = entries.filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) == month }.getOrDefault(false) }
    val total = monthly.sumOf { it.pay }
    val days = monthly.sumOf { it.days }
    val overtime = monthly.sumOf { it.overtimeHours }
    val allowance = monthly.sumOf { it.allowance }

    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Page, surface = Color.White)) {
        if (editor) {
            EditorScreen(editing, defaultRate.toDoubleOrNull() ?: 0.0, { editor = false }) { item ->
                val idx = entries.indexOfFirst { it.date == item.date }
                if (idx >= 0) entries[idx] = item else entries.add(item)
                saveEntries(context, entries)
                editor = false
            }
        } else {
            Scaffold(
                containerColor = Page,
                topBar = {
                    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("🐼 熊猫记工", fontSize = 22.sp, color = Ink, fontWeight = FontWeight.ExtraBold)
                            Text("记工更简单 · 工资更清晰", color = Blue, fontSize = 11.sp)
                        }
                        IconButton(onClick = { hidden = !hidden }) {
                            Icon(if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility, "隐藏或显示金额和工时", tint = Blue)
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(page == 0, { page = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("首页") })
                        NavigationBarItem(page == 1, { page = 1 }, icon = { Text("📒") }, label = { Text("记工明细") })
                        NavigationBarItem(page == 2, { page = 2 }, icon = { Text("¥") }, label = { Text("工资统计") })
                        NavigationBarItem(page == 3, { page = 3 }, icon = { Text("⚙") }, label = { Text("我的") })
                    }
                },
                floatingActionButton = {
                    if (page != 3) FloatingActionButton(onClick = { editing = null; editor = true }, containerColor = Blue, contentColor = Color.White) {
                        Icon(Icons.Default.Add, "新增记工")
                    }
                }
            ) { pad ->
                when (page) {
                    0 -> HomeScreen(Modifier.fillMaxSize().padding(pad), month, { month = it }, monthly, total, days, overtime, allowance, hidden,
                        { editing = it; editor = true }, { entries.remove(it); saveEntries(context, entries) })
                    1 -> RecordsScreen(Modifier.fillMaxSize().padding(pad), entries, hidden,
                        { editing = it; editor = true }, { entries.remove(it); saveEntries(context, entries) })
                    2 -> StatsScreen(Modifier.fillMaxSize().padding(pad), month, total, days, overtime, allowance, hidden)
                    else -> SettingsScreen(Modifier.fillMaxSize().padding(pad), defaultRate, hidden,
                        { defaultRate = it; context.getSharedPreferences("panda_work", 0).edit().putString("rate", it).apply() },
                        { hidden = !hidden })
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(Modifier.widthIn(min = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(label, color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun HomeScreen(modifier: Modifier, month: YearMonth, onMonth: (YearMonth) -> Unit,
    entries: List<WorkEntry>, total: Double, days: Double, overtime: Double, allowance: Double, hidden: Boolean,
    onEdit: (WorkEntry) -> Unit, onDelete: (WorkEntry) -> Unit) {
    val byDate = entries.associateBy { it.date }
    LazyColumn(modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp, bottom = 90.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Pale), shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🐼", fontSize = 42.sp)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("今天也辛苦了！", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("每天记一笔，工资自动统计", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onMonth(month.minusMonths(1)) }) { Text("‹") }
                        Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月")), Modifier.weight(1f), textAlign = TextAlign.Center, color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        TextButton(onClick = { onMonth(month.plusMonths(1)) }) { Text("›") }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        listOf("日","一","二","三","四","五","六").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = Muted, fontSize = 11.sp) }
                    }
                    val offset = month.atDay(1).dayOfWeek.value % 7
                    val cells = ((offset + month.lengthOfMonth() + 6) / 7) * 7
                    repeat(cells / 7) { week ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(7) { col ->
                                val day = week * 7 + col - offset + 1
                                Box(Modifier.weight(1f).height(52.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                                    if (day in 1..month.lengthOfMonth()) {
                                        val date = month.atDay(day).toString()
                                        val entry = byDate[date]
                                        Column(Modifier.fillMaxSize().background(if (date == LocalDate.now().toString()) Pale else Color.Transparent, RoundedCornerShape(9.dp))
                                            .clickable { entry?.let(onEdit) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text(day.toString(), color = if (entry == null) Ink else Blue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            if (entry != null) Text(if (hidden) "•••" else "¥" + "%.0f".format(entry.pay), color = Green, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text("点击有记录的日期可编辑", color = Muted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("本月出勤战报", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Metric("出勤天数", if (hidden) "**天" else "%.1f天".format(days))
                        Metric("加班时长", if (hidden) "**小时" else "%.1f小时".format(overtime))
                        Metric("补贴收入", if (hidden) "¥****" else "¥%.0f".format(allowance))
                        Metric("累计工资", if (hidden) "¥****" else "¥%.2f".format(total))
                    }
                }
            }
        }
        item { Text("本月记工记录", color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        items(entries.sortedByDescending { it.date }, key = { it.date }) { EntryRow(it, hidden, { onEdit(it) }, { onDelete(it) }) }
        if (entries.isEmpty()) item { EmptyHint() }
    }
}

@Composable
private fun RecordsScreen(modifier: Modifier, entries: List<WorkEntry>, hidden: Boolean, onEdit: (WorkEntry) -> Unit, onDelete: (WorkEntry) -> Unit) {
    LazyColumn(modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
        item { Text("全部记工记录", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        items(entries.sortedByDescending { it.date }, key = { it.date }) { EntryRow(it, hidden, { onEdit(it) }, { onDelete(it) }) }
        if (entries.isEmpty()) item { EmptyHint() }
    }
}

@Composable
private fun EntryRow(e: WorkEntry, hidden: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(e.date + " · " + e.project.ifBlank { e.mode }, color = Ink, fontWeight = FontWeight.Bold)
                Text(e.morning + " / " + e.afternoon + " · 加班 " + (if (hidden) "**小时" else "%.1f小时".format(e.overtimeHours)), color = Muted, fontSize = 10.sp)
                if (e.note.isNotBlank()) Text(e.note, color = Muted, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (hidden) "¥****" else "¥%.2f".format(e.pay), color = Green, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑", tint = Muted) }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除", tint = Muted) }
                }
            }
        }
    }
}

@Composable
private fun StatsScreen(modifier: Modifier, month: YearMonth, total: Double, days: Double, overtime: Double, allowance: Double, hidden: Boolean) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("工资统计", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月")), color = Muted)
        Card(colors = CardDefaults.cardColors(containerColor = Blue), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Text("本月累计应得工资", color = Color.White.copy(alpha = .8f))
                Text(if (hidden) "¥****" else "¥%.2f".format(total), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("出勤天数"); Text(if (hidden) "**天" else "%.1f天".format(days), fontWeight = FontWeight.Bold) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("加班时长"); Text(if (hidden) "**小时" else "%.1f小时".format(overtime), fontWeight = FontWeight.Bold) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("补贴收入"); Text(if (hidden) "¥****" else "¥%.2f".format(allowance), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier, rate: String, hidden: Boolean, onRate: (String) -> Unit, toggle: () -> Unit) {
    Column(modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("我的设置", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("默认日薪（元）", color = Ink, fontWeight = FontWeight.Bold)
                OutlinedTextField(rate, onRate, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), placeholder = { Text("设置常用日薪") })
                Text("新增记工时自动带入，可在当天修改。", color = Muted, fontSize = 11.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().clickable { toggle() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("隐私模式", color = Ink, fontWeight = FontWeight.Bold)
                    Text("隐藏首页、明细和统计中的金额及工时", color = Muted, fontSize = 11.sp)
                }
                Switch(hidden, { toggle() })
            }
        }
        Text("🐼 熊猫记工 · 个人记工记账工具", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyHint() {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🐼", fontSize = 34.sp)
            Text("还没有记工记录", color = Ink, fontWeight = FontWeight.Bold)
            Text("点击右下角 +，记录今天的出勤", color = Muted, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(old: WorkEntry?, initialRate: Double, onBack: () -> Unit, onSave: (WorkEntry) -> Unit) {
    var date by remember { mutableStateOf(old?.date ?: LocalDate.now().toString()) }
    var project by remember { mutableStateOf(old?.project ?: "") }
    var mode by remember { mutableStateOf(old?.mode ?: "点工") }
    var rate by remember { mutableStateOf((old?.dayRate ?: initialRate).takeIf { it > 0 }?.toString() ?: "") }
    var morning by remember { mutableStateOf(old?.morning ?: "上班") }
    var morningHours by remember { mutableStateOf(old?.morningHours?.toString() ?: "4.5") }
    var afternoon by remember { mutableStateOf(old?.afternoon ?: "上班") }
    var afternoonHours by remember { mutableStateOf(old?.afternoonHours?.toString() ?: "4.5") }
    var overtimeHours by remember { mutableStateOf(old?.overtimeHours?.toString() ?: "0") }
    var overtimeRate by remember { mutableStateOf(old?.overtimeRate?.toString() ?: "0") }
    var allowance by remember { mutableStateOf(old?.allowance?.toString() ?: "0") }
    var customPay by remember { mutableStateOf(old?.customPay?.toString() ?: "0") }
    var useCustom by remember { mutableStateOf(old?.useCustom ?: false) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var photo by remember { mutableStateOf(old?.photo ?: "") }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? -> photo = uri?.toString() ?: photo }
    val mh = morningHours.toDoubleOrNull() ?: 0.0
    val ah = afternoonHours.toDoubleOrNull() ?: 0.0
    val oh = overtimeHours.toDoubleOrNull() ?: 0.0
    val r = rate.toDoubleOrNull() ?: 0.0
    val ar = overtimeRate.toDoubleOrNull() ?: 0.0
    val al = allowance.toDoubleOrNull() ?: 0.0
    val ch = customPay.toDoubleOrNull() ?: 0.0
    val workedHours = (if (morning == "上班") mh else if (morning == "半天") 4.5 else 0.0) + (if (afternoon == "上班") ah else if (afternoon == "半天") 4.5 else 0.0)
    val estimate = if (useCustom) ch else r * workedHours / 9.0 + oh * ar + al

    Scaffold(containerColor = Page, topBar = {
        TopAppBar(title = { Text(if (old == null) "新增记工" else "修改记工", fontWeight = FontWeight.Bold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("取消") } })
    }, bottomBar = {
        Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("当天预计工资", color = Muted, fontSize = 11.sp)
                Text("¥%.2f".format(estimate), color = Green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = {
                val validDate = runCatching { LocalDate.parse(date) }.isSuccess
                if (!validDate || r < 0 || oh < 0 || ar < 0 || al < 0 || ch < 0 || mh < 0 || ah < 0) error = "请检查日期、工时和金额"
                else onSave(WorkEntry(date, project, mode, r, morning, mh, afternoon, ah, oh, ar, al, ch, useCustom, note, photo))
            }, shape = RoundedCornerShape(16.dp), modifier = Modifier.height(50.dp)) { Text("保存记工") }
        }
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp, bottom = 20.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("日期", color = Ink, fontWeight = FontWeight.Bold)
                        OutlinedTextField(date, { date = it }, modifier = Modifier.fillMaxWidth(), label = { Text("日期 YYYY-MM-DD") }, singleLine = true)
                        Text("工作项目", color = Ink, fontWeight = FontWeight.Bold)
                        OutlinedTextField(project, { project = it }, modifier = Modifier.fillMaxWidth(), label = { Text("工地名称 / 工作内容") }, singleLine = true)
                        Text("计工方式", color = Ink, fontWeight = FontWeight.Bold)
                        ChoiceRow(listOf("点工", "包工", "其他"), mode) { mode = it }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("上班时间", color = Ink, fontWeight = FontWeight.Bold)
                        SessionRow("上午", morning, { morning = it }, morningHours) { morningHours = it }
                        SessionRow("下午", afternoon, { afternoon = it }, afternoonHours) { afternoonHours = it }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("工资与其他费用", color = Ink, fontWeight = FontWeight.Bold)
                        AmountInput("日薪（元）", rate) { rate = it }
                        AmountInput("加班时长（小时）", overtimeHours) { overtimeHours = it }
                        AmountInput("加班单价（元/小时）", overtimeRate) { overtimeRate = it }
                        AmountInput("补贴 / 其他费用（元）", allowance) { allowance = it }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("使用自定义工资", Modifier.weight(1f), color = Ink)
                            Switch(useCustom, { useCustom = it })
                        }
                        if (useCustom) AmountInput("当天工资总额（元）", customPay) { customPay = it }
                        Text("换算：日薪 ÷ 9小时 × 实际工时 + 加班费 + 补贴", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("备注与照片留证", color = Ink, fontWeight = FontWeight.Bold)
                        OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("填写当天工作情况…") }, minLines = 2)
                        OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text(if (photo.isBlank()) "📷 选择照片留证" else "✓ 已选择照片，可重新选择") }
                        if (error.isNotBlank()) Text(error, color = Color.Red, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        options.forEach { option -> FilterChip(selected == option, { onSelect(option) }, label = { Text(option) }) }
    }
}

@Composable
private fun SessionRow(label: String, status: String, onStatus: (String) -> Unit, hours: String, onHours: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Ink, fontWeight = FontWeight.SemiBold)
        ChoiceRow(listOf("上班", "半天", "休息"), status, onStatus)
        if (status == "上班") AmountInput(label + "工时（小时）", hours, onHours)
    }
}

@Composable
private fun AmountInput(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, modifier = Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
