package com.presenz.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.presenz.app.vm.TeacherViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TeacherScreen(onBack: () -> Unit, vm: TeacherViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var subject by remember { mutableStateOf("") }

    // keep the screen awake so advertising isn't throttled
    val view = LocalView.current
    DisposableEffect(ui.running) {
        view.keepScreenOn = ui.running
        onDispose { view.keepScreenOn = false }
    }

    val startGate = rememberBleGate { vm.start(subject.ifBlank { "Untitled class" }) }
    val fresh = !ui.running && ui.records.isEmpty() && ui.code == "------"

    AuroraBackground {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("←", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable { onBack() })
                Spacer(Modifier.width(16.dp))
                Text(if (fresh) "New session" else ui.subject, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            if (fresh) {
                Spacer(Modifier.weight(1f))
                RadarPulse(Modifier.size(200.dp).align(Alignment.CenterHorizontally), active = false) {
                    Text("🎓", fontSize = 60.sp)
                }
                Spacer(Modifier.height(16.dp))
                GlassField(subject, { subject = it }, "Subject / class name")
                Spacer(Modifier.height(18.dp))
                GradientButton("Start broadcasting 📡") { startGate() }
                Spacer(Modifier.weight(1.2f))
            } else {
                Box(Modifier.fillMaxWidth().height(270.dp), contentAlignment = Alignment.Center) {
                    RadarPulse(Modifier.fillMaxSize(), active = ui.running)
                    CodeRing(ui.code, ui.progress, Modifier.size(200.dp))
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Pill(if (ui.running) "● LIVE" else "ENDED", if (ui.running) Aurora else Coral)
                    Spacer(Modifier.weight(1f))
                    Text("${ui.records.size} here", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
                ui.notice?.let { Text("⚠ $it", color = Coral, fontSize = 13.sp) }

                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.records.reversed(), key = { it.studentId }) { r ->
                        StudentRow(r)
                    }
                }

                Spacer(Modifier.height(10.dp))
                if (ui.running) {
                    GradientButton("End session", colors = listOf(Coral, Color(0xFFFF9B6B))) { vm.end() }
                } else {
                    GradientButton("Export PDF 📄", enabled = ui.records.isNotEmpty()) {
                        PdfExporter.share(context, ui.subject, ui.records)
                    }
                    Spacer(Modifier.height(10.dp))
                    GradientButton("New session", colors = listOf(Violet, Sky)) { vm.newSession() }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StudentRow(r: AttendanceRecord) {
    val time = remember(r.timestamp) { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(r.timestamp)) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Aurora, Violet))),
            contentAlignment = Alignment.Center
        ) {
            Text(r.studentName.take(1).uppercase(), color = Night, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(r.studentName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("${r.studentId} · $time", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        }
        SignalBars(r.rssi)
    }
}
