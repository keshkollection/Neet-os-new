package com.rishi.neetos

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

data class Question(val subject: String, val chapter: String, val text: String, val options: List<String>, val answer: Int, val why: String, val type: String, val topic: String = "")

internal fun loadQuestions(context: Context): List<Question> {
    val bundled = parse(context.assets.open("questions.json").bufferedReader().use { it.readText() })
    val file = context.filesDir.resolve("imported.json")
    return if (file.exists()) bundled + parse(file.readText()) else bundled
}

internal fun parse(json: String): List<Question> {
    val all = JSONArray(json)
    return List(all.length()) { i ->
        val q = all.getJSONArray(i)
        val o = q.getJSONArray(3)
        Question(q.getString(0), q.getString(1), q.getString(2), List(o.length()) { o.getString(it) }, q.getInt(4).also { require(it in 0 until o.length()) }, q.getString(5), q.optString(6, "dpp"), q.optString(7, ""))
    }
}

private fun prefs(c: Context) = c.getSharedPreferences("neetos", Context.MODE_PRIVATE)
private fun mistakes(c: Context): Set<String> = prefs(c).getStringSet("mistakes", emptySet()).orEmpty()

private fun record(c: Context, q: Question, correct: Boolean) {
    val p = prefs(c)
    val wrong = mistakes(c).toMutableSet()
    if (correct) wrong.remove(q.text) else wrong.add(q.text)
    p.edit()
        .putInt("att:${q.subject}", p.getInt("att:${q.subject}", 0) + 1)
        .putInt("cor:${q.subject}", p.getInt("cor:${q.subject}", 0) + if (correct) 1 else 0)
        .putStringSet("mistakes", wrong)
        .putInt("chapter_att:${q.subject}:${q.chapter}", p.getInt("chapter_att:${q.subject}:${q.chapter}", 0) + 1)
        .putInt("chapter_cor:${q.subject}:${q.chapter}", p.getInt("chapter_cor:${q.subject}:${q.chapter}", 0) + if (correct) 1 else 0)
        .putStringSet("study_days", p.getStringSet("study_days", emptySet()).orEmpty() + java.time.LocalDate.now().toString())
        .apply()
}

@Composable
internal fun Tile(title: String, detail: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(16.dp)) {
        Text(title, color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(detail, color = Muted, fontSize = 12.sp)
    }
}

