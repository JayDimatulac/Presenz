package com.presenz.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CoPresent
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenz.app.R

@Composable
fun RoleScreen(onTeacher: () -> Unit, onStudent: () -> Unit) {
    ScreenBg {
        // CICS building photo, faded into the page background
        Image(
            painter = painterResource(R.drawable.cics_building),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.52f).alpha(0.5f)
        )
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(0.52f)
                .background(Brush.verticalGradient(0f to Bg.copy(alpha = 0.35f), 1f to Bg))
        )

        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(48.dp))
            Wordmark(46)
            Spacer(Modifier.height(10.dp))
            Text("Attendance, made simple.", color = Ink.copy(alpha = 0.75f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
            RoleCard(Icons.Outlined.CoPresent, "I’m a Teacher", "Manage classes & attendance", onTeacher)
            Spacer(Modifier.height(12.dp))
            RoleCard(Icons.Outlined.School, "I’m a Student", "Check in & track your attendance", onStudent)
            Spacer(Modifier.height(16.dp))
            Text("A smarter start to every class.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun RoleCard(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    SoftCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(IconTile),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Brand, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = Muted, fontSize = 13.sp)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand)
        }
    }
}
