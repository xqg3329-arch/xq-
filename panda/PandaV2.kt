package com.panda.attendance
import android.content.Context
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.scale

private val N=Color(0xFF1687F8); private val B=Color(0xFFDCEEFF); private val G=Color(0xFF1687F8)
private val GL=Color.White; private val BG=Color(0xFFF3F8FF); private val INK=Color(0xFF17243B)
private val MUT=Color(0xFF7D8799); private val GREEN=Color(0xFF16866B)
private fun pref(c:Context)=c.getSharedPreferences("panda_work",0)
private fun cash(v:Double)="¥"+String.format(Locale.CHINA,"%,.2f",v)
private fun validBackupDate(value:String):Boolean=runCatching{LocalDate.parse(value,DateTimeFormatter.ISO_LOCAL_DATE).toString()==value}.getOrDefault(false)
private fun hours()=(1..48).map{it/2.0}
private data class LogItem(val date:String,val project:String,val attendance:String,val workHours:Double,val dayRate:Double,
 val standardHours:Double,val overtimeHours:Double,val overtimeMode:String,val overtimeValue:Double,val allowance:Double,val note:String,
 val id:String=UUID.randomUUID().toString(),val legacyJson:String="",val allowanceDetails:String="",val customPay:Double=0.0,val useCustom:Boolean=false,val workType:String="点工",val quantity:Double=1.0,val unit:String="项",val unitPrice:Double=0.0,val fixedAmount:Double=0.0){
 val days get()=when(workType){"短工"->quantity;"点工"->when(attendance){"一个工"->1.0;"半天"->0.5;"选小时"->if(standardHours>0)workHours/standardHours else 0.0;else->0.0};else->0.0}
 val countedHours get()=if(workType!="点工")0.0 else when(attendance){"一个工"->standardHours;"半天"->standardHours/2.0;"选小时"->workHours;else->0.0}
 val base get()=if(workType!="点工")0.0 else when(attendance){"一个工"->dayRate;"半天"->dayRate/2;"选小时"->if(standardHours>0)dayRate/standardHours*workHours else 0.0;else->0.0}
 val otPay get()=if(workType!="点工")0.0 else when{ overtimeMode=="默认单价"->(if(standardHours>0)dayRate/standardHours else 0.0)*overtimeHours; overtimeMode=="倍率"->(if(standardHours>0)dayRate/standardHours else 0.0)*overtimeValue*overtimeHours; overtimeMode.startsWith("换算")->(if(standardHours>0)dayRate/(if(overtimeMode=="换算标准")standardHours else overtimeMode.removePrefix("换算").toDoubleOrNull()?:standardHours) else 0.0)*overtimeHours; else->overtimeValue*overtimeHours }
 val pay get()=if(useCustom)customPay else when(workType){"包工","其他费用"->fixedAmount+allowance;"短工","工程量"->quantity*unitPrice+allowance;else->base+otPay+allowance}
}
private fun loadLogs(c:Context):List<LogItem>{
 val raw=pref(c).getString("entries","[]")?:"[]"
 return runCatching{val a=JSONArray(raw);(0 until a.length()).map{i->val o=a.getJSONObject(i)
  if(o.has("attendance")) LogItem(o.optString("date"),o.optString("project",""),o.optString("attendance","一个工"),o.optDouble("workHours",9.0),o.optDouble("dayRate",0.0),o.optDouble("standardHours",9.0),o.optDouble("overtimeHours",0.0),o.optString("overtimeMode","固定单价"),o.optDouble("overtimeValue",0.0),o.optDouble("allowance",0.0),o.optString("note",""),o.optString("id").ifBlank{UUID.randomUUID().toString()},o.toString(),o.optString("allowanceDetails",""),o.optDouble("customPay",0.0),o.optBoolean("useCustom",false),o.optString("workType","点工"),o.optDouble("quantity",1.0),o.optString("unit","项"),o.optDouble("unitPrice",0.0),o.optDouble("fixedAmount",0.0))
  else {val m=o.optString("morning","上班");val a2=o.optString("afternoon","上班");val h=(if(m=="上班")o.optDouble("morningHours",4.5) else if(m=="半天")4.5 else 0.0)+(if(a2=="上班")o.optDouble("afternoonHours",4.5) else if(a2=="半天")4.5 else 0.0);val att=if(h==0.0)"休息" else if(h>=9)"一个工" else if(h==4.5)"半天" else "选小时"
   LogItem(o.optString("date"),o.optString("project",""),att,h,o.optDouble("dayRate",0.0),9.0,o.optDouble("overtimeHours",0.0),"固定单价",o.optDouble("overtimeRate",0.0),o.optDouble("allowance",0.0),o.optString("note",""),o.optString("id").ifBlank{UUID.randomUUID().toString()},o.toString(),o.optString("allowanceDetails",""),o.optDouble("customPay",0.0),o.optBoolean("useCustom",false))}
 }}.getOrDefault(emptyList())
}
private fun saveLogs(c:Context,ls:List<LogItem>){val a=JSONArray();ls.forEach{e->val o=runCatching{JSONObject(e.legacyJson)}.getOrElse{JSONObject()};o.put("id",e.id).put("date",e.date).put("project",e.project).put("attendance",e.attendance).put("workHours",e.workHours).put("dayRate",e.dayRate).put("standardHours",e.standardHours).put("overtimeHours",e.overtimeHours).put("overtimeMode",e.overtimeMode).put("overtimeValue",e.overtimeValue).put("allowance",e.allowance).put("allowanceDetails",e.allowanceDetails).put("customPay",e.customPay).put("useCustom",e.useCustom).put("workType",e.workType).put("quantity",e.quantity).put("unit",e.unit).put("unitPrice",e.unitPrice).put("fixedAmount",e.fixedAmount).put("note",e.note);a.put(o)};pref(c).edit().putString("entries",a.toString()).apply()}
private data class ProjectRule(val dayRate:Double,val standardHours:Double,val overtimeMode:String,val overtimeValue:Double)
private fun loadProjectRule(c:Context,name:String):ProjectRule?{return runCatching{val all=JSONObject(pref(c).getString("project_rules","{}")?:"{}");val o=all.optJSONObject(name)?:return@runCatching null;ProjectRule(o.optDouble("dayRate",0.0),o.optDouble("standardHours",9.0),o.optString("overtimeMode","固定单价"),o.optDouble("overtimeValue",40.0))}.getOrNull()}
private fun saveProjectRule(c:Context,item:LogItem){if(item.project.isBlank())return;runCatching{val all=JSONObject(pref(c).getString("project_rules","{}")?:"{}");all.put(item.project,JSONObject().put("dayRate",item.dayRate).put("standardHours",item.standardHours).put("overtimeMode",item.overtimeMode).put("overtimeValue",item.overtimeValue));pref(c).edit().putString("project_rules",all.toString()).apply()}}
private data class WagePayment(val id:String,val project:String,val date:String,val amount:Double,val note:String,val method:String="转账",val receiptUri:String="",val type:String="工资结算")
private fun loadPayments(c:Context):List<WagePayment>{return runCatching{val a=JSONArray(pref(c).getString("wage_payments","[]")?:"[]");(0 until a.length()).map{i->val o=a.getJSONObject(i);WagePayment(o.optString("id"),o.optString("project"),o.optString("date"),o.optDouble("amount"),o.optString("note"),o.optString("method","转账"),o.optString("receiptUri",""),o.optString("type","工资结算"))}}.getOrDefault(emptyList())}
private fun savePayments(c:Context,items:List<WagePayment>){val a=JSONArray();items.forEach{a.put(JSONObject().put("id",it.id).put("project",it.project).put("date",it.date).put("amount",it.amount).put("note",it.note).put("method",it.method).put("receiptUri",it.receiptUri).put("type",it.type))};pref(c).edit().putString("wage_payments",a.toString()).apply()}
private fun loadAllProjectRules(c:Context):Map<String,ProjectRule>{return runCatching{val o=JSONObject(pref(c).getString("project_rules","{}")?:"{}");o.keys().asSequence().mapNotNull{k->o.optJSONObject(k)?.let{ k to ProjectRule(it.optDouble("dayRate"),it.optDouble("standardHours",9.0),it.optString("overtimeMode","固定单价"),it.optDouble("overtimeValue",40.0))}}.toMap()}.getOrDefault(emptyMap())}
private fun saveAllProjectRules(c:Context,items:Map<String,ProjectRule>){val o=JSONObject();items.forEach{(k,v)->o.put(k,JSONObject().put("dayRate",v.dayRate).put("standardHours",v.standardHours).put("overtimeMode",v.overtimeMode).put("overtimeValue",v.overtimeValue))};pref(c).edit().putString("project_rules",o.toString()).apply()}
private fun loadArchivedProjects(c:Context):Set<String>{return runCatching{val a=JSONArray(pref(c).getString("archived_projects","[]")?:"[]");(0 until a.length()).map{a.optString(it)}.filter{it.isNotBlank()}.toSet()}.getOrDefault(emptySet())}
private fun saveArchivedProjects(c:Context,items:Set<String>){val a=JSONArray();items.sorted().forEach{a.put(it)};pref(c).edit().putString("archived_projects",a.toString()).apply()}


