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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
private fun hours()=(2..20).map{it/2.0}
private data class LogItem(val date:String,val project:String,val attendance:String,val workHours:Double,val dayRate:Double,
 val standardHours:Double,val overtimeHours:Double,val overtimeMode:String,val overtimeValue:Double,val allowance:Double,val note:String,
 val id:String=UUID.randomUUID().toString(),val legacyJson:String="",val allowanceDetails:String="",val customPay:Double=0.0,val useCustom:Boolean=false,val workType:String="点工",val quantity:Double=1.0,val unit:String="项",val unitPrice:Double=0.0,val fixedAmount:Double=0.0){
 val days get()=when(workType){"短工"->quantity;"点工"->when(attendance){"一个工"->1.0;"半天"->0.5;"选小时"->if(standardHours>0)workHours/standardHours else 0.0;else->0.0};else->0.0}
 val base get()=if(workType!="点工")0.0 else when(attendance){"一个工"->dayRate;"半天"->dayRate/2;"选小时"->if(standardHours>0)dayRate/standardHours*workHours else 0.0;else->0.0}
 val otPay get()=if(workType!="点工")0.0 else if(overtimeMode=="倍率")(if(standardHours>0)dayRate/standardHours else 0.0)*overtimeValue*overtimeHours else overtimeValue*overtimeHours
 val pay get()=when(workType){"包工","其他费用"->fixedAmount;"短工","工程量"->quantity*unitPrice;else->if(useCustom)customPay else base+otPay+allowance}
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


@Composable fun PandaV2(context:Context){
 val logs=remember{mutableStateListOf<LogItem>().also{it.addAll(loadLogs(context))}}
 var splash by remember{mutableStateOf(true)};var tab by remember{mutableIntStateOf(0)};var editing by remember{mutableStateOf<LogItem?>(null)}
 var picked by remember{mutableStateOf(LocalDate.now())};var month by remember{mutableStateOf(YearMonth.now())};var hide by remember{mutableStateOf(false)};var lastBack by remember{mutableLongStateOf(0L)}
 var rate by remember{mutableStateOf(pref(context).getString("dayRate",pref(context).getString("rate","300"))?:"300")}
 var standard by remember{mutableStateOf(pref(context).getString("standardHours","9")?:"9")}
 var otMode by remember{mutableStateOf(pref(context).getString("overtimeMode","固定单价")?:"固定单价")}
 var otValue by remember{mutableStateOf(pref(context).getString("overtimeValue","40")?:"40")}
 val list=logs.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}
 val total=list.sumOf{it.pay};val days=list.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}};val ot=list.filter{it.workType=="点工"}.sumOf{it.overtimeHours};val extra=list.filter{it.workType=="点工"}.sumOf{it.allowance}
 BackHandler(enabled = !splash) { if (editing != null || tab == 4) { editing = null; tab = 0 } else if (tab != 0) { tab = 0 } else { val now = System.currentTimeMillis(); if (now - lastBack < 2000L) (context as? Activity)?.finish() else { lastBack = now; Toast.makeText(context, "再按一次退出熊猫记工", Toast.LENGTH_SHORT).show() } } }
 MaterialTheme(colorScheme=lightColorScheme(primary=N,secondary=G,background=BG,surface=Color.White,onSurface=INK)){
  when{
   splash->Splash{ splash=false }
   editing!=null||tab==4->Editor(editing,context,picked,rate.toDoubleOrNull()?:0.0,standard.toDoubleOrNull()?:9.0,otMode,otValue.toDoubleOrNull()?:40.0,{editing=null;tab=0}){item->
    if(editing==null)saveProjectRule(context,item)
    editing?.let{old->logs.removeAll{it.id==old.id}};logs.add(item);saveLogs(context,logs);month=YearMonth.from(LocalDate.parse(item.date));editing=null;tab=0}
   else->Scaffold(containerColor=BG,topBar={Row(Modifier.fillMaxWidth().background(N).padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("熊猫记工",color=GL,fontSize=21.sp,fontWeight=FontWeight.ExtraBold);Text("记工更轻松 · 工资更清晰",color=Color(0xFFB9C7DF),fontSize=11.sp)}}},
    bottomBar={NavigationBar(containerColor=Color.White){NavigationBarItem(tab==0,{tab=0},{Icon(Icons.Default.Home,null)},label={Text("首页")},colors=nav());NavigationBarItem(tab==5,{tab=5},{Icon(Icons.Default.EditCalendar,null)},label={Text("记工")},colors=nav());NavigationBarItem(tab==1,{tab=1},{Icon(Icons.Default.BarChart,null)},label={Text("统计")},colors=nav());NavigationBarItem(tab==2||tab==6,{tab=2},{Icon(Icons.Default.Person,null)},label={Text("我的")},colors=nav())}},
    floatingActionButton={if(tab!=2 && tab!=3 && tab!=6)FloatingActionButton(onClick={picked=LocalDate.now();editing=null;tab=4},containerColor=G,contentColor=N){Icon(Icons.Default.Add,"新增记工")}}){pad->
     when(tab){
      0->Home(Modifier.fillMaxSize().padding(pad),month,{month=it},list,logs.toList(),total,days,ot,extra,list.sumOf{it.pay}-loadPayments(context).filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==month}.getOrDefault(false)}.sumOf{it.amount},hide,{d,e->picked=d;editing=e;tab=4},{e->logs.remove(e);saveLogs(context,logs)},{hide=!hide},{tab=3},{tab=1},{tab=5},{tab=2},{tab=6})
      5->RecordsScreen(Modifier.fillMaxSize().padding(pad),month,{month=it},logs.toList(),hide,{d,e->picked=d;editing=e;tab=4},{e->logs.remove(e);saveLogs(context,logs)})
      6->ProjectsScreen(Modifier.fillMaxSize().padding(pad),context,logs.toList()){picked=LocalDate.now();editing=null;tab=4}
      1->Stats(Modifier.fillMaxSize().padding(pad),month,{month=it},logs.toList(),hide)
      3->PayrollScreen(Modifier.fillMaxSize().padding(pad),context,logs.toList(),hide)
      else->Settings(Modifier.fillMaxSize().padding(pad),context,logs.toList(),rate,standard,otMode,otValue,hide,{rate=it;pref(context).edit().putString("dayRate",it).apply()},{standard=it;pref(context).edit().putString("standardHours",it).apply()},{otMode=it;pref(context).edit().putString("overtimeMode",it).apply()},{otValue=it;pref(context).edit().putString("overtimeValue",it).apply()},{hide=!hide},{oldName,newName->logs.indices.forEach{i->if(logs[i].project==oldName)logs[i]=logs[i].copy(project=newName)};saveLogs(context,logs);val ps=loadPayments(context).map{if(it.project==oldName)it.copy(project=newName)else it};savePayments(context,ps)}){restored->logs.clear();logs.addAll(restored);rate=pref(context).getString("dayRate","300")?:"300";standard=pref(context).getString("standardHours","9")?:"9";otMode=pref(context).getString("overtimeMode","固定单价")?:"固定单价";otValue=pref(context).getString("overtimeValue","40")?:"40"}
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
  Canvas(Modifier.fillMaxSize()){
   val w=size.width; val h=size.height
   // Soft clouds and a scalable construction-site skyline.
   drawCircle(Color.White.copy(alpha=.48f),w*.13f,Offset(w*.16f,h*.23f))
   drawCircle(Color.White.copy(alpha=.55f),w*.17f,Offset(w*.31f,h*.22f))
   drawCircle(Color.White.copy(alpha=.42f),w*.12f,Offset(w*.46f,h*.24f))
   val skyline=Color(0xFF79B5E7).copy(alpha=.32f)
   drawRect(skyline,Offset(0f,h*.48f),Size(w,h*.23f))
   for(i in 0..5){
    val x=w*(.04f+i*.19f)
    drawRect(Color(0xFF6CA7D5).copy(alpha=.22f),Offset(x,h*(.43f+(i%2)*.05f)),Size(w*.12f,h*.28f))
    drawLine(Color(0xFF397FB7).copy(alpha=.48f),Offset(x-w*.02f,h*.42f),Offset(x+w*.16f,h*.42f),w*.009f)
    drawLine(Color(0xFF397FB7).copy(alpha=.48f),Offset(x+w*.02f,h*.42f),Offset(x+w*.02f,h*.23f),w*.009f)
    drawLine(Color(0xFF397FB7).copy(alpha=.4f),Offset(x+w*.02f,h*.24f),Offset(x+w*.14f,h*.34f),w*.006f)
   }
   drawOval(Brush.verticalGradient(listOf(Color(0xFF58A9F4),Color(0xFF1678D4))),Offset(-w*.18f,h*.80f),Size(w*1.36f,h*.32f))
   drawOval(Color(0xFF8BC7FF).copy(alpha=.75f),Offset(-w*.12f,h*.83f),Size(w*1.24f,h*.25f))
  }
  Column(Modifier.fillMaxSize().padding(horizontal=24.dp,vertical=34.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Text("熊猫记工",color=Color(0xFF126CC4),fontSize=38.sp,fontWeight=FontWeight.ExtraBold)
   Spacer(Modifier.height(8.dp))
   Text("记工更轻松  工资更清晰",color=Color(0xFF285A83),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
   Spacer(Modifier.weight(1f))
   PandaArt(Modifier.fillMaxWidth().height(390.dp).graphicsLayer{alpha=splashAlpha.value})
   Spacer(Modifier.weight(.55f))
   Text("让每一份辛苦，都有清晰记录",color=Color(0xFF245A88),fontSize=13.sp,fontWeight=FontWeight.Medium)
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
 val byDate=items.associateBy{it.date}
 Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){
  Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){
    Text("出勤日历",Modifier.weight(1f),color=INK,fontSize=15.sp,fontWeight=FontWeight.Bold)
    TextButton(onClick={onMonth(month.minusMonths(1))}){Text("‹",color=N,fontSize=22.sp)}
    Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月")),color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
    TextButton(onClick={onMonth(month.plusMonths(1))}){Text("›",color=N,fontSize=22.sp)}
    TextButton(onClick={onPick(LocalDate.now(),byDate[LocalDate.now().toString()])}){Text("今天",color=N,fontSize=12.sp,fontWeight=FontWeight.Bold)}
   }
   Week()
   val offset=month.atDay(1).dayOfWeek.value%7
   val rows=((offset+month.lengthOfMonth()+6)/7)
   repeat(rows){week->
    Row(Modifier.fillMaxWidth()){
     repeat(7){column->
      val day=week*7+column-offset+1
      Box(Modifier.weight(1f).height(44.dp).padding(2.dp),contentAlignment=Alignment.Center){
       if(day in 1..month.lengthOfMonth()){
        val date=month.atDay(day);val entry=byDate[date.toString()]
        Column(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(if(entry!=null)B else BG).clickable{onPick(date,entry)}.padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
         Text("$day",color=if(date==LocalDate.now())N else INK,fontWeight=if(date==LocalDate.now())FontWeight.ExtraBold else FontWeight.Medium,fontSize=13.sp)
         if(entry!=null)Text(when(entry.attendance){"一个工"->"1工";"半天"->"半工";"选小时"->"%.1fh".format(entry.workHours);"休息"->"休息";else->entry.attendance},fontSize=8.sp,color=GREEN,maxLines=1,fontWeight=FontWeight.SemiBold)
        }
       }
      }
     }
    }
   }
   Text("点击任意日期即可补记或修改当天记录",color=MUT,fontSize=10.sp)
  }
 }
}

