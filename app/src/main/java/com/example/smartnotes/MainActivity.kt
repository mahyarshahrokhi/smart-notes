package com.example.smartnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

private val android.content.Context.dataStore by preferencesDataStore(name = "notes")
data class Note(val id: Long, val title: String, val body: String, val created: Long, val opened: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SmartNotesApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartNotesApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val key = stringPreferencesKey("notes_json")
    val notes by context.dataStore.data.map { prefs ->
        val arr = JSONArray(prefs[key] ?: "[]")
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(Note(o.getLong("id"), o.getString("title"), o.getString("body"),
                    o.getLong("created"), o.getLong("opened")))
            }
        }
    }.collectAsState(initial = emptyList())

    var selected by remember { mutableStateOf<Note?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }

    fun persist(list: List<Note>) {
        scope.launch {
            val arr = JSONArray()
            list.forEach { n -> arr.put(JSONObject().put("id", n.id).put("title", n.title)
                .put("body", n.body).put("created", n.created).put("opened", n.opened)) }
            context.dataStore.edit { it[key] = arr.toString() }
        }
    }
    fun openNote(n: Note) {
        val updated = n.copy(opened = System.currentTimeMillis())
        persist(notes.map { if (it.id == n.id) updated else it })
        selected = updated
        title = updated.title
        body = updated.body
        editing = true
    }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    MaterialTheme {
        Scaffold(topBar = {
            TopAppBar(title = { Text(if (editing) "یادداشت" else "Smart Notes") },
                navigationIcon = { if (editing) TextButton(onClick = { editing = false; selected = null }) { Text("بازگشت") } },
                actions = {
                    if (editing) TextButton(onClick = {
                        val old = selected
                        val now = System.currentTimeMillis()
                        val n = if (old == null) Note(now, title.ifBlank { "یادداشت جدید" }, body, now, now)
                                else old.copy(title = title.ifBlank { "بدون عنوان" }, body = body)
                        val list = if (old == null) notes + n else notes.map { if (it.id == old.id) n else it }
                        persist(list); selected = n; editing = false
                    }) { Text("ذخیره") }
                    else TextButton(onClick = { selected = null; title = ""; body = ""; editing = true }) { Text("+ جدید") }
                })
        }) { padding ->
            if (editing) {
                Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("عنوان") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(body, { body = it }, label = { Text("متن یادداشت") },
                        modifier = Modifier.fillMaxWidth().weight(1f), minLines = 8)
                    Text("با باز کردن نوت، زمان «آخرین بازدید» ثبت می‌شود.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                    items(notes.sortedByDescending { it.opened }, key = { it.id }) { n ->
                        Column(Modifier.fillMaxWidth().clickable { openNote(n) }.padding(16.dp)) {
                            Text(n.title, style = MaterialTheme.typography.titleMedium)
                            Text(n.body.take(100).ifBlank { "یادداشت خالی" }, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Text("آخرین بازدید: ${fmt.format(Date(n.opened))}", style = MaterialTheme.typography.labelSmall)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
