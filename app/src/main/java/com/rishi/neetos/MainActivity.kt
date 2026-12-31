package com.rishi.neetos

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Bg = Color(0xFFF7F5F0)
internal val Surface = Color(0xFFFFFFFF)
internal val Surface2 = Color(0xFFE9E7FF)
private val Purple = Color(0xFF4F3CC9)
private val Cyan = Color(0xFFE8710A)
internal val Muted = Color(0xFF77766F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.sync(this)
        migrateMistakes(this)
        setContent { NeetOsApp() }
    }
}

internal class Ticks(private val prefs: SharedPreferences, private val prefix: String) {
    private val state = mutableStateMapOf<String, Boolean>().also { map ->
        prefs.all.forEach { (key, value) -> if (key.startsWith(prefix)) map[key.removePrefix(prefix)] = value == true }
    }
    operator fun get(key: String): Boolean = state[key] == true
    operator fun set(key: String, value: Boolean) {
        state[key] = value
        prefs.edit().putBoolean(prefix + key, value).apply()
    }
}

@Composable
internal fun rememberTicks(prefix: String): Ticks {
    val context = LocalContext.current
    return remember(prefix) { Ticks(context.getSharedPreferences("neetos", Context.MODE_PRIVATE), prefix) }
}

private data class Tab(val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("Routine", Icons.Default.CalendarMonth), Tab("Home", Icons.Default.Home),
    Tab("Study", Icons.Default.MenuBook), Tab("Plan", Icons.Default.Bolt),
    Tab("Tools", Icons.Default.Build), Tab("JARVIS", Icons.Default.SmartToy)
)

@Composable
private fun NeetOsApp() {
    var selected by remember { mutableIntStateOf(0) }
    var showProfile by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Purple, background = Bg, surface = Surface, onBackground = Color(0xFF171A21), onSurface = Color(0xFF171A21))) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Surface, contentColor = Muted) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(selected = selected == index, onClick = { selected = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple,
                            selectedTextColor = Color(0xFF171A21), indicatorColor = Color(0xFFE9E7FF), unselectedIconColor = Muted))
                }
            }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Bg)) {
                if (selected != 5) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("RISHI NOTES", color = Color(0xFF172B45), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text("LEARN • UNDERSTAND • REMEMBER", color = Muted, fontSize = 8.sp, letterSpacing = 0.6.sp)
                    }
                    Box(Modifier.size(40.dp).background(Surface2, CircleShape).clickable { showProfile = !showProfile }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, null, tint = Purple)
                    }
                }
                }
                if (showProfile && selected != 5) InfoCard("Profile & cloud account", "Data is saved only on this phone. Cloud sign-in is not available yet.")
                when (selected) {
                    1 -> HomeScreen(onPractice = { selected = 3 }, onRoutine = { selected = 0 }, onSyllabus = { selected = 2 })
                    0 -> RoutineScreen()
                    2 -> StudyScreen()
                    3 -> PlanScreen()
                    4 -> ToolsScreen()
                    else -> AiTutorScreen()
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onPractice: () -> Unit, onRoutine: () -> Unit, onSyllabus: () -> Unit) {
    val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)).uppercase()
    val greeting = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
    LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Column(Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF4F3CC9), Color(0xFF8B5CF6))), RoundedCornerShape(24.dp))
                .padding(20.dp)) {
                Text(today, color = Color(0xFFFFD166), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("$greeting, future doctor", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Aaj ka target pakdo.", color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Button(onClick = onPractice, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF4F3CC9))) {
                    Text("Practice shuru karo", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("Study", Icons.Default.MenuBook, Color(0xFF0E8A6B), Modifier.weight(1f), onSyllabus)
                Tile("Plan", Icons.Default.Bolt, Color(0xFFD9620B), Modifier.weight(1f), onPractice)
                Tile("Routine", Icons.Default.CalendarMonth, Color(0xFFC2367A), Modifier.weight(1f), onRoutine)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(20.dp)).padding(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TODAY'S FOCUS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("VIEW PLAN", modifier = Modifier.clickable(onClick = onRoutine), color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("Week ${thisWeek().title}", color = Color(0xFF171A21), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(thisWeek().text, color = Muted, fontSize = 12.sp)
                    Text("Consistency beats intensity. Complete one block at a time.", color = Muted, fontSize = 10.sp)
                }
            }
        }
        item { ExtrasPanel() }
        item { SectionTitle("QUICK OVERVIEW") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("Daily target", "${LocalContext.current.let { todayPrefs(it).getInt("done", 0) }} / ${LocalContext.current.let { reminderPrefs(it).getInt("target", 3) }}", "blocks done · set in Tools", Modifier.weight(1f), Purple)
                MetricCard("Questions", "${LocalContext.current.getSharedPreferences("neetos", Context.MODE_PRIVATE).let { p -> syllabus.map { it.first }.distinct().sumOf { p.getInt("att:$it", 0) } }}", "attempted", Modifier.weight(1f), Cyan)
            }
        }
        item { SectionTitle("YOUR NEXT TASKS") }
        items(listOf("Biology · 7:00–9:00", "Lecture · 10:00–1:00", "Revision + DPP · 2:30–4:30", "Next chapter · 6:00–8:30", "Practice + recall · 9:30–11:00")) { TaskRow(it) }
        item { Text("Routine follows your latest study timing. Tick each block after completing it.", color = Muted, fontSize = 10.sp) }
    }
}

