package com.presenz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.presenz.app.ble.CheckInState
import com.presenz.app.vm.StudentViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudentScreen(onBack: () -> Unit, vm: StudentViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val gate = rememberBleGate { vm.checkIn() }

    AuroraBackground {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("←", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable { vm.reset(); onBack() })
            }

            when (val s = state) {
                CheckInState.Idle -> {
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(200.dp), active = false) { Text("🙋", fontSize = 60.sp) }
                    Spacer(Modifier.height(8.dp))
                    Text("Ready to say “I’m here”?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(20.dp))
                    GlassField(vm.name, { vm.name = it }, "Full name")
                    Spacer(Modifier.height(12.dp))
                    GlassField(vm.studentId, { vm.studentId = it }, "Student ID",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
                    Spacer(Modifier.height(20.dp))
                    GradientButton(
                        "Find my class 📡",
                        enabled = vm.name.isNotBlank() && vm.studentId.isNotBlank()
                    ) { gate() }
                    Spacer(Modifier.weight(1.3f))
                }

                CheckInState.Scanning, is CheckInState.TooFar, CheckInState.Connecting -> {
                    val far = s is CheckInState.TooFar
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(300.dp), color = if (far) Coral else Aurora) {
                        Text(if (far) "🚶" else "📡", fontSize = 56.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        when (s) {
                            CheckInState.Connecting -> "Locking in your spot…"
                            is CheckInState.TooFar -> "Class found, but you’re too far"
                            else -> "Looking for your classroom…"
                        },
                        color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                    )
                    Text(
                        if (s is CheckInState.TooFar) "Signal ${s.rssi} dBm. Walk closer to the teacher’s phone."
                        else "Stay in the room. This takes a few seconds.",
                        color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.weight(1f))
                    GradientButton("Cancel", colors = listOf(Color(0xFF555B78), Color(0xFF3F4460))) { vm.reset() }
                    Spacer(Modifier.height(20.dp))
                }

                is CheckInState.Success -> {
                    val time = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(s.time))
                    Spacer(Modifier.weight(1f))
                    SuccessBurst(Modifier.size(300.dp))
                    Text("You’re in!", color = Aurora, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    Text("You’re marked present, ${vm.name.substringBefore(' ')}.", color = Color.White, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Pill("⏱ $time", Gold)
                    Spacer(Modifier.weight(1f))
                    GradientButton("Done") { vm.reset(); onBack() }
                    Spacer(Modifier.height(20.dp))
                }

                is CheckInState.Failed -> {
                    Spacer(Modifier.weight(1f))
                    RadarPulse(Modifier.size(200.dp), color = Coral, active = false) { Text("😕", fontSize = 60.sp) }
                    Text("Couldn’t check you in", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(s.reason, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.weight(1f))
                    GradientButton("Try again") { gate() }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
