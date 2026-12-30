package com.rishi.neetos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Divider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.media.MediaPlayer
import java.io.File
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

@Composable
internal fun AiTutorScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("neetos_ai", android.content.Context.MODE_PRIVATE) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "") ?: "") }
    var mode by remember { mutableStateOf("Companion") }
    var humourOn by remember { mutableStateOf(true) }
    var conversation by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var subject by remember { mutableStateOf("Biology") }
    var chapter by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Namaste! Main JARVIS hoon — tumhara all-round AI companion. Padhai ho, life ho ya bas bakchodi… bolo sir! 😎") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Backend URL set karna baaki hai") }
    var speaking by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("NEET JARVIS", color = Color(0xFF171A21), fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Text("Your personal AI companion · Smart, witty & helpful", color = Muted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Companion", "Teacher", "Doubt", "Examiner").forEach { item ->
                FilterChip(selected = mode == item, onClick = { mode = item }, label = { Text(item) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            FilterChip(selected = humourOn, onClick = { humourOn = !humourOn }, label = { Text(if (humourOn) "😂 Humour ON" else "Humour OFF") })
            Text("Friendly jokes · smart roasting", color = Muted, fontSize = 10.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Physics", "Chemistry", "Biology").forEach { item ->
                FilterChip(selected = subject == item, onClick = { subject = item }, label = { Text(item) })
            }
        }
        OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(16.dp)).padding(14.dp)) {
            Text("JARVIS RESPONSE", color = Color(0xFFA17C43), fontWeight = FontWeight.Bold, fontSize = 10.sp)
            Spacer(Modifier.height(8.dp))
            Text(answer, color = Color(0xFF171A21), fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = {
                if (speaking) { player?.stop(); player?.release(); player = null; speaking = false; status = "Voice stopped"; return@OutlinedButton }
                if (endpoint.isBlank()) { status = "Pehle backend URL save karo"; return@OutlinedButton }
                speaking = true; status = "Rishi voice mein bol raha hoon..."
                val spokenText = answer.take(4500)
                scope.launch {
                    try {
                        val audioFile = withContext(Dispatchers.IO) {
                            val base = endpoint.trim().trimEnd('/')
                            val conn = (URL("$base/speech").openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000
                                doOutput = true; setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            }
                            try {
                                conn.outputStream.use { it.write(JSONObject().put("text", spokenText).toString().toByteArray(Charsets.UTF_8)) }
                                if (conn.responseCode !in 200..299) {
                                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Voice service unavailable"
                                    throw IllegalStateException(err)
                                }
                                val bytes = conn.inputStream.use { it.readBytes() }
                                File.createTempFile("rishi-jarvis-voice", ".mp3", context.cacheDir).apply { writeBytes(bytes) }
                            } finally { conn.disconnect() }
                        }
                        player?.release()
                        player = MediaPlayer().apply {
                            setDataSource(audioFile.absolutePath)
                            setOnCompletionListener { it.release(); player = null; speaking = false; status = "Voice playback complete" }
                            setOnErrorListener { mp, _, _ -> mp.release(); player = null; speaking = false; status = "Audio playback error"; true }
                            prepare(); start()
                        }
                        status = "Playing in your cloned voice"
                    } catch (e: Exception) { speaking = false; status = "Voice setup pending: ${e.message ?: "unknown error"}" }
                }
            }, enabled = answer.isNotBlank()) {
                Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text(if (speaking) "Stop voice" else "Speak in my voice")
            }
        }
        OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Apna doubt ya instruction likho") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Button(onClick = {
            if (endpoint.isBlank()) { status = "Pehle backend URL enter karo. API key yahan nahi daalni."; return@Button }
            if (prompt.isBlank() || busy) return@Button
            busy = true; status = "JARVIS soch raha hai..."
            val q = prompt.trim(); prompt = ""
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val base = endpoint.trim().trimEnd('/')
                        val conn = (URL("$base/chat").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 60000
                            doOutput = true; setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        }
                        try {
                            val historyJson = JSONArray()
                            conversation.takeLast(12).forEach { (userText, assistantText) ->
                                historyJson.put(JSONObject().put("user", userText).put("assistant", assistantText))
                            }
                            val body = JSONObject().put("message", q).put("mode", mode).put("subject", subject).put("chapter", chapter).put("humour", humourOn).put("history", historyJson).toString()
                            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                            val raw = stream.bufferedReader().use { it.readText() }
                            if (conn.responseCode !in 200..299) throw IllegalStateException("Server ${conn.responseCode}: $raw")
                            JSONObject(raw).optString("reply", "Server se empty reply mila.")
                        } finally { conn.disconnect() }
                    }
                    answer = result; conversation = (conversation + (q to result)).takeLast(12); status = "Connected · $mode mode${if (humourOn) " · humour on" else ""}"
                } catch (e: Exception) {
                    status = "Connection nahi hua: ${e.message ?: "unknown error"}"
                } finally { busy = false }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Send, null); Spacer(Modifier.width(8.dp)); Text(if (busy) "Thinking..." else "Ask NEET JARVIS")
        }
        Text(status, color = Muted, fontSize = 11.sp)
        Divider(color = Surface2)
        Text("JARVIS PERSONALITY", color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text("Natural Hinglish conversation, desi humour, witty comebacks, friendly roasting, emotional understanding aur context yaad rakhne wala chat flow. Humour ko kabhi serious moments par force nahi karega.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        Divider(color = Surface2)
        Text("SECURE CONNECTION SETUP", color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text("Yahan apne deployed backend ka URL paste karo (example: https://your-server.example). Gemini API key app mein nahi, backend ke secret settings mein rahegi.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Backend URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim().trimEnd('/')).apply(); endpoint = endpoint.trim().trimEnd('/'); status = "Backend URL saved on this phone" }, modifier = Modifier.fillMaxWidth()) { Text("Save backend URL") }
        OutlinedButton(onClick = {
            if (endpoint.isBlank()) { status = "Pehle backend URL enter karo"; return@OutlinedButton }
            busy = true; status = "Backend check ho raha hai..."
            scope.launch {
                try {
                    val health = withContext(Dispatchers.IO) {
                        val conn = (URL("${endpoint.trim().trimEnd('/')}/health").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"; connectTimeout = 10000; readTimeout = 10000
                        }
                        try {
                            val code = conn.responseCode
                            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                            if (code !in 200..299) throw IllegalStateException("Server $code: $raw")
                            JSONObject(raw)
                        } finally { conn.disconnect() }
                    }
                    status = if (health.optBoolean("chatConfigured")) "Backend online · Gemini key configured · ${health.optString("model", "model unknown")}" else "Backend online, lekin Gemini API key host par set nahi hai"
                } catch (e: Exception) { status = "Backend check failed: ${e.message ?: "unknown error"}" }
                finally { busy = false }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Checking..." else "Test backend connection") }
        InfoCard("My cloned voice", "JARVIS speech uses your own cloned voice with a deeper, confident delivery. Activate it by setting ELEVENLABS_API_KEY and ELEVENLABS_VOICE_ID as private backend secrets. Never put provider keys in the APK.")
        InfoCard("Modes", "Companion: daily life, ideas, friendly chat and humour. Teacher: concept + daily-life examples. Doubt: step-by-step help. Examiner: NEET-style practice. Exam-critical facts should be checked against NCERT.")
    }
}
