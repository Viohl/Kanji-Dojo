package ua.syt0r.kanji.presentation.screen.main

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import ua.syt0r.kanji.presentation.common.LocalScreenIsActive
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import ua.syt0r.kanji.core.logger.Logger
import kotlin.reflect.KClass

@Composable
actual fun rememberMainNavigationState(
    startDestination: MainDestination?,
    onExit: (() -> Unit)?
): MainNavigationState {
    val navController = rememberNavController()
    return remember {
        AndroidMainNavigationState(
            navHostController = navController,
            configurations = defaultMainDestinations,
            defaultDestination = startDestination ?: MainDestination.Home,
            onExit = onExit
        )
    }
}


@Composable
actual fun MainNavigation(state: MainNavigationState) {
    state as AndroidMainNavigationState

    NavHost(
        navController = state.navHostController,
        startDestination = state.getRoute(state.defaultDestination::class),
        modifier = Modifier.fillMaxSize()
    ) {
        state.applyDestinations(this)
    }
}

@Immutable
private class AndroidMainNavigationState(
    val navHostController: NavHostController,
    val configurations: List<MainDestinationConfiguration<*>>,
    /** The first screen; its arguments, if it has any, are the route's defaults. */
    val defaultDestination: MainDestination,
    private val onExit: (() -> Unit)?
) : MainNavigationState {

    private val json: Json = getJsonWithSerializableDestinationsSupport()
    private val clazzToConfiguration = configurations.associateBy { it.clazz }
    private val routeToConfiguration = configurations.associateBy { getRoute(it.clazz) }

    private val _currentDestination = mutableStateOf<MainDestination?>(null)
    override val currentDestination: State<MainDestination?> = _currentDestination

    override fun navigateBack() {
        // A second tap while the previous screen is still animating in would pop that screen
        // too (and skip e.g. the practice screen's finish dialog). Only the screen that is
        // fully shown may be left.
        val isSettled = navHostController.currentBackStackEntry
            ?.lifecycle?.currentState == Lifecycle.State.RESUMED
        if (!isSettled) return
        // Leaving the first screen of a screen opened from another app goes back to that app
        if (onExit != null && navHostController.previousBackStackEntry == null) {
            onExit.invoke()
            return
        }
        navHostController.navigateUp()
    }

    override fun popUpToHome() {
        navHostController.popBackStack(
            route = getRoute(MainDestination.Home::class),
            inclusive = false
        )
    }

    override fun navigate(destination: MainDestination) {
        val route = getActualRoute(destination)
        navHostController.navigate(route)
    }

    override fun navigateToTop(destination: MainDestination) {
        val destinationRoute = getActualRoute(destination)
        val popUpToRoute = getRoute(destination::class)
        Logger.d("destinationRoute[$destinationRoute], popUpToRoute[$popUpToRoute]")
        navHostController.navigate(destinationRoute) {
            popUpTo(popUpToRoute) { inclusive = true }
        }
    }

    fun applyDestinations(builder: NavGraphBuilder) {
        configurations.forEach { builder.registerDestination(it) }
    }

    private fun getJsonWithSerializableDestinationsSupport(): Json {
        return Json {
            serializersModule = SerializersModule {
                polymorphic(MainDestination::class) {
                    configurations.forEach { it.subclassRegisterer.invoke(this) }
                }
            }
        }
    }

    private fun NavGraphBuilder.registerDestination(configuration: MainDestinationConfiguration<*>) {
        composable(
            route = getRoute(configuration.clazz),
            arguments = when (configuration) {
                is MainDestinationConfiguration.NoParams -> emptyList()
                is MainDestinationConfiguration.WithArguments -> listOf(
                    if (configuration.clazz == defaultDestination::class) {
                        startDestinationArgument()
                    } else {
                        serializedDestinationArgument
                    }
                )
            },
            content = { entry ->
                val destination = getDestination(entry)
                _currentDestination.value = destination
                // Resumed only while in front: not in the background, nor under another screen
                val lifecycleState = entry.lifecycle.currentStateFlow.collectAsState()
                val isActive = remember(entry) {
                    derivedStateOf { lifecycleState.value.isAtLeast(Lifecycle.State.RESUMED) }
                }
                CompositionLocalProvider(LocalScreenIsActive provides isActive) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        destination.Content(this@AndroidMainNavigationState)
                    }
                }
            }
        )
    }

    fun getRoute(clazz: KClass<out MainDestination>): String {
        val configuration = clazzToConfiguration.getValue(clazz)
        return when (configuration) {
            is MainDestinationConfiguration.NoParams -> clazz.simpleName!!
            is MainDestinationConfiguration.WithArguments -> "${clazz.simpleName}/{$DESTINATION_ARGUMENT_KEY}"
        }
    }

    /** Gives the start destination its arguments, as the start route can't carry them. */
    private fun startDestinationArgument() = navArgument(
        name = DESTINATION_ARGUMENT_KEY,
        builder = {
            type = NavType.StringType
            defaultValue = Uri.encode(
                json.encodeToString(PolymorphicSerializer(MainDestination::class), defaultDestination)
            )
        }
    )

    private fun getActualRoute(destination: MainDestination): String {
        val configuration = clazzToConfiguration.getValue(destination::class)
        if (configuration is MainDestinationConfiguration.NoParams)
            return destination::class.simpleName!!

        val uri = Uri.encode(
            json.encodeToString(PolymorphicSerializer(MainDestination::class), destination)
        )
        return "${destination::class.simpleName}/$uri"
    }

    private fun getDestination(entry: NavBackStackEntry): MainDestination {
        val route = entry.destination.route ?: getRoute(defaultDestination::class)
        val configuration = routeToConfiguration.getValue(route)

        if (configuration is MainDestinationConfiguration.NoParams) {
            return configuration.instance
        }

        val serializedDestination = Uri.decode(
            entry.arguments!!.getString(DESTINATION_ARGUMENT_KEY)!!
        )
        return json.decodeFromString<MainDestination>(serializedDestination)
    }

    companion object {
        private const val DESTINATION_ARGUMENT_KEY = "arg"

        private val serializedDestinationArgument = navArgument(
            name = DESTINATION_ARGUMENT_KEY,
            builder = { type = NavType.StringType }
        )
    }

}