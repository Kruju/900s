package app.ninehundreds.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ninehundreds.BuildConfig
import app.ninehundreds.MainViewModel
import app.ninehundreds.alarm.AlertChannel
import app.ninehundreds.session.SessionStatus
import app.ninehundreds.settings.AlertMode
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.util.totalsOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Page { HOME, HISTORY, SETTINGS }

/**
 * Picks the screen. An active session always wins: RUNNING/PAUSED -> Timer,
 * FINISHED -> Time's up, and the Log form on top when asked for.
 */
@Composable
fun AppRoot(vm: MainViewModel) {
    val session by vm.session.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val showLog by vm.showLog.collectAsStateWithLifecycle()
    val system by vm.system.collectAsStateWithLifecycle()
    val counterProjectId by vm.counterProjectId.collectAsStateWithLifecycle()

    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val c = Nine.colors

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> vm.onNotificationPermissionResult(granted) }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            val result = snackbar.showSnackbar(msg.text, msg.actionLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) msg.onAction?.invoke()
        }
    }

    val exportCsv: () -> Unit = {
        scope.launch {
            val intent = vm.exportCsv()
            if (intent != null) context.safeStart(intent)
        }
    }
    val fixNotifications: () -> Unit = {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.safeStart(
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }
    }

    val showLogScreen = showLog && session.isActive
    val background = when {
        showLogScreen -> c.lavender
        session.status == SessionStatus.FINISHED -> c.peach
        else -> c.background
    }

    BackHandler(enabled = showLogScreen) { vm.closeLog() }
    BackHandler(enabled = !session.isActive && page != Page.HOME) { page = Page.HOME }

    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        when {
            showLogScreen -> LogScreen(
                session = session,
                now = now,
                entries = entries,
                projects = projects,
                onSave = vm::save,
                onBack = vm::closeLog,
            )
            session.status == SessionStatus.FINISHED -> TimesUpScreen(
                session = session,
                keepGoingMillis = vm.keepGoingMillis(),
                onLog = vm::openLog,
                onKeepGoing = vm::keepGoing,
                onSilence = vm::silence,
                onDiscard = vm::discard,
            )
            session.isActive -> TimerScreen(
                session = session,
                now = now,
                alertLabel = alertLabel(settings.alert),
                onPause = vm::pause,
                onResume = vm::resume,
                onFinishNow = vm::finishNow,
                onDiscard = vm::discard,
                onCountdownDone = vm::onCountdownDone,
            )
            page == Page.HISTORY -> HistoryScreen(
                entries = entries,
                projects = projects,
                onBack = { page = Page.HOME },
                onExport = exportCsv,
                onAdd = vm::addManual,
                onUpdate = vm::updateEntry,
                onDelete = vm::deleteEntry,
            )
            page == Page.SETTINGS -> SettingsScreen(
                settings = settings,
                system = system,
                versionName = BuildConfig.VERSION_NAME,
                onUpdate = vm::updateSettings,
                onFixNotifications = fixNotifications,
                onFixBattery = {
                    context.safeStart(
                        Intent(
                            AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
                onChangeSound = {
                    context.safeStart(
                        Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                            .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, AlertChannel.forSettings(settings).id),
                    )
                },
                onExport = exportCsv,
                onBack = { page = Page.HOME },
            )
            else -> HomeScreen(
                totals = totalsOf(entries, counterProjectId, now),
                unit = settings.counterUnit,
                onUnit = { unit -> vm.updateSettings { it.copy(counterUnit = unit) } },
                projects = projects,
                counterProjectId = counterProjectId,
                onCounterProject = vm::setCounterProject,
                blockMinutes = settings.blockMinutes,
                onBlockMinutes = vm::setBlockMinutes,
                notificationsOff = !system.notificationsOn,
                onFixNotifications = fixNotifications,
                onStart = { task ->
                    if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    vm.start(task)
                },
                onHistory = { page = Page.HISTORY },
                onSettings = { page = Page.SETTINGS },
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

/** The current time, refreshed 4 times a second (enough for a smooth countdown). */
@Composable
fun rememberNow(intervalMillis: Long = 250L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMillis) {
        while (true) {
            now = System.currentTimeMillis()
            delay(intervalMillis)
        }
    }
    return now
}

private fun alertLabel(mode: AlertMode): String = when (mode) {
    AlertMode.RING -> "Ring"
    AlertMode.VIBRATE -> "Vibrate"
    AlertMode.BOTH -> "Ring + vibrate"
    AlertMode.SILENT -> "Silent"
}

private fun Context.safeStart(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Some phones lack a settings page; nothing useful to do.
    }
}
