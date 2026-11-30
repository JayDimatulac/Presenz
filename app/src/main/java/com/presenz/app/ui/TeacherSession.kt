package com.presenz.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.presenz.app.data.AttendanceRecord
import com.presenz.app.data.PdfExporter
import com.presenz.app.vm.AppViewModel
import com.presenz.app.vm.TeacherViewModel

@Composable
fun LiveSessionScreen(courseId: Long, app: AppViewModel, onBack: () -> Unit, vm: TeacherViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmEnd by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    // keep the screen awake while broadcasting
    val view = LocalView.current
    DisposableEffect(ui.running) {
        view.keepScreenOn = ui.running
        onDispose { view.keepScreenOn = false }
    }

    val gate = rememberBleGate { vm.start(courseId) }
    LaunchedEffect(Unit) { gate() }
    BackHandler(enabled = ui.running) { confirmLeave = true }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this session?") },
            text = { Text("Students will no longer be able to check in.") },
            confirmButton = { TextButton(onClick = { vm.end(); confirmEnd = false }) { Text("End session") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } }
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("End the session and leave?") },
            text = { Text("Leaving stops the broadcast.") },
            confirmButton = { TextButton(onClick = { vm.end(); confirmLeave = false; onBack() }) { Text("End & leave") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Stay") } }
        )
    }

    val present = ui.records.count { it.status == "PRESENT" }
    val late = ui.records.count { it.status == "LATE" }

    ScreenBg {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("←", color = Ink, fontSize = 28.sp, modifier = Modifier.clickable { if (ui.running) confirmLeave = true else onBack() })
                Spacer(Modifier.width(16.dp))
                Text(
                    if (ui.started) "${ui.courseCode} · Session ${ui.sessionNo}" else "Start attendance",
                    color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold
                )
            }

            if (!ui.started) {
                Spacer(Modifier.weight(1f))
                RadarPulse(Modifier.size(220.dp).align(Alignment.CenterHorizontally), active = false) {
                    Icon(Icons.Outlined.BluetoothSearching, contentDescription = null, tint = Brand, modifier = Modifier.size(56.dp))
                }
                Text(
                    "Allow Bluetooth to begin broadcasting. If nothing happens, tap the button.",
                    color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp)
                )
                PrimaryButton("Start broadcasting", icon = Icons.Outlined.BluetoothSearching) { gate() }
                Spacer(Modifier.weight(1.4f))
            } else {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    RadarPulse(Modifier.fillMaxSize(), active = ui.running)
                    CodeRing(ui.code, ui.progress, Modifier.size(190.dp))
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(if (ui.running) "● LIVE" else "ENDED", if (ui.running) Good else Bad)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "$present present · $late late" + if (ui.enrolled > 0) " · ${ui.enrolled} enrolled" else "",
                        color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold
                    )
                }
                ui.notice?.let { Text("⚠ $it", color = Bad, fontSize = 13.sp, modifier = Modifier.padding(bottom = 4.dp)) }

                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ui.records.reversed(), key = { it.studentId }) { r -> AttendanceRow(r, Modifier.animateItem()) }
                }
                Spacer(Modifier.height(10.dp))
                if (ui.running) {
                    PrimaryButton("End session", color = Bad) { confirmEnd = true }
                } else {
                    PrimaryButton("Export PDF", icon = Icons.Outlined.PictureAsPdf) {
                        val absent = app.db.absentOf(ui.sessionId, ui.courseId)
                        PdfExporter.share(
                            context, "${ui.courseCode} · ${ui.courseName}",
                            "Session ${ui.sessionNo} · ${fmtDate(System.currentTimeMillis())}",
                            ui.records, absent, ui.enrolled
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("Done", color = BrandDark) { onBack() }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun AttendanceRow(r: AttendanceRecord, modifier: Modifier = Modifier, showSignal: Boolean = true, hideTime: Boolean = false) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(r.studentName, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.studentName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(if (hideTime) r.studentId else "${r.studentId} · ${fmtTime(r.timestamp)}", color = Muted, fontSize = 12.sp)
        }
        Pill(statusLabel(r.status), statusColor(r.status))
        if (showSignal) {
            Spacer(Modifier.width(10.dp))
            SignalBars(r.rssi)
        }
    }
}

@Composable
fun SessionDetailScreen(sessionId: Long, app: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val row = remember { app.db.sessionRow(sessionId) }
    val records = remember { app.db.attendanceOf(sessionId) }
    val absent = remember { row?.let { app.db.absentOf(sessionId, it.courseId) } ?: emptyList() }

    ScreenBg {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("←", color = Ink, fontSize = 28.sp, modifier = Modifier.clickable { onBack() })
            if (row == null) {
                Text("Session not found.", color = Muted)
            } else {
                Column {
                    Eyebrow("SESSION ${row.no}")
                    Text("${row.courseCode} · ${row.courseName}", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(fmtDateTime(row.startedAt), color = Muted, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Present", row.present.toString(), Good, Modifier.weight(1f))
                    Stat("Late", row.late.toString(), Warn, Modifier.weight(1f))
                    Stat("Absent", if (row.enrolled > 0) row.absent.toString() else "—", Bad, Modifier.weight(1f))
                }
                records.forEach { AttendanceRow(it) }
                absent.forEach { (code, name) ->
                    AttendanceRow(AttendanceRecord(name, code, 0L, 0, "", "ABSENT"), showSignal = false, hideTime = true)
                }
                PrimaryButton("Export PDF", icon = Icons.Outlined.PictureAsPdf) {
                    PdfExporter.share(
                        context, "${row.courseCode} · ${row.courseName}",
                        "Session ${row.no} · ${fmtDate(row.startedAt)}", records, absent, row.enrolled
                    )
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    SoftCard(modifier) {
        Text(label.uppercase(), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 26.sp, fontWeight = FontWeight.Black)
    }
}
