package com.rishi.neetos

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.History
import android.speech.RecognizerIntent
import java.util.Locale
import android.media.MediaPlayer
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Add
import java.io.ByteArrayOutputStream
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.Brush
import java.io.File
import org.json.JSONArray
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class Msg(val fromUser: Boolean, val text: String, val error: Boolean = false)
private data class SavedChat(val id: Long, val title: String, val messages: List<Msg>)

// Screen ke bahar rakha hai, taaki tab badalne par chat na mite
private val chat = mutableStateListOf<Msg>()
private var busy by mutableStateOf(false)
private val mode = "Auto"


private val AiFont = FontFamily(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL))
private val chatScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

private fun ask(base: String, token: String, body: JSONObject): String {
    val conn = URL("${base.trim().trimEnd('/')}/chat").openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 20000
        conn.readTimeout = 60000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (token.isNotEmpty()) conn.setRequestProperty("X-App-Token", token)
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        val ok = conn.responseCode in 200..299
        val raw = (if (ok) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        check(ok) {
            val detail = runCatching { JSONObject(raw).getString("error") }.getOrDefault("request failed")
            "Server ${conn.responseCode}: $detail"
        }
        return JSONObject(raw).optString("reply", "Server se empty reply mila.")
    } finally {
        conn.disconnect()
    }
}

private fun fetchVoice(base: String, token: String, text: String, dir: File): File {
    val conn = URL("${base.trim().trimEnd('/')}/speech").openConnection() as HttpURLConnection
    try {
        conn.requestMethod = "POST"
        conn.connectTimeout = 20000
        conn.readTimeout = 90000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (token.isNotEmpty()) conn.setRequestProperty("X-App-Token", token)
        conn.outputStream.use { it.write(JSONObject().put("text", text.take(4500)).toString().toByteArray()) }
        check(conn.responseCode in 200..299) { conn.errorStream?.bufferedReader()?.readText() ?: "Voice unavailable" }
        return File.createTempFile("jarvis-voice", ".mp3", dir).apply { writeBytes(conn.inputStream.use { it.readBytes() }) }
    } finally {
        conn.disconnect()
    }
}

private fun checkHealth(base: String): String {
    val conn = URL("${base.trim().trimEnd('/')}/health").openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        return if (json.optBoolean("chatConfigured")) "Backend online, Gemini key set hai" else "Online hai, par Gemini key set nahi"
    } finally {
        conn.disconnect()
    }
}

