package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.RemindersViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.ReminderEditorScreen
import com.example.ui.screens.RemindersHomeScreen
import com.example.ui.theme.RingNoteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RemindersViewModel by viewModels {
        val app = application as RingNoteApplication
        RemindersViewModel.Factory(
            repository = app.repository,
            alarmScheduler = app.alarmScheduler,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RingNoteTheme {
                RingNoteRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RingNoteRoot(viewModel: RemindersViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission()) }
    var hasExactAlarmPermission by remember { mutableStateOf(viewModel.canScheduleExactAlarms()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    val exactAlarmSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        hasExactAlarmPermission = viewModel.canScheduleExactAlarms()
    }

    // Re-check permissions whenever user returns from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = checkNotificationPermission()
                hasExactAlarmPermission = viewModel.canScheduleExactAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Ask once gently on first launch for Android 13+ notification permission
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Collect one-shot UI events (snackbars, undo, past-alarm editor redirect)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = if (event.undoReminder != null) "Undo" else null,
                        duration = if (event.undoReminder != null) {
                            SnackbarDuration.Long
                        } else {
                            SnackbarDuration.Short
                        },
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoReminder != null) {
                        viewModel.undoDelete(event.undoReminder)
                    }
                }
                is UiEvent.OpenEditorForPastReminder -> {
                    viewModel.openEditEditor(event.reminder)
                }
            }
        }
    }

    val openExactAlarmSettings = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            runCatching { exactAlarmSettingsLauncher.launch(intent) }
        }
    }

    AnimatedContent(
        targetState = uiState.isEditorOpen,
        transitionSpec = {
            if (targetState) {
                (slideInVertically { it / 6 } + fadeIn()) togetherWith fadeOut()
            } else {
                fadeIn() togetherWith (slideOutVertically { it / 6 } + fadeOut())
            }
        },
        label = "screen_transition",
    ) { editorOpen ->
        if (editorOpen) {
            ReminderEditorScreen(
                existingReminder = uiState.editingReminder,
                nowMillis = uiState.nowMillis,
                onBack = { viewModel.closeEditor() },
                onSave = { id, title, notes, triggerAt, repeat, vibrate, snooze, soundLabel, ringtoneUri ->
                    viewModel.saveReminder(
                        existingId = id,
                        title = title,
                        notes = notes,
                        triggerAtMillis = triggerAt,
                        repeatType = repeat,
                        vibrate = vibrate,
                        snoozeMinutes = snooze,
                        soundLabel = soundLabel,
                        ringtoneUri = ringtoneUri,
                    )
                },
                onDelete = { reminder -> viewModel.deleteReminder(reminder) },
                onPreviewRing = { title, notes, snooze, vibrate, ringtoneUri ->
                    viewModel.triggerTestAlarm(
                        title = title,
                        notes = notes,
                        snoozeMinutes = snooze,
                        vibrate = vibrate,
                        ringtoneUri = ringtoneUri,
                    )
                },
            )
        } else {
            RemindersHomeScreen(
                uiState = uiState,
                hasNotificationPermission = hasNotificationPermission,
                hasExactAlarmPermission = hasExactAlarmPermission,
                snackbarHostState = snackbarHostState,
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onRequestExactAlarmPermission = openExactAlarmSettings,
                onSelectFilter = { viewModel.selectFilter(it) },
                onAddReminder = { viewModel.openNewEditor() },
                onEditReminder = { viewModel.openEditEditor(it) },
                onToggleReminder = { reminder, enabled -> viewModel.toggleReminder(reminder, enabled) },
                onDeleteReminder = { viewModel.deleteReminder(it) },
                onTestAlarm = { viewModel.triggerTestAlarm() },
            )
        }
    }
}
