package vn.tnt.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import dagger.hilt.android.AndroidEntryPoint
import vn.tnt.gym.core.designsystem.GymWindowTheme
import vn.tnt.gym.feature.*
import vn.tnt.gym.feature.cycling.RideScreen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    companion object {
        const val OPEN_RIDE = "vn.tnt.gym.open_ride"
        const val OPEN_WORKOUT = "vn.tnt.gym.open_workout"
    }
    private var openRide by mutableIntStateOf(0)
    private var openWorkout by mutableIntStateOf(0)
    private val model: GymViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == OPEN_RIDE) openRide++
        if (intent.getBooleanExtra(OPEN_WORKOUT, false)) openWorkout++
        enableEdgeToEdge()
        setContent {
            val choices by model.settings.collectAsStateWithLifecycle()
            GymWindowTheme(choices.theme) {
                GymNavigation(model, openWorkout, openRide)
            }
        }
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_RIDE) openRide++
        if (intent.getBooleanExtra(OPEN_WORKOUT, false)) openWorkout++
    }
}

private data class Tab(val route: String, val title: String, val icon: ImageVector)
private val progressIcon = materialIcon(name = "TrainingProgress") {
    materialPath {
        moveTo(3f, 13f)
        horizontalLineTo(7f)
        verticalLineTo(21f)
        horizontalLineTo(3f)
        close()
        moveTo(10f, 8f)
        horizontalLineTo(14f)
        verticalLineTo(21f)
        horizontalLineTo(10f)
        close()
        moveTo(17f, 3f)
        horizontalLineTo(21f)
        verticalLineTo(21f)
        horizontalLineTo(17f)
        close()
    }
}
private val tabs = listOf(
    Tab("home", "Tổng quan", Icons.Default.Home),
    Tab("calendar", "Lịch tập", Icons.Default.DateRange),
    Tab("workout", "Tập luyện", Icons.Default.PlayArrow),
    Tab("progress", "Tiến độ", progressIcon),
    Tab("profile", "Cá nhân", Icons.Default.Person)
)

@Composable private fun GymNavigation(vm: GymViewModel, openWorkout: Int, openRide: Int) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val activeFlow = remember(vm) { vm.repository.dao.active() }
    val active by activeFlow.collectAsStateWithLifecycle(null)
    val snack = remember { SnackbarHostState() }

    fun go(route: String) {
        nav.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    LaunchedEffect(openWorkout) { if (openWorkout > 0) go("workout") }
    LaunchedEffect(openRide) { if (openRide > 0) nav.navigate("cycling") { launchSingleTop = true } }
    LaunchedEffect(vm) { vm.messages.collect { snack.showSnackbar(it) } }

    val parent = nav.previousBackStackEntry?.destination?.route
    val selected = when {
        tabs.any { it.route == route } -> route
        tabs.any { it.route == parent } -> parent
        route == "settings" -> "profile"
        route == "reports" || route == "journal/{type}" -> "progress"
        else -> "workout"
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        tabs.forEach { tab ->
                            NavigationBarItem(selected = selected == tab.route, onClick = { go(tab.route) },
                                icon = { Icon(tab.icon, null) }, label = { Text(tab.title) })
                        }
                    }
                }
            }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0)) {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            tabs.forEach { tab ->
                                NavigationRailItem(selected = selected == tab.route, onClick = { go(tab.route) },
                                    icon = { Icon(tab.icon, null) }, label = { Text(tab.title) })
                            }
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    if (active != null && route != "workout") {
                        FilledTonalButton(onClick = { go("workout") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tiếp tục · ${active?.session?.title}")
                        }
                    }
                    NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
                        composable("home") { Dashboard(vm, { go("workout") }, { go("calendar") }, { go("progress") }, { nav.navigate("cycling/$it") }) }
                        composable("calendar") { CalendarScreen(vm, { go("workout") }, { nav.navigate("programs") }) }
                        composable("workout") { WorkoutScreen(vm, { nav.navigate("exercises") }, { nav.navigate("programs") }, { nav.navigate("history") }, { nav.navigate("cycling") }) }
                        composable("cycling/{rideId}") { RideScreen(vm.repository.dao, nav::popBackStack, it.arguments?.getString("rideId")) }
                        composable("cycling") { RideScreen(vm.repository.dao, nav::popBackStack) }
                        composable("progress") { ProgressScreen(vm, { nav.navigate("history") }, { nav.navigate("journal/$it") }, { nav.navigate("reports") }) }
                        composable("profile") { ProfileScreen(vm, { nav.navigate("settings") }, { nav.navigate("exercises") }) }
                        composable("settings") { SettingsScreen(vm, nav::popBackStack) }
                        composable("exercises") { ExerciseLibrary(vm, nav::popBackStack) }
                        composable("programs") { ProgramScreen(vm, { go("workout") }, nav::popBackStack) }
                        composable("history") { HistoryScreen(vm, { go("workout") }, nav::popBackStack) }
                        composable("journal/{type}") { JournalScreen(vm, it.arguments?.getString("type").orEmpty(), nav::popBackStack) }
                        composable("reports") { ReportScreen(vm, nav::popBackStack) }
                    }
                }
            }
        }
    }
}