// Photo ko chhota karke base64 JPEG banata hai
private fun encodePhoto(context: android.content.Context, uri: Uri): String {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > 1280) decoder.setTargetSize(info.size.width * 1280 / big, info.size.height * 1280 / big)
        }
    } else {
        context.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })!!
        }
    }
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
internal fun AiTutorScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("neetos_ai", android.content.Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var prompt by remember { mutableStateOf("") }
    val secrets = remember { context.getSharedPreferences("neetos_secret", android.content.Context.MODE_PRIVATE) }
    var token by remember { mutableStateOf(secrets.getString("token", "") ?: "") }
    var roast by remember { mutableStateOf(roastLevel(context)) }
    var settings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var savedChats by remember { mutableStateOf<List<SavedChat>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    // App band hone ke baad bhi chat bachi rahe
    remember {
        val stored = JSONArray(prefs.getString("chat_sessions", "[]"))
        val restored = mutableListOf<SavedChat>()
        for (i in 0 until stored.length()) {
            val item = stored.optJSONObject(i) ?: continue
            val messages = mutableListOf<Msg>()
            val rows = item.optJSONArray("messages") ?: JSONArray()
            for (j in 0 until rows.length()) rows.optJSONObject(j)?.let { row ->
                messages.add(Msg(row.optBoolean("u"), row.optString("t")))
            }
            restored.add(SavedChat(item.optLong("id", System.currentTimeMillis() + i), item.optString("title", "New chat"), messages))
        }
        savedChats = restored
        if (chat.isEmpty()) {
            val active = JSONArray(prefs.getString("chat", "[]"))
            for (i in 0 until active.length()) active.getJSONObject(i).let { chat.add(Msg(it.getBoolean("u"), it.getString("t"))) }
        }
        true
    }
    fun persistChats() {
        val out = JSONArray()
        savedChats.take(40).forEach { session ->
            val rows = JSONArray()
            session.messages.takeLast(60).forEach { rows.put(JSONObject().put("u", it.fromUser).put("t", it.text)) }
            out.put(JSONObject().put("id", session.id).put("title", session.title).put("messages", rows))
        }
        prefs.edit().putString("chat_sessions", out.toString()).apply()
    }
    fun archiveCurrentChat() {
        val messages = chat.filter { !it.error }.toList()
        if (messages.isNotEmpty()) {
            val title = messages.firstOrNull { it.fromUser }?.text?.take(42)?.ifBlank { "New chat" } ?: "New chat"
            savedChats = listOf(SavedChat(System.currentTimeMillis(), title, messages)) + savedChats.filterNot { it.messages == messages }
            persistChats()
        }
    }
    LaunchedEffect(chat.size) {
        val out = JSONArray()
        chat.filter { !it.error }.takeLast(60).forEach { out.put(JSONObject().put("u", it.fromUser).put("t", it.text)) }
        prefs.edit().putString("chat", out.toString()).apply()
    }
    DisposableEffect(Unit) { onDispose { player?.release() } }
    var photo by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) try { photo = encodePhoto(context, uri) } catch (e: Exception) { status = "Photo nahi khuli: ${e.message}" }
    }
    val voiceInput = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) prompt = listOf(prompt, spoken).filter { it.isNotBlank() }.joinToString(" ")
        }
    }
    // JARVIS has its own visual identity; the Notes/Books experience remains separate.
    val ink = Color(0xFFEAF6FF)
    val panel = Color(0xFF101F32)
    val cyan = Color(0xFF36E5FF)
    val brand = Brush.linearGradient(listOf(Color(0xFF07111F), Color(0xFF12365A), Color(0xFF07516A)))

    LaunchedEffect(chat.size, busy) {
        if (chat.isNotEmpty()) list.animateScrollToItem(if (busy) chat.size else chat.size - 1)
    }

    var attach by remember { mutableStateOf(false) }
    val cameraUri = remember {
        FileProvider.getUriForFile(context, context.packageName + ".files", File(context.cacheDir, "camera.jpg"))
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved) try { photo = encodePhoto(context, cameraUri) } catch (e: Exception) { status = "Photo nahi khuli: ${e.message}" }
    }

    fun send() {
        val image = photo
        val q = prompt.trim().ifEmpty { if (image != null) "Is photo mein kya hai? Samjhao." else "" }
        if (q.isEmpty() || busy) return
        if (endpoint.isBlank()) { settings = true; return }
        val history = JSONArray()
        chat.filter { !it.error }.chunked(2).filter { it.size == 2 && it[0].fromUser }.takeLast(12).forEach {
            history.put(JSONObject().put("user", it[0].text).put("assistant", it[1].text))
        }
        val body = JSONObject().put("message", q).put("mode", mode).put("subject", "sawaal ke hisaab se")
            .put("humour", roast != "Off").put("humourLevel", roast).put("history", history)
        // Only what the student reported through reminder buttons, plus real weather when available
        val state = reminderState(context)
        val facts = JSONObject().put("done", state.done).put("target", state.target)
            .put("notStudying", state.notStudying).put("snoozes", state.snoozes).put("unanswered", state.unanswered)
        state.weather?.let { facts.put("weather", it) }
        body.put("context", facts)
        // Pause roasting reminders for a day after a distressed message
        if (looksDistressed(q)) reminderPrefs(context).edit().putLong("calm_until", System.currentTimeMillis() + 24 * 60 * 60 * 1000L).apply()
        if (image != null) body.put("image", image)
        photo = null
        chat.add(Msg(true, q))
        prompt = ""
        status = ""
        busy = true
        val url = endpoint
        val key = token
        chatScope.launch {
            try {
                chat.add(Msg(false, withContext(Dispatchers.IO) { ask(url, key, body) }))
            } catch (e: Exception) {
                chat.removeLastOrNull()
                prompt = q
                photo = image
                status = "Connection nahi hua: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    fun speak(text: String) {
        player?.let { it.release(); player = null; status = ""; return }
        status = "Voice ban rahi hai..."
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetchVoice(endpoint, token, text, context.cacheDir) }
                player?.release()
                player = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener { it.release(); player = null; status = "" }
                    prepare()
                    start()
                }
                status = "Bol raha hoon (dobara dabao to band)"
            } catch (e: Exception) {
                status = "Voice setup pending: ${e.message}"
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF07111F))) {
        Column(Modifier.fillMaxWidth().background(brand).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Color(0xFF123B55), CircleShape), contentAlignment = Alignment.Center) {
                    Text("J", color = cyan, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("JARVIS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(if (busy) "ANALYSING • SOCH RAHA HOON..." else "AI STUDY COMPANION • ONLINE MODE", color = Color(0xFF9BC7D9), fontSize = 10.sp, letterSpacing = 0.5.sp)
                }
                IconButton(onClick = { showHistory = true }, enabled = !busy) { Icon(Icons.Default.History, "Chat history", tint = Color.White) }
                IconButton(onClick = { archiveCurrentChat(); chat.clear(); prompt = ""; photo = null }, enabled = !busy) { Icon(Icons.Default.Edit, "New chat", tint = Color.White) }
                IconButton(onClick = { roast = roastLevel(context); settings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
        }
        if (chat.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(92.dp).background(Color(0xFF102C43), CircleShape), contentAlignment = Alignment.Center) {
                        Text("J", color = cyan, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("JARVIS READY", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Aaj kya scene hai?", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Kuch bhi pooch bhai — padhai, planning ya bakchodi.", color = Color(0xFF9BC7D9), fontSize = 13.sp)
                    listOf("NEET ka ek tough sawaal samjha", "Mera study plan bana", "Aaj mood off hai").forEach { idea ->
                        SuggestionChip(onClick = { prompt = idea },
                            label = { Text(idea, color = Color(0xFFBFEFFF)) },
                            colors = SuggestionChipDefaults.suggestionChipColors(containerColor = panel, labelColor = Color(0xFFBFEFFF)))
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(chat) { m ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                        Column {
                        SelectionContainer {
                            Text(m.text, color = if (m.error) Color(0xFFFF8A80) else Color(0xFFEAF6FF), fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = AiFont,
                                modifier = if (m.fromUser) Modifier.padding(start = 48.dp)
                                    .background(Color(0xFF12445A), RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                else Modifier.padding(end = 20.dp)
                                    .background(panel, RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp))
                                    .padding(horizontal = 16.dp, vertical = 12.dp))
                        }
                        if (!m.fromUser) TextButton(onClick = { speak(m.text) }) {
                            Icon(Icons.Default.VolumeUp, null, Modifier.size(16.dp))
                            Text(" Speak in my voice", fontSize = 12.sp)
                        }
                        }
                    }
                }
                if (busy) item { Text("JARVIS process kar raha hai...", color = cyan, fontSize = 12.sp) }
            }
        }
        if (status.isNotEmpty()) Text(status, color = Color(0xFF9BC7D9), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (photo != null) TextButton(onClick = { photo = null }) { Text("Photo lagi hai ✕") }
            if (prompt.isNotBlank()) TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?tbm=isch&q=" + Uri.encode(prompt))))
            }) { Text("Photos dhoondo") }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Bottom) {
            Box {
                IconButton(onClick = { attach = true }, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.Add, "Photo lagao") }
                DropdownMenu(expanded = attach, onDismissRequest = { attach = false }) {
                    DropdownMenuItem(text = { Text("📷 Photo kheecho") }, onClick = {
                        attach = false
                        try { takePhoto.launch(cameraUri) } catch (e: Exception) { status = "Camera nahi khula: ${e.message}" }
                    })
                    DropdownMenuItem(text = { Text("🖼️ Gallery se lagao") }, onClick = { attach = false; pickPhoto.launch("image/*") })
                }
            }
            IconButton(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Bolo bhai, JARVIS sun raha hai")
                }
                try { voiceInput.launch(intent) } catch (_: Exception) { status = "Voice typing is device par available nahi hai" }
            }, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.Mic, "Voice input", tint = cyan) }
            OutlinedTextField(value = prompt, onValueChange = { prompt = it },
                placeholder = { Text("JARVIS se kuch bhi poochho...", color = Color(0xFF8AA9B9)) },
                modifier = Modifier.weight(1f), maxLines = 5, shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ink, unfocusedTextColor = ink,
                    focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF31536A),
                    cursorColor = cyan, focusedContainerColor = panel, unfocusedContainerColor = panel
                ))
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { send() }, enabled = !busy && (prompt.isNotBlank() || photo != null),
                modifier = Modifier.size(52.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF087E9A), contentColor = Color.White)) {
                Icon(Icons.Default.ArrowUpward, "Bhejo")
            }
        }
        if (chat.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Explain simply", "Give NEET tips", "Roast me").forEach { idea ->
                    SuggestionChip(onClick = { prompt = idea }, label = { Text(idea, fontSize = 11.sp) },
                        colors = SuggestionChipDefaults.suggestionChipColors(containerColor = panel, labelColor = Color(0xFFBFEFFF)))
                }
            }
        }
    }

    if (showHistory) AlertDialog(
        onDismissRequest = { showHistory = false },
        title = { Text("Recent chats") },
        text = {
            if (savedChats.isEmpty()) Text("Abhi koi saved chat nahi hai. New Chat shuru karo aur baad mein yahan milegi.")
            else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(savedChats, key = { it.id }) { session ->
                    TextButton(onClick = {
                        chat.clear()
                        chat.addAll(session.messages)
                        prompt = ""
                        photo = null
                        showHistory = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(session.title, maxLines = 1, fontWeight = FontWeight.SemiBold)
                            Text("${session.messages.size} messages", fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Close") } }
    )

    if (settings) AlertDialog(
        onDismissRequest = { settings = false },
        title = { Text("JARVIS settings") },
        text = {
            Column {
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, placeholder = { Text("https://your-server.example") }, singleLine = true)
                OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Access token (optional)") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                Text("Roast intensity", fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roastLevels.forEach { level ->
                        FilterChip(selected = roast == level, onClick = { roast = level; prefs.edit().putString("roast", level).apply() }, label = { Text(level) })
                    }
                }
                var health by remember { mutableStateOf("") }
                TextButton(onClick = {
                    health = "Check ho raha hai..."
                    scope.launch {
                        health = try { withContext(Dispatchers.IO) { checkHealth(endpoint) } }
                        catch (e: Exception) { "Check failed: ${e.message}" }
                    }
                }) { Text("Test connection") }
                Text(health, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim()).apply(); secrets.edit().putString("token", token.trim()).apply(); settings = false }) { Text("Save") }
        }
    )
}
