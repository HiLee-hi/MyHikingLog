package com.myhiking.log.presentation.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.myhiking.log.R
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.myhiking.log.presentation.adaptive.NavigationLayout
import com.myhiking.log.presentation.adaptive.ProvideAdaptiveLayoutInfo
import com.myhiking.log.presentation.calendar.CalendarScreen
import com.myhiking.log.presentation.home.HomeScreen
import com.myhiking.log.presentation.home.SummitRecordsScreen
import com.myhiking.log.presentation.mountain.MountainDetailScreen
import com.myhiking.log.presentation.mountain.MountainDetailViewModel
import com.myhiking.log.presentation.mountain.MountainsScreen
import com.myhiking.log.presentation.profile.ProfileScreen
import com.myhiking.log.presentation.profile.license.LicenseDetailScreen
import com.myhiking.log.presentation.profile.license.LicensesScreen
import com.myhiking.log.presentation.stamp.OtherMountainsScreen
import com.myhiking.log.presentation.stamp.StampsMapScreen
import com.myhiking.log.presentation.stamp.StampsScreen
import com.myhiking.log.presentation.stats.StatsScreen
import com.myhiking.log.presentation.summit.SummitEditorScreen
import com.myhiking.log.presentation.summit.SummitEditorViewModel
import com.myhiking.log.presentation.summit.SummitRecordScreen
import com.myhiking.log.presentation.summit.SummitRecordViewModel
import com.myhiking.log.util.AppLogger

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Mountains : Screen("mountains")
    object Stamps : Screen("stamps")
    object Stats : Screen("stats")
    object Profile : Screen("profile")

    // home children. calendar is full screen
    object Calendar : Screen("home/calendar")
    object Records : Screen("home/records")
    object HomeMountain : Screen("home/mountain/{mountainId}?name={name}") {
        fun of(mountainId: String) = "home/mountain/${Uri.encode(mountainId)}"
    }

    // stamp board children, stamp tab stays selected
    object StampMountain : Screen("stamps/mountain/{mountainId}?name={name}") {
        fun of(mountainId: String, name: String? = null) =
            "stamps/mountain/${Uri.encode(mountainId)}" + (name?.let { "?name=${Uri.encode(it)}" } ?: "")
    }
    object OtherMountains : Screen("stamps/others")
    object StampsMap : Screen("stamps/map")

    // profile children, full screen
    object Licenses : Screen("profile/licenses")
    object LicenseDetail : Screen("profile/licenses/{licenseId}") {
        const val ARG_LICENSE_ID = "licenseId"
        fun of(licenseId: String) = "profile/licenses/${Uri.encode(licenseId)}"
    }

    // read-only record, full screen
    object SummitRecord : Screen("record/{recordId}") {
        fun of(recordId: String) = "record/${Uri.encode(recordId)}"
    }

    // full screen, no nav bar. new: mountainId, edit: recordId
    object SummitEditor : Screen("summit/edit?mountainId={mountainId}&recordId={recordId}") {
        fun newRecord(mountainId: String) = "summit/edit?mountainId=${Uri.encode(mountainId)}"
        fun edit(recordId: String) = "summit/edit?recordId=${Uri.encode(recordId)}"
    }
}

data class BottomNavItem(
    val screen: Screen,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, R.string.nav_home, Icons.Default.Home),
    BottomNavItem(Screen.Mountains, R.string.nav_mountains, Icons.Default.Terrain),
    BottomNavItem(Screen.Stamps, R.string.nav_stamps, Icons.Default.GridView),
    BottomNavItem(Screen.Stats, R.string.nav_stats, Icons.Default.BarChart),
    BottomNavItem(Screen.Profile, R.string.nav_profile, Icons.Default.Person)
)

// call inside a destination: lifecycle = that back stack entry -> double tap pops once
@Composable
private fun NavController.backOnce(): () -> Unit = dropUnlessResumed { popBackStack() }

// tab route or one of its children ("stamps/others" -> stamps)
private fun String?.isInTab(tab: Screen): Boolean =
    this != null && (this == tab.route || startsWith("${tab.route}/"))

