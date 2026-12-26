package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmTimeCalculator
import com.example.data.ReminderEntity
import com.example.data.RepeatType
import java.util.Calendar

private val QUICK_TITLES = listOf(
    "Take Medicine",
    "Team Meeting",
    "Drink Water",
    "Workout",
    "Pay Bill",
    "Call Family",
)

private val SNOOZE_OPTIONS = listOf(5, 10, 15, 30)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorScreen(
    existingReminder: ReminderEntity?,
    nowMillis: Long,
    onBack: () -> Unit,
    onSave: (
        existingId: Long,
        title: String,
        notes: String,
        triggerAtMillis: Long,
        repeatType: RepeatType,
        vibrate: Boolean,
        snoozeMinutes: Int,
        soundLabel: String,
        ringtoneUri: String,
    ) -> Unit,
    onDelete: (ReminderEntity) -> Unit,
    onPreviewRing: (title: String, notes: String, snoozeMinutes: Int, vibrate: Boolean, ringtoneUri: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val initialTrigger = remember(existingReminder) {
        existingReminder?.triggerAtMillis ?: AlarmTimeCalculator.addMinutesRounded(15)
    }
    val initialCal = remember(initialTrigger) {
        Calendar.getInstance().apply { timeInMillis = initialTrigger }
    }

    var title by remember(existingReminder) { mutableStateOf(existingReminder?.title.orEmpty()) }
    var notes by remember(existingReminder) { mutableStateOf(existingReminder?.notes.orEmpty()) }
    var year by remember(existingReminder) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var monthZeroBased by remember(existingReminder) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var dayOfMonth by remember(existingReminder) { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }
    var hourOfDay by remember(existingReminder) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember(existingReminder) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    var repeatType by remember(existingReminder) {
        mutableStateOf(existingReminder?.repeat ?: RepeatType.NONE)
    }
    var vibrate by remember(existingReminder) { mutableStateOf(existingReminder?.vibrate ?: true) }
    var snoozeMinutes by remember(existingReminder) { mutableIntStateOf(existingReminder?.snoozeMinutes ?: 5) }
    var soundLabel by remember(existingReminder) {
        mutableStateOf(existingReminder?.soundLabel ?: context.getString(R.string.label_default_alarm_sound))
    }
    var ringtoneUri by remember(existingReminder) { mutableStateOf(existingReminder?.ringtoneUri.orEmpty()) }

    var showTitleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedTriggerMillis = remember(year, monthZeroBased, dayOfMonth, hourOfDay, minute) {
        AlarmTimeCalculator.buildTriggerMillis(year, monthZeroBased, dayOfMonth, hourOfDay, minute)
    }
    val isFuture = AlarmTimeCalculator.isInFuture(selectedTriggerMillis, nowMillis)

    // Keep state synced when applying a quick delay or calendar millis
    fun applyTriggerMillis(millis: Long) {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        year = cal.get(Calendar.YEAR)
        monthZeroBased = cal.get(Calendar.MONTH)
        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        minute = cal.get(Calendar.MINUTE)
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                ringtoneUri = pickedUri.toString()
                val ringtone = RingtoneManager.getRingtone(context, pickedUri)
                soundLabel = ringtone?.getTitle(context)?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.label_default_alarm_sound)
            } else {
                ringtoneUri = ""
                soundLabel = context.getString(R.string.label_default_alarm_sound)
            }
        }
    }

    LaunchedEffect(title) {
        if (showTitleError && title.isNotBlank()) showTitleError = false
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existingReminder == null) {
                            stringResource(R.string.dialog_title_new)
                        } else {
                            stringResource(R.string.dialog_title_edit)
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (existingReminder != null) {
                        IconButton(
                            onClick = { onDelete(existingReminder) },
                            modifier = Modifier.testTag("editor_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_reminder),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 4.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                showTitleError = true
                                return@Button
                            }
                            if (!isFuture) {
                                return@Button
                            }
                            onSave(
                                existingReminder?.id ?: 0L,
                                title,
                                notes,
                                selectedTriggerMillis,
                                repeatType,
                                vibrate,
                                snoozeMinutes,
                                soundLabel,
                                ringtoneUri,
                            )
                        },
                        enabled = isFuture,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .height(56.dp)
                            .testTag("save_reminder_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlarmAdd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val baseLabel = if (existingReminder == null) {
                            stringResource(R.string.action_save_alarm)
                        } else {
                            stringResource(R.string.action_update_alarm)
                        }
                        val buttonText = if (isFuture) {
                            "$baseLabel · ${AlarmTimeCalculator.formatCountdown(selectedTriggerMillis, nowMillis)}"
                        } else {
                            baseLabel
                        }
                        Text(
                            text = buttonText,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 1. Reminder Name & Notes
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.label_reminder_name)) },
                        placeholder = { Text(stringResource(R.string.label_reminder_name_hint)) },
                        singleLine = true,
                        isError = showTitleError,
                        supportingText = if (showTitleError) {
                            { Text(stringResource(R.string.error_empty_title)) }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_title_input"),
                    )

                    if (existingReminder == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QUICK_TITLES.forEach { preset ->
                                FilterChip(
                                    selected = title == preset,
                                    onClick = { title = preset },
                                    label = { Text(preset) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.label_notes)) },
                        placeholder = { Text(stringResource(R.string.label_notes_hint)) },
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_notes_input"),
                    )
                }

                // 2. Date & Time Selectors
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Date Card
                        Surface(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_date_button"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.label_date),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = AlarmTimeCalculator.formatRelativeDate(selectedTriggerMillis, nowMillis),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = AlarmTimeCalculator.formatFullDate(selectedTriggerMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Time Card
                        Surface(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_time_button"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.label_time),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = AlarmTimeCalculator.formatTime(selectedTriggerMillis),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isFuture) {
                                        AlarmTimeCalculator.formatCountdown(selectedTriggerMillis, nowMillis)
                                    } else {
                                        "In the past"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isFuture) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                            }
                        }
                    }

                    // Quick delay pills so users can easily set exact alarms (even +1 min for instant verification!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.label_quick_delays),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        listOf(
                            "+1 min" to 1,
                            "+5 min" to 5,
                            "+15 min" to 15,
                            "+30 min" to 30,
                            "+1 hr" to 60,
                        ).forEach { (label, mins) ->
                            FilterChip(
                                selected = false,
                                onClick = { applyTriggerMillis(AlarmTimeCalculator.addMinutesRounded(mins)) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(50),
                            )
                        }
                    }

                    // Quick date shortcuts
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                        val tomorrowCal = Calendar.getInstance().apply {
                            timeInMillis = nowMillis
                            add(Calendar.DAY_OF_YEAR, 1)
                        }
                        val isToday = year == todayCal.get(Calendar.YEAR) &&
                            monthZeroBased == todayCal.get(Calendar.MONTH) &&
                            dayOfMonth == todayCal.get(Calendar.DAY_OF_MONTH)
                        val isTomorrow = year == tomorrowCal.get(Calendar.YEAR) &&
                            monthZeroBased == tomorrowCal.get(Calendar.MONTH) &&
                            dayOfMonth == tomorrowCal.get(Calendar.DAY_OF_MONTH)

                        FilterChip(
                            selected = isToday,
                            onClick = {
                                year = todayCal.get(Calendar.YEAR)
                                monthZeroBased = todayCal.get(Calendar.MONTH)
                                dayOfMonth = todayCal.get(Calendar.DAY_OF_MONTH)
                            },
                            label = { Text("Today") },
                            shape = RoundedCornerShape(50),
                        )
                        FilterChip(
                            selected = isTomorrow,
                            onClick = {
                                year = tomorrowCal.get(Calendar.YEAR)
                                monthZeroBased = tomorrowCal.get(Calendar.MONTH)
                                dayOfMonth = tomorrowCal.get(Calendar.DAY_OF_MONTH)
                            },
                            label = { Text("Tomorrow") },
                            shape = RoundedCornerShape(50),
                        )
                    }

                    AnimatedVisibility(visible = !isFuture) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.error_past_time),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        applyTriggerMillis(
                                            AlarmTimeCalculator.moveToTomorrow(selectedTriggerMillis, nowMillis),
                                        )
                                    },
                                ) {
                                    Text(stringResource(R.string.action_move_tomorrow))
                                }
                            }
                        }
                    }
                }

                // 3. Repeat
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.label_repeat),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RepeatType.entries.forEach { option ->
                            FilterChip(
                                selected = repeatType == option,
                                onClick = { repeatType = option },
                                label = { Text(option.label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                                modifier = Modifier.testTag("repeat_chip_${option.storageValue.lowercase()}"),
                            )
                        }
                    }
                }

                // 4. Ring Settings Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Alarm tone selector
                        Surface(
                            onClick = {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, context.getString(R.string.label_sound))
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    val existingUri = if (ringtoneUri.isNotBlank()) {
                                        runCatching { Uri.parse(ringtoneUri) }.getOrNull()
                                    } else {
                                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                                    }
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                                }
                                ringtoneLauncher.launch(intent)
                            },
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_sound_button"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.label_sound),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = soundLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Vibration toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.label_vibration),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = vibrate,
                                onCheckedChange = { vibrate = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.testTag("vibration_switch"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Snooze length
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.label_snooze_duration),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SNOOZE_OPTIONS.forEach { mins ->
                                    FilterChip(
                                        selected = snoozeMinutes == mins,
                                        onClick = { snoozeMinutes = mins },
                                        label = { Text("${mins}m") },
                                        shape = RoundedCornerShape(50),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Preview ringing screen with the actual title the user typed
                OutlinedButton(
                    onClick = {
                        onPreviewRing(
                            title.ifBlank { "Take Morning Medicine" },
                            notes,
                            snoozeMinutes,
                            vibrate,
                            ringtoneUri,
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("editor_preview_ring_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_preview_ring),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = AlarmTimeCalculator.localYmdToUtcDatePickerMillis(
                year = year,
                monthZeroBased = monthZeroBased,
                dayOfMonth = dayOfMonth,
            ),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val (pickedYear, pickedMonth, pickedDay) =
                                AlarmTimeCalculator.utcDatePickerMillisToLocalYmd(utcMillis)
                            year = pickedYear
                            monthZeroBased = pickedMonth
                            dayOfMonth = pickedDay
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = hourOfDay,
            initialMinute = minute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = stringResource(R.string.label_time),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        hourOfDay = timePickerState.hour
                        minute = timePickerState.minute
                        showTimePicker = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
