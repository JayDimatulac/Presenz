package com.presenz.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Slowly drifting aurora glow on a deep-night gradient. */
@Composable
fun AuroraBackground(content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "aurora")
    val drift by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Night, Indigo)))
            .drawBehind {
                val r = size.width * 0.85f
                val c1 = Offset(size.width * (0.1f + 0.4f * drift), size.height * 0.12f)
                val c2 = Offset(size.width * (0.9f - 0.4f * drift), size.height * 0.85f)
                drawCircle(Brush.radialGradient(listOf(Aurora.copy(alpha = 0.22f), Color.Transparent), c1, r), r, c1)
                drawCircle(Brush.radialGradient(listOf(Violet.copy(alpha = 0.25f), Color.Transparent), c2, r), r, c2)
            },
        content = content
    )
}

/** Sonar-style expanding rings. Put a pin / emoji in the centre slot. */
@Composable
fun RadarPulse(
    modifier: Modifier = Modifier,
    color: Color = Aurora,
    active: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val t = rememberInfiniteTransition(label = "radar")
    val phase by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2800, easing = LinearEasing)), label = "phase"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2
            if (active) {
                for (i in 0..2) {
                    val p = (phase + i / 3f) % 1f
                    drawCircle(
                        color.copy(alpha = (1f - p) * 0.55f),
                        radius = maxR * (0.3f + 0.7f * p),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent), radius = maxR * 0.55f),
                radius = maxR * 0.55f
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    var m = modifier
        .clip(shape)
        .background(Color.White.copy(alpha = 0.07f))
        .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(20.dp), content = content)
}

@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(Aurora, Sky),
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(if (enabled) colors else listOf(Color(0xFF555B78), Color(0xFF3F4460))))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Night, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Aurora,
            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
            focusedLabelColor = Aurora,
            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
            cursorColor = Aurora,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** The big rotating-code dial with a countdown arc. */
@Composable
fun CodeRing(code: String, progress: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val tl = Offset(stroke / 2, stroke / 2)
            val sz = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.1f), 0f, 360f, false, tl, sz, style = Stroke(stroke))
            drawArc(
                Brush.sweepGradient(listOf(Aurora, Sky, Violet, Aurora)),
                -90f, 360f * progress.coerceIn(0f, 1f), false, tl, sz,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LIVE CODE", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, letterSpacing = 3.sp)
            Text(
                code.chunked(3).joinToString(" "),
                color = Color.White, fontSize = 34.sp,
                fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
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
                Modifier
                    .width(5.dp)
                    .height((6 + i * 5).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i <= level) Aurora else Color.White.copy(alpha = 0.15f))
            )
        }
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
    )
}

/** Confetti-style burst + bouncy check. */
@Composable
fun SuccessBurst(modifier: Modifier = Modifier) {
    val p = remember { Animatable(0f) }
    val s = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { s.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        p.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val palette = listOf(Aurora, Gold, Coral, Sky, Violet)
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
        Box(
            Modifier
                .size(120.dp)
                .scale(s.value)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Aurora, Sky))),
            contentAlignment = Alignment.Center
        ) {
            Text("✓", color = Night, fontSize = 64.sp, fontWeight = FontWeight.Black)
        }
    }
}