// single top + save/restore state
private fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppNavHost(appViewModel: AppViewModel = hiltViewModel()) {
    // recomputed on fold / rotate / resize
    ProvideAdaptiveLayoutInfo {
        AppNavHostContent(appViewModel)
    }
}

@Composable
private fun AppNavHostContent(appViewModel: AppViewModel) {
    // NavController above the nav UI -> bar <-> rail switch keeps the back stack
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isLoggedIn by appViewModel.isLoggedIn.collectAsStateWithLifecycle()
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current

    val navigateToProfile: () -> Unit = {
        AppLogger.i("NAVIGATION", "LoginRequired → navigate to Profile")
        navController.navigateToTab(Screen.Profile.route)
    }

    val openRecord: (String) -> Unit = { id ->
        AppLogger.d("NAVIGATION", "Open summit record")
        navController.navigate(Screen.SummitRecord.of(id)) { launchSingleTop = true }
    }
    val recordSummit: (String) -> Unit = { id ->
        AppLogger.d("NAVIGATION", "New summit record: $id")
        navController.navigate(Screen.SummitEditor.newRecord(id)) { launchSingleTop = true }
    }
    // compact: bar, else rail. record / license screens hide it
    val fullScreen = currentDestination?.route in setOf(Screen.SummitEditor.route, Screen.SummitRecord.route, Screen.Calendar.route, Screen.Licenses.route, Screen.LicenseDetail.route)
    val navigationSuiteType = when {
        fullScreen -> NavigationSuiteType.None
        adaptiveInfo.navigationLayout == NavigationLayout.Rail -> NavigationSuiteType.NavigationRail
        else -> NavigationSuiteType.NavigationBar
    }

    NavigationSuiteScaffold(
        layoutType = navigationSuiteType,
        navigationSuiteItems = {
            bottomNavItems.forEach { item ->
                item(
                    selected = currentDestination?.hierarchy?.any { it.route.isInTab(item.screen) } == true,
                    onClick = {
                        AppLogger.d("NAVIGATION", "BottomNav tab: ${item.screen.route}")
                        navController.navigateToTab(item.screen.route)
                    },
                    icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                    label = {
                        // label overflows on narrow cover screens -> one line, centered
                        Text(
                            text = stringResource(item.labelRes),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true)
                        )
                    }
                )
            }
        }
    ) {
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            // bar handles the bottom inset itself, rail doesn't
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End)
            )
        ) {
            composable(Screen.Home.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Home") }
                HomeScreen(
                    isLoggedIn = isLoggedIn,
                    onFindMountain = {
                        AppLogger.d("NAVIGATION", "Home → Mountains")
                        navController.navigateToTab(Screen.Mountains.route)
                    },
                    onOpenRecord = openRecord,
                    onOpenRecords = { navController.navigate(Screen.Records.route) { launchSingleTop = true } },
                    onOpenCalendar = { navController.navigate(Screen.Calendar.route) { launchSingleTop = true } },
                    onOpenStats = { navController.navigateToTab(Screen.Stats.route) },
                    onOpenStamps = { navController.navigateToTab(Screen.Stamps.route) },
                    onOpenMountain = { id -> navController.navigate(Screen.HomeMountain.of(id)) { launchSingleTop = true } },
                    onNavigateToLogin = navigateToProfile
                )
            }
            composable(Screen.Records.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Records") }
                SummitRecordsScreen(onBack = navController.backOnce(), onOpenRecord = openRecord)
            }
            composable(
                Screen.HomeMountain.route,
                arguments = listOf(
                    navArgument(MountainDetailViewModel.ARG_MOUNTAIN_ID) { type = NavType.StringType },
                    navArgument(MountainDetailViewModel.ARG_NAME) { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: HomeMountain") }
                MountainDetailScreen(
                    isLoggedIn = isLoggedIn,
                    onBack = navController.backOnce(),
                    onRecordSummit = recordSummit,
                    onOpenRecord = openRecord,
                    onNavigateToLogin = navigateToProfile
                )
            }
            composable(Screen.Calendar.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Calendar") }
                CalendarScreen(
                    isLoggedIn = isLoggedIn,
                    onBack = navController.backOnce(),
                    onOpenRecord = openRecord,
                    onNavigateToLogin = navigateToProfile
                )
            }
            composable(Screen.Mountains.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Mountains") }
                MountainsScreen(
                    isLoggedIn = isLoggedIn,
                    onRecordSummit = recordSummit,
                    onOpenRecord = openRecord,
                    onNavigateToLogin = navigateToProfile
                )
            }
            composable(Screen.Stamps.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Stamps") }
                StampsScreen(
                    isLoggedIn = isLoggedIn,
                    onNavigateToLogin = navigateToProfile,
                    onOpenMountain = { id -> navController.navigate(Screen.StampMountain.of(id)) { launchSingleTop = true } },
                    onOpenOthers = { navController.navigate(Screen.OtherMountains.route) { launchSingleTop = true } },
                    onOpenMap = { navController.navigate(Screen.StampsMap.route) { launchSingleTop = true } }
                )
            }
            composable(Screen.StampsMap.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: StampsMap") }
                StampsMapScreen(
                    onBack = navController.backOnce(),
                    onOpenMountain = { id, name -> navController.navigate(Screen.StampMountain.of(id, name)) { launchSingleTop = true } }
                )
            }
            composable(
                Screen.StampMountain.route,
                arguments = listOf(
                    navArgument(MountainDetailViewModel.ARG_MOUNTAIN_ID) { type = NavType.StringType },
                    navArgument(MountainDetailViewModel.ARG_NAME) { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: StampMountain") }
                MountainDetailScreen(
                    isLoggedIn = isLoggedIn,
                    onBack = navController.backOnce(),
                    onRecordSummit = recordSummit,
                    onOpenRecord = openRecord,
                    onNavigateToLogin = navigateToProfile
                )
            }
            composable(Screen.OtherMountains.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: OtherMountains") }
                OtherMountainsScreen(
                    onBack = navController.backOnce(),
                    onOpenMountain = { id, name -> navController.navigate(Screen.StampMountain.of(id, name)) { launchSingleTop = true } }
                )
            }
            composable(
                Screen.SummitRecord.route,
                arguments = listOf(navArgument(SummitRecordViewModel.ARG_RECORD_ID) { type = NavType.StringType })
            ) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: SummitRecord") }
                SummitRecordScreen(
                    onBack = navController.backOnce(),
                    onEdit = { id -> navController.navigate(Screen.SummitEditor.edit(id)) { launchSingleTop = true } }
                )
            }
            composable(Screen.Stats.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Stats") }
                StatsScreen(isLoggedIn = isLoggedIn, onNavigateToLogin = navigateToProfile)
            }
            composable(
                Screen.SummitEditor.route,
                arguments = listOf(
                    navArgument(SummitEditorViewModel.ARG_MOUNTAIN_ID) { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument(SummitEditorViewModel.ARG_RECORD_ID) { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: SummitEditor") }
                // back tap + save finishing at once -> pop only once
                SummitEditorScreen(onClose = navController.backOnce())
            }
            composable(Screen.Profile.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Profile") }
                ProfileScreen(
                    onLoginSuccess = {
                        AppLogger.i("NAVIGATION", "Login success → navigate to Home")
                        navController.navigateToTab(Screen.Home.route)
                    },
                    onOpenLicenses = { navController.navigate(Screen.Licenses.route) { launchSingleTop = true } }
                )
            }
            composable(Screen.Licenses.route) {
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: Licenses") }
                LicensesScreen(
                    onBack = navController.backOnce(),
                    onOpen = { id -> navController.navigate(Screen.LicenseDetail.of(id)) { launchSingleTop = true } }
                )
            }
            composable(
                Screen.LicenseDetail.route,
                arguments = listOf(navArgument(Screen.LicenseDetail.ARG_LICENSE_ID) { type = NavType.StringType })
            ) { entry ->
                LaunchedEffect(Unit) { AppLogger.d("NAVIGATION", "Screen: LicenseDetail") }
                LicenseDetailScreen(
                    licenseId = entry.arguments?.getString(Screen.LicenseDetail.ARG_LICENSE_ID).orEmpty(),
                    onBack = navController.backOnce()
                )
            }
        }
    }
}