@Composable
private fun Home(
 modifier:Modifier, month:YearMonth, onMonth:(YearMonth)->Unit, items:List<LogItem>, allItems:List<LogItem>,
 total:Double, days:Double, ot:Double, extra:Double, pending:Double, hide:Boolean,
 onPick:(LocalDate,LogItem?)->Unit, onDelete:(LogItem)->Unit, onToggleHide:()->Unit,
 onPayroll:()->Unit, onStats:()->Unit, onRecords:()->Unit, onSettings:()->Unit, onProjects:()->Unit
){
 val today=LocalDate.now()
 val projectNames=allItems.map{it.project}.filter{it.isNotBlank()}.distinct()
 var currentProject by remember(projectNames){mutableStateOf(projectNames.firstOrNull()?: "请选择项目")}
 var wageExpanded by remember{mutableStateOf(true)}
 LazyColumn(modifier.padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=8.dp,bottom=92.dp)){
  item{Row(Modifier.fillMaxWidth().padding(horizontal=3.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){Text("熊猫记工",color=INK,fontSize=21.sp,fontWeight=FontWeight.ExtraBold);Text("工人工作台  ·  "+today.format(DateTimeFormatter.ofPattern("yyyy年M月d日 E",Locale.CHINA)),color=MUT,fontSize=11.sp)}
   IconButton(onClick=onPayroll){Icon(Icons.Default.ReceiptLong,"工资流水",tint=N)}
   TextButton(onClick=onToggleHide){Icon(if(hide)Icons.Default.VisibilityOff else Icons.Default.Visibility,null,tint=N);Text(if(hide)"显示"else"隐私",color=N,fontSize=11.sp)}
  }}
  item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("当前班组 / 项目",color=MUT,fontSize=10.sp);Text(currentProject,color=INK,fontSize=14.sp,fontWeight=FontWeight.Bold)};TextButton(onClick=onSettings){Text("切换 / 管理  ›",color=N,fontSize=11.sp)}}
   if(projectNames.isNotEmpty())LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(projectNames.take(8)){name->Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if(name==currentProject)B else BG).clickable{currentProject=name}.padding(horizontal=10.dp,vertical=7.dp)){Text(name,color=if(name==currentProject)N else MUT,fontSize=10.sp,fontWeight=if(name==currentProject)FontWeight.Bold else FontWeight.Normal)}}}
  }}}
  item{Card(colors=CardDefaults.cardColors(containerColor=N),shape=RoundedCornerShape(17.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().clickable{wageExpanded=!wageExpanded}.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(month.format(DateTimeFormatter.ofPattern("yyyy年M月"))+" · 应得工资",color=Color(0xFFD8E9FF),fontSize=11.sp);Text(if(hide)"¥ ••••••"else cash(total),color=Color.White,fontSize=27.sp,fontWeight=FontWeight.ExtraBold)};Column(horizontalAlignment=Alignment.End){Text("待结算",color=Color(0xFFD8E9FF),fontSize=10.sp);Text(if(hide)"¥••••"else cash(pending),color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Bold);Text(if(wageExpanded)"收起详情⌃"else"展开详情⌄",color=Color(0xFFD8E9FF),fontSize=10.sp)}}
   if(wageExpanded){Divider(color=Color(0x5588BFFF));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Metric("出勤工数","%.1f工".format(days));Metric("加班时长","%.1f小时".format(ot));Metric("补贴费用",if(hide)"¥••••"else cash(extra))}}
  }}}
  item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(16.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){QuickAction("▣","记工"){onPick(today,null)};QuickAction("▤","记账"){onPayroll()};QuickAction("▦","项目管理"){onProjects()}};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){QuickAction("¥","工资结算"){onPayroll()};QuickAction("☁","数据备份"){onSettings()};QuickAction("•••","更多功能"){onSettings()}}}}}
  item{HomeCalendar(month,items,hide,onMonth,onPick)}
  item{Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFE5F2FF)),shape=RoundedCornerShape(15.dp)){Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("记工有记录，工资更清楚",color=Color(0xFF145FA8),fontSize=13.sp,fontWeight=FontWeight.Bold);Text("每天记一笔，月底自动汇总出勤与收入",color=Color(0xFF52789E),fontSize=10.sp)};Text("熊猫记工",color=N,fontSize=12.sp,fontWeight=FontWeight.ExtraBold)}}}
  item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
   OutlinedButton(onClick=onPayroll,modifier=Modifier.weight(1f).height(44.dp),shape=RoundedCornerShape(12.dp)){Icon(Icons.Default.AccountBalanceWallet,null);Spacer(Modifier.width(5.dp));Text("记借支 / 结算",fontSize=12.sp)}
   Button(onClick={onPick(today,null)},modifier=Modifier.weight(1f).height(44.dp),shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=N)){Icon(Icons.Default.Add,null);Spacer(Modifier.width(5.dp));Text("立即记工",fontSize=12.sp,color=Color.White,fontWeight=FontWeight.Bold)}
  }}
  item{Row(verticalAlignment=Alignment.CenterVertically){Text("最近记工",Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold,fontSize=15.sp);TextButton(onClick=onRecords){Text("全部记录 ›",color=N,fontSize=11.sp)}}}
  if(items.isEmpty())item{Text("还没有记工记录，点击「立即记工」开始记录。",Modifier.fillMaxWidth().padding(18.dp),color=MUT,fontSize=12.sp,textAlign=TextAlign.Center)}
  else items(items.sortedByDescending{it.date}.take(5),key={it.id}){e->EntryCard(e,hide,{onPick(LocalDate.parse(e.date),e)},{onDelete(e)})}
 }
}
@Composable
private fun ProjectsScreen(modifier:Modifier,context:Context,logs:List<LogItem>,onAdd:()->Unit){
 val rules=remember{loadAllProjectRules(context)}
 val names=(rules.keys+logs.map{it.project}.filter{it.isNotBlank()}).distinct().sorted()
 LazyColumn(modifier.padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=14.dp,bottom=90.dp)){
  item{PageHeading("项目 / 班组","查看各项目记工与工资规则")}
  item{Card(colors=CardDefaults.cardColors(containerColor=N),shape=RoundedCornerShape(17.dp),elevation=CardDefaults.cardElevation(2.dp)){Row(Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Column{Text("项目总数",color=Color(0xFFD8E9FF),fontSize=11.sp);Text("${names.size}",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Bold)};Column(horizontalAlignment=Alignment.End){Text("累计记工收入",color=Color(0xFFD8E9FF),fontSize=11.sp);Text(cash(logs.sumOf{it.pay}),color=Color.White,fontSize=21.sp,fontWeight=FontWeight.ExtraBold)}}}}
  item{Button(onClick=onAdd,modifier=Modifier.fillMaxWidth().height(46.dp),shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=N)){Icon(Icons.Default.Add,null);Spacer(Modifier.width(6.dp));Text("新增项目记工",fontWeight=FontWeight.Bold)}}
  if(names.isEmpty())item{Card(colors=CardDefaults.cardColors(containerColor=Color.White)){Column(Modifier.fillMaxWidth().padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally){Text("还没有项目",color=INK,fontWeight=FontWeight.Bold);Text("新增一条记工后，项目会自动显示在这里。",color=MUT,fontSize=12.sp)}}}
  else names.forEach{name->
   val rows=logs.filter{it.project==name};val earned=rows.sumOf{it.pay};val currentRows=rows.filter{runCatching{YearMonth.from(LocalDate.parse(it.date))==YearMonth.now()}.getOrDefault(false)};val rule=rules[name]
   item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text(name,Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold,fontSize=15.sp);Text("${rows.size} 笔记录",color=MUT,fontSize=11.sp)};Text("累计应得  "+cash(earned),color=N,fontWeight=FontWeight.Bold,fontSize=17.sp);Text("本月工时 %.1f 小时 · 本月工资 ".format(currentRows.filter{it.workType=="点工"}.sumOf{it.workHours})+cash(currentRows.sumOf{it.pay}),color=MUT,fontSize=11.sp);Text(if(rule!=null)"日薪 ${cash(rule.dayRate)} · 标准工时 ${rule.standardHours} 小时"else"尚未设置独立工资规则",color=MUT,fontSize=11.sp);Divider(color=BG);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("出勤 %.1f 天".format(rows.sumOf{it.days}),color=MUT,fontSize=10.sp);Text("加班 %.1f 小时".format(rows.sumOf{it.overtimeHours}),color=MUT,fontSize=10.sp);Text("补贴 "+cash(rows.sumOf{it.allowance}),color=MUT,fontSize=10.sp)};Text("最近记工："+(rows.maxByOrNull{it.date}?.date ?: "暂无记录"),color=MUT,fontSize=10.sp)}}}
  }
 }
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
 val workHours=records.filter{it.workType=="点工"}.sumOf{it.workHours}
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
  item{HomeCalendar(month,records,hide,onMonth,onPick)}
  item{Text("按日期查看每天的出勤与工资；点击日期可新增或修改记录。",Modifier.padding(horizontal=3.dp),color=MUT,fontSize=11.sp)}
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
 val paid=payments.groupBy{it.project}.mapValues{it.value.sumOf{p->p.amount}}
 val names=(earned.keys+paid.keys).distinct().sorted()
 val outstanding=names.sumOf{((earned[it]?:0.0)-(paid[it]?:0.0)).coerceAtLeast(0.0)}
  val dueCount=names.count{((earned[it]?:0.0)-(paid[it]?:0.0))>0.009}
 LazyColumn(modifier.padding(horizontal=15.dp),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=15.dp,bottom=90.dp)){
  item{PageHeading("工资结算","按项目核对未结工资，登记每一笔收款")}
  item{Card(elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=N)){Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("当前未结工资",color=Color(0xFFD8E9FF),fontSize=13.sp);Text(if(hide)"¥ ••••••"else cash(outstanding),color=Color.White,fontSize=30.sp,fontWeight=FontWeight.ExtraBold);Text("累计应得 "+(if(hide)"¥••••"else cash(earned.values.sum()))+"   ·   已支付(含借支) "+(if(hide)"¥••••"else cash(paid.values.sum())),color=Color(0xFFD8E9FF),fontSize=11.sp);Button(onClick={project=names.firstOrNull{(earned[it]?:0.0)-(paid[it]?:0.0)>0}.orEmpty();amount="";date=LocalDate.now().toString();method="银行卡";paymentType="工资结算";note="";error="";show=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=N)){Text("去结算",fontWeight=FontWeight.Bold)}}}}
  item{Choice(listOf("未结算 ($dueCount)","借支 / 结算记录 (${payments.size})"),if(settled)"借支 / 结算记录 (${payments.size})"else"未结算 ($dueCount)"){settled=it.startsWith("借支")}}
  if(!settled){names.forEach{name->val e=earned[name]?:0.0;val p=paid[name]?:0.0;val balance=e-p;val due=balance.coerceAtLeast(0.0);val advance=(-balance).coerceAtLeast(0.0);if(due>0.009||advance>0.009)item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(16.dp)){Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(name,color=INK,fontWeight=FontWeight.Bold);Text("累计应得 "+(if(hide)"¥••••"else cash(e))+" · 已支付(含借支) "+(if(hide)"¥••••"else cash(p)),color=MUT,fontSize=11.sp);if(due>0.009)Text("待结工资 "+(if(hide)"¥••••"else cash(due)),color=N,fontSize=19.sp,fontWeight=FontWeight.Bold);if(advance>0.009)Text("预支余额 "+(if(hide)"¥••••"else cash(advance)),color=Color(0xFFDA8A24),fontSize=17.sp,fontWeight=FontWeight.Bold)}}}}}
  else{items(payments.sortedByDescending{it.date},key={it.id}){p->Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(15.dp)){Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.project+" · "+p.date,color=INK,fontWeight=FontWeight.Bold);Text(p.type+" · "+p.method+" · "+p.note,color=MUT,fontSize=11.sp)};Text(if(hide)"¥••••"else cash(p.amount),color=GREEN,fontWeight=FontWeight.Bold)}}};if(payments.isEmpty())item{Text("还没有收款结算记录。",color=MUT)}}
 }
 if(show)AlertDialog(onDismissRequest={show=false},title={Text(if(paymentType=="借支")"登记借支"else"登记工资结算")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){if(names.isNotEmpty())Choice(names,project){project=it};Field("收款金额（元）",amount){amount=it};Field("收款日期 YYYY-MM-DD",date){date=it};Choice(listOf("工资结算","借支"),paymentType){paymentType=it};Choice(listOf("现金","银行卡","微信","支付宝","其他"),method){method=it};Field("备注 / 对应周期",note){note=it};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val v=amount.toDoubleOrNull();val due=(earned[project]?:0.0)-(paid[project]?:0.0);if(project.isBlank()||v==null||v<=0||runCatching{LocalDate.parse(date)}.isFailure)error="请填写有效项目、金额和日期"else if(paymentType=="工资结算"&&v>due+0.0001)error="结算金额不能超过当前未结金额；借支请切换为借支类型"else{payments.add(WagePayment(UUID.randomUUID().toString(),project,date,v,note,method,type=paymentType));savePayments(context,payments);show=false}}){Text(if(paymentType=="借支")"保存借支"else"保存结算")}},dismissButton={TextButton(onClick={show=false}){Text("取消")}})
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
    Text(e.attendance+(if(e.attendance=="选小时")" · "+e.workHours+"小时" else "")+"  加班 "+e.overtimeHours+"小时",color=MUT,fontSize=10.sp)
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
  val custom=filtered.filter{it.workType=="点工"&&it.useCustom}.sumOf{it.customPay};val regular=filtered.filter{it.workType=="点工"&&!it.useCustom};val base=regular.sumOf{it.base};val overtime=regular.sumOf{it.otPay};val extra=regular.sumOf{it.allowance};val total=filtered.sumOf{it.pay};val days=filtered.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}};val workHours=filtered.filter{it.workType=="点工"}.sumOf{it.workHours};val workHours=filtered.filter{it.workType=="点工"}.sumOf{it.workHours};val ot=filtered.filter{it.workType=="点工"}.sumOf{it.overtimeHours}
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
    item{Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){StatLine("出勤天数","%.1f 天".format(days));StatLine("加班时长","%.1f 小时".format(ot));Divider(color=BG);StatLine("基本工资",if(hide)"¥••••"else cash(base));StatLine("加班工资",if(hide)"¥••••"else cash(overtime));StatLine("补贴及其他",if(hide)"¥••••"else cash(extra));if(custom>0)StatLine("旧版自定义工资",if(hide)"¥••••"else cash(custom));StatLine("应得合计",if(hide)"¥••••"else cash(total))}}}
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
 val backupExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)runCatching{val root=JSONObject().put("format","panda_backup_v1").put("createdAt",System.currentTimeMillis()).put("entries",JSONArray(pref(context).getString("entries","[]")?:"[]")).put("project_rules",JSONObject(pref(context).getString("project_rules","{}")?:"{}")).put("wage_payments",JSONArray(pref(context).getString("wage_payments","[]")?:"[]")).put("dayRate",pref(context).getString("dayRate","300")).put("standardHours",pref(context).getString("standardHours","9")).put("overtimeMode",pref(context).getString("overtimeMode","固定单价")).put("overtimeValue",pref(context).getString("overtimeValue","40"));context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use{it.write(root.toString(2))} }}
 val csvExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->if(uri!=null)runCatching{val rows=buildString{append("\uFEFF日期,项目,出勤,工时,日薪,基本工资,旧版自定义工资,加班时长,加班工资,补贴合计,补贴明细,应得工资,备注\n");logs.forEach{e->val cells=listOf(e.date,e.project,e.attendance,e.workHours.toString(),e.dayRate.toString(),(if(e.useCustom)0.0 else e.base).toString(),(if(e.useCustom)e.customPay else 0.0).toString(),e.overtimeHours.toString(),e.otPay.toString(),e.allowance.toString(),e.allowanceDetails,e.pay.toString(),e.note);append(cells.joinToString(","){v->"\""+v.replace("\"","\"\"")+"\"" });append("\n")}};context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use{it.write(rows)}}}
 val backupImport=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)runCatching{val raw=context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}?:throw IllegalStateException("无法读取文件");val root=JSONObject(raw);require(root.optString("format")=="panda_backup_v1"&&root.optJSONArray("entries")!=null){"备份文件格式不正确"};pendingBackup=root}.onFailure{error=it.message?: "备份文件读取失败"}}
 var showPayment by remember{mutableStateOf(false)};var paymentProject by remember{mutableStateOf("")};var paymentAmount by remember{mutableStateOf("")};var paymentDate by remember{mutableStateOf(LocalDate.now().toString())};var paymentNote by remember{mutableStateOf("")};var paymentMethod by remember{mutableStateOf("转账")};var paymentReceipt by remember{mutableStateOf("")};val receiptPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){runCatching{context.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)};paymentReceipt=uri.toString()}}
 val earned=logs.groupBy{it.project}.mapValues{e->e.value.sumOf{it.pay}}
 val paid=payments.groupBy{it.project}.mapValues{e->e.value.sumOf{it.amount}}
 val projectNames=(earned.keys+projects.keys+paid.keys).filter{it.isNotBlank()}.distinct().sorted()
  val allEarned=earned.values.sum();val allPaid=paid.values.sum();val allDays=logs.groupBy{it.date}.values.sumOf{day->day.filter{it.workType=="点工"}.sumOf{it.days}.coerceAtMost(1.0)+day.filter{it.workType=="短工"}.sumOf{it.days}}
 Column(modifier.verticalScroll(rememberScrollState()).padding(15.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  PageHeading("我的","项目规则、工资设置与数据安全")
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(19.dp)){Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){Image(painterResource(id=R.drawable.panda_icon),contentDescription="熊猫记工",modifier=Modifier.size(54.dp).clip(CircleShape));Column(Modifier.weight(1f)){Text("熊猫记工",color=INK,fontSize=17.sp,fontWeight=FontWeight.Bold);Text("记录每一份努力，让工资更清晰",color=MUT,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=MUT)}}
  Card(colors=CardDefaults.cardColors(containerColor=N),elevation=CardDefaults.cardElevation(defaultElevation=3.dp),shape=RoundedCornerShape(19.dp)){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("累计收入（元）",color=Color(0xFFD6E9FF),fontSize=11.sp);Text(if(hide)"¥••••••"else cash(allEarned),color=Color.White,fontSize=23.sp,fontWeight=FontWeight.ExtraBold)};Divider(Modifier.height(42.dp).width(1.dp),color=Color(0x6688BFFF));Column(Modifier.padding(start=14.dp)){Text("累计记工",color=Color(0xFFD6E9FF),fontSize=11.sp);Text("%.1f天".format(allDays),color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold)}}}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("项目管理",color=INK,fontWeight=FontWeight.Bold,fontSize=17.sp);Text("每个项目独立保存日薪、标准工时和加班规则。历史记工不会因修改规则而变化。",color=MUT,fontSize=11.sp);Button(onClick={editName="";projectName="";projectRate=rate;projectHours=standard;projectMode=mode;projectValue=value;showProject=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("＋ 新建项目",color=Color.White)}
   if(projects.isEmpty())Text("还没有保存项目规则。新增项目后即可在记工时选择。",color=MUT,fontSize=12.sp)
   projectNames.forEach{name->val rule=projects[name];val e=earned[name]?:0.0;val p=paid[name]?:0.0;Card(Modifier.fillMaxWidth().clickable{editName=name;projectName=name;projectRate=(rule?.dayRate?:rate.toDoubleOrNull()?:300.0).toString();projectHours=(rule?.standardHours?:standard.toDoubleOrNull()?:9.0).toString();projectMode=rule?.overtimeMode?:mode;projectValue=(rule?.overtimeValue?:value.toDoubleOrNull()?:40.0).toString();showProject=true},colors=CardDefaults.cardColors(containerColor=Color(0xFFF5F9FF)),shape=RoundedCornerShape(13.dp),elevation=CardDefaults.cardElevation(defaultElevation=0.dp)){Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text(name,Modifier.weight(1f),color=INK,fontWeight=FontWeight.Bold);Text(if(e-p>0.009)"有未结工资"else"已结清",color=if(e-p>0.009)N else GREEN,fontSize=10.sp,fontWeight=FontWeight.Bold)};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("累计应得",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(e),color=INK,fontWeight=FontWeight.Bold,fontSize=12.sp)};Column{Text("已收",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(p),color=GREEN,fontWeight=FontWeight.Bold,fontSize=12.sp)};Column{Text("未收",color=MUT,fontSize=10.sp);Text(if(hide)"¥••••"else cash(e-p),color=if(e-p>0.009)N else GREEN,fontWeight=FontWeight.Bold,fontSize=12.sp)}};Text(if(rule==null)"尚未设置独立工资规则 · 点击设置" else "日薪 ${cash(rule.dayRate)} · 标准工时 ${rule.standardHours} 小时 · "+if(rule.overtimeMode=="倍率")"加班 ${rule.overtimeValue} 倍" else "加班 ${cash(rule.overtimeValue)}/小时",color=MUT,fontSize=10.sp)}}}
  }}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("工资结算",color=INK,fontWeight=FontWeight.Bold,fontSize=17.sp);val totalEarned=allEarned;val totalPaid=allPaid;Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Column{Text("累计应得",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(totalEarned),color=INK,fontWeight=FontWeight.Bold)};Column{Text("已收",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(totalPaid),color=GREEN,fontWeight=FontWeight.Bold)};Column{Text("未收",color=MUT,fontSize=11.sp);Text(if(hide)"¥••••"else cash(totalEarned-totalPaid),color=if(totalEarned-totalPaid>0)N else GREEN,fontWeight=FontWeight.Bold)}}
   Button(onClick={paymentProject=projectNames.firstOrNull().orEmpty();paymentAmount="";paymentDate=LocalDate.now().toString();paymentNote="";paymentMethod="转账";paymentReceipt="";error="";showPayment=true},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("＋ 登记收款",color=Color.White)}
   if(projectNames.isEmpty())Text("记工后会自动汇总应得工资。",color=MUT,fontSize=12.sp)
   projectNames.forEach{name->val e=earned[name]?:0.0;val p=paid[name]?:0.0;Column(Modifier.fillMaxWidth().padding(vertical=4.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,color=INK,fontWeight=FontWeight.SemiBold);Text(if(hide)"金额已隐藏"else"未收 ${cash(e-p)}",color=if(e-p>0)N else GREEN,fontSize=12.sp)};Text(if(hide)"应得/已收金额已隐藏"else"应得 ${cash(e)}  ·  已收 ${cash(p)}",color=MUT,fontSize=11.sp)}}
  }}
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("收款流水",color=INK,fontWeight=FontWeight.Bold);if(payments.isEmpty())Text("暂时没有收款记录。",color=MUT,fontSize=12.sp);payments.sortedByDescending{it.date}.forEach{p->Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.project+" · "+p.date,color=INK,fontWeight=FontWeight.SemiBold);Text(p.method+" · "+p.note,color=MUT,fontSize=11.sp);if(p.receiptUri.isNotBlank())TextButton(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(p.receiptUri),"image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))}.onFailure{Toast.makeText(context,"无法打开凭证照片",Toast.LENGTH_SHORT).show()}}){Text("查看凭证照片",color=N,fontSize=11.sp)}};Text(if(hide)"¥••••"else cash(p.amount),color=GREEN,fontWeight=FontWeight.Bold)}}}}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("工资计算设置",color=INK,fontWeight=FontWeight.Bold);Field("默认日工资（元）",rate,onRate);Field("标准工时（小时）",standard,onStandard);Choice(listOf("固定单价","倍率"),mode,onMode);Field(if(mode=="倍率")"默认加班倍率"else"默认加班单价（元/小时）",value,onValue);Row(Modifier.fillMaxWidth().clickable{toggle()}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("隐私模式",color=INK,fontWeight=FontWeight.Bold);Text("仅隐藏金额，不隐藏出勤和工时",color=MUT,fontSize=11.sp)};Switch(hide,{toggle()})}}}
  Card(colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=2.dp),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("数据备份与恢复",color=INK,fontWeight=FontWeight.Bold);Text("备份包含记工记录、项目工资规则、收款流水和默认设置。收款凭证照片保存在手机原位置，换机或重装前请另行保存照片。恢复前请确认文件来源。",color=MUT,fontSize=11.sp);Button(onClick={backupExport.launch("熊猫记工备份.json")},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=N)){Text("导出完整 JSON 备份",color=Color.White)};OutlinedButton(onClick={csvExport.launch("熊猫记工明细.csv")},modifier=Modifier.fillMaxWidth()){Text("导出记工明细 CSV")};OutlinedButton(onClick={backupImport.launch(arrayOf("application/json","text/*"))},modifier=Modifier.fillMaxWidth()){Text("从备份文件恢复")};Text("建议每月备份一次，并将文件保存到手机以外的位置。",color=MUT,fontSize=11.sp);if(error.isNotBlank())Text(error,color=Color.Red,fontSize=11.sp)}}
 }
 if(showProject)AlertDialog(onDismissRequest={showProject=false},title={Text(if(editName.isBlank())"新建项目"else"编辑项目")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){Field("项目名称",projectName){projectName=it};Field("项目日薪（元）",projectRate){projectRate=it};Field("标准工时",projectHours){projectHours=it};Choice(listOf("固定单价","倍率"),projectMode){projectMode=it};Field(if(projectMode=="倍率")"加班倍率"else"加班单价（元/小时）",projectValue){projectValue=it};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val n=projectName.trim();val r=projectRate.toDoubleOrNull();val h=projectHours.toDoubleOrNull();val v=projectValue.toDoubleOrNull();if(n.isBlank()||r==null||r<0||h==null||h<=0||v==null||v<0)error="请填写有效的项目名称和工资规则"else{if(editName.isNotBlank()&&editName!=n){projects.remove(editName);onRename(editName,n)};projects[n]=ProjectRule(r,h,projectMode,v);saveAllProjectRules(context,projects.toMap());showProject=false;error=""}}){Text("保存")}},dismissButton={Row{if(editName.isNotBlank())TextButton(onClick={projects.remove(editName);saveAllProjectRules(context,projects.toMap());showProject=false}){Text("归档项目",color=Color.Red)};TextButton(onClick={showProject=false}){Text("取消")}}})
 if(showPayment)AlertDialog(onDismissRequest={showPayment=false},title={Text("登记收款")},text={Column(verticalArrangement=Arrangement.spacedBy(7.dp)){if(projectNames.isNotEmpty())Choice(projectNames,paymentProject){paymentProject=it};Field("收款金额（元）",paymentAmount){paymentAmount=it};Field("收款日期（YYYY-MM-DD）",paymentDate){paymentDate=it};Field("备注/对应周期",paymentNote){paymentNote=it};Choice(listOf("现金","银行卡","微信","支付宝","其他"),paymentMethod){paymentMethod=it};OutlinedButton(onClick={receiptPicker.launch(arrayOf("image/*"))},modifier=Modifier.fillMaxWidth()){Text(if(paymentReceipt.isBlank())"添加收款凭证照片"else"✓ 已添加凭证，可重新选择")};if(error.isNotBlank())Text(error,color=Color.Red,fontSize=12.sp)}},confirmButton={TextButton(onClick={val a=paymentAmount.toDoubleOrNull();val outstanding=(earned[paymentProject]?:0.0)-(paid[paymentProject]?:0.0);if(paymentProject.isBlank()||a==null||a<=0||runCatching{LocalDate.parse(paymentDate)}.isFailure)error="请选择项目，并填写有效金额和日期"else if(a>outstanding+0.0001)error="收款金额超过该项目当前未结金额 ${cash(outstanding)}，请核对"else{payments.add(WagePayment(UUID.randomUUID().toString(),paymentProject,paymentDate,a,paymentNote,paymentMethod,paymentReceipt));savePayments(context,payments);showPayment=false;error=""}}){Text("保存收款")}},dismissButton={TextButton(onClick={showPayment=false}){Text("取消")}})
 if(pendingBackup!=null)AlertDialog(onDismissRequest={pendingBackup=null},title={Text("确认恢复备份？")},text={Text("恢复将覆盖当前记工记录、项目规则、收款流水和默认工资设置。建议先导出当前数据备份。")},confirmButton={TextButton(onClick={val root=pendingBackup!!;runCatching{pref(context).edit().putString("entries",root.getJSONArray("entries").toString()).putString("project_rules",root.optJSONObject("project_rules")?.toString()?: "{}").putString("wage_payments",root.optJSONArray("wage_payments")?.toString()?: "[]").putString("dayRate",root.optString("dayRate","300")).putString("standardHours",root.optString("standardHours","9")).putString("overtimeMode",root.optString("overtimeMode","固定单价")).putString("overtimeValue",root.optString("overtimeValue","40")).commit();onRestore(loadLogs(context));projects.clear();projects.putAll(loadAllProjectRules(context));payments.clear();payments.addAll(loadPayments(context));pendingBackup=null}.onFailure{error=it.message?: "恢复失败"}}){Text("确认覆盖恢复")}},dismissButton={TextButton(onClick={pendingBackup=null}){Text("取消")}})
}

