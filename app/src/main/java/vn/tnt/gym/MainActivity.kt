package vn.tnt.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.core.view.WindowCompat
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
import vn.tnt.gym.core.designsystem.GymTheme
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
            GymTheme(choices.theme) {
                val lightBars = MaterialTheme.colorScheme.surface == androidx.compose.ui.graphics.Color.White
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                    }
                }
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
private val tabs = listOf(
    Tab("home", "Tổng quan", Icons.Default.Home),
    Tab("calendar", "Lịch tập", Icons.Default.DateRange),
    Tab("workout", "Tập luyện", Icons.Default.PlayArrow),
    Tab("progress", "Tiến độ", Icons.Default.Star),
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

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            Column {
                if (active != null && route != "workout") {
                    Button(onClick = { go("workout") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        Text("Tiếp tục · ${active?.session?.title}")
                    }
                }
                HorizontalDivider()
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        NavigationBarItem(selected = route == tab.route, onClick = { go(tab.route) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.surface
                            ),
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = {
                                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    Text(tab.title, maxLines = 1)
                                    if (route == tab.route) Box(Modifier.padding(top = 2.dp).size(20.dp, 3.dp)
                                        .background(MaterialTheme.colorScheme.tertiary, CircleShape))
                                }
                            })
                    }
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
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
