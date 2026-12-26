package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmTimeCalculator
import com.example.data.ReminderEntity
import com.example.data.ReminderRepository
import com.example.data.RepeatType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReminderFilter(val label: String) {
    UPCOMING("Upcoming"),
    DONE("Done"),
    ALL("All"),
}

sealed interface UiEvent {
    data class ShowMessage(val text: String, val undoReminder: ReminderEntity? = null) : UiEvent
    data class OpenEditorForPastReminder(val reminder: ReminderEntity) : UiEvent
}

data class RemindersUiState(
    val isLoading: Boolean = true,
    val nowMillis: Long = System.currentTimeMillis(),
    val filter: ReminderFilter = ReminderFilter.UPCOMING,
    val allReminders: List<ReminderEntity> = emptyList(),
    val filteredReminders: List<ReminderEntity> = emptyList(),
    val nextAlarm: ReminderEntity? = null,
    val upcomingCount: Int = 0,
    val doneCount: Int = 0,
    val editingReminder: ReminderEntity? = null,
    val isEditorOpen: Boolean = false,
)

class RemindersViewModel(
    private val repository: ReminderRepository,
    private val alarmScheduler: AlarmScheduler,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(ReminderFilter.UPCOMING)
    private val editorState = MutableStateFlow<Pair<Boolean, ReminderEntity?>>(false to null)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private val clockFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<RemindersUiState> = combine(
        repository.allReminders,
        selectedFilter,
        editorState,
        clockFlow,
    ) { reminders, filter, editor, now ->
        val upcoming = reminders
            .filter { !it.isCompleted }
            .sortedWith(
                compareByDescending<ReminderEntity> { it.isEnabled }
                    .thenBy { it.triggerAtMillis },
            )
        val done = reminders
            .filter { it.isCompleted }
            .sortedByDescending { it.lastTriggeredMillis ?: it.triggerAtMillis }

        val nextArmed = reminders
            .filter { it.isEnabled && !it.isCompleted && it.triggerAtMillis >= now - 60_000L }
            .minByOrNull { it.triggerAtMillis }

        val filtered = when (filter) {
            ReminderFilter.UPCOMING -> upcoming
            ReminderFilter.DONE -> done
            ReminderFilter.ALL -> upcoming + done
        }

        RemindersUiState(
            isLoading = false,
            nowMillis = now,
            filter = filter,
            allReminders = reminders,
            filteredReminders = filtered,
            nextAlarm = nextArmed,
            upcomingCount = upcoming.size,
            doneCount = done.size,
            isEditorOpen = editor.first,
            editingReminder = editor.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RemindersUiState(),
    )

    fun selectFilter(filter: ReminderFilter) {
        selectedFilter.value = filter
    }

    fun openNewEditor() {
        editorState.value = true to null
    }

    fun openEditEditor(reminder: ReminderEntity) {
        editorState.value = true to reminder
    }

    fun closeEditor() {
        editorState.value = false to null
    }

    fun saveReminder(
        existingId: Long,
        title: String,
        notes: String,
        triggerAtMillis: Long,
        repeatType: RepeatType,
        vibrate: Boolean,
        snoozeMinutes: Int,
        soundLabel: String,
        ringtoneUri: String,
    ) {
        val entity = ReminderEntity(
            id = existingId,
            title = title.trim(),
            notes = notes.trim(),
            triggerAtMillis = triggerAtMillis,
            isEnabled = true,
            isCompleted = false,
            repeatType = repeatType.storageValue,
            vibrate = vibrate,
            snoozeMinutes = snoozeMinutes,
            soundLabel = soundLabel,
            ringtoneUri = ringtoneUri,
        )
        viewModelScope.launch {
            repository.saveAndSchedule(entity)
            closeEditor()
            val formatted = "${AlarmTimeCalculator.formatRelativeDate(triggerAtMillis)}, ${AlarmTimeCalculator.formatTime(triggerAtMillis)}"
            _events.emit(UiEvent.ShowMessage("Alarm set for $formatted"))
        }
    }

    fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        viewModelScope.launch {
            val ok = repository.setEnabled(reminder, enabled)
            if (!ok) {
                _events.emit(UiEvent.ShowMessage("Pick a future date & time to re-arm this alarm."))
                _events.emit(UiEvent.OpenEditorForPastReminder(reminder))
            } else if (enabled) {
                val formatted = AlarmTimeCalculator.formatTime(reminder.triggerAtMillis)
                _events.emit(UiEvent.ShowMessage("Alarm armed for $formatted"))
            } else {
                _events.emit(UiEvent.ShowMessage("Alarm turned off"))
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.deleteReminder(reminder.id)
            if (editorState.value.second?.id == reminder.id) {
                closeEditor()
            }
            _events.emit(
                UiEvent.ShowMessage(
                    text = "Deleted \"${reminder.title}\"",
                    undoReminder = reminder,
                ),
            )
        }
    }

    fun undoDelete(reminder: ReminderEntity) {
        viewModelScope.launch {
            repository.restoreReminder(reminder)
            _events.emit(UiEvent.ShowMessage("Restored \"${reminder.title}\""))
        }
    }

    fun triggerTestAlarm(
        title: String = "Take Morning Medicine",
        notes: String = "Preview of how your scheduled alarm will ring and show your reminder name.",
        snoozeMinutes: Int = 5,
        vibrate: Boolean = true,
        ringtoneUri: String = "",
    ) {
        alarmScheduler.triggerImmediateTestAlarm(
            title = title,
            notes = notes,
            snoozeMinutes = snoozeMinutes,
            vibrate = vibrate,
            ringtoneUri = ringtoneUri,
        )
    }

    fun canScheduleExactAlarms(): Boolean = alarmScheduler.canScheduleExactAlarms()

    class Factory(
        private val repository: ReminderRepository,
        private val alarmScheduler: AlarmScheduler,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RemindersViewModel(repository, alarmScheduler) as T
        }
    }
}
