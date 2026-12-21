package com.mounir.cylinderweld

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class WeldSample(
    val code: String, val className: String, val capacity: String,
    val outside: String, val inside: String, val note: String, val confirmed: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WeldApp(this) }
    }
}

fun copyImageToApp(context: Context, uri: Uri, prefix: String): String {
    val dir = File(context.filesDir, "weld_images").apply { mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "تعذر قراءة الصورة" }.use { source ->
            file.outputStream().use { output -> source.copyTo(output) }
        }
    }
    return file.absolutePath
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeldApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("weld_samples", Context.MODE_PRIVATE) }
    var samples by remember { mutableStateOf(loadSamples(prefs)) }
    var code by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("لحام شركة مؤكد") }
    var capacity by remember { mutableStateOf("12.5 كجم") }
    var confirmed by remember { mutableStateOf(true) }
    var outside by remember { mutableStateOf("") }
    var inside by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    fun pick(uri: Uri?, prefix: String, setter: (String) -> Unit) {
        if (uri != null) {
            try { setter(copyImageToApp(context, uri, prefix)); message = "تم حفظ الصورة داخل التطبيق." }
            catch (e: Exception) { message = "تعذر حفظ الصورة: ${e.message}" }
        }
    }
    val outsidePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { pick(it, "outside") { p -> outside = p } }
    val insidePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { pick(it, "inside") { p -> inside = p } }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF17445B), secondary = Color(0xFF168C91))) {
        Scaffold(
            topBar = { TopAppBar(title = { Column {
                Text("فاحص لحامات الأسطوانات", style = MaterialTheme.typography.titleLarge)
                Text("Cylinder Weld Inspector • يعمل محليًا", style = MaterialTheme.typography.labelSmall)
            } }) },
            bottomBar = { NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.AddAPhoto, null) }, label = { Text("عينة") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.FolderOpen, null) }, label = { Text("البيانات") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.Search, null) }, label = { Text("فحص") })
            } }
        ) { padding ->
            when (tab) {
                0 -> LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Text("تسجيل عينة مرجعية", style = MaterialTheme.typography.headlineSmall) }
                    item { OutlinedTextField(code, { code = it }, label = { Text("كود العينة / الأسطوانة") }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                            OutlinedTextField(category, {}, readOnly = true, label = { Text("التصنيف المؤكد") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded, { expanded = false }) {
                                listOf("لحام شركة مؤكد", "لحام خارجي مؤكد", "غير محسوم").forEach {
                                    DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false })
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(capacity, { capacity = it }, label = { Text("سعة الأسطوانة") }, modifier = Modifier.fillMaxWidth(),
                            supportingText = { Text("مثال: 12.5 كجم، 25 كجم، 30 كجم") })
                    }
                    item { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(confirmed, { confirmed = it })
                        Text("تم تأكيد التصنيف بواسطة جهة فنية مختصة")
                    } }
                    item { PhotoButton("صورة اللحام من الخارج", outside.isNotBlank()) { outsidePicker.launch("image/*") } }
                    item { PhotoButton("صورة اللحام من داخل الدرع", inside.isNotBlank()) { insidePicker.launch("image/*") } }
                    item { OutlinedTextField(note, { note = it }, label = { Text("مصدر التأكيد / ملاحظات") }, modifier = Modifier.fillMaxWidth(), minLines = 2) }
                    item { Button(onClick = {
                        if (code.isBlank() || outside.isBlank() || inside.isBlank()) message = "أدخل الكود واختر الصورتين."
                        else {
                            val item = WeldSample(code.trim(), category, capacity.trim(), outside, inside, note.trim(), confirmed)
                            samples = samples.filterNot { it.code == item.code } + item
                            saveSamples(prefs, samples)
                            code = ""; note = ""; outside = ""; inside = ""; message = "تم حفظ العينة وصورها محليًا."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("حفظ العينة") } }
                    if (message.isNotBlank()) item { Text(message, color = MaterialTheme.colorScheme.primary) }
                    item { TrainingStatus(samples) }
                    item { SafetyNote() }
                }
                1 -> LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Text("قاعدة بيانات التدريب المحلية", style = MaterialTheme.typography.headlineSmall) }
                    item { TrainingStatus(samples) }
                    item { Text("إجمالي العينات: ${samples.size}. الصور الأصلية منسوخة إلى مساحة التطبيق الخاصة، فلا تعتمد على بقاء رابط المعرض.") }
                    items(samples, key = { it.code }) { s ->
                        Card { Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${s.code} — ${s.className}", style = MaterialTheme.typography.titleMedium)
                            Text("السعة: ${s.capacity}")
                            Text(if (s.confirmed) "مصدر التصنيف: مؤكد" else "مصدر التصنيف: غير مؤكد")
                            if (s.note.isNotBlank()) Text(s.note)
                            TextButton(onClick = {
                                File(s.outside).delete(); File(s.inside).delete()
                                samples = samples.filterNot { it.code == s.code }; saveSamples(prefs, samples)
                            }) { Icon(Icons.Default.Delete, null); Text("حذف العينة") }
                        } }
                    }
                }
                else -> LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { Text("فحص أسطوانة جديدة", style = MaterialTheme.typography.headlineSmall) }
                    item { Text("اختر الصورتين. هذا الإصدار يحضّر مجموعة البيانات محليًا، لكنه لا يصدر حكمًا آليًا على اللحام.") }
                    item { PhotoButton("صورة اللحام من الخارج", outside.isNotBlank()) { outsidePicker.launch("image/*") } }
                    item { PhotoButton("صورة اللحام من داخل الدرع", inside.isNotBlank()) { insidePicker.launch("image/*") } }
                    item { Button(onClick = {
                        message = if (outside.isNotBlank() && inside.isNotBlank())
                            "تم حفظ صور الفحص مؤقتًا. لم يتم دمج نموذج ذكاء اصطناعي مدرّب بعد؛ لا توجد نتيجة تصنيف."
                        else "اختر الصورتين أولًا."
                    }, modifier = Modifier.fillMaxWidth()) { Text("تجهيز الفحص") } }
                    if (message.isNotBlank()) item { Text(message) }
                    item { SafetyNote() }
                }
            }
        }
    }
}

