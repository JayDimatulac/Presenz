package com.presenz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presenz.app.vm.AppViewModel

/** First time: create a PIN with your code. After that: just enter the PIN. */
@Composable
fun AccessScreen(role: String, vm: AppViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val student = role == "student"
    var has by remember { mutableStateOf(vm.auth.hasProfile(role)) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val codeLabel = if (student) "SR-Code" else "Employee code"

    ScreenBg {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Ink, modifier = Modifier.size(28.dp).clickable { onBack() })
            Wordmark(34)
            Pill(if (student) "STUDENT ACCESS" else "PROFESSOR ACCESS", Brand)
            Text(
                if (has) "Welcome back" else if (student) "Enter your\nSR-Code" else "Enter your\nemployee code",
                color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 36.sp
            )

            if (has) {
                Text("${vm.auth.name(role)} · ${vm.auth.code(role)}", color = Muted, fontSize = 15.sp)
                Field(pin, { pin = it.filter(Char::isDigit).take(6) }, "PIN", keyboardType = KeyboardType.NumberPassword, password = true)
            } else {
                Text(
                    "First time on this phone. Enter your $codeLabel, your full name, and create a 4 to 6 digit PIN.",
                    color = Muted, fontSize = 14.sp
                )
                Field(code, { code = it.take(15) }, codeLabel)
                Field(name, { name = it.take(60) }, "Full name")
                Field(pin, { pin = it.filter(Char::isDigit).take(6) }, "Create PIN", keyboardType = KeyboardType.NumberPassword, password = true)
                Field(pin2, { pin2 = it.filter(Char::isDigit).take(6) }, "Confirm PIN", keyboardType = KeyboardType.NumberPassword, password = true)
            }

            error?.let { Text(it, color = Bad, fontSize = 13.sp, fontWeight = FontWeight.Bold) }

            PrimaryButton(if (has) "Continue" else "Create PIN & continue") {
                if (has) {
                    error = vm.tryPin(role, pin)
                    if (error == null) onDone()
                } else {
                    val c = code.trim()
                    when {
                        !Regex("^[A-Za-z0-9-]{5,15}$").matches(c) -> error = "Enter a valid $codeLabel (letters, numbers and dash)."
                        name.isBlank() -> error = "Enter your full name."
                        !Regex("^\\d{4,6}$").matches(pin) -> error = "PIN must be 4 to 6 digits."
                        pin != pin2 -> error = "The two PINs don't match."
                        else -> {
                            vm.auth.register(role, c, name, pin)
                            error = vm.tryPin(role, pin)
                            if (error == null) onDone()
                        }
                    }
                }
            }

            if (has) {
                Text(
                    "Use a different code", color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { vm.auth.clear(role); has = false; pin = ""; error = null }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (student) "Don’t have a code? Check your student portal or your student ID!"
                else "Don’t have a code? Check your employee portal or your employee ID!",
                color = Muted, fontSize = 12.sp
            )
        }
    }
}
