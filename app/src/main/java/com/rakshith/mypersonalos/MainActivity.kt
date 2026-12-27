package com.rakshith.mypersonalos

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rakshith.mypersonalos.ui.arena.ArenaPalette
import com.rakshith.mypersonalos.ui.arena.ArenaScreen
import com.rakshith.mypersonalos.ui.arena.ArenaViewModel
import com.rakshith.mypersonalos.ui.dashboard.DashboardScreen
import com.rakshith.mypersonalos.ui.dashboard.HabitSummary
import com.rakshith.mypersonalos.ui.health.Forge
import com.rakshith.mypersonalos.ui.health.HealthScreen
import com.rakshith.mypersonalos.ui.health.HealthViewModel
import com.rakshith.mypersonalos.ui.money.MoneyManagerScreen
import com.rakshith.mypersonalos.ui.money.MoneyQuickAdd
import com.rakshith.mypersonalos.ui.money.MoneyViewModel
import com.rakshith.mypersonalos.ui.readlisten.ReadListenScreen
import com.rakshith.mypersonalos.ui.readlisten.ReadingRecommendations
import com.rakshith.mypersonalos.ui.readlisten.data.ReadingDefaults
import com.rakshith.mypersonalos.ui.readlisten.data.ReadingRepository
import com.rakshith.mypersonalos.ui.readlisten.playback.PlaybackManager
import com.rakshith.mypersonalos.ui.settings.SettingsScreen
import com.rakshith.mypersonalos.ui.shell.MiniPlayerBar
import com.rakshith.mypersonalos.ui.tasks.Task
import com.rakshith.mypersonalos.ui.tasks.TaskManagerScreen
import com.rakshith.mypersonalos.ui.tasks.TaskSection
import com.rakshith.mypersonalos.ui.tasks.TaskViewModel
import com.rakshith.mypersonalos.ui.theme.GroveTheme
import com.rakshith.mypersonalos.ui.theme.Room
import com.rakshith.mypersonalos.ui.theme.RoomSwitcherSheet
import com.rakshith.mypersonalos.ui.theme.roomPalette
import com.rakshith.mypersonalos.widget.GroveWidgets
import java.time.LocalDate

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Home : Screen("home", "Home", Icons.Default.Home)
    data object ReadListen : Screen("readlisten", "Read & Listen", Icons.Default.AutoStories)
    data object Money : Screen("money", "Money", Icons.Default.AccountBalanceWallet)
    data object Tasks : Screen("tasks", "Tasks", Icons.Default.Checklist)
    data object Fitness : Screen("fitness", "Fitness", Icons.Default.FitnessCenter)
    data object Arena : Screen("arena", "Arena", Icons.Default.EmojiEvents)
    data object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

private fun Room.toScreen(): Screen = when (this) {
    Room.HALLWAY -> Screen.Home
    Room.MONEY -> Screen.Money
    Room.LIBRARY -> Screen.Tasks
    Room.STUDIO -> Screen.Fitness
    Room.NOOK -> Screen.ReadListen
    Room.ARENA -> Screen.Arena
    Room.WORKSHOP -> Screen.Settings
}

class MainActivity : ComponentActivity() {
    private lateinit var preferences: AppPreferences
    private var requestedRoute by mutableStateOf<String?>(null)
    private var routeNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = AppPreferences(this)
        requestedRoute = intent.getStringExtra(EXTRA_NAVIGATION_ROUTE)
        PlaybackManager.initialize(applicationContext)
        GroveWidgets.start(applicationContext)
        enableEdgeToEdge()
        setContent {
            var themeMode by remember { mutableStateOf(preferences.themeMode) }
            var displayName by remember { mutableStateOf(preferences.displayName) }
            var balanceHidden by remember { mutableStateOf(preferences.balanceHidden) }
            var showRoomSwitcher by rememberSaveable { mutableStateOf(false) }
            var homeOrbExpanded by rememberSaveable { mutableStateOf(false) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val onFitness = backStackEntry?.destination?.route == Screen.Fitness.route
            val onArena = backStackEntry?.destination?.route == Screen.Arena.route
            val darkChrome = onFitness || onArena
            val lightSystemBars = !darkTheme && !darkChrome
            val currentRoom = when (backStackEntry?.destination?.route) {
                Screen.Home.route -> Room.HALLWAY
                Screen.Money.route -> Room.MONEY
                Screen.Tasks.route -> Room.LIBRARY
                Screen.ReadListen.route -> Room.NOOK
                Screen.Fitness.route -> Room.STUDIO
                Screen.Arena.route -> Room.ARENA
                Screen.Settings.route -> Room.WORKSHOP
                else -> Room.HALLWAY
            }

            LaunchedEffect(backStackEntry?.destination?.route) {
                homeOrbExpanded = false
            }

            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = lightSystemBars
                    isAppearanceLightNavigationBars = lightSystemBars
                }
            }

