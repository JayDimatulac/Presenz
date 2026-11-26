package com.presenz.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RoleScreen(onTeacher: () -> Unit, onStudent: () -> Unit) {
    AuroraBackground {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            RadarPulse(Modifier.size(250.dp)) { Text("📍", fontSize = 68.sp) }
            Text(
                "Presenz",
                style = TextStyle(
                    brush = Brush.horizontalGradient(listOf(Aurora, Sky, Violet)),
                    fontSize = 54.sp, fontWeight = FontWeight.Black
                )
            )
            Text(
                "“I’m here.” Attendance that knows\nwhere you actually are.",
                color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            RoleCard("🎓", "I’m a Teacher", "Start a session and watch the class appear", onTeacher)
            Spacer(Modifier.height(14.dp))
            RoleCard("🙋", "I’m a Student", "Walk in. Get detected. You’re marked.", onStudent)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RoleCard(emoji: String, title: String, sub: String, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 38.sp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp)
            }
        }
    }
}
