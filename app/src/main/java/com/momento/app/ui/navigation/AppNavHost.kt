package com.momento.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import com.momento.app.ui.components.CrashReportHost
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.momento.app.R
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.lock.LockScreen
import com.momento.app.ui.screens.AboutScreen
import com.momento.app.ui.screens.CalendarScreen
import com.momento.app.ui.screens.CategoriesScreen
import com.momento.app.ui.screens.DashboardScreen
import com.momento.app.ui.screens.DetailScreen
import com.momento.app.ui.screens.EditorScreen
import com.momento.app.ui.screens.ListScreen
import com.momento.app.ui.screens.OnboardingScreen
import com.momento.app.ui.screens.QuickAddScreen
import com.momento.app.ui.screens.SettingsScreen
import com.momento.app.ui.screens.StatisticsScreen
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val QUICK_ADD = "quick-add"
    const val LIST = "list/{kind}/{categoryId}"
    const val CALENDAR = "calendar"
    const val CATEGORIES = "categories"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val DETAIL = "detail/{id}"
    const val EDITOR = "editor?id={id}&day={day}"

    fun list(kind: ListKind, categoryId: Long = 0L): String = "list/${kind.name}/$categoryId"
    fun detail(id: Long): String = "detail/$id"
    fun editor(id: Long = 0L, day: Long = -1L): String = "editor?id=$id&day=$day"
}

enum class ListKind(val titleRes: Int) {
    ALL(R.string.nav_all),
    TODAY(R.string.nav_today),
    UPCOMING(R.string.nav_upcoming),
    OVERDUE(R.string.nav_overdue),
    COMPLETED(R.string.nav_completed),
    FAVORITES(R.string.nav_favorites),
    IMPORTANT(R.string.nav_important),
    RECURRING(R.string.nav_recurring),
    ARCHIVE(R.string.nav_archive),
    TRASH(R.string.nav_trash),
    CATEGORY(R.string.nav_categories),
}

private class DrawerEntry(
    val labelRes: Int,
    val icon: ImageVector,
    val route: String,
    val key: String,
)

/** Drawer entries in the order of the master brief. About is pinned at the bottom of the drawer instead. */
private val drawerEntries = listOf(
    DrawerEntry(R.string.nav_dashboard, Icons.Filled.Dashboard, Routes.DASHBOARD, Routes.DASHBOARD),
    DrawerEntry(R.string.nav_all, Icons.AutoMirrored.Filled.List, Routes.list(ListKind.ALL), "list/ALL"),
    DrawerEntry(R.string.nav_today, Icons.Filled.Today, Routes.list(ListKind.TODAY), "list/TODAY"),
    DrawerEntry(R.string.nav_upcoming, Icons.Filled.Event, Routes.list(ListKind.UPCOMING), "list/UPCOMING"),
    DrawerEntry(R.string.nav_calendar, Icons.Filled.CalendarMonth, Routes.CALENDAR, Routes.CALENDAR),
    DrawerEntry(R.string.nav_recurring, Icons.Filled.Repeat, Routes.list(ListKind.RECURRING), "list/RECURRING"),
    DrawerEntry(R.string.nav_important, Icons.Filled.PriorityHigh, Routes.list(ListKind.IMPORTANT), "list/IMPORTANT"),
    DrawerEntry(R.string.nav_favorites, Icons.Filled.Star, Routes.list(ListKind.FAVORITES), "list/FAVORITES"),
    DrawerEntry(R.string.nav_completed, Icons.Filled.CheckCircle, Routes.list(ListKind.COMPLETED), "list/COMPLETED"),
    DrawerEntry(R.string.nav_overdue, Icons.Filled.Warning, Routes.list(ListKind.OVERDUE), "list/OVERDUE"),
    DrawerEntry(R.string.nav_categories, Icons.Filled.Category, Routes.CATEGORIES, Routes.CATEGORIES),
    DrawerEntry(R.string.nav_archive, Icons.Filled.Archive, Routes.list(ListKind.ARCHIVE), "list/ARCHIVE"),
    DrawerEntry(R.string.nav_trash, Icons.Filled.Delete, Routes.list(ListKind.TRASH), "list/TRASH"),
    DrawerEntry(R.string.nav_statistics, Icons.Filled.BarChart, Routes.STATISTICS, Routes.STATISTICS),
    DrawerEntry(R.string.nav_settings, Icons.Filled.Settings, Routes.SETTINGS, Routes.SETTINGS),
)

