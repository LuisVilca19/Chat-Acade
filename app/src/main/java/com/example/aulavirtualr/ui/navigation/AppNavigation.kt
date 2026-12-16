package com.example.aulavirtualr.ui.navigation

import com.example.aulavirtualr.data.LoadTrace
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import android.net.Uri
import com.example.aulavirtualr.ui.components.LocalContent
import androidx.compose.ui.Modifier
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
import java.time.LocalDateTime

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

@Composable
fun AppNavigation(
    themeMode: String,
    onThemeModeChange: (String) -> Unit
) {
    val navController = rememberNavController()

    fun openScreen(route: String) {
        if (navController.currentDestination?.route == route) return
        if (route == ROUTE_ASSISTANT && navController.popBackStack(ROUTE_ASSISTANT, false)) return
        if (route == ROUTE_HOME) LoadTrace.start("courses")
        navController.navigate(route) { launchSingleTop = true }
    }

    val requested = remember { mutableStateOf<Activity?>(null) }
    fun planTask(task: Activity) {
        requested.value = task
        openScreen(ROUTE_ASSISTANT)
    }

    fun showDetail(courseId: String, id: Int, title: String = "", due: LocalDateTime? = null) {
        // El primer toque cambia el destino antes de consultar SIGEUN.
        if (navController.currentDestination?.route?.startsWith("$ROUTE_ACTIVITY/") == true) return
        LoadTrace.start("tap")
        LoadTrace.start("detail")
        val route = "$ROUTE_ACTIVITY/" + Uri.encode(courseId) + "/$id?title=" +
            Uri.encode(title) + "&due=" + Uri.encode(due?.toString().orEmpty())
        navController.navigate(route) { launchSingleTop = true }
    }

    fun openActivity(activity: Activity) {
        showDetail(activity.courseId, activity.id, activity.title,
            activity.dueDate.takeIf { activity.weekId <= 0 })
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_SPLASH,
            enterTransition = {
                fadeIn(tween(210)) + slideInHorizontally(tween(260)) { it / 9 }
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
                LocalContent(Modifier, true) {
                    HomeScreen(
                        onPlanTask = ::planTask,
                        onCourseClick = { courseId ->
                            navController.navigate("$ROUTE_COURSE/$courseId")
                        },
                        onTaskClick = { activity -> openActivity(activity) },
                        onSeeAllTasks = { openScreen(ROUTE_TASKS) },
                        onSeeAllCourses = { openScreen(ROUTE_COURSES) },
                        onSettingsClick = { openScreen(ROUTE_SETTINGS) },
                        onResourcesClick = {
                            navController.navigate(ROUTE_RESOURCES) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSpaces = { openScreen(ROUTE_SPACES) },
                        onOpenAssistant = { openScreen(ROUTE_ASSISTANT) },
                        onOpenCalendar = {
                            navController.navigate(ROUTE_CALENDAR) { launchSingleTop = true }
                        }
                    )
                }
            }

            composable(ROUTE_SPACES) {
                LocalContent(Modifier, true) {
                    SpacesScreen(
                        onBack = { navController.popBackStack() },
                        onPlanTask = ::planTask,
                        onActivityClick = { activity -> openActivity(activity) },
                        onOpenAssistant = { openScreen(ROUTE_ASSISTANT) }
                    )
                }
            }

            composable(ROUTE_ASSISTANT) {
                LocalContent(Modifier, false) {
                    AssistantScreen(
                        onOpenAula = { openScreen(ROUTE_HOME) },
                        onSettings = { openScreen(ROUTE_SETTINGS) },
                        onOpenCalendar = { openScreen(ROUTE_CALENDAR) },
                        requestedTask = requested.value,
                        onConsumed = { requested.value = null },
                        onOpenSpaces = { openScreen(ROUTE_SPACES) },
                        onOpenTask = { activity -> openActivity(activity) }
                    )
                }
            }

            composable(ROUTE_COURSES) {
                LocalContent(Modifier, true) {
                    CoursesScreen(
                        onBack = { navController.popBackStack() },
                        onCourseClick = { courseId ->
                            navController.navigate("$ROUTE_COURSE/$courseId")
                        }
                    )
                }
            }

            composable(ROUTE_TASKS) {
                LocalContent(Modifier, true) {
                    TasksScreen(
                        onBack = { navController.popBackStack() },
                        onActivityClick = { activity -> openActivity(activity) }
                    )
                }
            }

            composable(ROUTE_CALENDAR) {
                LocalContent(Modifier, true) {
                    CalendarScreen(
                        onBack = { navController.popBackStack() },
                        onEventClick = { event ->
                            showDetail(event.courseId, event.activityId, event.title, event.dueDate)
                        }
                    )
                }
            }

            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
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
                        showDetail(courseId, activityId)
                    }
                )
            }

            composable(
                route = "$ROUTE_ACTIVITY/{courseId}/{activityId}?title={title}&due={due}",
                arguments = listOf(
                    navArgument("courseId") { type = NavType.StringType },
                    navArgument("activityId") { type = NavType.IntType },
                    navArgument("title") { defaultValue = "" },
                    navArgument("due") { defaultValue = "" }
                )
            ) { entry ->
                val courseId = entry.arguments?.getString("courseId").orEmpty()
                val activityId = entry.arguments?.getInt("activityId") ?: 0
                ActivityScreen(
                    courseId = courseId,
                    activityId = activityId,
                    previewTitle = entry.arguments?.getString("title").orEmpty(),
                    resolveDue = entry.arguments?.getString("due").orEmpty(),
                    onBack = { if (navController.currentBackStackEntry == entry) {
                        LoadTrace.start("back")
                        navController.popBackStack()
                    } }
                )
            }
        }
    }
}