@Composable
private fun RoutineScreen() {
    val rows = listOf(
        Triple("7:00 – 9:00 AM", "Biology", "Lecture + NCERT line-by-line + topic DPP"),
        Triple("9:00 – 10:00 AM", "Break", "Breakfast + short rest"),
        Triple("10:00 AM – 1:00 PM", "Lecture block", "Scheduled chapter lecture + active notes"),
        Triple("1:00 – 2:30 PM", "Lunch + rest", "Food and recovery break"),
        Triple("2:30 – 4:30 PM", "Revision + DPP", "Revise lecture topic, solve topic-wise DPP and PYQs"),
        Triple("4:30 – 6:00 PM", "Break", "Refresh and reset"),
        Triple("6:00 – 8:30 PM", "Next chapter", "New chapter lecture/NCERT + topic-wise practice"),
        Triple("8:30 – 9:30 PM", "Dinner + break", "Dinner and short rest"),
        Triple("9:30 – 11:00 PM", "Extra practice", "Chemistry MCQs, pending DPP, mistake notebook and recall")
    )
    val completed = rememberTicks("routine:${LocalDate.now()}:")
    val done = rows.indices.count { completed["$it"] }
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenHeading("My Routine", "Your daily study plan · tap a task when completed") }
        item {
            Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TODAY'S COMPLETION", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("$done / ${rows.size}", color = Cyan, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(progress = { done.toFloat() / rows.size }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(7.dp), color = Purple, trackColor = Surface2)
            }
        }
        items(rows.size) { i ->
            val (time, subject, detail) = rows[i]
            Row(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = completed["$i"], onCheckedChange = { completed["$i"] = it }, colors = CheckboxDefaults.colors(checkedColor = Purple))
                Column(Modifier.width(112.dp)) { Text(time, color = Purple, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                Column(Modifier.weight(1f)) {
                    Text(subject, color = Color(0xFF171A21), fontWeight = FontWeight.SemiBold)
                    Text(detail, color = Muted, fontSize = 11.sp)
                }
            }
        }
        item { InfoCard("Routine editor", "Your latest study timing is loaded. Completion tracking is saved on this phone; editable time slots and cloud sync are still pending.") }
    }
}