            GroveTheme(darkTheme = darkTheme) {
                val moneyViewModel: MoneyViewModel = viewModel()
                val taskViewModel: TaskViewModel = viewModel()
                val healthViewModel: HealthViewModel = viewModel()
                val arenaViewModel: ArenaViewModel = viewModel()
                val readingRepository = remember { ReadingRepository(this@MainActivity) }
                val readingItems by readingRepository.observeItems().collectAsState(initial = emptyList())
                val brief = remember(readingItems) {
                    ReadingRecommendations.dailyBrief(readingItems, ReadingDefaults.defaultTopics)
                }
                val playback by PlaybackManager.state.collectAsState()

                var requestedTaskSection by remember { mutableStateOf(TaskSection.TODAY) }
                var taskSectionRequestId by remember { mutableIntStateOf(0) }
                var moneyQuickAdd by remember { mutableStateOf<MoneyQuickAdd?>(null) }
                var taskQuickAdd by remember { mutableStateOf(false) }

                val openTopLevel: (Screen) -> Unit = { screen ->
                    navController.navigateTopLevel(screen.route)
                }
                val goHome: () -> Unit = { openTopLevel(Screen.Home) }
                val openRoomSwitcher: () -> Unit = { showRoomSwitcher = true }

                val openTasksSection: (TaskSection) -> Unit = { section ->
                    requestedTaskSection = section
                    taskSectionRequestId++
                    openTopLevel(Screen.Tasks)
                }

                val onRouteRequest: (String) -> Unit = { route ->
                    val normalized = route.substringBefore("?")
                    val params = route.substringAfter("?", "")
                        .split("&")
                        .mapNotNull { part ->
                            val pieces = part.split("=", limit = 2)
                            if (pieces.size == 2 && pieces[0].isNotBlank()) {
                                pieces[0] to pieces[1]
                            } else {
                                null
                            }
                        }
                        .toMap()
                    when {
                        normalized == "tasks" -> {
                            val index = params["tab"]?.toIntOrNull()?.coerceIn(0, 4) ?: 0
                            if (params["add"] == "1") taskQuickAdd = true
                            openTasksSection(TaskSection.entries[index])
                        }
                        normalized == "money" -> {
                            when (params["add"]) {
                                "expense" -> moneyQuickAdd = MoneyQuickAdd.EXPENSE
                                "income" -> moneyQuickAdd = MoneyQuickAdd.INCOME
                            }
                            openTopLevel(Screen.Money)
                        }
                        normalized == "readlisten" -> openTopLevel(Screen.ReadListen)
                        // Old Assistant shortcuts now land on Home.
                        normalized == "assistant" -> openTopLevel(Screen.Home)
                        normalized == "arena" -> openTopLevel(Screen.Arena)
                        normalized == "fitness" -> openTopLevel(Screen.Fitness)
                        normalized == "settings" -> openTopLevel(Screen.Settings)
                        else -> {
                            val target = listOf(
                                Screen.Home, Screen.ReadListen, Screen.Money, Screen.Tasks,
                                Screen.Fitness, Screen.Arena
                            ).firstOrNull { it.route == normalized }
                            if (target != null) openTopLevel(target)
                        }
                    }
                }

                LaunchedEffect(routeNonce) {
                    requestedRoute?.let { route ->
                        onRouteRequest(route)
                        requestedRoute = null
                    }
                }

                LaunchedEffect(Unit) {
                    readingRepository.ensureSeeded()
                }

                val shellContainerColor by animateColorAsState(
                    targetValue = when {
                        onFitness -> Forge.Obsidian
                        onArena -> ArenaPalette.Bg
                        else -> MaterialTheme.colorScheme.background
                    },
                    animationSpec = tween(durationMillis = 260),
                    label = "shell-container-color"
                )

                Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = shellContainerColor,
                    bottomBar = {
                        if (playback.mediaId != null) {
                            MiniPlayerBar(
                                state = playback,
                                onTogglePlay = { PlaybackManager.togglePlayPause() },
                                onClose = { PlaybackManager.stop() },
                                onOpen = { openTopLevel(Screen.ReadListen) },
                                darkChrome = darkChrome
                            )
                        }
                    }
                ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Home.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding),
                            enterTransition = {
                                fadeIn(tween(260)) + scaleIn(tween(300), initialScale = 0.97f)
                            },
                            exitTransition = {
                                fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 1.015f)
                            },
                            popEnterTransition = {
                                fadeIn(tween(260)) + scaleIn(tween(300), initialScale = 0.97f)
                            },
                            popExitTransition = {
                                fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 1.015f)
                            }
                        ) {
                            composable(Screen.Home.route) {
                                val today = LocalDate.now()
                                val todayKey = today.toString()
                                val todayTasks = taskViewModel.tasksFor(todayKey).sortedWith(
                                    compareBy<Task> { it.isCompleted }
                                        .thenBy { it.priority.ordinal }
                                        .thenBy { it.scheduledMinute ?: Int.MAX_VALUE }
                                        .thenBy { it.title.lowercase() }
                                )
                                val habits = taskViewModel.habits.map { habit ->
                                    HabitSummary(
                                        title = habit.title,
                                        done = taskViewModel.habitCompleted(habit.id, today)
                                    )
                                }
                                DashboardScreen(
                                    displayName = displayName,
                                    todayTasks = todayTasks,
                                    habits = habits,
                                    transactions = moneyViewModel.transactions,
                                    weeklyExpenses = moneyViewModel.lastSevenDaysExpenses(),
                                    monthIncomePaise = moneyViewModel.currentMonthIncomePaise,
                                    monthExpensePaise = moneyViewModel.currentMonthExpensePaise,
                                    monthBudgetPaise = moneyViewModel.monthBudgetPaise,
                                    monthInvestedPaise = moneyViewModel.currentMonthInvestedPaise,
                                    balanceHidden = balanceHidden,
                                    onToggleBalance = {
                                        balanceHidden = !balanceHidden
                                        preferences.balanceHidden = balanceHidden
                                    },
                                    onToggleTask = { taskViewModel.toggleTaskCompletion(it) },
                                    onOpenRoomSwitcher = openRoomSwitcher,
                                    onNavigateToMoney = { openTopLevel(Screen.Money) },
                                    onNavigateToTasks = { openTasksSection(TaskSection.TODAY) },
                                    onNavigateToHabits = { openTasksSection(TaskSection.HABITS) },
                                    onNavigateToFitness = { openTopLevel(Screen.Fitness) },
                                    onNavigateToArena = { openTopLevel(Screen.Arena) },
                                    onNavigateToReadListen = { openTopLevel(Screen.ReadListen) },
                                    onNavigateToSettings = {
                                        navController.navigate(Screen.Settings.route)
                                    },
                                    onAddExpense = {
                                        moneyQuickAdd = MoneyQuickAdd.EXPENSE
                                        openTopLevel(Screen.Money)
                                    },
                                    onAddIncome = {
                                        moneyQuickAdd = MoneyQuickAdd.INCOME
                                        openTopLevel(Screen.Money)
                                    },
                                    onAddTask = {
                                        taskQuickAdd = true
                                        openTasksSection(TaskSection.TODAY)
                                    },
                                    briefStoryTitle = brief.stories.firstOrNull()?.title,
                                    briefPodcastTitle = brief.podcast?.title
                                )
                            }

                            composable(Screen.ReadListen.route) {
                                ReadListenScreen(
                                    onOpenMenu = goHome,
                                    onOpenRoomSwitcher = openRoomSwitcher
                                )
                            }

                            composable(Screen.Money.route) {
                                MoneyManagerScreen(
                                    viewModel = moneyViewModel,
                                    quickAdd = moneyQuickAdd,
                                    onQuickAddConsumed = { moneyQuickAdd = null },
                                    onOpenMenu = goHome,
                                    onOpenRoomSwitcher = openRoomSwitcher,
                                    homeOrbExpanded = homeOrbExpanded
                                )
                            }

                            composable(Screen.Tasks.route) {
                                TaskManagerScreen(
                                    viewModel = taskViewModel,
                                    initialSection = requestedTaskSection,
                                    sectionRequestId = taskSectionRequestId,
                                    openAddRequest = taskQuickAdd,
                                    onOpenAddConsumed = { taskQuickAdd = false },
                                    onOpenMenu = goHome,
                                    onOpenRoomSwitcher = openRoomSwitcher,
                                    homeOrbExpanded = homeOrbExpanded
                                )
                            }

                            composable(Screen.Fitness.route) {
                                HealthScreen(
                                    viewModel = healthViewModel,
                                    onOpenMenu = goHome,
                                    onOpenRoomSwitcher = openRoomSwitcher
                                )
                            }

                            composable(Screen.Arena.route) {
                                ArenaScreen(
                                    viewModel = arenaViewModel,
                                    onOpenMenu = goHome,
                                    onOpenRoomSwitcher = openRoomSwitcher
                                )
                            }

                            composable(
                                route = Screen.Settings.route,
                                enterTransition = {
                                    slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))
                                },
                                exitTransition = { fadeOut(tween(120)) },
                                popEnterTransition = { fadeIn(tween(200)) },
                                popExitTransition = {
                                    slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(160))
                                }
                            ) {
                                SettingsScreen(
                                    displayName = displayName,
                                    themeMode = themeMode,
                                    onDisplayNameChange = {
                                        displayName = it
                                        preferences.displayName = it
                                    },
                                    onThemeModeChange = {
                                        themeMode = it
                                        preferences.themeMode = it
                                    },
                                    onBackClick = {
                                        if (!navController.popBackStack()) {
                                            navController.navigateTopLevel(Screen.Home.route)
                                        }
                                    },
                                    transactionCount = moneyViewModel.transactions.size,
                                    investmentCount = moneyViewModel.investments.size,
                                    taskCount = taskViewModel.tasks.size,
                                    habitCount = taskViewModel.habits.size,
                                    noteCount = taskViewModel.notes.size,
                                    exerciseCount = healthViewModel.exercises.size,
                                    mealCount = healthViewModel.meals.size,
                                    onDataRestored = {
                                        displayName = preferences.displayName
                                        themeMode = preferences.themeMode
                                        balanceHidden = preferences.balanceHidden
                                        healthViewModel.reloadTargets()
                                        GroveWidgets.refreshAll(this@MainActivity)
                                    },
                                    onOpenRoomSwitcher = openRoomSwitcher
                                )
                            }
                        }
                    }
                HomeOrb(
                    expanded = homeOrbExpanded,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onExpandedChange = { homeOrbExpanded = it },
                    onSelectRoom = { room ->
                        homeOrbExpanded = false
                        openTopLevel(room.toScreen())
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (playback.mediaId != null) 100.dp else 12.dp)
                )
                }
                if (showRoomSwitcher) {
                    RoomSwitcherSheet(
                        currentRoom = currentRoom,
                        onDismiss = { showRoomSwitcher = false },
                        onSelectRoom = { room -> openTopLevel(room.toScreen()) }
                    )
                }
            }
        }
    }

    /**
     * Top-level modules are separate destinations: state is saved when leaving
     * and restored when returning, and the back stack never grows by walking
     * between modules. Back from a module returns Home, then exits.
     */
    private fun NavHostController.navigateTopLevel(route: String) {
        navigate(route) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedRoute = intent.getStringExtra(EXTRA_NAVIGATION_ROUTE)
        routeNonce++
    }

    override fun onStart() {
        super.onStart()
        GroveWidgets.refreshAll(this)
    }

    companion object {
        const val EXTRA_NAVIGATION_ROUTE = "navigation_route"
    }
}

