package com.presenz.app

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.presenz.app.ui.AccessScreen
import com.presenz.app.ui.CheckInScreen
import com.presenz.app.ui.LiveSessionScreen
import com.presenz.app.ui.PresenzTheme
import com.presenz.app.ui.RoleScreen
import com.presenz.app.ui.SessionDetailScreen
import com.presenz.app.ui.StudentShell
import com.presenz.app.ui.TeacherShell
import com.presenz.app.vm.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        )
        setContent { PresenzTheme { PresenzApp() } }
    }
}

@Composable
fun PresenzApp() {
    val nav = rememberNavController()
    val app: AppViewModel = viewModel()
    val toRole = { nav.navigate("role") { popUpTo("role") { inclusive = true } } }

    NavHost(nav, startDestination = "role") {
        composable("role") {
            RoleScreen(
                onTeacher = { nav.navigate("access/teacher") },
                onStudent = { nav.navigate("access/student") }
            )
        }
        composable("access/{role}") { entry ->
            val role = entry.arguments?.getString("role") ?: "student"
            AccessScreen(
                role, app,
                onBack = { nav.popBackStack() },
                onDone = { nav.navigate(role) { popUpTo("role") } }
            )
        }
        composable("student") {
            StudentShell(app, onCheckIn = { nav.navigate("checkin") }, onExit = { toRole() })
        }
        composable("checkin") { CheckInScreen(app, onBack = { nav.popBackStack() }) }
        composable("teacher") {
            TeacherShell(
                app,
                onStart = { id -> nav.navigate("live/$id") },
                onOpenSession = { id -> nav.navigate("session/$id") },
                onExit = { toRole() }
            )
        }
        composable("live/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            LiveSessionScreen(id, app, onBack = { nav.popBackStack() })
        }
        composable("session/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: 0L
            SessionDetailScreen(id, app, onBack = { nav.popBackStack() })
        }
    }
}