@Composable fun PandaV2(context:Context){
 val logs=remember{mutableStateListOf<LogItem>().also{it.addAll(loadLogs(context))}}
 var splash by remember{mutableStateOf(true)};var tab by remember{mutableIntStateOf(0)};var editing by remember{mutableStateOf<LogItem?>(null)}
 var picked by remember{mutableStateOf(LocalDate.now())};var selectedProject by remember{mutableStateOf("")};var month by remember{mutableStateOf(YearMonth.now())};var hide by remember{mutableStateOf(false)};var lastBack by remember{mutableLongStateOf(0L)}
 var rate by remember{mutableStateOf(pref(context).getString("dayRate",pref(context).getString("rate","300"))?:"300")}
 var standard by remember{mutableStateOf(pref(context).getString("standardHours","9")?:"9")}
 var otMode by remember{mutableStateOf(pref(context).getString("overtimeMode","固定单价")?:"固定单价")}
 var otValue by remember{mutableStateOf(pref(context).getString("overtimeValue","40")?:"40")}
 val list=logs.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}
 val total=list.sumOf{it.pay};val days=list.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}};val ot=list.filter{it.workType=="点工"}.sumOf{it.overtimeHours};val extra=list.filter{!it.useCustom}.sumOf{it.allowance}
 BackHandler(enabled = !splash) { if (editing != null || tab == 4) { editing = null; tab = 0 } else if (tab != 0) { tab = 0 } else { val now = System.currentTimeMillis(); if (now - lastBack < 2000L) (context as? Activity)?.finish() else { lastBack = now; Toast.makeText(context, "再按一次退出熊猫记工", Toast.LENGTH_SHORT).show() } } }
 MaterialTheme(colorScheme=lightColorScheme(primary=N,secondary=G,background=BG,surface=Color.White,onSurface=INK)){
  val baseDensity=LocalDensity.current
  CompositionLocalProvider(LocalDensity provides Density(baseDensity.density*1.06f,baseDensity.fontScale)) {
  when{
   splash->Splash{ splash=false }
   editing!=null||tab==4->Editor(editing,context,picked,rate.toDoubleOrNull()?:0.0,standard.toDoubleOrNull()?:9.0,otMode,otValue.toDoubleOrNull()?:40.0,selectedProject,{editing=null;tab=0}){item->
    saveProjectRule(context,item);rate=item.dayRate.toString();standard=item.standardHours.toString();otMode=item.overtimeMode;otValue=item.overtimeValue.toString();pref(context).edit().putString("dayRate",rate).putString("standardHours",standard).putString("overtimeMode",otMode).putString("overtimeValue",otValue).putString("lastProject",item.project).apply()
    editing?.let{old->logs.removeAll{it.id==old.id}};logs.add(item);saveLogs(context,logs);month=YearMonth.from(LocalDate.parse(item.date));editing=null;tab=0}
   else->Scaffold(containerColor=BG,bottomBar={NavigationBar(containerColor=Color.White){NavigationBarItem(tab==0,{tab=0},{Icon(Icons.Default.Home,null)},label={Text("首页")},colors=nav());NavigationBarItem(tab==1,{tab=1},{Icon(Icons.Default.BarChart,null)},label={Text("统计")},colors=nav());NavigationBarItem(tab==2,{tab=2},{Icon(Icons.Default.Person,null)},label={Text("我的")},colors=nav())}},
    floatingActionButton={if(tab!=2 && tab!=3 && tab!=6)FloatingActionButton(onClick={picked=LocalDate.now();editing=null;tab=4},containerColor=G,contentColor=Color.White){Text("记一笔",fontWeight=FontWeight.Bold,fontSize=13.sp)}}){pad->
     when(tab){
      0->Home(Modifier.fillMaxSize().padding(pad),month,{month=it},list,logs.toList(),total,days,ot,extra,list.sumOf{it.pay}-loadPayments(context).filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}.sumOf{it.amount},hide,{d,e->picked=d;editing=e;tab=4},{e->logs.remove(e);saveLogs(context,logs)},{hide=!hide},{name->selectedProject=name},{tab=3},{tab=1},{tab=5},{tab=2},{tab=6})
      5->RecordsScreen(Modifier.fillMaxSize().padding(pad),month,{month=it},logs.toList(),hide,{d,e->picked=d;editing=e;tab=4},{e->logs.remove(e);saveLogs(context,logs)})
      6->ProjectsScreen(Modifier.fillMaxSize().padding(pad),context,logs.toList()){oldName,newName->logs.indices.forEach{i->if(logs[i].project==oldName)logs[i]=logs[i].copy(project=newName)};saveLogs(context,logs);val renamedPayments=loadPayments(context).map{if(it.project==oldName)it.copy(project=newName)else it};savePayments(context,renamedPayments)}
      1->Stats(Modifier.fillMaxSize().padding(pad),month,{month=it},logs.toList(),hide)
      3->PayrollScreen(Modifier.fillMaxSize().padding(pad),context,logs.toList(),hide)
      else->Settings(Modifier.fillMaxSize().padding(pad),context,logs.toList(),rate,standard,otMode,otValue,hide,{rate=it;pref(context).edit().putString("dayRate",it).apply()},{standard=it;pref(context).edit().putString("standardHours",it).apply()},{otMode=it;pref(context).edit().putString("overtimeMode",it).apply()},{otValue=it;pref(context).edit().putString("overtimeValue",it).apply()},{hide=!hide},{oldName,newName->logs.indices.forEach{i->if(logs[i].project==oldName)logs[i]=logs[i].copy(project=newName)};saveLogs(context,logs);val ps=loadPayments(context).map{if(it.project==oldName)it.copy(project=newName)else it};savePayments(context,ps)}){restored->logs.clear();logs.addAll(restored);rate=pref(context).getString("dayRate","300")?:"300";standard=pref(context).getString("standardHours","9")?:"9";otMode=pref(context).getString("overtimeMode","固定单价")?:"固定单价";otValue=pref(context).getString("overtimeValue","40")?:"40"}
     }
    }
  }
  }
 }
}
@Composable private fun nav()=NavigationBarItemDefaults.colors(selectedIconColor=G,selectedTextColor=G,unselectedIconColor=Color(0xFF9EACC4),unselectedTextColor=Color(0xFF9EACC4),indicatorColor=B)
@Composable private fun Splash(onEnter:()->Unit){
 val splashAlpha=remember{Animatable(0f)}
 LaunchedEffect(Unit){
  splashAlpha.animateTo(1f,animationSpec=tween(450,easing=FastOutSlowInEasing))
  delay(2550)
  onEnter()
 }
 Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFBFE3FF),Color(0xFFF7FBFF),Color(0xFFDCEEFF))))){
  Image(
   painter=painterResource(id=R.drawable.panda_splash),
   contentDescription="熊猫记工高清启动画面",
   modifier=Modifier.fillMaxSize().graphicsLayer{alpha=splashAlpha.value},
   contentScale=ContentScale.Crop
  )
  Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x330B4B83),Color.Transparent,Color(0x550B4B83)))))
  Column(Modifier.fillMaxSize().padding(horizontal=24.dp,vertical=34.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Text("熊猫记工",color=Color.White,fontSize=36.sp,fontWeight=FontWeight.ExtraBold)
   Spacer(Modifier.height(7.dp))
   Text("记工更轻松  工资更清晰",color=Color.White,fontSize=16.sp,fontWeight=FontWeight.Bold)
   Spacer(Modifier.weight(1f))
   Text("让每一份辛苦，都有清晰记录",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
  }
 }
}
@Composable private fun PandaArt(modifier:Modifier){Canvas(modifier){val w=size.width;val h=size.height
 drawOval(Brush.linearGradient(listOf(Color(0xFF318FE0),Color(0xFF0C4C91)),Offset(w*.2f,h*.62f),Offset(w*.8f,h)),Offset(w*.16f,h*.61f),Size(w*.68f,h*.42f))
 drawCircle(Color(0xFF17243B),w*.14f,Offset(w*.28f,h*.30f));drawCircle(Color(0xFF17243B),w*.14f,Offset(w*.72f,h*.30f))
 drawOval(Brush.linearGradient(listOf(Color.White,Color(0xFFE7F2FF)),Offset(w*.35f,h*.18f),Offset(w*.7f,h*.75f)),Offset(w*.20f,h*.20f),Size(w*.60f,h*.57f))
 drawOval(Color(0xFF17243B),Offset(w*.28f,h*.37f),Size(w*.17f,h*.19f));drawOval(Color(0xFF17243B),Offset(w*.55f,h*.37f),Size(w*.17f,h*.19f))
 drawCircle(Color.White,w*.025f,Offset(w*.39f,h*.44f));drawCircle(Color.White,w*.025f,Offset(w*.62f,h*.44f))
 drawCircle(Color(0xFFFFB8B8).copy(alpha=.42f),w*.035f,Offset(w*.29f,h*.55f));drawCircle(Color(0xFFFFB8B8).copy(alpha=.42f),w*.035f,Offset(w*.71f,h*.55f))
 drawOval(Color(0xFF17243B),Offset(w*.45f,h*.53f),Size(w*.10f,h*.065f))
 drawArc(Color(0xFF17243B),15f,150f,false,Offset(w*.42f,h*.55f),Size(w*.16f,h*.12f),style=Stroke(w*.012f))
 drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFFE27A),Color(0xFFFFB91F)),Offset(w*.25f,h*.12f),Offset(w*.75f,h*.28f)),Offset(w*.18f,h*.16f),Size(w*.64f,h*.105f),androidx.compose.ui.geometry.CornerRadius(w*.04f))
 drawArc(Color(0xFFFFB91F),180f,180f,false,Offset(w*.24f,h*.035f),Size(w*.52f,h*.25f),style=Stroke(w*.075f))
 drawRoundRect(Brush.linearGradient(listOf(Color(0xFF318FE0),Color(0xFF0C4C91)),Offset(w*.18f,h*.62f),Offset(w*.8f,h*.96f)),Offset(w*.16f,h*.62f),Size(w*.68f,h*.35f),androidx.compose.ui.geometry.CornerRadius(w*.12f))
 drawRoundRect(Color(0xFFB9DCFF),Offset(w*.43f,h*.66f),Size(w*.14f,h*.24f),androidx.compose.ui.geometry.CornerRadius(w*.035f))
 drawRoundRect(Color(0xFF173B67),Offset(w*.67f,h*.64f),Size(w*.23f,h*.27f),androidx.compose.ui.geometry.CornerRadius(w*.035f))
 drawRoundRect(Color(0xFFF8FBFF),Offset(w*.70f,h*.68f),Size(w*.17f,h*.19f),androidx.compose.ui.geometry.CornerRadius(w*.018f))
 drawCircle(Color(0xFF1687F8),w*.025f,Offset(w*.785f,h*.76f))
 drawRoundRect(Color(0xFF17243B),Offset(w*.02f,h*.66f),Size(w*.24f,h*.09f),androidx.compose.ui.geometry.CornerRadius(w*.05f))
 drawCircle(Color(0xFFF8FBFF),w*.085f,Offset(w*.08f,h*.64f))
}}
@Composable private fun PageHeading(title:String,subtitle:String){Column(verticalArrangement=Arrangement.spacedBy(3.dp)){Text(title,color=INK,fontSize=23.sp,fontWeight=FontWeight.ExtraBold);Text(subtitle,color=MUT,fontSize=11.sp)}}
@Composable private fun Metric(label:String,value:String){Column{Text(value,color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Bold);Text(label,color=Color(0xFFB6C3D9),fontSize=10.sp)}}
@Composable private fun Week(){Row(Modifier.fillMaxWidth()){listOf("日","一","二","三","四","五","六").forEach{Text(it,Modifier.weight(1f),textAlign=TextAlign.Center,color=MUT,fontSize=11.sp)}}}
@Composable
private fun HomeCalendar(month:YearMonth,items:List<LogItem>,hide:Boolean,onMonth:(YearMonth)->Unit,onPick:(LocalDate,LogItem?)->Unit){
 val byDate=items.groupBy{it.date}
 Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){
  Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("出勤日历",Modifier.weight(1f),color=INK,fontSize=15.sp,fontWeight=FontWeight.Bold)
    TextButton(onClick={onMonth(month.minusMonths(1))}){Text("‹",color=N,fontSize=22.sp)}
    Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月")),color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
    TextButton(onClick={onMonth(month.plusMonths(1))}){Text("›",color=N,fontSize=22.sp)}
    TextButton(onClick={onPick(LocalDate.now(),byDate[LocalDate.now().toString()]?.firstOrNull())}){Text("今天",color=N,fontSize=12.sp,fontWeight=FontWeight.Bold)}
   }
   Week()
   val offset=month.atDay(1).dayOfWeek.value%7
   val rows=((offset+month.lengthOfMonth()+6)/7)
   repeat(rows){week->
    Row(Modifier.fillMaxWidth()){
     repeat(7){column->
      val day=week*7+column-offset+1
      Box(Modifier.weight(1f).height(74.dp).padding(2.dp),contentAlignment=Alignment.Center){
       if(day in 1..month.lengthOfMonth()){
        val date=month.atDay(day)
        val dayItems=byDate[date.toString()].orEmpty()
        val workUnits=dayItems.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+dayItems.filter{it.workType=="短工"}.sumOf{it.days}
        val overtime=dayItems.fold(0.0){total,entry->
         val value=entry.overtimeHours
         if(value.isFinite()&&value>0.0)total+value else total
        }
        val dayColor=when{dayItems.any{it.workType=="点工"&&it.attendance=="一个工"}->Color(0xFF2878C7);dayItems.any{it.workType=="点工"&&(it.attendance=="半天"||it.attendance=="选小时")}||dayItems.any{it.workType=="短工"||it.workType=="工程量"}->Color(0xFF7657B8);dayItems.any{it.attendance=="休息"}->Color(0xFF278A78);else->Color(0xFF2878C7)}
        Column(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(if(dayItems.isNotEmpty())dayColor else BG).clickable{onPick(date,dayItems.firstOrNull())}.padding(vertical=1.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp,Alignment.CenterVertically)){
         Text("$day",color=if(dayItems.isNotEmpty())Color.White else if(date==LocalDate.now())N else INK,fontWeight=FontWeight.ExtraBold,fontSize=13.sp,maxLines=1)
         if(workUnits>0.0)Text(if(workUnits%1.0==0.0)"${workUnits.toInt()}工" else String.format(Locale.CHINA,"%.1f工",workUnits),fontSize=10.sp,color=Color.White,maxLines=1,fontWeight=FontWeight.ExtraBold)
         if(overtime>0.0)Text((if(overtime%1.0==0.0)overtime.toInt().toString()else String.format(Locale.CHINA,"%.1f",overtime))+"H",fontSize=11.sp,color=Color(0xFFFFC6FF),maxLines=1,fontWeight=FontWeight.ExtraBold)
        }
       }
      }
     }
    }
   }
   Row(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
    Text("● 工数",color=GREEN,fontSize=10.sp,fontWeight=FontWeight.SemiBold)
    Text("● 加班小时",color=Color(0xFF9B59D0),fontSize=10.sp,fontWeight=FontWeight.SemiBold)
    Spacer(Modifier.weight(1f))
    Text("点击日期进入记工",color=MUT,fontSize=10.sp)
   }
  }
 }
}

