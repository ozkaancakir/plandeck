package com.ozkancakir.plandeck.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.ozkancakir.plandeck.AppContainer
import com.ozkancakir.plandeck.BuildConfig
import com.ozkancakir.plandeck.domain.RoomRepository
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.ui.create.CreateRoomScreen
import com.ozkancakir.plandeck.ui.create.CreateRoomViewModel
import com.ozkancakir.plandeck.ui.home.HomeScreen
import com.ozkancakir.plandeck.ui.home.HomeViewModel
import com.ozkancakir.plandeck.ui.join.JoinRoomScreen
import com.ozkancakir.plandeck.ui.join.JoinRoomViewModel
import com.ozkancakir.plandeck.ui.room.RoomScreen
import com.ozkancakir.plandeck.ui.room.RoomUiState
import com.ozkancakir.plandeck.ui.room.RoomViewModel
import com.ozkancakir.plandeck.ui.settings.AppLanguage
import com.ozkancakir.plandeck.ui.settings.SettingsScreen
import com.ozkancakir.plandeck.ui.summary.SummaryScreen
import com.ozkancakir.plandeck.ui.summary.SummaryViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// Not private: the serializer of a route is looked up with reflection, which fails for private objects.

@Serializable
internal data object HomeRoute

@Serializable
internal data object CreateRoute

@Serializable
internal data object JoinRoute

@Serializable
internal data class RoomRoute(val code: String)

@Serializable
internal data class SummaryRoute(val sessionId: Long)

@Serializable
internal data object SettingsRoute

/** The start screen only leads to rooms if there is a server. */
private fun AppContainer.requireRooms(): RoomRepository = checkNotNull(rooms) { "This build has no server" }

@Composable
fun AppNavHost(
    container: AppContainer,
    settings: Settings,
    navController: NavHostController = rememberNavController()
) {
    // A quick double tap must not open the same screen twice.
    fun open(route: Any) = navController.navigate(route) { launchSingleTop = true }

    /** Opens a room, or a summary, without keeping the finished screens on the back stack. */
    fun openFromHome(route: Any) = navController.navigate(route) { popUpTo<HomeRoute>() }
    fun backToHome() {
        navController.popBackStack<HomeRoute>(inclusive = false)
    }

    NavHost(navController, startDestination = HomeRoute) {
        composable<HomeRoute> {
            val viewModel = viewModel { HomeViewModel(container.rooms != null, container.history) }
            val state by viewModel.state.collectAsStateWithLifecycle()
            HomeScreen(
                state = state,
                onCreate = { open(CreateRoute) },
                onJoin = { open(JoinRoute) },
                onOpenSession = { open(SummaryRoute(it)) },
                onOpenSettings = { open(SettingsRoute) }
            )
        }
        composable<CreateRoute> {
            val viewModel = viewModel {
                CreateRoomViewModel(container.requireRooms(), container.settings, createSavedStateHandle())
            }
            LaunchedEffect(viewModel.createdCode) {
                viewModel.createdCode?.let {
                    openFromHome(RoomRoute(it))
                    viewModel.onNavigated()
                }
            }
            CreateRoomScreen(
                form = viewModel.form,
                isBusy = viewModel.isBusy,
                failure = viewModel.failure,
                onEdit = viewModel::edit,
                onAddStories = viewModel::addStories,
                onRemoveStory = viewModel::removeStory,
                onSubmit = viewModel::submit,
                onBack = ::backToHome
            )
        }
        composable<JoinRoute> {
            val viewModel = viewModel {
                JoinRoomViewModel(container.requireRooms(), container.settings, createSavedStateHandle())
            }
            LaunchedEffect(viewModel.joinedCode) {
                viewModel.joinedCode?.let {
                    openFromHome(RoomRoute(it))
                    viewModel.onNavigated()
                }
            }
            JoinRoomScreen(
                form = viewModel.form,
                isBusy = viewModel.isBusy,
                failure = viewModel.failure,
                onEdit = viewModel::edit,
                onSubmit = viewModel::submit,
                onBack = ::backToHome
            )
        }
        composable<RoomRoute> { entry ->
            val code = entry.toRoute<RoomRoute>().code
            val viewModel = viewModel {
                RoomViewModel(
                    code = code,
                    rooms = container.requireRooms(),
                    history = container.history,
                    savedState = createSavedStateHandle(),
                    now = System::currentTimeMillis
                )
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(state) {
                val finished = state as? RoomUiState.Finished ?: return@LaunchedEffect
                if (finished.sessionId == null) backToHome() else openFromHome(SummaryRoute(finished.sessionId))
            }
            RoomScreen(state, actions = viewModel, onBackToStart = ::backToHome)
        }
        composable<SummaryRoute> { entry ->
            val sessionId = entry.toRoute<SummaryRoute>().sessionId
            val viewModel = viewModel { SummaryViewModel(sessionId, container.history) }
            val session by viewModel.session.collectAsStateWithLifecycle()
            SummaryScreen(session, onDelete = { viewModel.delete(::backToHome) }, onDone = ::backToHome)
        }
        composable<SettingsRoute> {
            val scope = rememberCoroutineScope()
            SettingsScreen(
                themeMode = settings.themeMode,
                language = AppLanguage.current(),
                version = BuildConfig.VERSION_NAME,
                onThemeMode = { scope.launch { container.settings.setThemeMode(it) } },
                onLanguage = AppLanguage::apply,
                onBack = ::backToHome
            )
        }
    }
}
