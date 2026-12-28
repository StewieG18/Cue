package com.jhouanese.cue.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jhouanese.cue.CueApplication
import com.jhouanese.cue.ui.screens.AddTaskViewModel
import com.jhouanese.cue.ui.screens.CalendarScreen
import com.jhouanese.cue.ui.screens.CalendarViewModel
import com.jhouanese.cue.ui.screens.CategoriesScreen
import com.jhouanese.cue.ui.screens.CategoriesViewModel
import com.jhouanese.cue.ui.screens.HomeScreen
import com.jhouanese.cue.ui.screens.HomeViewModel
import com.jhouanese.cue.ui.screens.ReminderAccessScreen
import com.jhouanese.cue.ui.screens.SearchScreen
import com.jhouanese.cue.ui.screens.SearchViewModel
import com.jhouanese.cue.ui.screens.SettingsScreen
import com.jhouanese.cue.ui.screens.SettingsViewModel
import com.jhouanese.cue.ui.screens.TaskDetailsScreen
import com.jhouanese.cue.ui.screens.TaskDetailsViewModel
import com.jhouanese.cue.ui.screens.clockChanges
import com.jhouanese.cue.widget.WidgetIntents

@Composable
fun CueNavHost(
    application: CueApplication,
    notificationTaskId: Long?,
    widgetAction: String?,
    onLaunchHandled: () -> Unit,
) {
    val navController = rememberNavController()
    var addSheetOpen by rememberSaveable { mutableStateOf(false) }
    val repository = application.taskRepository
    val timeChanges = remember(application) { clockChanges(application) }
    val openTask: (Long) -> Unit = { taskId ->
        navController.navigate("task/$taskId") { launchSingleTop = true }
    }
    val goBack: () -> Unit = { navController.popBackStack() }
    NavHost(
        navController = navController,
        startDestination = "home",
        enterTransition = { fadeIn(tween(150)) },
        exitTransition = { fadeOut(tween(100)) },
    ) {
        composable("home") {
            val homeViewModel: HomeViewModel = viewModel { HomeViewModel(repository, timeChanges) }
            val addTaskViewModel: AddTaskViewModel = viewModel {
                AddTaskViewModel(
                    repository,
                    application.preferences,
                    application.settings,
                )
            }
            HomeScreen(
                viewModel = homeViewModel,
                addTaskViewModel = addTaskViewModel,
                addSheetOpen = addSheetOpen,
                onAddSheetChange = { addSheetOpen = it },
                onReminderAccess = {
                    navController.navigate("reminder_access") { launchSingleTop = true }
                },
                onManageCategories = {
                    navController.navigate("categories") { launchSingleTop = true }
                },
                onOpenCalendar = {
                    navController.navigate("calendar") { launchSingleTop = true }
                },
                onSearch = {
                    navController.navigate("search") { launchSingleTop = true }
                },
                onSettings = {
                    navController.navigate("settings") { launchSingleTop = true }
                },
                onOpenTask = openTask,
            )
        }
        composable("calendar") {
            val model: CalendarViewModel = viewModel {
                CalendarViewModel(repository, createSavedStateHandle(), timeChanges)
            }
            CalendarScreen(model, onBack = goBack, onOpenTask = openTask)
        }
        composable("search") {
            val model: SearchViewModel = viewModel { SearchViewModel(repository, createSavedStateHandle()) }
            SearchScreen(model, onBack = goBack, onOpenTask = openTask)
        }
        composable("settings") {
            val model: SettingsViewModel = viewModel { SettingsViewModel(application.settings, repository) }
            SettingsScreen(model, onBack = goBack)
        }
        composable("categories") {
            val categoriesViewModel: CategoriesViewModel = viewModel { CategoriesViewModel(repository) }
            CategoriesScreen(categoriesViewModel, onBack = goBack)
        }
        composable("reminder_access") {
            ReminderAccessScreen(
                scheduler = application.reminderScheduler,
                notifications = application.reminderNotifications,
                onBack = goBack,
            )
        }
        composable(
            route = "task/{taskId}",
            arguments = listOf(navArgument("taskId") { type = NavType.LongType }),
        ) { entry ->
            val taskId = checkNotNull(entry.arguments).getLong("taskId")
            val detailsViewModel: TaskDetailsViewModel = viewModel {
                TaskDetailsViewModel(repository, taskId, application.settings, createSavedStateHandle())
            }
            TaskDetailsScreen(detailsViewModel, onBack = goBack)
        }
    }

    LaunchedEffect(notificationTaskId, widgetAction) {
        if (notificationTaskId != null) {
            addSheetOpen = false
            navController.navigate("task/$notificationTaskId") {
                popUpTo("home")
                launchSingleTop = true
            }
            onLaunchHandled()
        } else if (widgetAction != null) {
            navController.popBackStack("home", inclusive = false)
            addSheetOpen = widgetAction == WidgetIntents.ADD
            onLaunchHandled()
        }
    }
}
