package com.dragon.reminder.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dragon.reminder.dragonApp
import com.dragon.reminder.ui.birthdays.BirthdaysScreen
import com.dragon.reminder.ui.farm.BatchDetailScreen
import com.dragon.reminder.ui.farm.BatchEditScreen
import com.dragon.reminder.ui.farm.FarmScreen
import com.dragon.reminder.ui.clients.ClientDetailScreen
import com.dragon.reminder.ui.clients.ClientsScreen
import com.dragon.reminder.ui.components.CallOutcomePrompt
import com.dragon.reminder.ui.edit.EditReminderScreen
import com.dragon.reminder.ui.home.HomeScreen
import com.dragon.reminder.ui.settings.SettingsScreen
import com.dragon.reminder.ui.theme.DragonTheme
import com.dragon.reminder.util.LocaleHelper
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Re-register alarms each time the app opens (cheap, idempotent, self-healing).
        dragonApp.appScope.launch {
            dragonApp.repository.rescheduleAll()
            try {
                dragonApp.backup.autoBackupIfDue()
            } catch (e: Exception) {
                android.util.Log.w("DragonReminder", "Auto backup failed", e)
            }
        }
        setContent {
            DragonTheme {
                FirstLaunchPermissions()
                AppNavigation()
                CallOutcomePrompt()
            }
        }
    }
}

@Composable
private fun FirstLaunchPermissions() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.dragonApp
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val settings = app.settings.current()
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted && !settings.introShown) {
            app.settings.setIntroShown()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onAdd = { nav.navigate("edit/0") },
                onEdit = { id -> nav.navigate("edit/$id") },
                onSettings = { nav.navigate("settings") },
                onClients = { nav.navigate("clients") },
                onFarm = { nav.navigate("farm") },
                onBirthdays = { nav.navigate("birthdays") },
            )
        }
        composable(
            route = "edit/{id}?clientId={clientId}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("clientId") { type = NavType.LongType; defaultValue = -1L },
            ),
        ) { entry ->
            val clientId = entry.arguments?.getLong("clientId") ?: -1L
            EditReminderScreen(
                id = entry.arguments?.getLong("id") ?: 0L,
                initialClientId = clientId.takeIf { it > 0 },
                onDone = { nav.popBackStack() },
            )
        }
        composable("farm") {
            FarmScreen(
                onBack = { nav.popBackStack() },
                onOpenBatch = { id -> nav.navigate("batch/$id") },
                onNewBatch = { nav.navigate("batch_edit/0") },
            )
        }
        composable(
            route = "batch/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            BatchDetailScreen(
                batchId = entry.arguments?.getLong("id") ?: 0L,
                onBack = { nav.popBackStack() },
                onEditBatch = { id -> nav.navigate("batch_edit/$id") },
            )
        }
        composable(
            route = "batch_edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            BatchEditScreen(
                batchId = id,
                onBack = { nav.popBackStack() },
                onDone = { savedId ->
                    nav.popBackStack()
                    if (id == 0L) nav.navigate("batch/$savedId")
                },
            )
        }
        composable("birthdays") {
            BirthdaysScreen(onBack = { nav.popBackStack() })
        }
        composable("clients") {
            ClientsScreen(
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate("client/$id") },
            )
        }
        composable(
            route = "client/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            ClientDetailScreen(
                clientId = entry.arguments?.getLong("id") ?: 0L,
                onBack = { nav.popBackStack() },
                onNewReminder = { cid -> nav.navigate("edit/0?clientId=$cid") },
                onEditReminder = { rid -> nav.navigate("edit/$rid") },
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
    }
}
