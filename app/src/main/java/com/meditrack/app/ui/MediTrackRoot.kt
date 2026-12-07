package com.meditrack.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditrack.app.appContainer
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.meditrack.app.ui.components.BottomBarHeight
import com.meditrack.app.ui.components.NavTab
import com.meditrack.app.ui.components.PremiumBottomNavigation
import com.meditrack.app.ui.screens.AboutScreen
import com.meditrack.app.ui.screens.HistoryScreen
import com.meditrack.app.ui.screens.MedicineEditorScreen
import com.meditrack.app.ui.screens.SettingsScreen
import com.meditrack.app.ui.screens.TodayScreen
import com.meditrack.app.ui.screens.TreatmentDetailScreen
import com.meditrack.app.ui.screens.TreatmentsScreen
import com.meditrack.app.ui.theme.MediTrackTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

private object Routes {
    const val TODAY = "today"
    const val TREATMENTS = "treatments"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val TREATMENT = "treatment/{id}"
    const val ABOUT = "about"
    const val MEDICINE = "medicine?id={id}&treatmentId={treatmentId}"

    fun treatment(id: Long) = "treatment/$id"
    fun medicine(id: Long? = null, treatmentId: Long? = null) = "medicine?id=${id ?: -1}&treatmentId=${treatmentId ?: -1}"
}

private val Tabs = listOf(
    NavTab(Routes.TODAY, "Today", Icons.Outlined.Today, Icons.Rounded.Today),
    NavTab(Routes.TREATMENTS, "Treatments", Icons.Outlined.Medication, Icons.Rounded.Medication),
    NavTab(Routes.HISTORY, "History", Icons.Outlined.History, Icons.Rounded.History),
    NavTab(Routes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings),
)

@Composable
fun MediTrackRoot() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route in Tabs.map { it.route }
    val hazeState = remember { HazeState() }
    val motion = MediTrackTheme.motion
    val updates = LocalContext.current.appContainer.updates
    val updateState by updates.state.collectAsStateWithLifecycle()
    val updateSheet by updates.sheetVisible.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { updates.checkOnLaunch() }
    val bottomPadding = BottomBarHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Transitions: tabs cross-fade; pushed screens slide in from the side; the editor rises like a sheet.
    val fade = if (motion.enabled) 220 else 0
    val push = if (motion.enabled) 300 else 0
    val tabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = { fadeIn(tween(fade)) }
    val tabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = { fadeOut(tween(fade)) }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = nav,
            startDestination = Routes.TODAY,
            modifier = Modifier
                .fillMaxSize()
                .haze(hazeState),
            enterTransition = tabEnter,
            exitTransition = tabExit,
            popEnterTransition = tabEnter,
            popExitTransition = tabExit,
        ) {
            composable(Routes.TODAY) {
                TodayScreen(
                    bottomPadding = bottomPadding,
                    onAddMedicine = { nav.navigate(Routes.medicine()) },
                    onEditMedicine = { nav.navigate(Routes.medicine(id = it)) },
                    onOpenProfile = { nav.selectTab(Routes.SETTINGS) },
                )
            }
            composable(Routes.TREATMENTS) {
                TreatmentsScreen(bottomPadding = bottomPadding, onOpen = { nav.navigate(Routes.treatment(it)) })
            }
            composable(Routes.HISTORY) { HistoryScreen(bottomPadding = bottomPadding) }
            composable(Routes.SETTINGS) {
                SettingsScreen(bottomPadding = bottomPadding, onOpenAbout = { nav.navigate(Routes.ABOUT) })
            }
            composable(
                Routes.ABOUT,
                enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(push)) },
                exitTransition = { fadeOut(tween(push)) },
                popEnterTransition = { fadeIn(tween(push)) },
                popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(push)) },
            ) { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(
                Routes.TREATMENT,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
                enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(push)) },
                exitTransition = { fadeOut(tween(push)) },
                popEnterTransition = { fadeIn(tween(push)) },
                popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(push)) },
            ) { backStack ->
                val id = backStack.arguments?.getLong("id") ?: 0L
                TreatmentDetailScreen(
                    treatmentId = id,
                    onBack = { nav.popBackStack() },
                    onAddMedicine = { tid -> nav.navigate(Routes.medicine(treatmentId = tid)) },
                    onEditMedicine = { nav.navigate(Routes.medicine(id = it)) },
                )
            }
            composable(
                Routes.MEDICINE,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("treatmentId") { type = NavType.LongType; defaultValue = -1L },
                ),
                enterTransition = { slideInVertically(tween(push)) { it } + fadeIn(tween(push)) },
                exitTransition = { fadeOut(tween(fade)) },
                popEnterTransition = { fadeIn(tween(fade)) },
                popExitTransition = { slideOutVertically(tween(push)) { it } + fadeOut(tween(push)) },
            ) { backStack ->
                val id = backStack.arguments?.getLong("id")?.takeIf { it > 0 }
                val tid = backStack.arguments?.getLong("treatmentId")?.takeIf { it > 0 }
                MedicineEditorScreen(medicineId = id, treatmentId = tid, onClose = { nav.popBackStack() })
            }
        }

        AnimatedVisibility(
            visible = showBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(fade)) { it } + fadeIn(tween(fade)),
            exit = slideOutVertically(tween(fade)) { it } + fadeOut(tween(fade)),
        ) {
            PremiumBottomNavigation(
                tabs = Tabs,
                selectedRoute = route,
                onSelect = { nav.selectTab(it.route) },
                hazeState = hazeState,
            )
        }

        if (updateSheet) UpdateSheet(updateState, updates, onDismiss = updates::hideSheet)
    }
}

private fun NavHostController.selectTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

