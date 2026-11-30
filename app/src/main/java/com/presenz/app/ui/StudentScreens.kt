package com.presenz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.presenz.app.ble.CheckInState
import com.presenz.app.data.EventRow
import com.presenz.app.vm.AppViewModel
import com.presenz.app.vm.StudentViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROLE = "student"

@Composable
fun StudentShell(vm: AppViewModel, onCheckIn: () -> Unit, onExit: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val events = remember { vm.db.events() }
    ScreenBg {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> StudentHome(vm, events, onCheckIn)
                    1 -> StudentRecords(events)
                    2 -> StudentAlerts(events)
                    else -> StudentProfile(vm, events, onExit)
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
private fun StudentHome(vm: AppViewModel, events: List<EventRow>, onCheckIn: () -> Unit) {
    val ok = events.filter { it.kind == "PRESENT" || it.kind == "LATE" }
    val late = ok.count { it.kind == "LATE" }
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }
    Page {
        Column {
            Text(date, color = Muted, fontSize = 13.sp)
            Text(
                "${greeting()}, ${vm.auth.name(ROLE).substringBefore(' ')}!",
                color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black
            )
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Text("Your attendance", color = BrandDark, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${ok.size}", fontSize = 44.sp, fontWeight = FontWeight.Black, color = Brand)
                Spacer(Modifier.width(8.dp))
                Text("classes attended", color = Muted, modifier = Modifier.padding(bottom = 10.dp))
            }
            Text("${ok.size - late} on time · $late late", color = Ink, fontSize = 13.sp)
        }
        SoftCard(Modifier.fillMaxWidth()) {
            Eyebrow("CHECK IN")
            Text("Ready for class?", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Text(
                "Stay inside the classroom, then tap below. Your phone finds your teacher’s session over Bluetooth. No code to type and no QR to scan.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp)
            )
            PrimaryButton("Find my class", icon = Icons.Outlined.BluetoothSearching, onClick = onCheckIn)
        }
        Text("Recent check-ins", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (ok.isEmpty()) Text("No check-ins yet.", color = Muted, fontSize = 13.sp)
        else ok.take(3).forEach { EventCard(it) }
    }
}

@Composable
private fun EventCard(e: EventRow) {
    val (icon, color, title) = when (e.kind) {
        "PRESENT" -> Triple("✓", Good, "Attendance recorded")
        "LATE" -> Triple("⏰", Warn, "Late attendance")
        else -> Triple("✕", Bad, "Check-in blocked")
    }
    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Text(icon, color = color, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (e.courseCode.isNotBlank()) {
                    Text("${e.courseCode} · ${e.courseName}", color = Muted, fontSize = 12.sp)
                }
                if (e.note.isNotBlank()) Text(e.note, color = Muted, fontSize = 12.sp)
                Text(fmtDateTime(e.ts), color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun StudentRecords(events: List<EventRow>) {
    val ok = events.filter { it.kind == "PRESENT" || it.kind == "LATE" }
    val byCourse = ok.groupBy { it.courseCode.ifBlank { "Class" } }
    Page {
        Column {
            Eyebrow("STUDENT PORTAL")
            Text("My records", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("A look back at the classes you attended.", color = Muted, fontSize = 13.sp)
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("${ok.size}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Brand)
                    Text("Classes attended", color = Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("${byCourse.size}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Brand)
                    Text("Courses", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Text("Attendance history", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (byCourse.isEmpty()) Text("Nothing here yet. Your check-ins will appear after your first class.", color = Muted, fontSize = 13.sp)
        byCourse.forEach { (code, list) ->
            SoftCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(code, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(list.first().courseName.ifBlank { "Class" }, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Pill("${list.size} classes", Brand)
                }
                Text(
                    list.sortedBy { it.ts }.joinToString(" · ") { fmtDate(it.ts) + if (it.kind == "LATE") " (late)" else "" },
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun StudentAlerts(events: List<EventRow>) {
    Page {
        Column {
            Eyebrow("STUDENT PORTAL")
            Text("Notifications", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("Stay up to date with your attendance.", color = Muted, fontSize = 13.sp)
        }
        if (events.isEmpty()) Text("No notifications yet.", color = Muted, fontSize = 13.sp)
        events.forEach { EventCard(it) }
    }
}

@Composable
private fun StudentProfile(vm: AppViewModel, events: List<EventRow>, onExit: () -> Unit) {
    val courses = events.filter { it.kind != "BLOCKED" && it.courseCode.isNotBlank() }
        .map { it.courseCode to it.courseName }.distinct()
    Page {
        Column {
            Eyebrow("STUDENT PORTAL")
            Text("My profile", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        SoftCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(vm.auth.name(ROLE))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(vm.auth.name(ROLE), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("SR-Code", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    Pill(vm.auth.code(ROLE), Brand)
                }
            }
        }
        SoftCard(Modifier.fillMaxWidth()) {
            Eyebrow("ENROLLED COURSES")
            if (courses.isEmpty()) Text("Courses appear after your first check-in.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            courses.forEach { (c, n) -> Text("$c · $n", color = Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp)) }
        }
        SoftCard(Modifier.fillMaxWidth(), fill = Sky) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = BrandDark, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("One phone, one SR-Code", color = BrandDark, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Text(
                "Your first check-in links your SR-Code to this phone on your teacher’s device. Other phones can’t use it unless your teacher resets it.",
                color = Ink, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
            )
        }
        PrimaryButton("Sign out", color = Bad) { vm.signOut(); onExit() }
    }
}

// ---------- check-in (Bluetooth, replaces the QR scanner) ----------

@Composable
fun CheckInScreen(app: AppViewModel, onBack: () -> Unit, vm: StudentViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val name = app.auth.name(ROLE)
    val code = app.auth.code(ROLE)
    val gate = rememberBleGate { vm.checkIn(name, code) }

    ScreenBg {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("←", color = Ink, fontSize = 28.sp, modifier = Modifier.clickable { vm.reset(); onBack() })
            }
            when (val s = state) {
                CheckInState.Idle -> {
                    Text("Let’s check you in", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.fillMaxWidth())
                    Text(
                        "Stay inside the classroom. Presenz finds your teacher’s session over Bluetooth.",
                        color = Muted, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(240.dp), active = false) {
                        Icon(Icons.Outlined.BluetoothSearching, contentDescription = null, tint = Brand, modifier = Modifier.size(56.dp))
                    }
                    Text("$name · $code", color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Find my class  →") { gate() }
                    Text(
                        "Bluetooth only. No camera and no code to type.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp)
                    )
                }

                CheckInState.Scanning, is CheckInState.TooFar, CheckInState.Connecting -> {
                    val far = s is CheckInState.TooFar
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(300.dp), color = if (far) Warn else Brand) {
                        Icon(
                            if (far) Icons.Outlined.NearMe else Icons.Outlined.BluetoothSearching,
                            contentDescription = null, tint = if (far) Warn else Brand, modifier = Modifier.size(56.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when (s) {
                            CheckInState.Connecting -> "Locking in your spot…"
                            is CheckInState.TooFar -> "Class found, but you’re too far"
                            else -> "Looking for your classroom…"
                        },
                        color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                    )
                    Text(
                        if (s is CheckInState.TooFar) "Signal ${s.rssi} dBm. Walk closer to the teacher’s phone."
                        else "Stay in the room. This takes a few seconds.",
                        color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Cancel", color = Muted) { vm.reset() }
                    Spacer(Modifier.height(20.dp))
                }

                is CheckInState.Success -> {
                    Spacer(Modifier.weight(1f))
                    SuccessBurst(Modifier.size(290.dp), color = if (s.late) Warn else Good)
                    Text(if (s.late) "Checked in (late)" else "You’re in!", color = if (s.late) Warn else Good, fontSize = 32.sp, fontWeight = FontWeight.Black)
                    if (s.courseCode.isNotBlank()) {
                        Text("${s.courseCode} · ${s.courseName}", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Session ${s.sessionNo}", color = Muted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Pill("⏱ ${fmtTime(s.time)}", Brand)
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Done") { vm.reset(); onBack() }
                    Spacer(Modifier.height(20.dp))
                }

                is CheckInState.Failed -> {
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(200.dp), color = Bad, active = false) {
                        Icon(Icons.Outlined.SentimentDissatisfied, contentDescription = null, tint = Bad, modifier = Modifier.size(56.dp))
                    }
                    Text("Couldn’t check you in", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(s.reason, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.weight(1f))
                    PrimaryButton("Try again") { gate() }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