@Composable
private fun Home(
 modifier:Modifier, month:YearMonth, onMonth:(YearMonth)->Unit, items:List<LogItem>, allItems:List<LogItem>,
 total:Double, days:Double, ot:Double, extra:Double, pending:Double, hide:Boolean,
 onPick:(LocalDate,LogItem?)->Unit, onDelete:(LogItem)->Unit, onToggleHide:()->Unit,
 onProjectSelected:(String)->Unit, onPayroll:()->Unit, onStats:()->Unit, onRecords:()->Unit, onSettings:()->Unit, onProjects:()->Unit
){
 val today=LocalDate.now()
 val projectNames=allItems.map{it.project}.filter{it.isNotBlank()}.distinct()
 var currentProject by remember(projectNames){mutableStateOf(projectNames.firstOrNull()?: "请选择项目")}
  LaunchedEffect(currentProject){onProjectSelected(if(currentProject=="请选择项目") "" else currentProject)}
 var wageExpanded by remember{mutableStateOf(true)}
 val homeDensity=LocalDensity.current
 CompositionLocalProvider(LocalDensity provides Density(homeDensity.density*0.90f,homeDensity.fontScale)) {
 LazyColumn(modifier.padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(top=5.dp,bottom=80.dp)){
  item{Row(Modifier.fillMaxWidth().padding(horizontal=3.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){Text("熊猫记工",color=INK,fontSize=21.sp,fontWeight=FontWeight.ExtraBold);Text("工人工作台  ·  "+today.format(DateTimeFormatter.ofPattern("yyyy年M月d日 E",Locale.CHINA)),color=MUT,fontSize=11.sp)}
   IconButton(onClick=onPayroll){Icon(Icons.Default.ReceiptLong,"工资流水",tint=N)}
   TextButton(onClick=onToggleHide){Icon(if(hide)Icons.Default.VisibilityOff else Icons.Default.Visibility,null,tint=N);Text(if(hide)"显示"else"隐私",color=N,fontSize=11.sp)}
  }}

  item{Card(colors=CardDefaults.cardColors(containerColor=N),shape=RoundedCornerShape(17.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().clickable{wageExpanded=!wageExpanded}.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月"))+" · 应得工资",color=Color(0xFFD8E9FF),fontSize=11.sp);Text(if(hide)"¥ ••••••"else cash(total),color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)};Column(horizontalAlignment=Alignment.End){Text("待结算",color=Color(0xFFD8E9FF),fontSize=10.sp);Text(if(hide)"¥••••"else cash(pending),color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Bold);Text(if(wageExpanded)"收起详情⌃"else"展开详情⌄",color=Color(0xFFD8E9FF),fontSize=10.sp)}}
   if(wageExpanded){Divider(color=Color(0x5588BFFF));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("出勤工数","%.1f工".format(days));Metric("加班时长","%.1f小时".format(ot));Metric("补贴费用",if(hide)"¥••••"else cash(extra))}}
  }}}
  item{HomeCalendar(month,items,hide,onMonth){date,entry->onPick(date,entry)}}
  item{Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFE5F2FF)),shape=RoundedCornerShape(15.dp)){Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("记工有记录，工资更清楚",color=Color(0xFF145FA8),fontSize=13.sp,fontWeight=FontWeight.Bold);Text("每天记一笔，月底自动汇总出勤与收入",color=Color(0xFF52789E),fontSize=10.sp)};Text("熊猫记工",color=N,fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}}}
  item{Row(verticalAlignment=Alignment.CenterVertically){Text("最近记工",Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold,fontSize=15.sp);TextButton(onClick=onRecords){Text("全部记录 ›",color=N,fontSize=11.sp)}}}
  if(items.isEmpty())item{Text("还没有记工记录，点击「立即记工」开始记录。",Modifier.fillMaxWidth().padding(18.dp),color=MUT,fontSize=12.sp,textAlign=TextAlign.Center)}
  else items(items.sortedByDescending{it.date}.take(5),key={it.id}){e->EntryCard(e,hide,{onPick(LocalDate.parse(e.date),e)},{onDelete(e)})}
 }
 }
}
@Composable
private fun ProjectsScreen(modifier:Modifier,context:Context,logs:List<LogItem>,onRename:(String,String)->Unit){
 val rules=remember{mutableStateMapOf<String,ProjectRule>().also{it.putAll(loadAllProjectRules(context))}}
 val payments=remember{loadPayments(context)}
 val archived=remember{mutableStateOf(loadArchivedProjects(context))}
 val names=(rules.keys+logs.map{it.project}.filter{it.isNotBlank()}+payments.map{it.project}).distinct().sorted()
 var showArchived by remember{mutableStateOf(false)}
 var showEditor by remember{mutableStateOf(false)}
 var editName by remember{mutableStateOf("")}
 var projectName by remember{mutableStateOf("")}
 var projectRate by remember{mutableStateOf("300")}
 var projectHours by remember{mutableStateOf("9")}
 var projectMode by remember{mutableStateOf("固定单价")}
 var projectValue by remember{mutableStateOf("40")}
 var error by remember{mutableStateOf("")}
 val visibleNames=names.filter{archived.value.contains(it)==showArchived}
 LazyColumn(modifier.padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=14.dp,bottom=90.dp)){
  item{PageHeading("项目管理","独立管理项目、工资规则、收支与完工归档")}
  item{Card(colors=CardDefaults.cardColors(containerColor=N),shape=RoundedCornerShape(17.dp),elevation=CardDefaults.cardElevation(2.dp)){Row(Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("项目总数",color=Color(0xFFD8E9FF),fontSize=11.sp);Text("${names.count{!archived.value.contains(it)}}",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Bold)};Column(horizontalAlignment=Alignment.End){Text("累计记工收入",color=Color(0xFFD8E9FF),fontSize=11.sp);Text(cash(logs.sumOf{it.pay}),color=Color.White,fontSize=21.sp,fontWeight=FontWeight.ExtraBold)}}}}
  item{Button(onClick={editName="";projectName="";projectRate="300";projectHours="9";projectMode="固定单价";projectValue="40";error="";showEditor=true},modifier=Modifier.fillMaxWidth().height(46.dp),shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=N)){Icon(Icons.Default.Add,null);Spacer(Modifier.width(6.dp));Text("新建项目",fontWeight=FontWeight.Bold)}}
  item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("项目列表",color=INK,fontWeight=FontWeight.Bold,fontSize=16.sp);TextButton(onClick={showArchived=!showArchived}){Text(if(showArchived)"查看进行中项目"else"查看已归档项目",color=N)}}}
  if(visibleNames.isEmpty())item{Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.fillMaxWidth().padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(if(showArchived)"暂无已归档项目"else"还没有项目",color=INK,fontWeight=FontWeight.Bold);Text(if(showArchived)"完工项目归档后会显示在这里。"else"点击「新建项目」建立项目并设置独立工资规则。",color=MUT,fontSize=12.sp)}}}
  else visibleNames.forEach{name->
   val rows=logs.filter{it.project==name};val earned=rows.sumOf{it.pay};val projectPayments=payments.filter{it.project==name};val received=projectPayments.filter{it.type!="扣款"}.sumOf{it.amount};val deductions=projectPayments.filter{it.type=="扣款"}.sumOf{it.amount};val outstanding=earned-received-deductions;val currentRows=rows.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==YearMonth.now()}.getOrDefault(false)};val rule=rules[name]
   item{Card(Modifier.fillMaxWidth().clickable{editName=name;projectName=name;projectRate=(rule?.dayRate?:300.0).toString();projectHours=(rule?.standardHours?:9.0).toString();projectMode=rule?.overtimeMode?:"固定单价";projectValue=(rule?.overtimeValue?:40.0).toString();error="";showEditor=true},colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text(name,Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold,fontSize=15.sp);Text(if(showArchived)"已完工归档"else"进行中",color=if(showArchived)MUT else GREEN,fontSize=11.sp,fontWeight=FontWeight.Bold)};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("累计应得",color=MUT,fontSize=10.sp);Text(cash(earned),color=N,fontWeight=FontWeight.Bold,fontSize=14.sp)};Column{Text("已收/借支",color=MUT,fontSize=10.sp);Text(cash(received),color=GREEN,fontWeight=FontWeight.Bold,fontSize=14.sp)};Column{Text("扣款",color=MUT,fontSize=10.sp);Text(cash(deductions),color=Color(0xFFDA8A24),fontWeight=FontWeight.Bold,fontSize=14.sp)};Column{Text("未结",color=MUT,fontSize=10.sp);Text(cash(outstanding),color=if(outstanding>0)N else GREEN,fontWeight=FontWeight.Bold,fontSize=14.sp)}};Text("本月工时 %.1f 小时 · 本月工资 ".format(currentRows.filter{it.workType=="点工"}.sumOf{it.countedHours})+cash(currentRows.sumOf{it.pay}),color=MUT,fontSize=11.sp);Text(if(rule!=null)"日薪 ${cash(rule.dayRate)} · 标准工时 ${rule.standardHours} 小时 · 加班"+if(rule.overtimeMode=="倍率")" ${rule.overtimeValue} 倍"else" ${cash(rule.overtimeValue)}/小时" else "尚未设置独立工资规则",color=MUT,fontSize=11.sp);Divider(color=BG);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("出勤 %.1f 天".format(rows.sumOf{it.days}),color=MUT,fontSize=10.sp);Text("加班 %.1f 小时".format(rows.sumOf{it.overtimeHours}),color=MUT,fontSize=10.sp);Text("补贴 "+cash(rows.filter{!it.useCustom}.sumOf{it.allowance}),color=MUT,fontSize=10.sp)};Text("最近记工："+(rows.maxByOrNull{it.date}?.date ?: "暂无记录"),color=MUT,fontSize=10.sp);Text("点击卡片编辑项目资料与工资规则",color=N,fontSize=10.sp)}}}
  }
 }
 if(showEditor)AlertDialog(onDismissRequest={showEditor=false},title={Text(if(editName.isBlank())"新建项目"else"编辑项目")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){Field("项目名称",projectName){projectName=it};Field("项目日薪（元）",projectRate){projectRate=it};Field("标准工时",projectHours){projectHours=it};Choice(listOf("固定单价","倍率"),projectMode){projectMode=it};Field(if(projectMode=="倍率")"加班倍率"else"加班单价（元/小时）",projectValue){projectValue=it};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val n=projectName.trim();val rate=projectRate.toDoubleOrNull();val hours=projectHours.toDoubleOrNull();val value=projectValue.toDoubleOrNull();if(n.isBlank()||rate==null||rate<0||hours==null||hours<=0||value==null||value<0)error="请填写有效的项目名称和工资规则"else if(editName.isBlank()&&names.contains(n))error="项目名称已存在"else{if(editName.isNotBlank()&&editName!=n){val old=rules.remove(editName);if(old!=null)rules[n]=old;val nextArchived=archived.value.toMutableSet().also{if(it.remove(editName))it.add(n)};archived.value=nextArchived;saveArchivedProjects(context,nextArchived);onRename(editName,n)};rules[n]=ProjectRule(rate,hours,projectMode,value);saveAllProjectRules(context,rules.toMap());showEditor=false;error=""}}){Text("保存项目")}},dismissButton={Row{if(editName.isNotBlank())TextButton(onClick={val next=archived.value.toMutableSet();if(next.contains(editName))next.remove(editName)else next.add(editName);archived.value=next;saveArchivedProjects(context,next);showEditor=false}){Text(if(archived.value.contains(editName))"取消归档"else"完工归档",color=if(archived.value.contains(editName))N else Color(0xFFDA8A24))};TextButton(onClick={showEditor=false}){Text("取消")}}})
}
@Composable
private fun RecordsScreen(
 modifier:Modifier, month:YearMonth, onMonth:(YearMonth)->Unit, allItems:List<LogItem>, hide:Boolean,
 onPick:(LocalDate,LogItem?)->Unit, onDelete:(LogItem)->Unit
){
 val records=allItems.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}.sortedByDescending{it.date}
 val income=records.sumOf{it.pay}
 val days=records.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}}
 val overtime=records.filter{it.workType=="点工"}.sumOf{it.overtimeHours}
 val workHours=records.filter{it.workType=="点工"}.sumOf{it.countedHours}
 LazyColumn(modifier.padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(11.dp),contentPadding=PaddingValues(top=13.dp,bottom=96.dp)){
  item{PageHeading("记工明细","按月份查看出勤、补记日期与每日工资")}
  item{Row(Modifier.fillMaxWidth().padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically){Text("本月共 ${records.size} 笔记录",color=MUT,fontSize=11.sp);Spacer(Modifier.weight(1f));Text("点击日历日期可补记或修改",color=MUT,fontSize=10.sp)}}
  item{
   Card(elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(19.dp),colors=CardDefaults.cardColors(containerColor=N)){
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月"))+"记工汇总",Modifier.weight(1f),color=Color(0xFFD8E9FF),fontSize=12.sp)
      TextButton(onClick={onMonth(month.minusMonths(1))}){Text("‹",color=Color.White,fontSize=20.sp)}
      TextButton(onClick={onMonth(month.plusMonths(1))}){Text("›",color=Color.White,fontSize=20.sp)}
     }
     Text(if(hide)"¥ ••••••"else cash(income),color=Color.White,fontSize=28.sp,fontWeight=FontWeight.ExtraBold)
     Divider(color=Color(0x5588BFFF))
     Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("出勤天数","%.1f天".format(days));Metric("工作时长","%.1f小时".format(workHours))}
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("工资收入",if(hide)"¥••••"else cash(income));Metric("加班时长","%.1f小时".format(overtime))}
     }
    }
   }
  }
  item{
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("每日记录",Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold,fontSize=16.sp)
    TextButton(onClick={onPick(LocalDate.now(),null)}){Text("＋ 补记",color=N)}
   }
  }
  if(records.isEmpty())item{
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(16.dp)){
    Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text("这个月还没有记录",color=INK,fontWeight=FontWeight.Bold)
     Text("可以选择日期补记，不必只记录当天。",color=MUT,fontSize=12.sp)
     Button(onClick={onPick(LocalDate.now(),null)},colors=ButtonDefaults.buttonColors(containerColor=N)){Text("新增记工",color=Color.White)}
    }
   }
  }else items(records,key={it.id}){e->EntryCard(e,hide,{onPick(LocalDate.parse(e.date),e)},{onDelete(e)})}
 }
}
@Composable private fun QuickAction(symbol:String,label:String,onClick:()->Unit){
 val tint=when(label){"补记昨天"->Color(0xFF21A67A);"工资结算"->Color(0xFFFF9B38);"查看统计"->Color(0xFF8A6BE8);else->N}
 Column(Modifier.width(68.dp).clip(RoundedCornerShape(13.dp)).clickable(onClick=onClick).padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
  Box(Modifier.size(44.dp).clip(CircleShape).background(tint.copy(alpha=.13f)),contentAlignment=Alignment.Center){Text(symbol,color=tint,fontSize=22.sp,fontWeight=FontWeight.Bold)}
  Text(label,color=INK,fontSize=10.sp,fontWeight=FontWeight.Medium)
 }
}
@Composable private fun PayrollScreen(modifier:Modifier,context:Context,logs:List<LogItem>,hide:Boolean){
 val payments=remember{mutableStateListOf<WagePayment>().also{it.addAll(loadPayments(context))}}
 var settled by remember{mutableStateOf(false)}
 var show by remember{mutableStateOf(false)}
 var project by remember{mutableStateOf("")};var amount by remember{mutableStateOf("")};var date by remember{mutableStateOf(LocalDate.now().toString())};var method by remember{mutableStateOf("银行卡")};var paymentType by remember{mutableStateOf("工资结算")};var note by remember{mutableStateOf("")};var error by remember{mutableStateOf("")}
 val earned=logs.groupBy{it.project.ifBlank{"未分类项目"}}.mapValues{it.value.sumOf{e->e.pay}}
 val paid=payments.groupBy{it.project}.mapValues{it.value.sumOf{p->p.amount}};val cashPaid=payments.filter{it.type!="扣款"}.groupBy{it.project}.mapValues{it.value.sumOf{p->p.amount}};val deductions=payments.filter{it.type=="扣款"}.groupBy{it.project}.mapValues{it.value.sumOf{p->p.amount}}
 val names=(earned.keys+paid.keys).distinct().sorted()
 val outstanding=names.sumOf{((earned[it]?:0.0)-(paid[it]?:0.0)).coerceAtLeast(0.0)}
  val dueCount=names.count{((earned[it]?:0.0)-(paid[it]?:0.0))>0.009}
 LazyColumn(modifier.padding(horizontal=15.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=15.dp,bottom=90.dp)){
  item{PageHeading("工资结算","按项目核对未结工资，登记每一笔收款")}
  item{Card(elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=N)){Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("当前未结工资",color=Color(0xFFD8E9FF),fontSize=13.sp);Text(if(hide)"¥ ••••••"else cash(outstanding),color=Color.White,fontSize=30.sp,fontWeight=FontWeight.ExtraBold);Text("累计应得 "+(if(hide)"¥••••"else cash(earned.values.sum()))+"   ·   已收/借支 "+(if(hide)"¥••••"else cash(cashPaid.values.sum()))+"   ·   扣款 "+(if(hide)"¥••••"else cash(deductions.values.sum())),color=Color(0xFFD8E9FF),fontSize=11.sp);Button(onClick={project=names.firstOrNull{(earned[it]?:0.0)-(paid[it]?:0.0)>0}.orEmpty();amount="";date=LocalDate.now().toString();method="银行卡";paymentType="工资结算";note="";error="";show=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=N)){Text("去结算",fontWeight=FontWeight.Bold)}}}}
  item{Choice(listOf("未结算 ($dueCount)","资金流水 (${payments.size})"),if(settled)"资金流水 (${payments.size})"else"未结算 ($dueCount)"){settled=it.startsWith("资金流水")}}
  if(!settled){names.forEach{name->val e=earned[name]?:0.0;val p=paid[name]?:0.0;val balance=e-p;val due=balance.coerceAtLeast(0.0);val advance=(-balance).coerceAtLeast(0.0);if(due>0.009||advance>0.009)item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(16.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(name,color=INK,fontWeight=FontWeight.Bold);Text("应得 "+(if(hide)"¥••••"else cash(e))+" · 已收/借支 "+(if(hide)"¥••••"else cash(cashPaid[name]?:0.0))+" · 扣款 "+(if(hide)"¥••••"else cash(deductions[name]?:0.0)),color=MUT,fontSize=11.sp);if(due>0.009)Text("待结工资 "+(if(hide)"¥••••"else cash(due)),color=N,fontSize=19.sp,fontWeight=FontWeight.Bold);if(advance>0.009)Text("预支余额 "+(if(hide)"¥••••"else cash(advance)),color=Color(0xFFDA8A24),fontSize=17.sp,fontWeight=FontWeight.Bold)}}}}}
  else{items(payments.sortedByDescending{it.date},key={it.id}){p->Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(15.dp)){Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.project+" · "+p.date,color=INK,fontWeight=FontWeight.Bold);Text(p.type+" · "+p.method+" · "+p.note,color=MUT,fontSize=11.sp)};Text(if(hide)"¥••••"else cash(p.amount),color=GREEN,fontWeight=FontWeight.Bold)}}};if(payments.isEmpty())item{Text("还没有收款结算记录。",color=MUT)}}
 }
 if(show)AlertDialog(onDismissRequest={show=false},title={Text(when(paymentType){"借支"->"登记借支";"扣款"->"登记扣款";else->"登记工资结算"})},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){if(names.isNotEmpty())Choice(names,project){project=it};Field("收款金额（元）",amount){amount=it};Field("收款日期 YYYY-MM-DD",date){date=it};Choice(listOf("工资结算","借支","扣款"),paymentType){paymentType=it};Choice(listOf("现金","银行卡","微信","支付宝","其他"),method){method=it};Field("备注 / 对应周期",note){note=it};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val v=amount.toDoubleOrNull();val due=(earned[project]?:0.0)-(paid[project]?:0.0);if(project.isBlank()||v==null||v<=0||runCatching{LocalDate.parse(date)}.isFailure)error="请填写有效项目、金额和日期"else if(paymentType!="借支"&&v>due+0.0001)error="结算或扣款金额不能超过当前未结金额；借支请切换为借支类型"else{payments.add(WagePayment(UUID.randomUUID().toString(),project,date,v,note,method,type=paymentType));savePayments(context,payments);show=false}}){Text(when(paymentType){"借支"->"保存借支";"扣款"->"保存扣款";else->"保存结算"})}},dismissButton={TextButton(onClick={show=false}){Text("取消")}})
}
@Composable
private fun CalendarPage(
    modifier: Modifier,
    month: YearMonth,
    onMonth: (YearMonth) -> Unit,
    items: List<LogItem>,
    hide: Boolean,
    onPick: (LocalDate, LogItem?) -> Unit
) {
    val byDate = items.associateBy { it.date }
    Column(modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("出勤日历", color = INK, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(21.dp)
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onMonth(month.minusMonths(1)) }) {
                        Text("‹", color = N, fontSize = 24.sp)
                    }
                    Text(
                        month.format(DateTimeFormatter.ofPattern("yyyy年M月")),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        color = INK,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { onMonth(month.plusMonths(1)) }) {
                        Text("›", color = N, fontSize = 24.sp)
                    }
                }
                Week()
                val offset = month.atDay(1).dayOfWeek.value % 7
                val cellCount = ((offset + month.lengthOfMonth() + 6) / 7) * 7
                repeat(cellCount / 7) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = week * 7 + column - offset + 1
                            Box(
                                Modifier.weight(1f).height(51.dp).padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(day)
                                    val entry = byDate[date.toString()]
                                    Column(
                                        Modifier.fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (entry != null) Color(0xFFEAF0FB)
                                                else Color.Transparent
                                            )
                                            .clickable { onPick(date, entry) },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text("$day", color = INK)
                                        if (entry != null) {
                                            Text(entry.attendance.ifBlank { "已记工" },fontSize = 8.sp,color = N,maxLines = 1)
                                            Text(if (hide) "••" else "¥%.0f".format(entry.pay),fontSize = 9.sp,color = GREEN)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Text("点选日期，直接新增或修改当天记录", color = MUT, fontSize = 12.sp)
    }
}
@Composable private fun EntryCard(e:LogItem,hide:Boolean,onEdit:()->Unit,onDelete:()->Unit){
 val day=runCatching{LocalDate.parse(e.date)}.getOrNull()
 Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(16.dp)){
  Row(Modifier.fillMaxWidth().padding(11.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.width(48.dp).clip(RoundedCornerShape(11.dp)).background(B).padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Text(day?.dayOfMonth?.toString()?:e.date.takeLast(2),color=N,fontSize=18.sp,fontWeight=FontWeight.ExtraBold)
    Text(day?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT,Locale.CHINA)?: "",color=N,fontSize=10.sp)
   }
   Column(Modifier.weight(1f).padding(horizontal=10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
    Text(e.project.ifBlank{e.attendance},color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
    Text(when(e.workType){"点工"->e.attendance+(if(e.attendance=="选小时")" · "+e.workHours+"小时" else "")+"  加班 "+e.overtimeHours+"小时";"包工"->"包工结算 · "+cash(e.fixedAmount);"短工"->"短工 "+e.quantity+"天 × "+cash(e.unitPrice)+"/天";"工程量"->"工程量 "+e.quantity+" "+e.unit+" × "+cash(e.unitPrice);else->"其他费用 · "+cash(e.fixedAmount)},color=MUT,fontSize=10.sp)
    if(e.allowanceDetails.isNotBlank())Text("补贴："+e.allowanceDetails,color=MUT,fontSize=10.sp)
    if(e.note.isNotBlank())Text(e.note,color=MUT,fontSize=10.sp,maxLines=1)
   }
   Column(horizontalAlignment=Alignment.End){
    Text(if(hide)"¥••••" else "+"+cash(e.pay),color=N,fontWeight=FontWeight.ExtraBold,fontSize=14.sp)
    Row{IconButton(onClick=onEdit){Icon(Icons.Default.Edit,"编辑",tint=MUT)};IconButton(onClick=onDelete){Icon(Icons.Default.Delete,"删除",tint=MUT)}}
   }
  }
 }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Stats(modifier:Modifier,month:YearMonth,onMonth:(YearMonth)->Unit,items:List<LogItem>,hide:Boolean){
  var scope by remember{mutableStateOf("本月")}
  var selected by remember(month,scope){mutableStateOf("全部项目")}
  var rangeStart by remember{mutableStateOf(LocalDate.now().withDayOfMonth(1))}
  var rangeEnd by remember{mutableStateOf(LocalDate.now())}
  var dateTarget by remember{mutableStateOf("start")}
  var showDatePicker by remember{mutableStateOf(false)}
  val pickerState= rememberDatePickerState(initialSelectedDateMillis=rangeStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
  val validRange=!rangeStart.isAfter(rangeEnd)
  val scopedItems=when(scope){
   "本年"->items.filter{runCatching{LocalDate.parse(it.date).year==month.year}.getOrDefault(false)}
   "上月"->items.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month.minusMonths(1)}.getOrDefault(false)}
   "自定义"->if(validRange)items.filter{runCatching{val d=LocalDate.parse(it.date);!d.isBefore(rangeStart)&&!d.isAfter(rangeEnd)}.getOrDefault(false)}else emptyList()
   else->items.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}
  }
  val projectNames=listOf("全部项目")+scopedItems.map{it.project}.filter{it.isNotBlank()}.distinct().sorted()
  val filtered=if(selected=="全部项目")scopedItems else scopedItems.filter{it.project==selected}
  val custom=filtered.filter{it.useCustom}.sumOf{it.customPay};val regular=filtered.filter{it.workType=="点工"&&!it.useCustom};val base=regular.sumOf{it.base};val overtime=regular.sumOf{it.otPay};val contractPay=filtered.filter{it.workType=="包工"&&!it.useCustom}.sumOf{it.fixedAmount};val shortPay=filtered.filter{it.workType=="短工"&&!it.useCustom}.sumOf{it.quantity*it.unitPrice};val quantityPay=filtered.filter{it.workType=="工程量"&&!it.useCustom}.sumOf{it.quantity*it.unitPrice};val otherPay=filtered.filter{it.workType=="其他费用"&&!it.useCustom}.sumOf{it.fixedAmount};val extra=filtered.filter{!it.useCustom}.sumOf{it.allowance};val total=filtered.sumOf{it.pay};val days=filtered.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}};val workHours=filtered.filter{it.workType=="点工"}.sumOf{it.countedHours};val ot=filtered.filter{it.workType=="点工"}.sumOf{it.overtimeHours};val fullDays=regular.filter{it.attendance=="一个工"}.map{it.date}.distinct().size;val halfDays=regular.filter{it.attendance=="半天"}.map{it.date}.distinct().size;val hourlyDays=regular.filter{it.attendance=="选小时"}.map{it.date}.distinct().size;val restDays=regular.filter{it.attendance=="休息"}.map{it.date}.distinct().size;val overtimeEntries=regular.filter{it.overtimeHours>0}.map{it.date}.distinct().size;val averagePerWorkday=if(days>0)total/days else 0.0;val recordDays=filtered.map{it.date}.distinct().size;val averagePerRecordDay=if(recordDays>0)total/recordDays else 0.0
  val periodLabel=when(scope){"本年"->month.year.toString()+"年";"上月"->month.minusMonths(1).format(DateTimeFormatter.ofPattern("yyyy年M月")); "自定义"->rangeStart.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))+" 至 "+rangeEnd.format(DateTimeFormatter.ofPattern("yyyy年M月d日"));else->month.format(DateTimeFormatter.ofPattern("yyyy年M月"))}
  LazyColumn(modifier.padding(horizontal=15.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=14.dp,bottom=90.dp)){
   item{PageHeading("工资统计","收入构成、出勤情况与工资变化一目了然")}
   item{Choice(listOf("本月","上月","本年","自定义"),scope){scope=it;selected="全部项目"}}
   if(scope=="自定义"){
    item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(16.dp)){Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text("选择统计日期范围",color=INK,fontWeight=FontWeight.Bold)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      OutlinedButton(onClick={dateTarget="start";pickerState.selectedDateMillis=rangeStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();showDatePicker=true},modifier=Modifier.weight(1f)){Text("开始："+rangeStart.format(DateTimeFormatter.ofPattern("M月d日")))}
      OutlinedButton(onClick={dateTarget="end";pickerState.selectedDateMillis=rangeEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();showDatePicker=true},modifier=Modifier.weight(1f)){Text("结束："+rangeEnd.format(DateTimeFormatter.ofPattern("M月d日")))}
     }
     if(!validRange)Text("结束日期不能早于开始日期，请重新选择。",color=Color.Red,fontSize=12.sp)
     else Text("统计区间："+periodLabel,color=MUT,fontSize=11.sp)
    }}}
   }else{
    item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){TextButton(onClick={onMonth(if(scope=="本年")month.minusYears(1)else month.minusMonths(1))}){Text("‹",fontSize=23.sp,color=N)};Text(periodLabel,Modifier.weight(1f),textAlign=TextAlign.Center,color=INK,fontWeight=FontWeight.Bold);TextButton(onClick={onMonth(if(scope=="本年")month.plusYears(1)else month.plusMonths(1))}){Text("›",fontSize=23.sp,color=N)}}}}
   }
   item{LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(projectNames){name->val active=name==selected;Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if(active)N else Color.White).clickable{selected=name}.padding(horizontal=14.dp,vertical=9.dp)){Text(name,color=if(active)Color.White else INK,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}}}
   item{
     Card(colors=CardDefaults.cardColors(containerColor=N),elevation=CardDefaults.cardElevation(defaultElevation=3.dp),shape=RoundedCornerShape(22.dp)){
      Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
       Text((if(selected=="全部项目")"" else "$selected · ")+when(scope){"本年"->"本年累计应得";"上月"->"上月累计应得";"自定义"->"所选区间应得";else->"本月总收入（元）"},color=Color(0xFFD9E8FF),fontSize=12.sp)
       Text(if(hide)"¥••••••"else cash(total),color=GL,fontSize=30.sp,fontWeight=FontWeight.ExtraBold)
       Divider(color=Color(0x5588BFFF))
       Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("出勤天数","%.1f天".format(days));Metric("工作时长","%.1f小时".format(workHours))}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("加班时长","%.1f小时".format(ot));Metric("补贴收入",if(hide)"¥••••"else cash(extra))}
       }
      }
     }
    }
    item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){StatLine("出勤天数","%.1f 天".format(days));StatLine("全天 / 半天 / 按小时","%d / %d / %d 天".format(fullDays,halfDays,hourlyDays));StatLine("休息记录","%d 天".format(restDays));StatLine("加班次数 / 时长","%d 次 / %.1f 小时".format(overtimeEntries,ot));StatLine("日均收入（按出勤天数）",if(hide)"¥••••"else cash(averagePerWorkday));StatLine("日均收入（按记工日期）",if(hide)"¥••••"else cash(averagePerRecordDay));Divider(color=BG);StatLine("基本工资",if(hide)"¥••••"else cash(base));StatLine("加班工资",if(hide)"¥••••"else cash(overtime));if(contractPay>0)StatLine("包工结算",if(hide)"¥••••"else cash(contractPay));if(shortPay>0)StatLine("短工工资",if(hide)"¥••••"else cash(shortPay));if(quantityPay>0)StatLine("工程量工资",if(hide)"¥••••"else cash(quantityPay));if(otherPay>0)StatLine("其他费用",if(hide)"¥••••"else cash(otherPay));StatLine("补贴",if(hide)"¥••••"else cash(extra));if(custom>0)StatLine("自定义工资",if(hide)"¥••••"else cash(custom));StatLine("应得合计",if(hide)"¥••••"else cash(total))}}}
   item{Text("统计范围："+periodLabel+" · "+(if(selected=="全部项目")"全部项目" else selected),Modifier.padding(horizontal=3.dp),color=MUT,fontSize=11.sp)}
   item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("收入趋势",color=INK,fontWeight=FontWeight.Bold);val points=when(scope){"本年"->(1..12).map{m->filtered.filter{runCatching{LocalDate.parse(it.date).monthValue==m}.getOrDefault(false)}.sumOf{it.pay}};"上月"->{val cm=month.minusMonths(1);(1..cm.lengthOfMonth()).map{d->filtered.filter{it.date==cm.atDay(d).toString()}.sumOf{it.pay}}};"自定义"->{val span=java.time.temporal.ChronoUnit.DAYS.between(rangeStart,rangeEnd).toInt().coerceAtLeast(0);if(span>30)(0..((span+6)/7)).map{w->val a=rangeStart.plusDays((w*7).toLong());val b=minOf(rangeEnd,a.plusDays(6));filtered.filter{runCatching{val d=LocalDate.parse(it.date);!d.isBefore(a)&&!d.isAfter(b)}.getOrDefault(false)}.sumOf{it.pay}}else(0..span).map{d->val day=rangeStart.plusDays(d.toLong());filtered.filter{it.date==day.toString()}.sumOf{it.pay}}};else->(1..month.lengthOfMonth()).map{d->filtered.filter{it.date==month.atDay(d).toString()}.sumOf{it.pay}}};Canvas(Modifier.fillMaxWidth().height(112.dp)){val maxV=(points.maxOrNull()?:0.0).coerceAtLeast(1.0);val step=size.width/(points.size.coerceAtLeast(2)-1);val path=Path();points.forEachIndexed{i,v->val x=i*step;val y=size.height-(v/maxV).toFloat()*(size.height*.82f)-size.height*.08f;if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};drawLine(Color(0xFFE7F1FF),Offset(0f,size.height*.5f),Offset(size.width,size.height*.5f),1f);drawPath(path, N, style=Stroke(width=4f,cap=StrokeCap.Round));points.forEachIndexed{i,v->if(v>0)drawCircle(N,4f,Offset(i*step,size.height-(v/maxV).toFloat()*(size.height*.82f)-size.height*.08f))}};Text("按日期汇总每日应得工资",color=MUT,fontSize=10.sp)}}}
   item{Text("每日记工明细",color=INK,fontWeight=FontWeight.Bold,fontSize=16.sp)}
   if(filtered.isEmpty())item{Text(if(scope=="自定义")if(validRange)"所选日期范围内还没有记工记录。"else"请先调整日期范围。"else if(scope=="本年")"这一年还没有记工记录。"else"这个月份还没有记工记录。",color=MUT,fontSize=12.sp)}
   items(filtered.sortedByDescending{it.date},key={it.id}){e->Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(14.dp)){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(e.date+" · "+e.project.ifBlank{e.workType},color=INK,fontWeight=FontWeight.SemiBold);Text(when(e.workType){"点工"->e.attendance+" · 加班 "+e.overtimeHours+" 小时";"短工"->"短工 "+e.quantity+"天 × "+cash(e.unitPrice)+"/天";"工程量"->"工程量 "+e.quantity+" "+e.unit+" × "+cash(e.unitPrice); "包工"->"包工结算";else->"其他费用"},color=MUT,fontSize=11.sp)};Text(if(hide)"¥••••"else cash(e.pay),color=GREEN,fontWeight=FontWeight.Bold)}}}
  }
  if(showDatePicker)DatePickerDialog(onDismissRequest={showDatePicker=false},confirmButton={TextButton(onClick={pickerState.selectedDateMillis?.let{val chosen=java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate();if(dateTarget=="start")rangeStart=chosen else rangeEnd=chosen};showDatePicker=false}){Text("确定")}},dismissButton={TextButton(onClick={showDatePicker=false}){Text("取消")}}){DatePicker(state=pickerState)}
}
@Composable private fun StatLine(a:String,b:String){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(a,color=MUT);Text(b,color=INK,fontWeight=FontWeight.Bold)}}
@Composable private fun Settings(modifier:Modifier,context:Context,logs:List<LogItem>,rate:String,standard:String,mode:String,value:String,hide:Boolean,onRate:(String)->Unit,onStandard:(String)->Unit,onMode:(String)->Unit,onValue:(String)->Unit,toggle:()->Unit,onRename:(String,String)->Unit,onRestore:(List<LogItem>)->Unit){
 val projects=remember{mutableStateMapOf<String,ProjectRule>().also{it.putAll(loadAllProjectRules(context))}}
 val payments=remember{mutableStateListOf<WagePayment>().also{it.addAll(loadPayments(context))}}
 var showProject by remember{mutableStateOf(false)}
 var editName by remember{mutableStateOf("")};var projectName by remember{mutableStateOf("")};var projectRate by remember{mutableStateOf("300")};var projectHours by remember{mutableStateOf("9")};var projectMode by remember{mutableStateOf("固定单价")};var projectValue by remember{mutableStateOf("40")}
 var error by remember{mutableStateOf("")};var pendingBackup by remember{mutableStateOf<JSONObject?>(null)}
 val backupExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)runCatching{val root=JSONObject().put("format","panda_backup_v1").put("createdAt",System.currentTimeMillis()).put("entries",JSONArray(pref(context).getString("entries","[]")?:"[]")).put("project_rules",JSONObject(pref(context).getString("project_rules","{}")?:"{}")).put("wage_payments",JSONArray(pref(context).getString("wage_payments","[]")?:"[]")).put("archived_projects",JSONArray(pref(context).getString("archived_projects","[]")?:"[]")).put("dayRate",pref(context).getString("dayRate","300")).put("standardHours",pref(context).getString("standardHours","9")).put("overtimeMode",pref(context).getString("overtimeMode","固定单价")).put("overtimeValue",pref(context).getString("overtimeValue","40"));(context.contentResolver.openOutputStream(uri)?:throw IllegalStateException("无法创建备份文件")).bufferedWriter(Charsets.UTF_8).use{it.write(root.toString(2))}.also{error=""}}.onFailure{error=it.message?: "备份导出失败"} }
 val csvExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->if(uri!=null)runCatching{val rows=buildString{append("\uFEFF日期,项目,工作类型,出勤,工时,数量,单位,计价单价,固定金额,日薪,基本工资,自定义工资,加班时长,加班工资,补贴合计,补贴明细,应得工资,备注\n");logs.forEach{e->val cells=listOf(e.date,e.project,e.workType,e.attendance,e.countedHours.toString(),e.quantity.toString(),e.unit,e.unitPrice.toString(),e.fixedAmount.toString(),e.dayRate.toString(),(if(e.useCustom)0.0 else e.base).toString(),(if(e.useCustom)e.customPay else 0.0).toString(),e.overtimeHours.toString(),(if(e.useCustom)0.0 else e.otPay).toString(),(if(e.useCustom)0.0 else e.allowance).toString(),e.allowanceDetails,e.pay.toString(),e.note);append(cells.joinToString(","){v->"\""+v.replace("\"","\"\"")+"\"" });append("\n")}};(context.contentResolver.openOutputStream(uri)?:throw IllegalStateException("无法创建 CSV 文件")).bufferedWriter(Charsets.UTF_8).use{it.write(rows)}.also{error=""}}.onFailure{error=it.message?: "CSV 导出失败"}}
 val backupImport=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)runCatching{val raw=context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}?:throw IllegalStateException("无法读取文件");val root=JSONObject(raw);require(root.optString("format")=="panda_backup_v1"&&root.optJSONArray("entries")!=null){"备份文件格式不正确"};val es=root.getJSONArray("entries");require(es.length()<=100000){"记工记录数量异常"};for(i in 0 until es.length()){val e=es.optJSONObject(i)?:throw IllegalArgumentException("第${i+1}条记工记录格式错误");require(validBackupDate(e.optString("date"))){"记工日期无效"};for(k in listOf("workHours","dayRate","standardHours","overtimeHours","overtimeValue","allowance","customPay","quantity","unitPrice","fixedAmount"))if(e.has(k)){val v=e.optDouble(k,Double.NaN);require(v.isFinite()&&v>=0){"记工金额或工时数据异常"}}};val ps=root.optJSONArray("wage_payments")?:JSONArray();require(ps.length()<=100000){"资金流水数量异常"};for(i in 0 until ps.length()){val p=ps.optJSONObject(i)?:throw IllegalArgumentException("资金流水格式错误");require(p.optString("project").isNotBlank()&&validBackupDate(p.optString("date"))){"资金流水项目或日期无效"};val amount=p.optDouble("amount",Double.NaN);require(amount.isFinite()&&amount>0){"资金流水金额无效"};require(p.optString("type","工资结算") in listOf("工资结算","借支","扣款")){"资金流水类型无效"}};val rules=root.optJSONObject("project_rules");if(root.has("project_rules"))require(rules!=null){"项目规则格式错误"};rules?.keys()?.forEach{k->val rule=rules.optJSONObject(k)?:throw IllegalArgumentException("项目规则格式错误");require(k.isNotBlank()){"项目名称无效"};val dr=rule.optDouble("dayRate",Double.NaN);val sh=rule.optDouble("standardHours",Double.NaN);val ov=rule.optDouble("overtimeValue",Double.NaN);require(dr.isFinite()&&dr>=0&&sh.isFinite()&&sh>0&&ov.isFinite()&&ov>=0){"项目工资规则数据异常"};require(rule.optString("overtimeMode","固定单价") in listOf("固定单价","倍率")){"项目加班规则无效"}};val archived=root.optJSONArray("archived_projects");if(root.has("archived_projects"))require(archived!=null){"归档项目数据格式错误"};archived?.let{a->for(i in 0 until a.length())require(a.optString(i).isNotBlank()){"归档项目名称无效"}};for((key,default) in listOf("dayRate" to "300","standardHours" to "9","overtimeValue" to "40")){val v=root.optString(key,default).toDoubleOrNull();require(v!=null&&v.isFinite()&&v>=0&&(key!="standardHours"||v>0)){"默认工资设置异常"}};require(root.optString("overtimeMode","固定单价") in listOf("固定单价","倍率")){"默认加班规则无效"};pendingBackup=root}.onFailure{error=it.message?: "备份文件读取失败"}}
 var showPayment by remember{mutableStateOf(false)};var paymentProject by remember{mutableStateOf("")};var paymentAmount by remember{mutableStateOf("")};var paymentDate by remember{mutableStateOf(LocalDate.now().toString())};var paymentNote by remember{mutableStateOf("")};var paymentMethod by remember{mutableStateOf("转账")};var paymentType by remember{mutableStateOf("工资结算")};var paymentReceipt by remember{mutableStateOf("")};var deletePayment by remember{mutableStateOf<WagePayment?>(null)};val receiptPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){runCatching{context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)};paymentReceipt=uri.toString()}}
 val earned=logs.groupBy{it.project}.mapValues{e->e.value.sumOf{it.pay}}
 val paid=payments.groupBy{it.project}.mapValues{e->e.value.sumOf{it.amount}};val cashPaid=payments.filter{it.type!="扣款"}.groupBy{it.project}.mapValues{e->e.value.sumOf{it.amount}};val deductions=payments.filter{it.type=="扣款"}.groupBy{it.project}.mapValues{e->e.value.sumOf{it.amount}}
 val projectNames=(earned.keys+projects.keys+paid.keys).filter{it.isNotBlank()}.distinct().sorted()
  val allEarned=earned.values.sum();val allPaid=cashPaid.values.sum();val allDeductions=deductions.values.sum();val allOutstanding=allEarned-allPaid-allDeductions;val allDays=logs.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}}
 Column(modifier.verticalScroll(rememberScrollState()).padding(15.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  PageHeading("我的","项目规则、工资设置与数据安全")
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(19.dp)){Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Image(painterResource(id=R.drawable.ic_panda_launcher_foreground),contentDescription="熊猫记工桌面图标",modifier=Modifier.size(54.dp).clip(CircleShape));Column(Modifier.weight(1f)){Text("熊猫记工",color=INK,fontSize=17.sp,fontWeight=FontWeight.Bold);Text("记录每一份努力，让工资更清晰",color=MUT,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=MUT)}}
  Card(colors=CardDefaults.cardColors(containerColor=N),elevation=CardDefaults.cardElevation(defaultElevation=3.dp),shape=RoundedCornerShape(19.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("累计收入（元）",color=Color(0xFFD6E9FF),fontSize=11.sp);Text(if(hide)"¥••••••"else cash(allEarned),color=Color.White,fontSize=23.sp,fontWeight=FontWeight.ExtraBold)};Divider(Modifier.height(42.dp).width(1.dp),color=Color(0x6688BFFF));Column(Modifier.padding(start=14.dp)){Text("累计记工",color=Color(0xFFD6E9FF),fontSize=11.sp);Text("%.1f天".format(allDays),color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold)}}}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("项目管理",color=INK,fontWeight=FontWeight.Bold,fontSize=17.sp);Text("每个项目独立保存日薪、标准工时和加班规则。历史记工不会因修改规则而变化。",color=MUT,fontSize=11.sp);Button(onClick={editName="";projectName="";projectRate=rate;projectHours=standard;projectMode=mode;projectValue=value;showProject=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("＋ 新建项目",color=Color.White)}
   if(projects.isEmpty())Text("还没有保存项目规则。新增项目后即可在记工时选择。",color=MUT,fontSize=12.sp)
   projectNames.forEach{name->val rule=projects[name];val e=earned[name]?:0.0;val p=paid[name]?:0.0;Card(Modifier.fillMaxWidth().clickable{editName=name;projectName=name;projectRate=(rule?.dayRate?:rate.toDoubleOrNull()?:300.0).toString();projectHours=(rule?.standardHours?:standard.toDoubleOrNull()?:9.0).toString();projectMode=rule?.overtimeMode?:mode;projectValue=(rule?.overtimeValue?:value.toDoubleOrNull()?:40.0).toString();showProject=true},colors=CardDefaults.cardColors(containerColor=Color(0xFFF5F9FF)),shape=RoundedCornerShape(13.dp),elevation=CardDefaults.cardElevation(defaultElevation=0.dp)){Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text(name,Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold);Text(if(e-p>0.009)"有未结工资"else"已结清",color=if(e-p>0.009)N else GREEN,fontSize=10.sp,fontWeight=FontWeight.Bold)};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("累计应得",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(e),color=INK,fontWeight=FontWeight.Bold,fontSize=12.sp)};Column{Text("已收/借支",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(cashPaid[name]?:0.0),color=GREEN,fontWeight=FontWeight.Bold,fontSize=12.sp)};Column{Text("扣款",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(deductions[name]?:0.0),color=Color(0xFFDA8A24),fontWeight=FontWeight.Bold,fontSize=12.sp)};Column{Text("未结",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(e-p),color=if(e-p>0.009)N else GREEN,fontWeight=FontWeight.Bold,fontSize=12.sp)}};Text(if(rule==null)"尚未设置独立工资规则 · 点击设置" else "日薪 ${cash(rule.dayRate)} · 标准工时 ${rule.standardHours} 小时 · "+if(rule.overtimeMode=="倍率")"加班 ${rule.overtimeValue} 倍" else "加班 ${cash(rule.overtimeValue)}/小时",color=MUT,fontSize=10.sp)}}}
  }}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("工资计算设置",color=INK,fontWeight=FontWeight.Bold);Field("默认日工资（元）",rate,onRate);Field("标准工时（小时）",standard,onStandard);Choice(listOf("固定单价","倍率"),if(mode.startsWith("换算"))"倍率" else mode,{selected->onMode(if(selected=="倍率")"换算标准" else selected)});if(mode.startsWith("换算")){Text("按日工资换算加班单价",color=MUT,fontSize=11.sp);Choice(listOf("3小时/1工","6小时/1工","9小时/1工"),when(mode){"换算3"->"3小时/1工";"换算6"->"6小时/1工";"换算9"->"9小时/1工";else->"标准工时"}, {selected->onMode("换算"+selected.substringBefore("小时").ifBlank{"标准"})});val divisor=when(mode){"换算3"->3.0;"换算6"->6.0;"换算9"->9.0;else->standard.toDoubleOrNull()?:9.0};val converted=(rate.toDoubleOrNull()?:0.0)/divisor;OutlinedTextField(value=String.format(Locale.CHINA,"%.2f",converted),onValueChange={},readOnly=true,modifier=Modifier.fillMaxWidth(),label={Text("换算后加班单价（元/小时）")},singleLine=true,shape=RoundedCornerShape(11.dp));Text("换算公式：日工资 ÷ "+(if(mode=="换算标准")"标准工时" else divisor.toString()+"小时"),color=MUT,fontSize=10.sp)}else Field("固定加班单价（元/小时）",value,onValue);Row(Modifier.fillMaxWidth().clickable{toggle()}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("隐私模式",color=INK,fontWeight=FontWeight.Bold);Text("仅隐藏金额，不隐藏出勤和工时",color=MUT,fontSize=11.sp)};Switch(hide,{toggle()})}}}
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("收款流水",color=INK,fontWeight=FontWeight.Bold);if(payments.isEmpty())Text("暂时没有收款记录。",color=MUT,fontSize=12.sp);payments.sortedByDescending{it.date}.forEach{p->Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.project+" · "+p.date,color=INK,fontWeight=FontWeight.SemiBold);Text(p.type+" · "+p.method+" · "+p.note,color=MUT,fontSize=11.sp);TextButton(onClick={deletePayment=p}){Text("删除流水",color=Color.Red,fontSize=10.sp)};if(p.receiptUri.isNotBlank())TextButton(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(p.receiptUri),"image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}.onFailure{Toast.makeText(context,"无法打开凭证照片",Toast.LENGTH_SHORT).show()}}){Text("查看凭证照片",color=N,fontSize=11.sp)}};Text(if(hide)"¥••••"else cash(p.amount),color=GREEN,fontWeight=FontWeight.Bold)}}}}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("工资结算",color=INK,fontWeight=FontWeight.Bold,fontSize=17.sp);val totalEarned=allEarned;val totalPaid=allPaid;Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("累计应得",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(totalEarned),color=INK,fontWeight=FontWeight.Bold)};Column{Text("已收/借支",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(totalPaid),color=GREEN,fontWeight=FontWeight.Bold)};Column{Text("扣款",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(allDeductions),color=Color(0xFFDA8A24),fontWeight=FontWeight.Bold)};Column{Text("未结",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(allOutstanding),color=if(allOutstanding>0)N else GREEN,fontWeight=FontWeight.Bold)}}
   Button(onClick={paymentProject=projectNames.firstOrNull().orEmpty();paymentAmount="";paymentDate=LocalDate.now().toString();paymentNote="";paymentMethod="转账";paymentType="工资结算";paymentReceipt="";error="";showPayment=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("＋ 登记收款 / 借支 / 扣款",color=Color.White)}
   if(projectNames.isEmpty())Text("记工后会自动汇总应得工资。",color=MUT,fontSize=12.sp)
   projectNames.forEach{name->val e=earned[name]?:0.0;val p=paid[name]?:0.0;Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,color=INK,fontWeight=FontWeight.SemiBold);Text(if(hide)"金额已隐藏"else"未结 ${cash(e-p)}",color=if(e-p>0)N else GREEN,fontSize=12.sp)};Text(if(hide)"金额已隐藏"else"应得 ${cash(e)} · 已收/借支 ${cash(cashPaid[name]?:0.0)} · 扣款 ${cash(deductions[name]?:0.0)}",color=MUT,fontSize=11.sp)}}
  }}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("数据备份与恢复",color=INK,fontWeight=FontWeight.Bold);Text("备份包含记工记录、项目工资规则、收款流水和默认设置。收款凭证照片保存在手机原位置，换机或重装前请另行保存照片。恢复前请确认文件来源。",color=MUT,fontSize=11.sp);Button(onClick={backupExport.launch("熊猫记工备份.json")},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("导出完整 JSON 备份",color=Color.White)};OutlinedButton(onClick={csvExport.launch("熊猫记工明细.csv")},modifier=Modifier.fillMaxWidth()){Text("导出记工明细 CSV")};OutlinedButton(onClick={backupImport.launch(arrayOf("application/json","text/*"))},modifier=Modifier.fillMaxWidth()){Text("从备份文件恢复")};Text("建议每月备份一次，并将文件保存到手机以外的位置。",color=MUT,fontSize=11.sp);if(error.isNotBlank())Text(error,color=Color.Red,fontSize=11.sp)}}
 }
 if(showProject)AlertDialog(onDismissRequest={showProject=false},title={Text(if(editName.isBlank())"新建项目"else"编辑项目")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){Field("项目名称",projectName){projectName=it};Field("项目日薪（元）",projectRate){projectRate=it};Field("标准工时",projectHours){projectHours=it};Choice(listOf("固定单价","倍率"),projectMode){projectMode=it};Field(if(projectMode=="倍率")"加班倍率"else"加班单价（元/小时）",projectValue){projectValue=it};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val n=projectName.trim();val r=projectRate.toDoubleOrNull();val h=projectHours.toDoubleOrNull();val v=projectValue.toDoubleOrNull();if(n.isBlank()||r==null||r<0||h==null||h<=0||v==null||v<0)error="请填写有效的项目名称和工资规则"else{if(editName.isNotBlank()&&editName!=n){projects.remove(editName);onRename(editName,n)};projects[n]=ProjectRule(r,h,projectMode,v);saveAllProjectRules(context,projects.toMap());showProject=false;error=""}}){Text("保存")}},dismissButton={Row{if(editName.isNotBlank())TextButton(onClick={projects.remove(editName);saveAllProjectRules(context,projects.toMap());showProject=false}){Text("归档项目",color=Color.Red)};TextButton(onClick={showProject=false}){Text("取消")}}})
 if(showPayment)AlertDialog(onDismissRequest={showPayment=false},title={Text(when(paymentType){"借支"->"登记借支";"扣款"->"登记扣款";else->"登记收款"})},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){if(projectNames.isNotEmpty())Choice(projectNames,paymentProject){paymentProject=it};Field("收款金额（元）",paymentAmount){paymentAmount=it};Field("收款日期（YYYY-MM-DD）",paymentDate){paymentDate=it};Field("备注/对应周期",paymentNote){paymentNote=it};Choice(listOf("工资结算","借支","扣款"),paymentType){paymentType=it};Choice(listOf("现金","银行卡","微信","支付宝","其他"),paymentMethod){paymentMethod=it};OutlinedButton(onClick={receiptPicker.launch(arrayOf("image/*"))},modifier=Modifier.fillMaxWidth()){Text(if(paymentReceipt.isBlank())"添加收款凭证照片"else"✓ 已添加凭证，可重新选择")};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val a=paymentAmount.toDoubleOrNull();val outstanding=(earned[paymentProject]?:0.0)-(paid[paymentProject]?:0.0);if(paymentProject.isBlank()||a==null||a<=0||runCatching{LocalDate.parse(paymentDate)}.isFailure)error="请选择项目，并填写有效金额和日期"else if(paymentType!="借支"&&a>outstanding+0.0001)error="结算或扣款金额超过当前未结金额 ${cash(outstanding)}，请核对"else{payments.add(WagePayment(UUID.randomUUID().toString(),paymentProject,paymentDate,a,paymentNote,paymentMethod,paymentReceipt,paymentType));savePayments(context,payments);showPayment=false;error=""}}){Text(when(paymentType){"借支"->"保存借支";"扣款"->"保存扣款";else->"保存收款"})}},dismissButton={TextButton(onClick={showPayment=false}){Text("取消")}})
 if(deletePayment!=null)AlertDialog(onDismissRequest={deletePayment=null},title={Text("删除这笔流水？")},text={Text("删除后会立即重新计算该项目的未结工资。")},confirmButton={TextButton(onClick={val target=deletePayment;payments.removeAll{it.id==target?.id};savePayments(context,payments);deletePayment=null}){Text("确认删除",color=Color.Red)}},dismissButton={TextButton(onClick={deletePayment=null}){Text("取消")}})
  if(pendingBackup!=null)AlertDialog(onDismissRequest={pendingBackup=null},title={Text("确认恢复备份？")},text={Text("恢复将覆盖当前记工记录、项目规则、收款流水和默认工资设置。建议先导出当前数据备份。")},confirmButton={TextButton(onClick={val root=pendingBackup!!;runCatching{val saved=pref(context).edit().putString("entries",root.getJSONArray("entries").toString()).putString("project_rules",root.optJSONObject("project_rules")?.toString()?: "{}").putString("wage_payments",root.optJSONArray("wage_payments")?.toString()?: "[]").putString("archived_projects",root.optJSONArray("archived_projects")?.toString()?: "[]").putString("dayRate",root.optString("dayRate","300")).putString("standardHours",root.optString("standardHours","9")).putString("overtimeMode",root.optString("overtimeMode","固定单价")).putString("overtimeValue",root.optString("overtimeValue","40")).commit();check(saved){"数据写入失败"};onRestore(loadLogs(context));projects.clear();projects.putAll(loadAllProjectRules(context));payments.clear();payments.addAll(loadPayments(context));pendingBackup=null;error=""}.onFailure{error=it.message?: "恢复失败"}}){Text("确认覆盖恢复")}},dismissButton={TextButton(onClick={pendingBackup=null}){Text("取消")}})
}

