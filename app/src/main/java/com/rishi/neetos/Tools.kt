package com.rishi.neetos

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

private data class RevisionEntry(val date: LocalDate, val subject: String, val chapter: String, val topic: String) {
    val key: String get() = "$date|$subject|$chapter|$topic"
}

@Composable
internal fun ToolsScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("neetos", Context.MODE_PRIVATE) }
    val bank = remember { loadQuestions(context) }
    var page by remember { mutableStateOf("hub") }
    var refresh by remember { mutableIntStateOf(0) }
    var quiz by remember { mutableStateOf<List<Question>?>(null) }
    quiz?.let { Quiz(it) { quiz = null; refresh++ }; return }
    BackHandler(page != "hub") { page = "hub" }

    when (page) {
        "mistakes" -> {
            val missed = remember(refresh) { prefs.getStringSet("mistakes", emptySet()).orEmpty().toSet() }
            Page {
                item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
                item { ScreenHeading("Mistake Notebook", "Incorrect questions saved automatically from practice") }
                if (missed.isEmpty()) item { InfoCard("All clear!", "Abhi koi saved mistake nahi hai. DPP aur mock practice karte raho.") }
                items(missed.toList()) { text ->
                    val q = bank.firstOrNull { it.text == text }
                    Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(text, color = Color(0xFF171A21), fontWeight = FontWeight.SemiBold)
                        if (q != null) {
                            Text("${q.subject} · ${q.chapter}", color = Muted, fontSize = 11.sp)
                            Text("Correct answer: ${q.options[q.answer]}", color = Color(0xFF245C42), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(q.why, color = Color(0xFF343B45), fontSize = 12.sp)
                        } else Text("Question source is not in the current bundled bank.", color = Muted, fontSize = 11.sp)
                        OutlinedButton(onClick = {
                            val next = prefs.getStringSet("mistakes", emptySet()).orEmpty().toMutableSet()
                            next.remove(text); prefs.edit().putStringSet("mistakes", next).apply(); refresh++
                        }) { Text("Mark as revised") }
                    }
                }
            }
        }
        "revision" -> {
            val today = LocalDate.now()
            val entries = remember(refresh) {
                prefs.getStringSet("log", emptySet()).orEmpty().mapNotNull { raw ->
                    val p = raw.split("|", limit = 4)
                    if (p.size == 4) runCatching { RevisionEntry(LocalDate.parse(p[0]), p[1], p[2], p[3]) }.getOrNull() else null
                }.sortedBy { it.date }
            }
            val due = entries.flatMap { e -> listOf(1, 3, 7, 15, 30).mapNotNull { gap ->
                val dueDate = e.date.plusDays(gap.toLong())
                val doneKey = "revision:${e.key}:$gap"
                if (!prefs.getBoolean(doneKey, false) && !dueDate.isAfter(today)) Triple(e, gap, doneKey) else null
            } }
            Page {
                item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
                item { ScreenHeading("Smart Revision", "Spaced revision checkpoints: 1 · 3 · 7 · 15 · 30 days") }
                if (due.isEmpty()) item { InfoCard("No revision due", "Plan mein topic add karoge to due dates yahan appear hongi. Future revision dates automatically calculate hoti hain.") }
                items(due) { (entry, gap, key) ->
                    Tile("${entry.topic} · ${gap}-day revision", "${entry.subject} · ${entry.chapter} · studied ${entry.date}") {
                        prefs.edit().putBoolean(key, true).apply(); refresh++
                    }
                }
                item { Text("Tap a due topic to mark that revision checkpoint complete.", color = Muted, fontSize = 11.sp) }
            }
        }
        "pyq" -> {
            val pyqs = bank.filter { it.type.equals("pyq", true) }
            Page {
                item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
                item { ScreenHeading("PYQ Bank", "Questions tagged as PYQ in the current offline bank") }
                item { InfoCard("Available questions", "${pyqs.size} PYQ-tagged questions. Verify exam year/source from the question metadata before treating any item as an official past-year question.") }
                if (pyqs.isNotEmpty()) item { Button(onClick = { quiz = pyqs.shuffled() }, modifier = Modifier.fillMaxWidth()) { Text("Practice PYQs") } }
            }
        }
        "ncert" -> {
            val bio = bank.filter { it.subject.equals("Biology", true) }
            Page {
                item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
                item { ScreenHeading("NCERT Biology Practice", "Biology questions from the bundled bank") }
                item { InfoCard("Content note", "This opens the available Biology question bank. Exact NCERT sentence-to-question mapping and page references are not yet verified, so this is not labelled as a complete line-by-line NCERT test.") }
                if (bio.isNotEmpty()) item { Button(onClick = { quiz = bio.shuffled() }, modifier = Modifier.fillMaxWidth()) { Text("Start Biology practice") } }
            }
        }
        "coverage" -> {
            val chapterRows = remember {
                val a = JSONArray(context.assets.open("books.json").bufferedReader().use { it.readText() })
                val map = JSONObject(context.assets.open("dpp_topics.json").bufferedReader().use { it.readText() })
                buildList {
                    for (i in 0 until a.length()) {
                        val row = a.getJSONArray(i)
                        val subject = row.getString(0)
                        val chapter = row.getString(1)
                        val topics = map.optJSONArray(chapter) ?: JSONArray()
                        for (j in 0 until topics.length()) {
                            val topic = topics.getString(j)
                            val count = bank.count { it.subject.equals(subject, true) && it.chapter.equals(chapter, true) && it.topic.equals(topic, true) }
                            add(Triple("$subject · $chapter", topic, count))
                        }
                    }
                }
            }
            Page {
                item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
                item { ScreenHeading("DPP Coverage Audit", "Live counts from the bundled question bank") }
                item { InfoCard("Current bank", "${bank.size} questions across ${chapterRows.size} listed topics. Your target is 20 unique questions per topic (5 easy, 10 medium, 5 hard). Topics below 20 still need authoring and review.") }
                items(chapterRows) { (chapter, topic, count) ->
                    Tile(topic, "$chapter · $count / 20 questions${if (count >= 20) " · target reached" else " · content needed"}") { }
                }
            }
        }
        "stats" -> Page {
            item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
            item { ScreenHeading("Analytics", "All attempts saved on this phone") }
            items(listOf("Biology", "Physics", "Chemistry")) { subject ->
                val total = prefs.getInt("att:$subject", 0)
                val right = prefs.getInt("cor:$subject", 0)
                InfoCard(subject, if (total == 0) "No attempts yet" else "${right * 100 / total}% accuracy · $right of $total correct")
            }
        }
        "formula" -> Page {
            item { TextButton(onClick = { page = "hub" }) { Text("‹ Study tools") } }
            item { ScreenHeading("Formula & Reaction Bank", "Starter revision cards · expand subject-wise next") }
            item { InfoCard("Physics · Motion", "v = u + at\ns = ut + ½at²\nv² = u² + 2as") }
            item { InfoCard("Physics · Electricity", "V = IR\nP = VI = I²R = V²/R") }
            item { InfoCard("Chemistry · Mole concept", "n = given mass / molar mass\nNumber of particles = n × Nₐ") }
            item { InfoCard("Chemistry · pH", "pH = −log₁₀[H⁺]\nAt 25°C: pH + pOH = 14 (for dilute aqueous solutions)") }
            item { InfoCard("Biology · Quick recall", "DNA: deoxyribonucleic acid\nATP: major cellular energy currency\nRibosomes: protein synthesis") }
            item { Text("Starter cards only; a fully sourced chapter-wise formula/reaction library is a later content task.", color = Muted, fontSize = 11.sp) }
        }
        else -> Page {
            item { ScreenHeading("Study Tools", "Extra tools connected to your existing NEET-OS data") }
            item { Tile("Smart Revision", "Due topics from your Study Plan · 1/3/7/15/30-day checkpoints") { page = "revision" } }
            item { Tile("DPP Coverage Audit", "${bank.size} bundled questions · check every topic against the 20-question target") { page = "coverage" } }
            item { Tile("Mistake Notebook", "${prefs.getStringSet("mistakes", emptySet()).orEmpty().size} saved incorrect questions · review and clear when learned") { page = "mistakes" } }
            item { Tile("PYQ Bank", "${bank.count { it.type.equals("pyq", true) }} PYQ-tagged questions in the current bank") { page = "pyq" } }
            item { Tile("NCERT Biology Practice", "Practice available Biology questions; exact line mapping is pending") { page = "ncert" } }
            item { Tile("Formula & Reaction Bank", "Physics formulas, Chemistry basics and Biology recall cards") { page = "formula" } }
            item { Tile("Analytics", "Subject-wise attempts and accuracy") { page = "stats" } }
        }
    }
}
