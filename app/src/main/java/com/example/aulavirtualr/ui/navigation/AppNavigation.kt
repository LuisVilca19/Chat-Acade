package com.example.aulavirtualr.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.ui.screens.activity.ActivityScreen
import com.example.aulavirtualr.ui.screens.assistant.AssistantScreen
import com.example.aulavirtualr.ui.screens.calendar.CalendarScreen
import com.example.aulavirtualr.ui.screens.course.CourseScreen
import com.example.aulavirtualr.ui.screens.courses.CoursesScreen
import com.example.aulavirtualr.ui.screens.home.HomeScreen
import com.example.aulavirtualr.ui.screens.login.LoginScreen
import com.example.aulavirtualr.ui.screens.resources.ResourcesScreen
import com.example.aulavirtualr.ui.screens.settings.SettingsScreen
import com.example.aulavirtualr.ui.screens.spaces.SpacesScreen
import com.example.aulavirtualr.ui.screens.splash.SplashScreen
import com.example.aulavirtualr.ui.screens.tasks.TasksScreen
import kotlinx.coroutines.launch

private const val ROUTE_SPLASH = "splash"
private const val ROUTE_LOGIN = "login"
private const val ROUTE_HOME = "home"
private const val ROUTE_SPACES = "spaces"
private const val ROUTE_ASSISTANT = "assistant"
private const val ROUTE_COURSES = "courses"
private const val ROUTE_TASKS = "tasks"
private const val ROUTE_CALENDAR = "calendar"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_RESOURCES = "resources"
private const val ROUTE_COURSE = "course"
private const val ROUTE_ACTIVITY = "activity"

private val bottomItems = listOf(
    BottomItem(ROUTE_HOME, "Aula", Icons.Outlined.Home),
    BottomItem(ROUTE_SPACES, "Espacios", Icons.Outlined.SpaceDashboard),
    BottomItem(ROUTE_ASSISTANT, "Asistente", Icons.Outlined.AutoAwesome, emphasized = true),
    BottomItem(ROUTE_SETTINGS, "Ajustes", Icons.Outlined.Settings)
)

