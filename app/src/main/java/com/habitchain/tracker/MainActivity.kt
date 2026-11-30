package com.habitchain.tracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.screens.EditHabitScreen
import com.habitchain.tracker.ui.screens.HabitDetailScreen
import com.habitchain.tracker.ui.screens.HomeScreen
import com.habitchain.tracker.ui.screens.StatsScreen
import com.habitchain.tracker.ui.screens.WeeklyScreen
import com.habitchain.tracker.ui.theme.HabitChainTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_HABIT_ID = "habit_id"
    }

    private val vm: AppViewModel by viewModels()

    /** Habit to open when the app is launched from a reminder notification. */
    private val pendingOpen = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            HabitChainTheme {
                AppNavigation(vm, pendingOpen)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_HABIT_ID, -1L) ?: -1L
        if (id > 0) pendingOpen.value = id
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab("home", "Habits", Icons.Filled.Home),
    Tab("weekly", "Weekly", Icons.Filled.DateRange),
    Tab("stats", "Stats", Icons.Filled.Star),
)

@Composable
private fun AppNavigation(vm: AppViewModel, pendingOpen: MutableState<Long?>) {
    val nav = rememberNavController()
    val pending = pendingOpen.value
    LaunchedEffect(pending) {
        if (pending != null) {
            nav.navigate("detail/$pending")
            pendingOpen.value = null
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    val bottomBar: @Composable () -> Unit = {
        NavigationBar {
            Tabs.forEach { tab ->
                NavigationBarItem(
                    selected = route == tab.route,
                    onClick = {
                        if (route != tab.route) {
                            nav.navigate(tab.route) {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                    label = { Text(tab.label) }
                )
            }
        }
    }

    val openDetail: (Long) -> Unit = { id -> nav.navigate("detail/$id") }

    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                vm = vm,
                onOpen = openDetail,
                onAdd = { nav.navigate("edit/-1") },
                onEdit = { id -> nav.navigate("edit/$id") },
                bottomBar = bottomBar
            )
        }
        composable("weekly") { WeeklyScreen(vm, openDetail, bottomBar) }
        composable("stats") { StatsScreen(vm, openDetail, bottomBar) }
        composable(
            "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            HabitDetailScreen(
                vm = vm,
                habitId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate("edit/$id") }
            )
        }
        composable(
            "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            EditHabitScreen(
                vm = vm,
                habitId = id,
                onDone = { nav.popBackStack() },
                onDeleted = { nav.popBackStack("home", inclusive = false) }
            )
        }
    }
}