@Composable private fun Field(label:String,value:String,onValue:(String)->Unit){OutlinedTextField(value,onValue,modifier=Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,shape=RoundedCornerShape(11.dp))}
@Composable private fun Choice(options:List<String>,selected:String,onSelect:(String)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){options.forEach{o->val active=o==selected;Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(active)N else Color(0xFFF0F2F7)).clickable{onSelect(o)}.padding(11.dp),contentAlignment=Alignment.Center){Text(o,color=if(active)GL else INK,fontWeight=FontWeight.Bold)}}}}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Editor(old:LogItem?,context:Context,initialDate:LocalDate,initialRate:Double,initialStandard:Double,defaultMode:String,defaultValue:Double,onBack:()->Unit,onSave:(LogItem)->Unit){
 var date by remember{mutableStateOf(runCatching{LocalDate.parse(old?.date?:initialDate.toString())}.getOrDefault(initialDate))}
 var month by remember{mutableStateOf(YearMonth.from(date))}
 var project by remember{mutableStateOf(old?.project?:"")}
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
 var mode by remember{mutableStateOf(old?.overtimeMode?:defaultMode)}
 var value by remember{mutableStateOf((old?.overtimeValue?:defaultValue).toString())}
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
 val savedProjects=remember{loadAllProjectRules(context)}
 val r=rate.toDoubleOrNull()?:0.0
 val sh=standard.toDoubleOrNull()?:0.0
 val ov=value.toDoubleOrNull()?:0.0
 val al=allowance.toDoubleOrNull()?:0.0
 val base=when(attendance){"一个工"->r;"半天"->r/2;"选小时"->if(sh>0)r/sh*workHours else 0.0;else->0.0}
 val otPay=if(mode=="倍率")(if(sh>0)r/sh else 0.0)*ov*otHours else ov*otHours
 val qty=quantity.toDoubleOrNull()?:0.0
 val price=unitPrice.toDoubleOrNull()?:0.0
 val fixed=fixedAmount.toDoubleOrNull()?:0.0
 val sum=when(workType){"包工","其他费用"->fixed;"短工","工程量"->qty*price;else->if(useCustom)customPay.toDoubleOrNull()?:0.0 else base+otPay+al}
 Scaffold(containerColor=BG,topBar={TopAppBar(title={Text(if(old==null)"新增记工"else"修改记工",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp)},navigationIcon={TextButton(onClick=onBack){Text("取消",color=GL)}},colors=TopAppBarDefaults.topAppBarColors(containerColor=N))},bottomBar={
  Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){Text("本次预计工资",color=MUT,fontSize=10.sp);Text(cash(sum),color=N,fontSize=21.sp,fontWeight=FontWeight.ExtraBold)}
   Button(onClick={
    if(project.isBlank())error="请填写工作项目"
    else if(workType=="点工"&&(rate.toDoubleOrNull()==null||r<0||standard.toDoubleOrNull()==null||sh<=0||workHours<0||otHours<0||value.toDoubleOrNull()==null||ov<0||allowance.toDoubleOrNull()==null||al<0||(useCustom&&(customPay.toDoubleOrNull()==null||customPay.toDoubleOrNull()!!<0))))error="请检查日薪、标准工时、加班单价和补贴金额"
    else if(workType=="包工"||workType=="其他费用"){if(fixedAmount.toDoubleOrNull()==null||fixed<0)error="请输入有效的结算金额"}
    else if(workType=="短工"||workType=="工程量"){if(quantity.toDoubleOrNull()==null||qty<=0||unitPrice.toDoubleOrNull()==null||price<0)error="请输入有效的数量和单价"}
    if(error.isBlank()){val candidate=LogItem(date.toString(),project,attendance,workHours,r,sh,otHours,mode,ov,al,note,old?.id?:UUID.randomUUID().toString(),old?.legacyJson?:"",allowanceDetails,if(useCustom)(customPay.toDoubleOrNull()?:0.0)else(old?.customPay?:0.0),useCustom,workType,qty,unit,price,fixed);val duplicate=project.isNotBlank()&&loadLogs(context).any{it.id!=old?.id&&it.date==candidate.date&&it.project.trim()==candidate.project.trim()};if(duplicate)duplicateItem=candidate else onSave(candidate)}
   },colors=ButtonDefaults.buttonColors(containerColor=N),shape=RoundedCornerShape(13.dp),contentPadding=PaddingValues(horizontal=28.dp,vertical=12.dp)){Text("保存记工",fontWeight=FontWeight.Bold)}
  }
 }){pad->
  Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal=14.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text("记工日期",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
      Spacer(Modifier.weight(1f))
      TextButton(onClick={date=LocalDate.now();month=YearMonth.from(date)},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text("今天",fontSize=11.sp)}
      TextButton(onClick={date=LocalDate.now().minusDays(1);month=YearMonth.from(date)},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){Text("昨天",fontSize=11.sp)}
     }
     Row(verticalAlignment=Alignment.CenterVertically){
      TextButton(onClick={val n=month.minusMonths(1);month=n;date=n.atDay(date.dayOfMonth.coerceAtMost(n.lengthOfMonth()))},contentPadding=PaddingValues(horizontal=7.dp,vertical=0.dp)){Text("‹",fontSize=22.sp)}
      Text(date.format(DateTimeFormatter.ofPattern("yyyy年M月d日 E",Locale.CHINA)),Modifier.weight(1f),color=N,fontWeight=FontWeight.Bold,fontSize=15.sp,textAlign=TextAlign.Center)
      TextButton(onClick={val n=month.plusMonths(1);month=n;date=n.atDay(date.dayOfMonth.coerceAtMost(n.lengthOfMonth()))},contentPadding=PaddingValues(horizontal=7.dp,vertical=0.dp)){Text("›",fontSize=22.sp)}
     }
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){Text("工作项目",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp);Spacer(Modifier.weight(1f));Text("选择项目",color=MUT,fontSize=10.sp)}
     if(savedProjects.isNotEmpty())LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(savedProjects.keys.sorted()){name->val active=project==name;Box(Modifier.clip(RoundedCornerShape(18.dp)).background(if(active)N else Color(0xFFF0F5FC)).clickable{project=name;savedProjects[name]?.let{rule->rate=rule.dayRate.toString();standard=rule.standardHours.toString();mode=rule.overtimeMode;value=rule.overtimeValue.toString()}}.padding(horizontal=11.dp,vertical=7.dp)){Text(name,color=if(active)Color.White else N,fontSize=11.sp,fontWeight=FontWeight.SemiBold)}}}
     Field("项目名称",project){v->project=v;if(old==null)loadProjectRule(context,v)?.let{rule->rate=rule.dayRate.toString();standard=rule.standardHours.toString();mode=rule.overtimeMode;value=rule.overtimeValue.toString()}}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
     Text("工作类型",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
      listOf("点工","包工","短工","工程量","其他费用").forEach{kind->val active=workType==kind;Box(Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if(active)N else Color(0xFFF0F4FA)).clickable{workType=kind}.padding(vertical=10.dp),contentAlignment=Alignment.Center){Text(kind,color=if(active)Color.White else INK,fontSize=10.sp,fontWeight=FontWeight.SemiBold)}}
     }
     Divider(color=Color(0xFFEAF0F7))
     if(workType=="点工"){
      Text("出勤情况",color=INK,fontWeight=FontWeight.SemiBold,fontSize=12.sp)
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
       listOf("一个工","半天","选小时","休息").forEach{opt->val active=attendance==opt;Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(active)Color(0xFFE7F2FF)else Color(0xFFF5F7FA)).clickable{attendance=opt}.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)){Text(when(opt){"一个工"->"1.0";"半天"->"0.5";"选小时"->"小时";else->"休息"},color=if(active)N else MUT,fontSize=14.sp,fontWeight=FontWeight.ExtraBold);Text(opt,color=if(active)N else INK,fontSize=10.sp,fontWeight=FontWeight.SemiBold)}}
      }
      if(attendance=="选小时"){Text("工作时长：$workHours 小时",color=MUT,fontSize=11.sp);HourScroll(workHours){workHours=it}}
     }else{
      Text(when(workType){"包工"->"包工记录";"短工"->"短工记录";"工程量"->"工程量记录";else->"其他费用记录"},color=INK,fontWeight=FontWeight.SemiBold,fontSize=12.sp)
      when(workType){
       "包工"->{Field("包工结算总额（元）",fixedAmount){fixedAmount=it};Text("按整项工程结算，金额直接计入工资汇总。",color=MUT,fontSize=10.sp)}
       "短工"->{Field("短工天数",quantity){quantity=it};Field("每日单价（元）",unitPrice){unitPrice=it};Text("计算方式：天数 × 每日单价",color=MUT,fontSize=10.sp)}
       "工程量"->{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Column(Modifier.weight(1f)){Field("工程数量",quantity){quantity=it}};Column(Modifier.weight(1f)){Field("计量单位",unit){unit=it}}};Field("每单位单价（元）",unitPrice){unitPrice=it};Text("计算方式：工程数量 × 单价",color=MUT,fontSize=10.sp)}
       else->{Field("其他费用金额（元）",fixedAmount){fixedAmount=it};Text("如需备注费用原因，可在下方备注填写。",color=MUT,fontSize=10.sp)}
      }
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      Column(Modifier.weight(1f)){Field("日工资（元）",rate){rate=it}}
      Column(Modifier.weight(1f)){Field("标准工时",standard){standard=it}}
     }
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp)){
     Row(Modifier.fillMaxWidth().clickable{showOvertime=!showOvertime},verticalAlignment=Alignment.CenterVertically){Text("加班",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp);Spacer(Modifier.weight(1f));Text(if(otHours>0)"$otHours 小时"else"添加加班",color=N,fontSize=11.sp);Text(if(showOvertime)" －"else" ＋",color=N,fontWeight=FontWeight.Bold)}
     if(showOvertime){Spacer(Modifier.height(7.dp));Text("加班时长 · $otHours 小时",color=MUT,fontSize=11.sp);HourScroll(otHours,true){otHours=it};Choice(listOf("固定单价","倍率"),mode){mode=it};Field(if(mode=="倍率")"加班倍率"else"加班单价（元/小时）",value){value=it}}
    }
   }
   Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(15.dp),elevation=CardDefaults.cardElevation(1.dp)){
    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp)){
     Row(Modifier.fillMaxWidth().clickable{showAllowance=!showAllowance},verticalAlignment=Alignment.CenterVertically){Text("补贴及其他费用",color=INK,fontWeight=FontWeight.Bold,fontSize=13.sp);Spacer(Modifier.weight(1f));Text(if(al>0)cash(al)else"添加补贴",color=N,fontSize=11.sp);Text(if(showAllowance)" －"else" ＋",color=N,fontWeight=FontWeight.Bold)}
     if(showAllowance){Spacer(Modifier.height(7.dp));Field("费用金额（元）",allowance){allowance=it};Field("费用说明",allowanceDetails){allowanceDetails=it}}
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("自定义当天工资",color=INK,fontWeight=FontWeight.SemiBold,fontSize=12.sp);Text("开启后以手动金额为准，不重复叠加日薪、加班和补贴",color=MUT,fontSize=10.sp)};Switch(checked=useCustom,onCheckedChange={useCustom=it})}
     if(useCustom)Field("自定义工资（元）",customPay){customPay=it}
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
}
@Composable private fun HourScroll(value:Double,zero:Boolean=false,onSelect:(Double)->Unit){val opts=(if(zero)listOf(0.0)else emptyList())+hours();LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(opts){v->val active=value==v;Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if(active)N else Color(0xFFF0F2F7)).clickable{onSelect(v)}.padding(horizontal=12.dp,vertical=10.dp)){Text(if(v%1.0==0.0)v.toInt().toString()else v.toString(),color=if(active)GL else INK,fontWeight=FontWeight.Bold)}}}}