/**
 * Center-anchored Home Orb. Collapsed it is a 52dp circular Home button; a tap
 * expands it sideways from the center into a capsule that keeps the Home icon
 * anchored in the middle: Money / Tasks / Read & Listen on the left, Fitness /
 * Arena / Close on the right. Long-pressing the collapsed orb jumps straight
 * to Home. Picking a room collapses the orb and routes through the shell's
 * top-level navigation so back behavior and saved state stay intact.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeOrb(
    expanded: Boolean,
    currentRoom: Room,
    darkChrome: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectRoom: (Room) -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (darkChrome) Color(0xFF10141A) else MaterialTheme.colorScheme.surface
    val borderColor = if (darkChrome) Color(0x33FFFFFF) else MaterialTheme.colorScheme.outlineVariant
    val contentColor = if (darkChrome) Color(0xFFF4F6F9) else MaterialTheme.colorScheme.onSurface
    val homeAccent = orbRoomAccent(Room.HALLWAY, darkChrome)
    val collapsedInteraction = if (expanded) {
        Modifier
    } else {
        Modifier.combinedClickable(
            onClickLabel = "Expand home menu",
            onLongClickLabel = "Go home",
            role = Role.Button,
            onLongClick = { onSelectRoom(Room.HALLWAY) },
            onClick = { onExpandedChange(true) }
        )
    }
    val orbModifier = modifier
        .animateContentSize(
            alignment = Alignment.Center,
            animationSpec = tween(durationMillis = 280)
        )
        .then(if (expanded) Modifier else Modifier.size(52.dp))
        .then(collapsedInteraction)
        .then(
            if (expanded) {
                Modifier
            } else {
                Modifier.semantics {
                    contentDescription = "Home menu. Tap to expand, long press to go home"
                }
            }
        )

    Surface(
        modifier = orbModifier,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 12.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .height(52.dp)
                .then(if (expanded) Modifier.padding(horizontal = 4.dp) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (expanded) {
                OrbRoomCell(
                    room = Room.MONEY,
                    icon = Screen.Money.icon,
                    label = Screen.Money.title,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onClick = { onSelectRoom(Room.MONEY) }
                )
                OrbRoomCell(
                    room = Room.LIBRARY,
                    icon = Screen.Tasks.icon,
                    label = Screen.Tasks.title,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onClick = { onSelectRoom(Room.LIBRARY) }
                )
                OrbRoomCell(
                    room = Room.NOOK,
                    icon = Screen.ReadListen.icon,
                    label = Screen.ReadListen.title,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onClick = { onSelectRoom(Room.NOOK) }
                )
            }

            val homeActive = currentRoom == Room.HALLWAY
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .then(
                        if (expanded) {
                            Modifier
                                .combinedClickable(
                                    onClickLabel = "Go home",
                                    role = Role.Button,
                                    onClick = { onSelectRoom(Room.HALLWAY) }
                                )
                                .semantics {
                                    contentDescription = if (homeActive) {
                                        "Home, current room"
                                    } else {
                                        "Home"
                                    }
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (homeActive) {
                    Box(
                        modifier = Modifier
                            .size(if (expanded) 36.dp else 40.dp)
                            .clip(CircleShape)
                            .background(
                                homeAccent.copy(
                                    alpha = if (darkChrome) 0.22f else 0.14f
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = homeAccent.copy(alpha = 0.38f),
                                shape = CircleShape
                            )
                    )
                }
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    tint = homeAccent,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (expanded) {
                OrbRoomCell(
                    room = Room.STUDIO,
                    icon = Screen.Fitness.icon,
                    label = Screen.Fitness.title,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onClick = { onSelectRoom(Room.STUDIO) }
                )
                OrbRoomCell(
                    room = Room.ARENA,
                    icon = Screen.Arena.icon,
                    label = Screen.Arena.title,
                    currentRoom = currentRoom,
                    darkChrome = darkChrome,
                    onClick = { onSelectRoom(Room.ARENA) }
                )
                OrbCloseCell(
                    darkChrome = darkChrome,
                    onClick = { onExpandedChange(false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrbRoomCell(
    room: Room,
    icon: ImageVector,
    label: String,
    currentRoom: Room,
    darkChrome: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 42.dp
) {
    val active = room == currentRoom
    val accent = orbRoomAccent(room, darkChrome)
    val inactiveTint = if (darkChrome) Color(0xB3CBD2DC) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .clip(CircleShape)
            .combinedClickable(
                onClickLabel = "Go to $label",
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = if (active) "$label, current room" else label
            },
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (darkChrome) 0.22f else 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.38f), CircleShape)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else inactiveTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrbCloseCell(
    darkChrome: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inactiveTint = if (darkChrome) Color(0xB3CBD2DC) else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .width(42.dp)
            .fillMaxHeight()
            .clip(CircleShape)
            .combinedClickable(
                onClickLabel = "Collapse home menu",
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "Close home menu" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = inactiveTint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun orbRoomAccent(room: Room, darkChrome: Boolean): Color =
    if (darkChrome) {
        when (room) {
            Room.HALLWAY -> Color(0xFFFFD27A)
            Room.MONEY -> Color(0xFFF0A68F)
            Room.LIBRARY -> Color(0xFFE3A199)
            Room.NOOK -> Color(0xFFD0A3B8)
            Room.STUDIO -> Color(0xFFA9BCCB)
            Room.ARENA -> Color(0xFFA9C4E4)
            Room.WORKSHOP -> Color(0xFFE0B48C)
        }
    } else {
        roomPalette(room).accent
    }
