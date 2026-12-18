package app.nimbo.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.nimbo.data.Perms
import app.nimbo.ui.screens.CloudScreen
import app.nimbo.ui.screens.FoldersScreen
import app.nimbo.ui.screens.PhotosScreen
import app.nimbo.ui.screens.PermissionScreen
import app.nimbo.ui.screens.SettingsScreen
import app.nimbo.ui.screens.ViewerScreen
import app.nimbo.ui.theme.NimboTheme
import app.nimbo.ui.theme.isDark

private val TAB_ROUTES = setOf("photos", "cloud", "settings")

@Composable
fun NimboRoot(vm: MainViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    NimboTheme(themeMode = settings.themeMode) {
        val dark = isDark(settings.themeMode)
        val context = LocalContext.current
        val activity = context as ComponentActivity
        DisposableEffect(dark) {
            activity.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT
                ) { dark },
                navigationBarStyle = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT
                ) { dark }
            )
            onDispose { }
        }

        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onPermissionChanged() }
        val hasPerm by vm.hasPermission.collectAsStateWithLifecycle()
        val permLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { vm.onPermissionChanged() }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!hasPerm) {
                PermissionScreen(onRequest = { permLauncher.launch(Perms.required()) })
            } else {
                AppContent(vm)
            }
        }
    }
}

@Composable
private fun AppContent(vm: MainViewModel) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in TAB_ROUTES

    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            snackbar.showSnackbar(context.getString(m.res, *m.args.toTypedArray()))
        }
    }

    val goTab: (String) -> Unit = { r ->
        nav.navigate(r) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openSettings: () -> Unit = { goTab("settings") }
    val openViewer: () -> Unit = { nav.navigate("viewer") { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }

    // Deslizar para o lado troca de aba (só nas telas com a barra de navegação)
    val tabOrder = listOf("photos", "cloud", "settings")
    val swipeTabs = Modifier.pointerInput(route) {
        if (route !in TAB_ROUTES) return@pointerInput
        val threshold = 96.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var dx = 0f
            var dy = 0f
            var abort = false
            do {
                val ev = awaitPointerEvent(PointerEventPass.Final)
                if (ev.changes.size > 1) abort = true
                val c = ev.changes.firstOrNull { it.id == down.id }
                if (c != null) {
                    val d = c.position - c.previousPosition
                    // se alguém (ex.: a rolagem) consumiu o movimento, não é um deslize de aba
                    if (d != Offset.Zero && c.isConsumed) abort = true
                    dx += d.x
                    dy += d.y
                }
            } while (!abort && ev.changes.any { it.pressed })
            if (!abort && kotlin.math.abs(dx) > threshold && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 2f) {
                val i = tabOrder.indexOf(route)
                val next = if (dx < 0) i + 1 else i - 1
                if (i >= 0 && next in tabOrder.indices) goTab(tabOrder[next])
            }
        }
    }

    Box(Modifier.fillMaxSize().then(swipeTabs)) {
        NavHost(
            navController = nav,
            startDestination = "cloud",
            enterTransition = { fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(160)) },
            popExitTransition = { fadeOut(tween(120)) }
        ) {
            composable("photos") {
                PhotosScreen(vm, openViewer, openSettings, goTab)
            }
            composable("cloud") {
                CloudScreen(
                    vm,
                    onOpenViewer = openViewer,
                    onOpenSettings = openSettings,
                    onTab = goTab
                )
            }
            composable("viewer") { ViewerScreen(vm, back) }
            composable("settings") {
                SettingsScreen(
                    vm,
                    onOpenFolders = { nav.navigate("folders") { launchSingleTop = true } },
                    onTab = goTab
                )
            }
            composable("folders") { FoldersScreen(vm, back) }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showBar) 96.dp else 0.dp)
        )
    }
}
