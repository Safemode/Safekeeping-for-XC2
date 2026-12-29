package com.safemode.safekeepingforxc2.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.MapFocus
import com.safemode.safekeepingforxc2.ui.components.HelpTip
import com.safemode.safekeepingforxc2.ui.screens.charts.AffinityChartsScreen
import com.safemode.safekeepingforxc2.ui.screens.charts.DriverChartsScreen
import com.safemode.safekeepingforxc2.ui.screens.checklist.ChecklistScreen
import com.safemode.safekeepingforxc2.ui.screens.combos.BladeCombosScreen
import com.safemode.safekeepingforxc2.ui.screens.entry.EntrySheet
import com.safemode.safekeepingforxc2.ui.screens.entry.EntrySheetViewModel
import com.safemode.safekeepingforxc2.ui.screens.favorites.FavoritesScreen
import com.safemode.safekeepingforxc2.ui.screens.home.HomeScreen
import com.safemode.safekeepingforxc2.ui.screens.maps.MapsScreen
import com.safemode.safekeepingforxc2.ui.screens.next.WhatsNextScreen
import com.safemode.safekeepingforxc2.ui.screens.odds.PullOddsScreen
import com.safemode.safekeepingforxc2.ui.screens.planner.SkillPlannerScreen
import com.safemode.safekeepingforxc2.ui.screens.salvage.SalvageScreen
import com.safemode.safekeepingforxc2.ui.screens.settings.SettingsScreen
import com.safemode.safekeepingforxc2.ui.screens.shopping.ShoppingListScreen
import com.safemode.safekeepingforxc2.ui.screens.timeline.ChapterTimelineScreen

/** Optional nav argument naming the entry a screen should open on. */
const val FOCUS_ARG = "focusId"

/** The pattern NavHost registers: matches both `uniques` and `uniques?focusId=um_12`. */
private fun focusPattern(route: String) = "$route?$FOCUS_ARG={$FOCUS_ARG}"

/** The concrete route to navigate to. Without a focus it stays the bare id. */
private fun routeFor(route: String, focusId: String?) =
    if (focusId == null) route else "$route?$FOCUS_ARG=${Uri.encode(focusId)}"

private val focusArguments: List<NamedNavArgument> = listOf(
    navArgument(FOCUS_ARG) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    }
)

private val NavBackStackEntry.focusId: String? get() = arguments?.getString(FOCUS_ARG)

/**
 * Moves between top-level destinations, so the drawer and the Home cards can't drift apart on
 * back-stack behaviour. [focusId] carries a search result through to the screen that owns it.
 */
fun NavHostController.navigateToDestination(route: String, focusId: String? = null) {
    // Re-navigating to the screen you are already on is a no-op, unless a focus is being applied.
    val currentBase = currentDestination?.route?.substringBefore('?')
    if (focusId == null && route == currentBase) return
    navigate(routeFor(route, focusId)) {
        // Keep the back stack flat: browsing lists shouldn't mean a dozen back presses to leave.
        // Deliberately no saveState/restoreState, so a list opens at its top rather than wherever
        // it was left. Rotation is unaffected: that restores through the activity's saved state.
        popUpTo(graph.startDestinationId)
        launchSingleTop = true
    }
}

/**
 * Opens an entry in the screen that owns it, keeping the current screen on the stack. For the
 * places you work through and come back to, such as Favorites. Without a [focusId] it only opens the screen.
 */
fun NavHostController.navigateToEntry(route: String, focusId: String?) {
    navigate(routeFor(route, focusId)) { launchSingleTop = true }
}

/**
 * Goes to a screen that links back to this one. When it is the screen the player just came from, this goes back to it, so
 * going to and fro keeps both where they were and doesn't pile up on the stack.
 */
fun NavHostController.navigateToPartner(route: String) {
    if (previousBackStackEntry?.destination?.route?.substringBefore('?') == route) popBackStack() else navigateToEntry(route, null)
}