@Composable
fun AppRoot(
    vm: MomentoViewModel,
    openReminderId: Long,
    onOpenHandled: () -> Unit,
    openQuickAdd: Boolean,
    onQuickAddHandled: () -> Unit,
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentKey = currentKeyOf(backStackEntry)
    val settings by vm.settings.collectAsState()
    val locked by vm.locked.collectAsState()

    // Onboarding is the first screen until the user finishes it. The drawer stays closed
    // while onboarding runs or while the app is locked.
    val startRoute = if (settings.onboardingDone) Routes.DASHBOARD else Routes.ONBOARDING
    val drawerEnabled = settings.onboardingDone && !locked

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    LaunchedEffect(openReminderId) {
        if (openReminderId >= 0L) {
            navController.navigate(Routes.detail(openReminderId))
            onOpenHandled()
        }
    }

    LaunchedEffect(openQuickAdd) {
        if (openQuickAdd) {
            navController.navigate(Routes.QUICK_ADD) { launchSingleTop = true }
            onQuickAddHandled()
        }
    }

    // Used by the drawer: closes it, then opens the chosen screen.
    val navigateFromDrawer: (String) -> Unit = { route ->
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { inclusive = false }
            launchSingleTop = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CrashReportHost()
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerEnabled,
            drawerContent = {
                ModalDrawerSheet {
                    Column(modifier = Modifier.padding(start = 28.dp, top = 24.dp, end = 28.dp, bottom = 12.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // The entries scroll on a short screen; About stays pinned below them so it is always reachable.
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        drawerEntries.forEach { entry ->
                            NavigationDrawerItem(
                                label = { Text(stringResource(entry.labelRes)) },
                                icon = { Icon(entry.icon, contentDescription = null) },
                                selected = currentKey == entry.key,
                                onClick = { navigateFromDrawer(entry.route) },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp))
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.nav_about)) },
                        icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        selected = currentKey == Routes.ABOUT,
                        onClick = { navigateFromDrawer(Routes.ABOUT) },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
            },
        ) {
            NavHost(navController = navController, startDestination = startRoute) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        vm = vm,
                        onFinished = {
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        },
                    )
                }

                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        vm = vm,
                        onMenu = openDrawer,
                        onOpenReminder = { id -> navController.navigate(Routes.detail(id)) },
                        onCreate = { navController.navigate(Routes.QUICK_ADD) },
                        onCalendar = { navController.navigate(Routes.CALENDAR) },
                    )
                }

                composable(Routes.QUICK_ADD) {
                    QuickAddScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.LIST,
                    arguments = listOf(
                        navArgument("kind") { type = NavType.StringType },
                        navArgument("categoryId") { type = NavType.LongType; defaultValue = 0L },
                    ),
                ) { entry ->
                    val kind = ListKind.valueOf(entry.arguments?.getString("kind") ?: ListKind.ALL.name)
                    val categoryId = entry.arguments?.getLong("categoryId") ?: 0L
                    ListScreen(
                        vm = vm,
                        kind = kind,
                        categoryId = categoryId,
                        onMenu = openDrawer,
                        onOpenReminder = { id -> navController.navigate(Routes.detail(id)) },
                        onCreate = { navController.navigate(Routes.editor()) },
                    )
                }

                composable(Routes.CALENDAR) {
                    CalendarScreen(
                        vm = vm,
                        onMenu = openDrawer,
                        onOpenReminder = { id -> navController.navigate(Routes.detail(id)) },
                        onCreateOnDay = { epochDay -> navController.navigate(Routes.editor(day = epochDay)) },
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        vm = vm,
                        onMenu = openDrawer,
                        onOpenCategory = { id -> navController.navigate(Routes.list(ListKind.CATEGORY, id)) },
                    )
                }

                composable(Routes.STATISTICS) {
                    StatisticsScreen(vm = vm, onMenu = openDrawer)
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        vm = vm,
                        onMenu = openDrawer,
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(onMenu = openDrawer)
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    DetailScreen(
                        vm = vm,
                        reminderId = entry.arguments?.getLong("id") ?: -1L,
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(Routes.editor(id = id)) },
                    )
                }

                composable(
                    route = Routes.EDITOR,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("day") { type = NavType.LongType; defaultValue = -1L },
                    ),
                ) { entry ->
                    EditorScreen(
                        vm = vm,
                        reminderId = entry.arguments?.getLong("id") ?: 0L,
                        dayEpoch = entry.arguments?.getLong("day") ?: -1L,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }

        // The lock overlay sits above everything, so no screen is visible until the PIN or biometrics succeed.
        if (locked) {
            LockScreen(vm = vm, biometricEnabled = settings.biometricUnlock)
        }
    }
}

private fun currentKeyOf(entry: NavBackStackEntry?): String? {
    val route = entry?.destination?.route ?: return null
    return if (route == Routes.LIST) "list/" + (entry.arguments?.getString("kind") ?: "") else route
}
