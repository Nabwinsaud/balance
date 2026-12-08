package com.balance.ledger.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.balance.ledger.ui.expenses.ExpensesScreen
import com.balance.ledger.ui.people.PeopleScreen
import com.balance.ledger.ui.person.PersonScreen
import com.balance.ledger.ui.person.PersonViewModel
import com.balance.ledger.ui.settings.SettingsScreen
import com.balance.ledger.ui.todos.TodosScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Balance("balance", "Balance", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
    Expenses("expenses", "Expenses", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    Todos("todos", "To-dos", Icons.Outlined.TaskAlt, Icons.Filled.TaskAlt),
    Settings("settings", "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
}

private const val PERSON_ROUTE = "person/{${PersonViewModel.ARG_ID}}"

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBar = Tab.entries.any { tab -> destination?.hierarchy?.any { it.route == tab.route } == true }
    val openPerson: (Long) -> Unit = { id -> nav.navigate("person/$id") { launchSingleTop = true } }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(visible = showBar, enter = expandVertically(), exit = shrinkVertically()) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val selected = destination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.Balance.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn(tween(150)) },
            exitTransition = { fadeOut(tween(120)) },
        ) {
            composable(Tab.Balance.route) { PeopleScreen(onOpenPerson = openPerson) }
            composable(Tab.Expenses.route) { ExpensesScreen() }
            composable(Tab.Todos.route) { TodosScreen(onOpenPerson = openPerson) }
            composable(Tab.Settings.route) { SettingsScreen() }
            composable(
                route = PERSON_ROUTE,
                arguments = listOf(navArgument(PersonViewModel.ARG_ID) { type = NavType.LongType }),
                enterTransition = { slideInHorizontally(tween(200)) { it / 5 } + fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(170)) { it / 5 } + fadeOut(tween(170)) },
            ) {
                PersonScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