@Composable
fun AppNavigation(
    themeMode: String,
    onThemeModeChange: (String) -> Unit
) {
    val navController = rememberNavController()
    var currentRoute by remember {
        mutableStateOf(navController.currentDestination?.route)
    }

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            currentRoute = destination.route
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    val dashboard by RepositoryProvider.dashboard.state.collectAsState()
    val showBottomBar = currentRoute != null &&
        currentRoute != ROUTE_SPLASH &&
        currentRoute != ROUTE_LOGIN &&
        currentRoute != ROUTE_ASSISTANT &&
        !(currentRoute == ROUTE_HOME &&
            dashboard.loading &&
            dashboard.courses.isEmpty())
    val dockRoute = when {
        currentRoute?.startsWith("$ROUTE_COURSE/") == true ||
            currentRoute?.startsWith("$ROUTE_ACTIVITY/") == true ||
            currentRoute == ROUTE_COURSES ||
            currentRoute == ROUTE_TASKS ||
            currentRoute == ROUTE_CALENDAR ||
            currentRoute == ROUTE_RESOURCES -> ROUTE_HOME
        else -> currentRoute
    }

    val scope = rememberCoroutineScope()

    fun navigateToTab(route: String) {
        if (navController.currentDestination?.route == route) return
        navController.navigate(route) {
            // Las pestañas abren su raíz. Restaurar toda la pila reabría la última tarea.
            popUpTo(ROUTE_ASSISTANT) { inclusive = false }
            launchSingleTop = true
        }
    }

    val requested = remember { mutableStateOf<Activity?>(null) }
    fun planTask(task: Activity) {
        requested.value = task
        navigateToTab(ROUTE_ASSISTANT)
    }

    fun openActivity(activity: Activity) {
        if (activity.weekId > 0) {
            navController.navigate("$ROUTE_ACTIVITY/${activity.courseId}/${activity.id}")
            return
        }

        val dueDate = activity.dueDate ?: return
        scope.launch {
            val resolved = runCatching {
                RepositoryProvider.repository.resolveActivityId(
                    courseId = activity.courseId,
                    title = activity.title,
                    dueDate = dueDate
                )
            }.getOrNull()

            if (resolved != null) {
                navController.navigate("$ROUTE_ACTIVITY/${activity.courseId}/$resolved")
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                AulaDock(
                    items = bottomItems,
                    currentRoute = dockRoute,
                    onSelect = ::navigateToTab
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_SPLASH,
            enterTransition = {
                val from = bottomItems.indexOfFirst { it.route == initialState.destination.route }
                val to = bottomItems.indexOfFirst { it.route == targetState.destination.route }
                val direction = if (to >= 0 && from > to) -1 else 1
                fadeIn(tween(210)) + slideInHorizontally(tween(260)) { direction * it / 9 }
            },
            exitTransition = { fadeOut(tween(130)) },
            popEnterTransition = { fadeIn(tween(200)) + slideInHorizontally(tween(230)) { -it / 12 } },
            popExitTransition = { fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 8 } },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ROUTE_SPLASH) {
                SplashScreen(
                    onFinished = {
                        val target = if (RepositoryProvider.isLoggedIn()) {
                            ROUTE_ASSISTANT
                        } else {
                            ROUTE_LOGIN
                        }
                        navController.navigate(target) {
                            popUpTo(ROUTE_SPLASH) { inclusive = true }
                        }
                    }
                )
            }

            composable(ROUTE_LOGIN) {
                LoginScreen(
                    onLoginSuccess = {
                        navController.navigate(ROUTE_ASSISTANT) {
                            popUpTo(ROUTE_LOGIN) { inclusive = true }
                        }
                    },
                    onDemoClick = {
                        navController.navigate(ROUTE_ASSISTANT) {
                            popUpTo(ROUTE_LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(ROUTE_HOME) {
                HomeScreen(
                    onPlanTask = ::planTask,
                    onCourseClick = { courseId ->
                        navController.navigate("$ROUTE_COURSE/$courseId")
                    },
                    onTaskClick = { activity -> openActivity(activity) },
                    onSeeAllTasks = { navigateToTab(ROUTE_TASKS) },
                    onSeeAllCourses = { navigateToTab(ROUTE_COURSES) },
                    onSettingsClick = { navigateToTab(ROUTE_SETTINGS) },
                    onResourcesClick = {
                        navController.navigate(ROUTE_RESOURCES) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSpaces = { navigateToTab(ROUTE_SPACES) },
                    onOpenAssistant = { navigateToTab(ROUTE_ASSISTANT) },
                    onOpenCalendar = {
                        navController.navigate(ROUTE_CALENDAR) { launchSingleTop = true }
                    }
                )
            }

            composable(ROUTE_SPACES) {
                SpacesScreen(
                    onPlanTask = ::planTask,
                    onActivityClick = { activity -> openActivity(activity) },
                    onOpenAssistant = { navigateToTab(ROUTE_ASSISTANT) }
                )
            }

            composable(ROUTE_ASSISTANT) {
                AssistantScreen(
                    onOpenAula = { navigateToTab(ROUTE_HOME) },
                    requestedTask = requested.value,
                    onConsumed = { requested.value = null },
                    onOpenSpaces = { navigateToTab(ROUTE_SPACES) },
                    onOpenTask = { activity -> openActivity(activity) }
                )
            }

            composable(ROUTE_COURSES) {
                CoursesScreen(
                    onCourseClick = { courseId ->
                        navController.navigate("$ROUTE_COURSE/$courseId")
                    }
                )
            }

            composable(ROUTE_TASKS) {
                TasksScreen(
                    onActivityClick = { activity -> openActivity(activity) }
                )
            }

            composable(ROUTE_CALENDAR) {
                CalendarScreen(
                    onEventClick = { courseId, activityId ->
                        navController.navigate("$ROUTE_ACTIVITY/$courseId/$activityId")
                    }
                )
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onLogout = {
                        RepositoryProvider.logout()
                        navController.navigate(ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onOpenResources = {
                        navController.navigate(ROUTE_RESOURCES) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(ROUTE_RESOURCES) {
                ResourcesScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "$ROUTE_COURSE/{courseId}",
                arguments = listOf(
                    navArgument("courseId") { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments?.getString("courseId").orEmpty()
                CourseScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onActivityClick = { activityId ->
                        navController.navigate("$ROUTE_ACTIVITY/$courseId/$activityId")
                    }
                )
            }

            composable(
                route = "$ROUTE_ACTIVITY/{courseId}/{activityId}",
                arguments = listOf(
                    navArgument("courseId") { type = NavType.StringType },
                    navArgument("activityId") { type = NavType.IntType }
                )
            ) { entry ->
                val courseId = entry.arguments?.getString("courseId").orEmpty()
                val activityId = entry.arguments?.getInt("activityId") ?: 0
                ActivityScreen(
                    courseId = courseId,
                    activityId = activityId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
