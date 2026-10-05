package app.rainisland.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.rainisland.launcher.LauncherMessage
import app.rainisland.launcher.LauncherViewModel
import app.rainisland.launcher.R
import app.rainisland.launcher.appsForDrawer
import app.rainisland.launcher.dockedApps
import app.rainisland.launcher.motion.MotionTokens
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(model: LauncherViewModel) {
    val installed by model.apps.collectAsStateWithLifecycle()
    val loading by model.loading.collectAsStateWithLifecycle()
    val query by model.query.collectAsStateWithLifecycle()
    val dockKeys by model.dockKeys.collectAsStateWithLifecycle()
    val drawerOpen by model.drawerOpen.collectAsStateWithLifecycle()
    val focusSearch by model.focusSearch.collectAsStateWithLifecycle()
    val ownPackage = LocalContext.current.packageName
    val entries = installed.map { it.entry }
    val visibleKeys = appsForDrawer(entries, query, ownPackage).map { it.key }.toSet()
    val byKey = installed.associateBy { it.entry.key }
    val visibleInstalled = installed.filter { it.entry.key in visibleKeys }
    val dock = dockedApps(entries, dockKeys).mapNotNull { byKey[it.key] }

    val snackbarHostState = remember { SnackbarHostState() }
    val pinned = stringResource(R.string.pinned)
    val unpinned = stringResource(R.string.unpinned)
    val dockFull = stringResource(R.string.dock_full)
    val couldNotOpen = stringResource(R.string.could_not_open)
    LaunchedEffect(model) {
        model.messages.collect { message ->
            val text = when (message) {
                LauncherMessage.Pinned -> pinned
                LauncherMessage.Unpinned -> unpinned
                LauncherMessage.DockFull -> dockFull
                LauncherMessage.CouldNotOpen -> couldNotOpen
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    BackHandler(enabled = drawerOpen) { model.closeDrawer() }

    val progress by animateFloatAsState(
        targetValue = if (drawerOpen) 1f else 0f,
        animationSpec = tween(MotionTokens.DrawerTravelMs, easing = MotionTokens.TravelEasing),
        label = "drawerTravel",
    )
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(drawerOpen, focusSearch) {
        if (drawerOpen && focusSearch) {
            delay(MotionTokens.DrawerTravelMs.toLong())
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val travelPx = with(density) { configuration.screenHeightDp.dp.toPx() }

    Box(Modifier.fillMaxSize()) {
        WallpaperScrim(Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .homeGestures(
                    onSwipeUp = { model.openDrawer(search = false) },
                    onDoubleTap = { model.openDrawer(search = true) },
                ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Clock(Modifier.padding(horizontal = 28.dp, vertical = 28.dp))
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SearchBarButton(onClick = { model.openDrawer(search = true) })
                DockRow(dock = dock, onOpen = model::openApp)
            }
        }
        if (progress > 0f || drawerOpen) {
            AppDrawer(
                apps = visibleInstalled,
                loading = loading && installed.isEmpty(),
                query = query,
                onQueryChange = model::onQueryChange,
                focusRequester = focusRequester,
                onOpen = model::openApp,
                onTogglePin = model::togglePin,
                onClose = model::closeDrawer,
                modifier = Modifier.offset {
                    IntOffset(0, ((1f - progress) * travelPx).roundToInt())
                },
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun WallpaperScrim(modifier: Modifier = Modifier) {
    Box(
        modifier.background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.45f),
                0.28f to Color.Transparent,
                0.62f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.62f),
            ),
        ),
    )
}

@Composable
private fun Clock(modifier: Modifier = Modifier) {
    val now = rememberMinuteClock()
    val context = LocalContext.current
    val time = remember {
        val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    }
    val date = remember {
        DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
    }
    Column(modifier) {
        Text(
            text = now.format(time),
            color = Color.White,
            fontSize = 64.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 68.sp,
        )
        Text(
            text = now.format(date),
            color = Color.White.copy(alpha = 0.86f),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun rememberMinuteClock(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = LocalDateTime.now()
            now = current
            val nextMinute = current.plusMinutes(1).withSecond(0).withNano(0)
            val waitMs = java.time.Duration.between(current, nextMinute).toMillis().coerceAtLeast(1_000)
            delay(waitMs)
        }
    }
    return now
}

@Composable
private fun DockRow(
    dock: List<app.rainisland.launcher.InstalledApp>,
    onOpen: (app.rainisland.launcher.AppEntry) -> Unit,
) {
    if (dock.isEmpty()) {
        Text(
            text = stringResource(R.string.dock_hint),
            modifier = Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dock.forEach { app ->
                AppCell(
                    label = app.entry.label,
                    icon = app.icon,
                    showLabel = false,
                    onClick = { onOpen(app.entry) },
                )
            }
        }
    }
}