@Composable private fun Field(label:String,value:String,onValue:(String)->Unit){OutlinedTextField(value,onValue,modifier=Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,shape=RoundedCornerShape(11.dp))}
@Composable private fun Choice(options:List<String>,selected:String,onSelect:(String)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){options.forEach{o->val active=o==selected;Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(active)N else Color(0xFFF0F2F7)).clickable{onSelect(o)}.padding(11.dp),contentAlignment=Alignment.Center){Text(o,color=if(active)GL else INK,fontWeight=FontWeight.Bold)}}}}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Editor(old:LogItem?,context:Context,initialDate:LocalDate,initialRate:Double,initialStandard:Double,defaultMode:String,defaultValue:Double,initialProject:String,onBack:()->Unit,onSave:(LogItem)->Unit){
 var date by remember{mutableStateOf(runCatching{LocalDate.parse(old?.date?:initialDate.toString())}.getOrDefault(initialDate))}
 var month by remember{mutableStateOf(YearMonth.from(date))}
 var project by remember{mutableStateOf(old?.project?:pref(context).getString("lastProject",initialProject)?.takeIf{!it.isNullOrBlank()}?:initialProject)}
 var workType by remember{mutableStateOf(old?.workType?:"点工")}
 var quantity by remember{mutableStateOf((old?.quantity?:1.0).toString())}
 var unit by remember{mutableStateOf(old?.unit?:"项")}
 var unitPrice by remember{mutableStateOf((old?.unitPrice?:0.0).toString())}
 var fixedAmount by remember{mutableStateOf((old?.fixedAmount?:0.0).toString())}
 var attendance by remember{mutableStateOf(old?.attendance?:"一个工")}
 var workHours by remember{mutableDoubleStateOf(old?.workHours?:initialStandard)}
 var rate by remember{mutableStateOf((old?.dayRate?:initialRate).toString())}
 var standard by remember{mutableStateOf((old?.standardHours?:initialStandard).toString())}
 var otHours by remember{mutableDoubleStateOf(old?.overtimeHours?:0.0)}
 var mode by remember{mutableStateOf(old?.overtimeMode?:"默认单价")}
 var value by remember{mutableStateOf((old?.overtimeValue?:((initialRate/initialStandard.coerceAtLeast(0.1)))).toString())}
 var showOtSettings by remember{mutableStateOf(false)}
 var otSettingInput by remember{mutableStateOf(value)}
 var projectMenu by remember{mutableStateOf(false)}
 var showProjectEdit by remember{mutableStateOf(false)}
 var projectEditInput by remember{mutableStateOf(project)}
 var allowance by remember{mutableStateOf((old?.allowance?:0.0).toString())}
 var allowanceDetails by remember{mutableStateOf(old?.allowanceDetails?:"")}
 var customPay by remember{mutableStateOf((old?.customPay?:0.0).toString())}
 var useCustom by remember{mutableStateOf(old?.useCustom==true)}
 var note by remember{mutableStateOf(old?.note?:"")}
 var error by remember{mutableStateOf("")}
 var duplicateItem by remember{mutableStateOf<LogItem?>(null)}
 var showOvertime by remember{mutableStateOf((old?.overtimeHours?:0.0)>0.0)}
 var showAllowance by remember{mutableStateOf((old?.allowance?:0.0)>0.0||(old?.allowanceDetails?.isNotBlank()==true))}
 var showNote by remember{mutableStateOf(old?.note?.isNotBlank()==true)}
 val savedProjects=remember{loadAllProjectRules(context).filterKeys{!loadArchivedProjects(context).contains(it)}}
 val r=rate.toDoubleOrNull()?:0.0
 val sh=standard.toDoubleOrNull()?:0.0
 val ov=value.toDoubleOrNull()?:0.0
 val al=allowance.toDoubleOrNull()?:0.0
 val base=when(attendance){"一个工"->r;"半天"->r/2;"选小时"->if(sh>0)r/sh*workHours else 0.0;else->0.0}
 val divisor=when{mode=="换算标准"->sh;mode.startsWith("换算")->mode.removePrefix("换算").toDoubleOrNull()?:sh;else->0.0};val otPay=when{mode=="默认单价"->(if(sh>0)r/sh else 0.0)*otHours;mode=="倍率"->(if(sh>0)r/sh else 0.0)*ov*otHours;mode.startsWith("换算")->(if(divisor>0)r/divisor else 0.0)*otHours;else->ov*otHours}
 val qty=quantity.toDoubleOrNull()?:0.0
 val price=unitPrice.toDoubleOrNull()?:0.0
 val fixed=fixedAmount.toDoubleOrNull()?:0.0
 val sum=if(useCustom)(customPay.toDoubleOrNull()?:0.0)else when(workType){"包工","其他费用"->fixed+al;"短工","工程量"->qty*price+al;else->base+otPay+al}
 Scaffold(containerColor=BG,topBar={TopAppBar(title={Text("记工",color=Color(0xFF17243B),fontWeight=FontWeight.Bold,fontSize=18.sp)},navigationIcon={IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,"返回",tint=Color(0xFF17243B))}},actions={IconButton(onClick={date=LocalDate.now();month=YearMonth.from(date)}){Icon(Icons.Default.CalendarToday,"选择日期",tint=Color(0xFF17243B))}},colors=TopAppBarDefaults.topAppBarColors(containerColor=BG))},bottomBar={
  Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal=14.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
   Button(onClick={
    error=""
    if(allowance.toDoubleOrNull()==null||!al.isFinite()||al<0)error="请输入有效的补贴金额"
    else if(useCustom&&(customPay.toDoubleOrNull()==null||!(customPay.toDoubleOrNull()!!).isFinite()||customPay.toDoubleOrNull()!!<0))error="请输入有效的自定义工资"
    else if(workType=="点工"&&(rate.toDoubleOrNull()==null||!r.isFinite()||r<0||standard.toDoubleOrNull()==null||!sh.isFinite()||sh<=0||workHours<0||!workHours.isFinite()||(attendance=="选小时"&&workHours<=0)||workHours>24||otHours<0||!otHours.isFinite()||otHours>24||value.toDoubleOrNull()==null||!ov.isFinite()||ov<0))error="请检查日薪、标准工时和加班单价"
    else if(workType=="包工"||workType=="其他费用"){if(fixedAmount.toDoubleOrNull()==null||!fixed.isFinite()||fixed<0)error="请输入有效的结算金额"}
    else if(workType=="短工"||workType=="工程量"){if(quantity.toDoubleOrNull()==null||!qty.isFinite()||qty<=0||unitPrice.toDoubleOrNull()==null||!price.isFinite()||price<0)error="请输入有效的数量和单价" else if(workType=="工程量"&&unit.isBlank())error="请填写工程量计量单位"}
    if(error.isBlank()){val projectName=project.trim().ifBlank{"未知项目"};val candidate=LogItem(date.toString(),projectName,attendance,workHours,r,sh,otHours,mode,ov,al,note,old?.id?:UUID.randomUUID().toString(),old?.legacyJson?:"",allowanceDetails,if(useCustom)(customPay.toDoubleOrNull()?:0.0)else(old?.customPay?:0.0),useCustom,workType,qty,unit,price,fixed);val duplicate=loadLogs(context).any{it.id!=old?.id&&it.date==candidate.date&&it.project.trim()==candidate.project.trim()};if(duplicate)duplicateItem=candidate else onSave(candidate)}
   },modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N),shape=RoundedCornerShape(14.dp),contentPadding=PaddingValues(vertical=13.dp)){Text("保存记录",fontWeight=FontWeight.Bold,fontSize=16.sp)}
  }
 }){pad->
  Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal=10.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Icon(Icons.Default.CalendarMonth,"日期",tint=N,modifier=Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("记工日期",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
      Spacer(Modifier.weight(1f))
      TextButton(onClick={date=LocalDate.now();month=YearMonth.from(date)},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text("今天",fontSize=11.sp)}
      TextButton(onClick={date=LocalDate.now().minusDays(1);month=YearMonth.from(date)},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text("昨天",fontSize=11.sp)}
     }
     Row(verticalAlignment=Alignment.CenterVertically){
      TextButton(onClick={val n=month.minusMonths(1);month=n;date=n.atDay(date.dayOfMonth.coerceAtMost(n.lengthOfMonth()))},contentPadding=PaddingValues(horizontal=7.dp,vertical=0.dp)){Text("‹",fontSize=22.sp)}
      Text(date.format(DateTimeFormatter.ofPattern("yyyy年M月d日 E",Locale.CHINA)),Modifier.weight(1f),color=N,fontWeight=FontWeight.Bold,fontSize=13.sp,textAlign=TextAlign.Center)
      TextButton(onClick={val n=month.plusMonths(1);month=n;date=n.atDay(date.dayOfMonth.coerceAtMost(n.lengthOfMonth()))},contentPadding=PaddingValues(horizontal=7.dp,vertical=0.dp)){Text("›",fontSize=22.sp)}
     }
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){Text("👷",fontSize=19.sp);Spacer(Modifier.width(6.dp));Text("选择项目",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp);Spacer(Modifier.weight(1f));Text("可切换已保存项目",color=MUT,fontSize=10.sp)}
     Box{
      Row(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF4F7FC)).clickable{projectMenu=true}.padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
       Text(project.ifBlank{"请选择项目"},Modifier.weight(1f),color=if(project.isBlank())MUT else INK,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
       Icon(Icons.Default.ArrowDropDown,"选择项目",tint=N,modifier=Modifier.size(23.dp))
      }
      DropdownMenu(expanded=projectMenu,onDismissRequest={projectMenu=false}){
       savedProjects.keys.sorted().forEach{name->DropdownMenuItem(text={Text(name)},onClick={project=name;projectMenu=false;savedProjects[name]?.let{rule->rate=rule.dayRate.toString();standard=rule.standardHours.toString();mode=rule.overtimeMode;value=rule.overtimeValue.toString()}})}
       DropdownMenuItem(text={Text("自定义项目名称…")},onClick={projectMenu=false;projectEditInput=project;showProjectEdit=true})
      }
     }
     if(savedProjects.isEmpty())Text("可直接选择项目或在保存时使用项目名称",color=MUT,fontSize=10.sp)
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("工作类型",color=INK,fontWeight=FontWeight.Bold,fontSize=11.sp);Spacer(Modifier.weight(1f));Text(workType,color=N,fontWeight=FontWeight.SemiBold,fontSize=10.sp)}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("点工","包工","短工","工程量","其他费用").forEach{kind->val active=workType==kind;Box(Modifier.weight(1f).height(31.dp).clip(RoundedCornerShape(8.dp)).background(if(active)N else Color(0xFFF0F4FA)).clickable{workType=kind},contentAlignment=Alignment.Center){Text(kind,color=if(active)Color.White else INK,fontSize=9.sp,fontWeight=FontWeight.SemiBold)}}}
     Divider(color=Color(0xFFEAF0F7))
     if(workType=="点工"){
      Text("今天上班情况",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
       listOf(Triple("一个工","☀️","全天"),Triple("半天","🌤️","半天"),Triple("选小时","🕒","选时"),Triple("休息","🛋️","休息")).forEach{(key,emoji,label)->val active=attendance==key;Box(Modifier.weight(1f).height(82.dp).clip(RoundedCornerShape(12.dp)).background(if(active)Color(0xFFE4F4FC)else Color(0xFFF1F4FA)).clickable{attendance=key;if(key=="一个工")workHours=sh else if(key=="半天")workHours=sh/2}){
        Column(Modifier.fillMaxSize().padding(top=8.dp,bottom=7.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){Text(emoji,fontSize=19.sp);Text(label,color=if(active)N else INK,fontSize=12.sp,fontWeight=FontWeight.Bold);Text(when(key){"一个工"->"1工";"半天"->"0.5工";"选小时"->"按时计";else->"0工"},color=if(active)N else MUT,fontSize=10.sp,fontWeight=FontWeight.Medium)}
        if(active)Box(Modifier.align(Alignment.BottomEnd).size(20.dp).clip(RoundedCornerShape(topStart=9.dp,bottomEnd=12.dp)).background(N),contentAlignment=Alignment.Center){Text("✓",color=Color.White,fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}
       }}
      }
      if(attendance=="选小时"){Text("选择工作时长（小时）",color=MUT,fontSize=11.sp,fontWeight=FontWeight.Medium);HourScroll(workHours){workHours=it}}
     }else{
      Text(when(workType){"包工"->"包工记录";"短工"->"短工记录";"工程量"->"工程量记录";else->"其他费用记录"},color=INK,fontWeight=FontWeight.SemiBold,fontSize=12.sp)
      when(workType){
       "包工"->{Field("包工结算总额（元）",fixedAmount){fixedAmount=it};Text("按整项工程结算，金额直接计入工资汇总。",color=MUT,fontSize=10.sp)}
       "短工"->{Field("短工天数",quantity){quantity=it};Field("每日单价（元）",unitPrice){unitPrice=it};Text("计算方式：天数 × 每日单价",color=MUT,fontSize=10.sp)}
       "工程量"->{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Field("工程数量",quantity){quantity=it}};Column(Modifier.weight(1f)){Field("计量单位",unit){unit=it}}};Field("每单位单价（元）",unitPrice){unitPrice=it};Text("计算方式：工程数量 × 单价",color=MUT,fontSize=10.sp)}
       else->{Field("其他费用金额（元）",fixedAmount){fixedAmount=it};Text("如需备注费用原因，可在下方备注填写。",color=MUT,fontSize=10.sp)}
      }
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
      Column(Modifier.weight(1f)){OutlinedTextField(rate,{rate=it},modifier=Modifier.fillMaxWidth().height(55.dp),label={Text("日工资（元）",fontSize=10.sp)},singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(fontSize=12.sp),shape=RoundedCornerShape(10.dp))}
      Column(Modifier.weight(1f)){OutlinedTextField(standard,{standard=it},modifier=Modifier.fillMaxWidth().height(55.dp),label={Text("标准工时",fontSize=10.sp)},singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(fontSize=12.sp),shape=RoundedCornerShape(10.dp))}
     }
     
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=6.dp)){
     Row(Modifier.fillMaxWidth().clickable{showOvertime=!showOvertime},verticalAlignment=Alignment.CenterVertically){Text("⏱️",fontSize=16.sp);Spacer(Modifier.width(5.dp));Text("加班（小时）",color=INK,fontWeight=FontWeight.Bold,fontSize=12.sp);Spacer(Modifier.weight(1f));Text(if(otHours>0)"$otHours 小时"else"未加班",color=N,fontSize=12.sp,fontWeight=FontWeight.SemiBold);Text(if(showOvertime)" －"else" ＋",color=N,fontWeight=FontWeight.Bold)}
     if(showOvertime){Spacer(Modifier.height(7.dp));Text("常用加班时长（小时）",color=MUT,fontSize=10.sp);OvertimeScroll(otHours){otHours=it};Row(verticalAlignment=Alignment.CenterVertically){Text("加班单价：",color=MUT,fontSize=11.sp);Text(cash(if(mode=="默认单价"&&sh>0)r/sh else ov)+"/小时",color=N,fontSize=12.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));TextButton(onClick={otSettingInput=value;showOtSettings=true}){Text("加班设置",fontSize=11.sp)}}}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=6.dp)){
     Row(Modifier.fillMaxWidth().clickable{showAllowance=!showAllowance},verticalAlignment=Alignment.CenterVertically){Text("🎁",fontSize=16.sp);Spacer(Modifier.width(5.dp));Text("补贴类型及金额",color=INK,fontWeight=FontWeight.Bold,fontSize=12.sp);Spacer(Modifier.weight(1f));Text(if(al>0)cash(al)else"添加补贴",color=N,fontSize=11.sp);Text(if(showAllowance)" －"else" ＋",color=N,fontWeight=FontWeight.Bold)}
     if(showAllowance){Spacer(Modifier.height(7.dp));Field("费用金额（元）",allowance){allowance=it};Field("费用说明",allowanceDetails){allowanceDetails=it}}
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("自定义当天工资",color=INK,fontWeight=FontWeight.SemiBold,fontSize=12.sp);Text("开启后以手动金额为准，不重复叠加日薪、加班和补贴",color=MUT,fontSize=10.sp)};Switch(checked=useCustom,onCheckedChange={useCustom=it})}
     if(useCustom)Field("自定义工资（元）",customPay){customPay=it}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFEAF4FF)),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
     Text("当天预计收入",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
     Text(cash(sum),color=N,fontWeight=FontWeight.ExtraBold,fontSize=21.sp)
     Divider(color=Color(0xFFD5E7FA))
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("基本工资",color=MUT,fontSize=10.sp);Text(cash(base),color=INK,fontSize=12.sp,fontWeight=FontWeight.SemiBold)};Column{Text("加班工资",color=MUT,fontSize=10.sp);Text(cash(otPay),color=INK,fontSize=12.sp,fontWeight=FontWeight.SemiBold)};Column{Text("补贴",color=MUT,fontSize=10.sp);Text(cash(al),color=INK,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}
     if(workType!="点工"){Text("计价收入：${cash(sum-al)}",color=INK,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp)){
     Row(Modifier.fillMaxWidth().clickable{showNote=!showNote},verticalAlignment=Alignment.CenterVertically){Text("备注",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp);Spacer(Modifier.weight(1f));Text(if(note.isNotBlank())"已填写"else"选填",color=MUT,fontSize=11.sp);Text(if(showNote)" －"else" ＋",color=N,fontWeight=FontWeight.Bold)}
     if(showNote){Spacer(Modifier.height(6.dp));OutlinedTextField(note,{note=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("记录当天特殊情况")},minLines=2,shape=RoundedCornerShape(10.dp))}
     if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)
    }
   }
  }
 }
 if(duplicateItem!=null)AlertDialog(onDismissRequest={duplicateItem=null},title={Text("当天已有同项目记录")},text={Text("这个日期已经记录过「$project」。如果确实是不同工种或不同笔工，可以继续保存；否则建议返回检查，避免重复计算工资。")},confirmButton={TextButton(onClick={val item=duplicateItem;duplicateItem=null;if(item!=null)onSave(item)}){Text("仍然保存")}},dismissButton={TextButton(onClick={duplicateItem=null}){Text("返回检查")}})
 if(showProjectEdit) AlertDialog(
  onDismissRequest={showProjectEdit=false},
  title={Text("项目名称")},
  text={OutlinedTextField(value=projectEditInput,onValueChange={projectEditInput=it},singleLine=true,label={Text("请输入项目名称")})},
  confirmButton={TextButton(onClick={project=projectEditInput.trim();showProjectEdit=false;loadProjectRule(context,project)?.let{rule->rate=rule.dayRate.toString();standard=rule.standardHours.toString();mode=rule.overtimeMode;value=rule.overtimeValue.toString()}}){Text("确定")}},
  dismissButton={TextButton(onClick={showProjectEdit=false}){Text("取消")}}
 )
 if(showOtSettings) AlertDialog(
  onDismissRequest={showOtSettings=false},
  title={Text("加班设置")},
  text={
   Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text("默认单价按日工资 ÷ 标准工时自动计算。",color=MUT,fontSize=12.sp)
    OutlinedTextField(value=otSettingInput,onValueChange={otSettingInput=it},modifier=Modifier.fillMaxWidth(),label={Text("自定义加班金额（元/小时）")},singleLine=true,shape=RoundedCornerShape(10.dp))
    Text("当前默认单价：${cash(if(sh>0)r/sh else 0.0)}/小时",color=MUT,fontSize=11.sp)
   }
  },
  confirmButton={
   TextButton(onClick={
    val custom=otSettingInput.toDoubleOrNull()
    if(custom!=null&&custom>=0&&custom.isFinite()){
     value=custom.toString()
     mode="固定单价"
     showOtSettings=false
    }
   }){Text("保存自定义金额")}
  },
  dismissButton={
   Row{
    TextButton(onClick={mode="默认单价";showOtSettings=false}){Text("恢复默认")}
    TextButton(onClick={showOtSettings=false}){Text("取消")}
   }
  }
 )
}
@Composable private fun HourScroll(value:Double,zero:Boolean=false,onSelect:(Double)->Unit){val opts=(if(zero)listOf(0.0)else emptyList())+hours();LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(opts){v->val active=value==v;Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if(active)N else Color(0xFFF0F2F7)).clickable{onSelect(v)}.padding(horizontal=12.dp,vertical=10.dp)){Text(if(v%1.0==0.0)v.toInt().toString()else v.toString(),color=if(active)GL else INK,fontWeight=FontWeight.Bold)}}}}
@Composable private fun OvertimeScroll(value:Double,onSelect:(Double)->Unit){val opts=listOf(0.0,1.0,1.4,2.0,2.5)+(3..10).map{it.toDouble()};LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(opts){v->val active=value==v;Box(Modifier.clip(RoundedCornerShape(9.dp)).background(if(active)N else Color(0xFFF0F2F7)).clickable{onSelect(v)}.padding(horizontal=10.dp,vertical=8.dp)){Text(if(v%1.0==0.0)v.toInt().toString()else v.toString(),color=if(active)GL else INK,fontSize=11.sp,fontWeight=FontWeight.Bold)}}}}
