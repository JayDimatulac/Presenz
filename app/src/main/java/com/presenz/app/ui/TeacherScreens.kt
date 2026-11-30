package com.presenz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenz.app.data.Course
import com.presenz.app.vm.AppViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROLE = "teacher"

@Composable
fun TeacherShell(vm: AppViewModel, onStart: (Long) -> Unit, onOpenSession: (Long) -> Unit, onExit: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    val courses = remember(version) { vm.db.courses() }
    ScreenBg {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> TeacherHome(vm, courses, onStart) { version++ }
                    1 -> TeacherRecords(vm, courses, onOpenSession)
                    2 -> TeacherAlerts(vm)
                    else -> TeacherProfile(vm, courses, onExit)
                }
            }
            TabBar(listOf(Icons.Outlined.Home to "Home", Icons.Outlined.Description to "Records", Icons.Outlined.Notifications to "Alerts", Icons.Outlined.Person to "Profile"), tab) { tab = it }
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
private fun TeacherHome(vm: AppViewModel, courses: List<Course>, onStart: (Long) -> Unit, onChanged: () -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }

    if (showAdd) {
        AddCourseDialog(onDismiss = { showAdd = false }) { code, name, section, room, roster ->
            val id = vm.db.addCourse(code, name, section, room)
            if (roster.isNotBlank()) vm.db.importRoster(id, roster)
            showAdd = false
            onChanged()
        }
    }

    Page {
        Column {
            Text(date, color = Muted, fontSize = 13.sp)
            Text("${greeting()}, ${vm.auth.name(ROLE)}!", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Text("Your teaching overview", color = BrandDark, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${courses.size}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Brand)
                    Text("Courses handled", color = Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("${courses.sumOf { it.enrolled }}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Brand)
                    Text("Students enrolled", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Text("Your courses", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (courses.isEmpty()) {
            Text("No courses yet. Add one to start taking attendance.", color = Muted, fontSize = 13.sp)
        }
        courses.forEach { c ->
            SoftCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.code} · ${c.name}", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        val where = listOf(c.section, c.room).filter { it.isNotBlank() }.joinToString(" · ")
                        if (where.isNotBlank()) Text(where, color = Muted, fontSize = 12.sp)
                    }
                    Pill(if (c.enrolled > 0) "${c.enrolled} students" else "Open list", Brand)
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Start attendance") { onStart(c.id) }
            }
        }
        PrimaryButton("＋  Add course", color = BrandDark) { showAdd = true }
    }
}

@Composable
private fun AddCourseDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var roster by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a course") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(code, { code = it.take(12) }, "Course code (e.g. CS204)")
                Field(name, { name = it.take(60) }, "Course name")
                Field(section, { section = it.take(20) }, "Section (optional)")
                Field(room, { room = it.take(30) }, "Room (optional)")
                Field(roster, { roster = it }, "Class list (optional)", singleLine = false, minLines = 4)
                Text(
                    "One student per line: SR-Code, Full name. With a class list, only those SR-Codes can check in and absent students are counted. Leave it empty to let anyone in the room check in.",
                    color = Muted, fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (code.isNotBlank() && name.isNotBlank()) onSave(code.trim().uppercase(), name.trim(), section.trim(), room.trim(), roster)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TeacherRecords(vm: AppViewModel, courses: List<Course>, onOpen: (Long) -> Unit) {
    val sessions = remember { vm.db.sessions() }
    val avg = sessions.mapNotNull { it.rate }.let { if (it.isEmpty()) null else it.average().toInt() }
    Page {
        Column {
            Eyebrow("PROFESSOR PORTAL")
            Text("Attendance records", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Text("Average attendance", color = BrandDark, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (avg != null) "$avg%" else "—", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Brand)
            Text("${sessions.size} sessions · ${courses.size} courses", color = Muted, fontSize = 12.sp)
            if (avg == null && sessions.isNotEmpty()) {
                Text("Add a class list to a course to see percentages.", color = Muted, fontSize = 12.sp)
            }
        }
        Text("By course", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (courses.isEmpty()) Text("No courses yet.", color = Muted, fontSize = 13.sp)
        courses.forEach { c ->
            val rates = sessions.filter { it.courseId == c.id }.mapNotNull { it.rate }
            val a = if (rates.isEmpty()) null else rates.average().toInt()
            SoftCard(Modifier.fillMaxWidth()) {
                Row {
                    Text("${c.code} · ${c.name}", color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (a != null) "$a%" else "—", color = Brand, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(8.dp))
                Bar((a ?: 0) / 100f)
            }
        }
        Text("Recent sessions", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (sessions.isEmpty()) Text("No sessions yet. Start attendance from the Home tab.", color = Muted, fontSize = 13.sp)
        sessions.take(20).forEach { s ->
            SoftCard(Modifier.fillMaxWidth(), onClick = { onOpen(s.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${s.courseCode} · Session ${s.no}", color = Ink, fontWeight = FontWeight.Bold)
                        Text(fmtDateTime(s.startedAt), color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${s.present} present", color = Good, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${s.late} late", color = Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (s.enrolled > 0) Text("${s.absent} absent", color = Bad, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherAlerts(vm: AppViewModel) {
    val alerts = remember { vm.db.alerts() }
    Page {
        Column {
            Eyebrow("PROFESSOR PORTAL")
            Text("Security alerts", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("Blocked and suspicious check-in attempts.", color = Muted, fontSize = 13.sp)
        }
        if (alerts.isEmpty()) Text("No alerts. Blocked attempts will show up here.", color = Muted, fontSize = 13.sp)
        alerts.forEach { a ->
            SoftCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Block, contentDescription = null, tint = Bad, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(a.message, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(fmtDateTime(a.ts), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherProfile(vm: AppViewModel, courses: List<Course>, onExit: () -> Unit) {
    var phones by remember { mutableIntStateOf(vm.db.bindingCount()) }
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset registered phones?") },
            text = { Text("Every SR-Code will be free to register with a new phone again.") },
            confirmButton = {
                TextButton(onClick = { vm.db.clearBindings(); phones = 0; confirmReset = false }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }

    Page {
        Column {
            Eyebrow("PROFESSOR PORTAL")
            Text("My profile", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        SoftCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(vm.auth.name(ROLE))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(vm.auth.name(ROLE), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Employee code", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    Pill(vm.auth.code(ROLE), Brand)
                }
            }
        }
        SoftCard(Modifier.fillMaxWidth()) {
            Eyebrow("COURSES")
            if (courses.isEmpty()) Text("No courses yet.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            courses.forEach { Text("${it.code} · ${it.name}", color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = BrandDark, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Registered phones: $phones", color = BrandDark, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Text(
                "Each SR-Code is linked to the first phone that checks in with it, and that phone cannot be used for another SR-Code.",
                color = Ink, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
            Text("Reset all", color = Bad, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { confirmReset = true })
        }
        PrimaryButton("Sign out", color = Bad) { vm.signOut(); onExit() }
    }
}