@Composable
internal fun Page(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

private fun askDoubt(c: Context, q: Question) {
    val text = "Ye NEET sawaal Indian teacher ki tarah casual Hinglish mein step by step samjhao:\n${q.text}\n${q.options.joinToString(" | ")}\nAnswer: ${q.options[q.answer]}"
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
    c.startActivity(android.content.Intent.createChooser(send, "Ask doubt"))
}

@Composable
internal fun Quiz(questions: List<Question>, timeLimitSeconds: Int? = null, deferAnswers: Boolean = false, onFinish: () -> Unit = {}, onExit: () -> Unit) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    var picked by remember { mutableIntStateOf(-1) }
    var checked by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    val missed = remember { mutableStateListOf<Question>() }
    val selectedAnswers = remember(questions) { mutableStateListOf<Int>().apply { repeat(questions.size) { add(-1) } } }
    var correctCount by remember { mutableIntStateOf(0) }
    var remaining by remember { mutableIntStateOf(timeLimitSeconds ?: -1) }
    LaunchedEffect(timeLimitSeconds) {
        if (timeLimitSeconds != null) {
            while (remaining > 0) { delay(1000); remaining-- }
            if (remaining == 0) index = questions.size
        }
    }
    BackHandler(onBack = onExit)
    if (index >= questions.size) {
        val finalMissed = if (deferAnswers) questions.filterIndexed { i, q -> selectedAnswers[i] >= 0 && selectedAnswers[i] != q.answer } else missed.toList()
        val finalCorrect = if (deferAnswers) questions.indices.count { selectedAnswers[it] == questions[it].answer } else correctCount
        val unanswered = if (deferAnswers) selectedAnswers.count { it < 0 } else 0
        val finalScore = if (deferAnswers) questions.indices.sumOf { i -> when (selectedAnswers[i]) { -1 -> 0; questions[i].answer -> 4; else -> -1.toInt() }.toInt() } else score
        LaunchedEffect(Unit) {
            if (deferAnswers) questions.forEachIndexed { i, q -> if (selectedAnswers[i] >= 0) record(context, q, selectedAnswers[i] == q.answer) }
            onFinish()
        }
        Page {
            item { ScreenHeading("Score: $finalScore / ${questions.size * 4}", "Correct $finalCorrect · Wrong ${finalMissed.size} · Unattempted $unanswered") }
            item { InfoCard("Weak chapters", finalMissed.groupingBy { it.chapter }.eachCount().entries.sortedByDescending { it.value }.joinToString("\n") { "${it.key}: ${it.value}" }.ifEmpty { "No incorrect answers. Review unattempted questions separately." }) }
            if (deferAnswers && unanswered > 0) item { InfoCard("Unattempted questions", "$unanswered question(s) were left blank. They receive 0 marks, not −1.") }
            items(finalMissed.size) { i ->
                val m = finalMissed[i]
                InfoCard(m.text, "Sahi jawab: ${m.options[m.answer]}\n${m.why}")
                TextButton(onClick = { askDoubt(context, m) }) { Text("Ask doubt") }
            }
            item { Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("Done") } }
        }
        return
    }
    val q = questions[index]
    Page {
        item { ScreenHeading("Question ${index + 1} of ${questions.size}", "${q.subject} · ${q.chapter}" + if (q.topic.isNotBlank() && !q.options[q.answer].startsWith(q.topic.take(40))) " · ${q.topic}" else "") }
        if (timeLimitSeconds != null) item {
            val mins = (remaining.coerceAtLeast(0) / 60).toString().padStart(2, '0')
            val secs = (remaining.coerceAtLeast(0) % 60).toString().padStart(2, '0')
            Text("TIME LEFT  $mins:$secs", color = Color(0xFFA17C43), fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = androidx.compose.ui.Modifier.fillMaxWidth())
        }
        item { Text(q.text, color = Color(0xFF171A21), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        items(q.options.size) { i ->
            val colour = when {
                checked && i == q.answer -> Color(0xFFD9F5E5)
                checked && i == picked -> Color(0xFFFFE0E5)
                picked == i -> Color(0xFFE8ECFF)
                else -> Surface2
            }
            Text(q.options[i], color = Color(0xFF171A21), modifier = Modifier.fillMaxWidth().background(colour, RoundedCornerShape(12.dp)).clickable(enabled = !checked) { picked = i }.padding(14.dp))
        }
        if (checked) item {
            InfoCard(if (picked == q.answer) "Sahi hai!" else "Galat, koi nahi", q.why)
            TextButton(onClick = { askDoubt(context, q) }) { Text("Ask doubt") }
        }
        item {
            Button(enabled = picked >= 0, modifier = Modifier.fillMaxWidth(), onClick = {
                if (deferAnswers) {
                    selectedAnswers[index] = picked
                    index++; picked = -1; checked = false
                } else if (!checked) {
                    val correct = picked == q.answer
                    score += if (correct) 4 else -1
                    record(context, q, correct)
                    if (correct) correctCount++ else missed.add(q)
                    checked = true
                } else {
                    index++; picked = -1; checked = false
                }
            }) { Text(if (deferAnswers) "Save & Next" else if (checked) "Next" else "Check answer") }
        }
        item { TextButton(onClick = { if (deferAnswers) selectedAnswers[index] = -1 else missed.add(q); index++; picked = -1; checked = false }, enabled = !checked) { Text("Skip") } }
    }
}

private data class StudyChapter(val subject: String, val title: String, val topics: List<String>)

private fun loadStudyChapters(context: Context): List<StudyChapter> {
    val books = JSONArray(context.assets.open("books.json").bufferedReader().use { it.readText() })
    val topicMap = org.json.JSONObject(context.assets.open("dpp_topics.json").bufferedReader().use { it.readText() })
    return List(books.length()) { i ->
        val row = books.getJSONArray(i)
        val subject = row.getString(0)
        val title = row.getString(1)
        val stored = topicMap.optJSONArray(title)
        val topics = if (stored != null) List(stored.length()) { stored.getString(it) } else emptyList()
        StudyChapter(subject, title, topics)
    }
}

@Composable
fun StudyScreen() {
    val context = LocalContext.current
    val bank = remember { loadQuestions(context) }
    val catalog = remember { loadStudyChapters(context) }
    val done = rememberTicks("syllabus:")
    var subject by remember { mutableStateOf<String?>(null) }
    var quiz by remember { mutableStateOf<List<Question>?>(null) }
    var books by remember { mutableStateOf(false) }
    if (books) { BooksScreen { books = false }; return }
    quiz?.let { Quiz(it) { quiz = null }; return }
    val open = subject
    if (open == null) {
        Page {
            item { ScreenHeading("Study", "Complete chapter catalogue · ${catalog.size} chapters · ${bank.size} offline questions") }
            item { Tile("Mixed NEET Practice", "30 random questions · +4 / −1 · from the available offline bank") { quiz = bank.shuffled().take(minOf(30, bank.size)) } }
            item { Tile("Books & Notes", "Open all chapter notes, examples and revision tools") { books = true } }
            items(listOf("Biology", "Physics", "Chemistry")) { name ->
                val chapters = catalog.filter { it.subject.equals(name, true) }
                Tile(name, "${chapters.count { done["$name/${it.title}"] }} / ${chapters.size} chapters completed · ${chapters.size} chapters in library") { subject = name }
            }
        }
        return
    }
    BackHandler { subject = null }
    val chapters = catalog.filter { it.subject.equals(open, true) }
    Page {
        item { TextButton(onClick = { subject = null }) { Text("‹ All subjects") } }
        item { ScreenHeading(open, "${chapters.size} chapters · topic catalogue · offline question availability shown separately") }
        items(chapters) { entry ->
            val chapter = entry.title
            val chapterQuestions = bank.filter { it.subject.equals(open, true) && it.chapter.equals(chapter, true) }
            val topicGroups = chapterQuestions.filter { it.topic.isNotBlank() }.groupBy { it.topic }.toSortedMap()
            Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = done["$open/$chapter"], onCheckedChange = { done["$open/$chapter"] = it })
                    Text(chapter, color = Color(0xFF171A21), fontSize = 13.sp, modifier = Modifier.weight(1f))
                    if (chapterQuestions.isNotEmpty()) TextButton(onClick = { quiz = chapterQuestions }) { Text("DPP (${chapterQuestions.size})") }
                }
                Text("${entry.topics.size} listed study topics · ${chapterQuestions.size} questions currently available", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp))
                entry.topics.forEach { topic ->
                    val qs = topicGroups[topic].orEmpty()
                    Row(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(9.dp)).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(topic, color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        if (qs.isNotEmpty()) TextButton(onClick = { quiz = qs }) { Text("Practice (${qs.size})") }
                        else Text("Coming soon", color = Muted, fontSize = 9.sp)
                    }
                }
                if (chapterQuestions.isEmpty()) Text("Question bank for this chapter is not included yet. Topic names are shown from the notes catalogue; no placeholder questions are counted as completed DPPs.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(start = 12.dp, bottom = 5.dp))
            }
        }
    }
}

@Composable
fun StatsScreen() {
    val context = LocalContext.current
    Page {
        item { ScreenHeading("Analytics", "All attempts saved on this phone") }
        items(syllabus.map { it.first }.distinct()) { s ->
            val total = prefs(context).getInt("att:$s", 0)
            val right = prefs(context).getInt("cor:$s", 0)
            InfoCard(s, if (total == 0) "No attempts yet" else "${right * 100 / total}% accuracy · $right of $total correct")
        }
    }
}
