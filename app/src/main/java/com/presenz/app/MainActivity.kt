package com.presenz.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.presenz.app.ui.PresenzTheme
import com.presenz.app.ui.RoleScreen
import com.presenz.app.ui.StudentScreen
import com.presenz.app.ui.TeacherScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PresenzTheme { PresenzApp() } }
    }
}

@Composable
fun PresenzApp() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "role") {
        composable("role") {
            RoleScreen(
                onTeacher = { nav.navigate("teacher") },
                onStudent = { nav.navigate("student") }
            )
        }
        composable("teacher") { TeacherScreen(onBack = { nav.popBackStack() }) }
        composable("student") { StudentScreen(onBack = { nav.popBackStack() }) }
    }
}