@Composable
fun TrainingStatus(samples: List<WeldSample>) {
    val usable = samples.count { it.confirmed && it.className != "غير محسوم" }
    val company = samples.count { it.confirmed && it.className == "لحام شركة مؤكد" }
    val external = samples.count { it.confirmed && it.className == "لحام خارجي مؤكد" }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2F5))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("حالة تجهيز الذكاء الاصطناعي", style = MaterialTheme.typography.titleMedium)
            Text("عينات مؤكدة صالحة مبدئيًا: $usable")
            Text("لحام شركة: $company   •   لحام خارجي: $external")
            Text("حالة النموذج: غير مدرّب — لا يصدر التطبيق حاليًا قرارًا آليًا.")
            Text("التوصية: اجمع عينات متنوعة ومؤكدة من كل فئة، مع تصوير واضح ومتقارب الزوايا.")
        }
    }
}

@Composable
fun PhotoButton(label: String, selected: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(Icons.Default.AddAPhoto, null); Spacer(Modifier.width(8.dp))
        Text(if (selected) "$label ✓" else label)
    }
}

@Composable
fun SafetyNote() {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3DF))) {
        Text("تنبيه سلامة: التطبيق أداة لتجميع البيانات والتحضير للمساعدة الفنية فقط. لا تعتمد عليه لقبول الأسطوانة أو تشغيلها أو الحكم على سلامتها. أي اشتباه في لحام أو إصلاح يستلزم عزل الأسطوانة وفحصها بواسطة جهة فنية معتمدة.",
            Modifier.padding(14.dp), color = Color(0xFF684515), style = MaterialTheme.typography.bodySmall)
    }
}

fun loadSamples(prefs: android.content.SharedPreferences): List<WeldSample> {
    val arr = JSONArray(prefs.getString("items", "[]"))
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        WeldSample(o.optString("code"), o.optString("className"), o.optString("capacity", "غير محدد"),
            o.optString("outside"), o.optString("inside"), o.optString("note"), o.optBoolean("confirmed", false))
    }
}
fun saveSamples(prefs: android.content.SharedPreferences, samples: List<WeldSample>) {
    val arr = JSONArray()
    samples.forEach { arr.put(JSONObject().put("code", it.code).put("className", it.className)
        .put("capacity", it.capacity).put("outside", it.outside).put("inside", it.inside)
        .put("note", it.note).put("confirmed", it.confirmed)) }
    prefs.edit().putString("items", arr.toString()).apply()
}
