package com.presenz.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RoleScreen(onTeacher: () -> Unit, onStudent: () -> Unit) {
    ScreenBg {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            RadarPulse(Modifier.size(220.dp)) { Text("📍", fontSize = 60.sp) }
            Wordmark(46)
            Text("Attendance, made simple.", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.weight(1f))
            Eyebrow("LET’S GET STARTED", Modifier.fillMaxWidth())
            Text(
                "Are you a teacher\nor a student?", color = Ink, fontSize = 28.sp,
                fontWeight = FontWeight.Black, lineHeight = 34.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            Text(
                "Choose your role to continue.", color = Muted, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            )
            RoleCard("🎓", "I’m a Teacher", "Manage classes & attendance", onTeacher)
            Spacer(Modifier.height(12.dp))
            RoleCard("🙋", "I’m a Student", "Check in & track your attendance", onStudent)
            Spacer(Modifier.height(16.dp))
            Text("A smarter start to every class.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun RoleCard(emoji: String, title: String, sub: String, onClick: () -> Unit) {
    SoftCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 32.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = Muted, fontSize = 13.sp)
            }
            Text("›", color = Muted, fontSize = 26.sp)
        }
    }
}