@Composable internal fun ScreenHeading(title: String, subtitle: String) { Column(Modifier.padding(bottom = 4.dp)) { Text(title, color = Color(0xFF171A21), fontSize = 23.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = Muted, fontSize = 12.sp) } }
@Composable internal fun SectionTitle(title: String) { Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
@Composable private fun TaskRow(text: String) { Row(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.RadioButtonUnchecked, null, tint = Purple, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(10.dp)); Text(text, color = Color(0xFF171A21), fontSize = 12.sp) } }
@Composable private fun MetricCard(label: String, value: String, detail: String, modifier: Modifier, accent: Color) { Column(modifier.background(Surface, RoundedCornerShape(14.dp)).padding(11.dp)) { Text(label, color = Muted, fontSize = 10.sp); Text(value, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text(detail, color = Muted, fontSize = 9.sp) } }
@Composable private fun ActionCard(title: String, detail: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) { Column(modifier.background(Surface, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(13.dp)) { Icon(icon, null, tint = Purple); Spacer(Modifier.height(8.dp)); Text(title, color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 13.sp); Text(detail, color = Muted, fontSize = 10.sp) } }
@Composable private fun PracticeTile(title: String, detail: String, icon: ImageVector, action: String) { Row(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Purple, modifier = Modifier.size(25.dp)); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(title, color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(detail, color = Muted, fontSize = 11.sp) }; Text(action, color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold) } }
@Composable
private fun Tile(label: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.background(color, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable internal fun InfoCard(title: String, detail: String) { Column(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(14.dp)).padding(14.dp)) { Text(title, color = Color(0xFF171A21), fontWeight = FontWeight.Bold, fontSize = 13.sp); Spacer(Modifier.height(4.dp)); Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 16.sp) } }

internal val syllabus = listOf(
    "Physics" to listOf("Units & Dimensions", "Dual Nature", "Atoms", "Kinematics", "Laws of Motion", "Work, Energy and Power", "Rotational Motion", "Gravitation", "Properties of Solids and Liquids", "Thermodynamics (Physics)", "Kinetic Theory of Gases", "Oscillations and Waves", "Electrostatics", "Current Electricity", "Magnetic Effects of Current and Magnetism", "Electromagnetic Induction and AC", "Electromagnetic Waves", "Optics", "Electronic Devices", "Experimental Skills", "Motion in a Straight Line", "Motion in a Plane", "Solids", "Fluids", "Thermal Properties", "Moving Charges", "Magnetism & Matter", "Ray Optics", "Wave Optics"),
    "Chemistry" to listOf("Mole Concept", "Redox Reactions", "Periodic Table", "Chemical Bonding", "Atomic Structure", "Chemical Thermodynamics", "Solutions", "Equilibrium", "Electrochemistry", "Chemical Kinetics", "p-Block Elements", "d- and f-Block Elements", "Coordination Compounds", "Purification and Characterisation of Organic Compounds", "Some Basic Principles of Organic Chemistry", "Hydrocarbons", "Organic Compounds Containing Halogens", "Organic Compounds Containing Oxygen", "Organic Compounds Containing Nitrogen", "Biomolecules (Chemistry)", "Principles Related to Practical Chemistry", "Chemical Equilibrium", "Ionic Equilibrium", "Organic Reaction Mechanism (GOC)", "Alcohols and Phenols", "Aldehydes and Ketones", "Carboxylic Acids", "Amines"),
    "Biology" to listOf("The Living World", "Biological Classification", "Plant Kingdom", "Animal Kingdom", "Structural Organisation in Animals and Plants", "Cell Structure and Function", "Plant Physiology", "Human Physiology", "Reproduction", "Genetics and Evolution", "Biology and Human Welfare", "Biotechnology and Its Applications", "Ecology and Environment", "Morphology of Flowering Plants", "Anatomy of Flowering Plants", "Cell Cycle and Cell Division", "Photosynthesis", "Respiration in Plants", "Plant Growth and Development", "Breathing and Exchange of Gases", "Body Fluids and Circulation", "Excretory Products and Their Elimination", "Locomotion and Movement", "Neural Control and Coordination", "Chemical Coordination and Integration", "Human Reproduction", "Reproductive Health", "Molecular Basis of Inheritance", "Evolution", "Microbes in Human Welfare", "Biotechnology: Principles and Processes", "Organisms and Populations", "Ecosystem", "Biodiversity and Conservation")
)
