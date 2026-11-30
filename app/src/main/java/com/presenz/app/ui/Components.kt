package com.presenz.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.presenz.app.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------- small helpers ----------

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return if (h < 12) "Good morning" else if (h < 18) "Good afternoon" else "Good evening"
}

fun fmtDate(ts: Long): String = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ts))
fun fmtDateTime(ts: Long): String = SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()).format(Date(ts))
fun fmtTime(ts: Long): String = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(ts))

fun statusColor(s: String): Color = when (s) { "PRESENT" -> Good; "LATE" -> Warn; else -> Bad }
fun statusLabel(s: String): String = when (s) { "PRESENT" -> "Present"; "LATE" -> "Late"; else -> "Absent" }

// ---------- building blocks ----------

@Composable
fun ScreenBg(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Bg), content = content)
}

@Composable
fun Wordmark(size: Int = 40) {
    Image(
        painter = painterResource(R.drawable.presenz_logo),
        contentDescription = "Presenz",
        contentScale = ContentScale.Fit,
        modifier = Modifier.height((size * 1.5f).dp).aspectRatio(3.125f)
    )
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    fill: Color = Color.White,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    var m = modifier.clip(shape).background(fill).border(1.dp, Line, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Brand,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) color else Color(0xFFB8C7D4))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Brand, unfocusedBorderColor = Line,
            focusedLabelColor = Brand, unfocusedLabelColor = Muted, cursorColor = Brand,
            focusedTextColor = Ink, unfocusedTextColor = Ink,
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp
    )
}

@Composable
fun Avatar(name: String, size: Dp = 64.dp) {
    val initials = name.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(Modifier.size(size).clip(CircleShape).background(Brand), contentAlignment = Alignment.Center) {
        Text(initials.ifBlank { "?" }, color = Color.White, fontWeight = FontWeight.Black, fontSize = (size.value / 2.6f).sp)
    }
}

@Composable
fun TabBar(tabs: List<Pair<ImageVector, String>>, selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = Color.White) {
        tabs.forEachIndexed { i, (icon, label) ->
            NavigationBarItem(
                selected = i == selected,
                onClick = { onSelect(i) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = Sky, selectedTextColor = Brand)
            )
        }
    }
}

@Composable
fun SignalBars(rssi: Int, modifier: Modifier = Modifier) {
    val level = when {
        rssi > -55 -> 4
        rssi > -65 -> 3
        rssi > -75 -> 2
        else -> 1
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..4) {
            Box(
                Modifier.width(5.dp).height((6 + i * 5).dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i <= level) Brand else Line)
            )
        }
    }
}

/** A simple progress bar drawn with boxes (avoids Material version differences). */
@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(Brand))
    }
}

// ---------- animated pieces ----------

/** Sonar rings. Put an emoji in the centre slot. */
@Composable
fun RadarPulse(
    modifier: Modifier = Modifier,
    color: Color = Brand,
    active: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val t = rememberInfiniteTransition(label = "radar")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "phase")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            if (active) {
                for (i in 0..2) {
                    val p = (phase + i / 3f) % 1f
                    drawCircle(color.copy(alpha = (1f - p) * 0.5f), radius = maxR * (0.3f + 0.7f * p), style = Stroke(width = 3.dp.toPx()))
                }
            }
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent), radius = maxR * 0.55f),
                radius = maxR * 0.55f
            )
        }
        content()
    }
}

/** Big rotating-code dial with a countdown arc. */
@Composable
fun CodeRing(code: String, progress: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(Line, 0f, 360f, false, tl, sz, style = Stroke(stroke))
            drawArc(Brand, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LIVE CODE", color = Muted, fontSize = 11.sp, letterSpacing = 3.sp)
            Text(
                code.chunked(3).joinToString(" "), color = Ink, fontSize = 32.sp,
                fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
            )
        }
    }
}

/** Confetti-style burst around a bouncy check. */
@Composable
fun SuccessBurst(modifier: Modifier = Modifier, color: Color = Good) {
    val p = remember { Animatable(0f) }
    val s = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { s.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        p.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val palette = listOf(Brand, Good, Warn, Sky, BrandDark)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            for (i in 0 until 18) {
                val a = (i * 2 * PI / 18).toFloat()
                val r = maxR * (0.45f + 0.55f * p.value)
                drawCircle(
                    palette[i % palette.size].copy(alpha = (1f - p.value).coerceIn(0f, 1f)),
                    radius = (5 + (i % 3) * 2).dp.toPx(),
                    center = Offset(center.x + cos(a) * r, center.y + sin(a) * r)
                )
            }
        }
        Box(Modifier.size(110.dp).scale(s.value).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Text("✓", color = Color.White, fontSize = 60.sp, fontWeight = FontWeight.Black)
        }
    }
}