@Composable
fun Xc2NavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    /**
     * Lets a screen claim the back press while it has something to dismiss. Keyed by the screen's
     * route so a screen being torn down can only ever retract its own registration.
     */
    onScreenBackHandlerChange: (key: String, handler: (() -> Unit)?) -> Unit = { _, _ -> },
    /** Lets a screen offer tips for the top bar's help button. Keyed by route for the same reason. */
    onScreenHelpChange: (key: String, tips: List<HelpTip>?) -> Unit = { _, _ -> },
    /** Lets a screen keep sideways drags to itself, which would otherwise open the drawer. Keyed by route as well. */
    onScreenDragsChange: (key: String, ownsDrags: Boolean) -> Unit = { _, _ -> }
) {
    fun backHandlerFor(destination: Xc2Destination): ((() -> Unit)?) -> Unit =
        { handler -> onScreenBackHandlerChange(destination.route, handler) }

    fun helpFor(destination: Xc2Destination): (List<HelpTip>?) -> Unit =
        { tips -> onScreenHelpChange(destination.route, tips) }

    val openChart: (String) -> Unit = { bladeId ->
        navController.navigateToEntry(Campaign.of(bladeId).affinityChartsId, bladeId)
    }

    val openMap: (MapFocus) -> Unit = { focus ->
        navController.navigateToEntry(Campaign.of(focus.mapId).mapsId, focus.id)
    }

    // One sheet for every screen, over whichever of them opened it.
    val sheet: EntrySheetViewModel = viewModel(factory = EntrySheetViewModel.Factory)
    val sheetTrail by sheet.trail.collectAsStateWithLifecycle()
    val sheetDone by sheet.isDone.collectAsStateWithLifecycle()
    EntrySheet(
        trail = sheetTrail,
        isDone = sheetDone,
        onDoneChange = sheet::setDone,
        onOpenLink = { sheet.open(it) },
        onBack = sheet::back,
        onClose = sheet::close,
        onOpenInList = { entry ->
            sheet.close()
            navController.navigateToEntry(entry.category.id, entry.item.id)
        },
        onOpenChart = { bladeId ->
            sheet.close()
            openChart(bladeId)
        },
        onOpenMap = { focus ->
            sheet.close()
            openMap(focus)
        }
    )

    NavHost(
        navController = navController,
        startDestination = Xc2Destination.Home.route,
        modifier = modifier
    ) {
        composable(Xc2Destination.Home.route) {
            HomeScreen(
                onCategoryClick = { route -> navController.navigateToDestination(route) },
                // Kept on the stack, so back returns to the results.
                onResultClick = { route, itemId -> navController.navigateToEntry(route, itemId) },
                onWhatsNext = { navController.navigateToDestination(Xc2Destination.WhatsNext.route) },
                onBackHandlerChange = backHandlerFor(Xc2Destination.Home)
            )
        }

        composable(Xc2Destination.Favorites.route) {
            FavoritesScreen(onOpen = { route, itemId -> navController.navigateToEntry(route, itemId) })
        }

        composable(Xc2Destination.ChapterTimeline.route) {
            ChapterTimelineScreen(
                onOpen = { route, itemId -> navController.navigateToEntry(route, itemId) },
                onHelpChange = helpFor(Xc2Destination.ChapterTimeline)
            )
        }

        composable(Xc2Destination.WhatsNext.route) {
            WhatsNextScreen(
                onOpen = { route, itemId -> navController.navigateToEntry(route, itemId) },
                onHelpChange = helpFor(Xc2Destination.WhatsNext)
            )
        }

        composable(Xc2Destination.SkillPlanner.route) {
            SkillPlannerScreen(
                onOpenLink = { sheet.open(it) },
                onOpenMap = openMap,
                onHelpChange = helpFor(Xc2Destination.SkillPlanner)
            )
        }

        composable(Xc2Destination.PullOdds.route) {
            PullOddsScreen(
                onOpenLink = { sheet.open(it) },
                onOpenBlades = { navController.navigateToPartner(Categories.rareBlades.id) },
                onHelpChange = helpFor(Xc2Destination.PullOdds)
            )
        }

        composable(Xc2Destination.ShoppingList.route) {
            ShoppingListScreen(
                onOpenLink = { sheet.open(it) },
                onOpenChart = openChart,
                onHelpChange = helpFor(Xc2Destination.ShoppingList)
            )
        }

        composable(Xc2Destination.Settings.route) { SettingsScreen() }

        listOf(
            Campaign.MAIN to Xc2Destination.AffinityCharts,
            Campaign.TORNA to Xc2Destination.TornaAffinityCharts
        ).forEach { (campaign, destination) ->
            composable(focusPattern(destination.route), focusArguments) { entry ->
                AffinityChartsScreen(
                    campaign = campaign,
                    focusBladeId = entry.focusId,
                    onBackHandlerChange = backHandlerFor(destination),
                    onHelpChange = helpFor(destination),
                    onOpenLink = { sheet.open(it) }
                )
            }
        }

        listOf(
            Campaign.MAIN to Xc2Destination.DriverCharts,
            Campaign.TORNA to Xc2Destination.TornaDriverCharts
        ).forEach { (campaign, destination) ->
            composable(destination.route) {
                DriverChartsScreen(campaign = campaign, onHelpChange = helpFor(destination))
            }
        }

        composable(focusPattern(Xc2Destination.Salvage.route), focusArguments) { entry ->
            SalvageScreen(
                focusPointId = entry.focusId,
                onSearchDismissChange = backHandlerFor(Xc2Destination.Salvage),
                onHelpChange = helpFor(Xc2Destination.Salvage),
                onOpenMap = openMap
            )
        }

        listOf(
            Campaign.MAIN to Xc2Destination.Maps,
            Campaign.TORNA to Xc2Destination.TornaMaps
        ).forEach { (campaign, destination) ->
            composable(focusPattern(destination.route), focusArguments) { entry ->
                MapsScreen(
                    campaign = campaign,
                    focusId = entry.focusId,
                    onBackHandlerChange = backHandlerFor(destination),
                    onHelpChange = helpFor(destination),
                    onDragsChange = { onScreenDragsChange(destination.route, it) },
                    onOpenEntry = sheet::open
                )
            }
        }

        composable(Xc2Destination.BladeCombos.route) {
            BladeCombosScreen(onHelpChange = helpFor(Xc2Destination.BladeCombos))
        }

        // Every other list is the same screen with different data.
        allDestinations.filterIsInstance<Xc2Destination.Checklist>().forEach { destination ->
            composable(focusPattern(destination.route), focusArguments) { entry ->
                ChecklistScreen(
                    category = destination.category,
                    focusItemId = entry.focusId,
                    onSearchDismissChange = backHandlerFor(destination),
                    onHelpChange = helpFor(destination),
                    onOpenChart = openChart,
                    onOpenLink = { sheet.open(it) },
                    onOpenMap = openMap,
                    onOpenOdds = { navController.navigateToPartner(Xc2Destination.PullOdds.route) }
                        .takeIf { destination.category == Categories.rareBlades }
                )
            }
        }
    }
}
