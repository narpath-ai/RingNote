package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.alarm.AlarmTimeCalculator
import com.example.data.ReminderEntity
import com.example.ui.ReminderFilter
import com.example.ui.RemindersUiState
import com.example.ui.components.NextAlarmHeroCard
import com.example.ui.components.PermissionNoticeBanner
import com.example.ui.components.ReminderCard

@Composable
fun RemindersHomeScreen(
    uiState: RemindersUiState,
    hasNotificationPermission: Boolean,
    hasExactAlarmPermission: Boolean,
    snackbarHostState: SnackbarHostState,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onSelectFilter: (ReminderFilter) -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onToggleReminder: (ReminderEntity, Boolean) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onTestAlarm: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddReminder,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.action_new_reminder),
                        style = MaterialTheme.typography.titleSmall,
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier.testTag("add_reminder_fab"),
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isExpanded = maxWidth >= 800.dp

            if (isExpanded) {
                // Canonical 2-pane adaptive layout for tablets & wide foldables
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ClockHeader(
                            nowMillis = uiState.nowMillis,
                            onTestAlarm = onTestAlarm,
                        )
                        PermissionStack(
                            hasNotificationPermission = hasNotificationPermission,
                            hasExactAlarmPermission = hasExactAlarmPermission,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onRequestExactAlarmPermission = onRequestExactAlarmPermission,
                        )
                        NextAlarmHeroCard(
                            nextAlarm = uiState.nextAlarm,
                            nowMillis = uiState.nowMillis,
                            onClickAlarm = onEditReminder,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                    ) {
                        FilterTabRow(
                            selectedFilter = uiState.filter,
                            upcomingCount = uiState.upcomingCount,
                            doneCount = uiState.doneCount,
                            allCount = uiState.allReminders.size,
                            onSelectFilter = onSelectFilter,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        RemindersListContent(
                            uiState = uiState,
                            onEditReminder = onEditReminder,
                            onToggleReminder = onToggleReminder,
                            onDeleteReminder = onDeleteReminder,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                // Compact / phone portrait layout
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 12.dp,
                            bottom = 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "header") {
                            ClockHeader(
                                nowMillis = uiState.nowMillis,
                                onTestAlarm = onTestAlarm,
                            )
                        }

                        if (!hasNotificationPermission || !hasExactAlarmPermission) {
                            item(key = "permissions") {
                                PermissionStack(
                                    hasNotificationPermission = hasNotificationPermission,
                                    hasExactAlarmPermission = hasExactAlarmPermission,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onRequestExactAlarmPermission = onRequestExactAlarmPermission,
                                )
                            }
                        }

                        item(key = "hero") {
                            NextAlarmHeroCard(
                                nextAlarm = uiState.nextAlarm,
                                nowMillis = uiState.nowMillis,
                                onClickAlarm = onEditReminder,
                            )
                        }

                        item(key = "filters") {
                            FilterTabRow(
                                selectedFilter = uiState.filter,
                                upcomingCount = uiState.upcomingCount,
                                doneCount = uiState.doneCount,
                                allCount = uiState.allReminders.size,
                                onSelectFilter = onSelectFilter,
                            )
                        }

                        if (uiState.filteredReminders.isEmpty() && !uiState.isLoading) {
                            item(key = "empty") {
                                EmptyRemindersState(filter = uiState.filter)
                            }
                        } else {
                            items(
                                items = uiState.filteredReminders,
                                key = { it.id },
                            ) { reminder ->
                                ReminderCard(
                                    reminder = reminder,
                                    nowMillis = uiState.nowMillis,
                                    onClick = { onEditReminder(reminder) },
                                    onToggle = { enabled -> onToggleReminder(reminder, enabled) },
                                    onDelete = { onDeleteReminder(reminder) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockHeader(
    nowMillis: Long,
    onTestAlarm: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = AlarmTimeCalculator.formatTimeWithSeconds(nowMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = AlarmTimeCalculator.formatHeaderDate(nowMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            IconButton(
                onClick = onTestAlarm,
                modifier = Modifier.testTag("test_alarm_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = stringResource(R.string.cd_test_alarm),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionStack(
    hasNotificationPermission: Boolean,
    hasExactAlarmPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimatedVisibility(
            visible = !hasNotificationPermission,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PermissionNoticeBanner(
                title = stringResource(R.string.perm_notifications_title),
                description = stringResource(R.string.perm_notifications_desc),
                isCritical = true,
                buttonLabel = stringResource(R.string.action_grant_permission),
                onAction = onRequestNotificationPermission,
                testTag = "permission_notifications_banner",
            )
        }
        AnimatedVisibility(
            visible = !hasExactAlarmPermission,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PermissionNoticeBanner(
                title = stringResource(R.string.perm_exact_alarm_title),
                description = stringResource(R.string.perm_exact_alarm_desc),
                isCritical = false,
                buttonLabel = stringResource(R.string.action_grant_permission),
                onAction = onRequestExactAlarmPermission,
                testTag = "permission_exact_alarm_banner",
            )
        }
    }
}

@Composable
private fun FilterTabRow(
    selectedFilter: ReminderFilter,
    upcomingCount: Int,
    doneCount: Int,
    allCount: Int,
    onSelectFilter: (ReminderFilter) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val entries = listOf(
            ReminderFilter.UPCOMING to upcomingCount,
            ReminderFilter.DONE to doneCount,
            ReminderFilter.ALL to allCount,
        )
        entries.forEach { (filter, count) ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = {
                    Text(
                        text = "${filter.label} ($count)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == filter,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.testTag("filter_tab_${filter.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun RemindersListContent(
    uiState: RemindersUiState,
    onEditReminder: (ReminderEntity) -> Unit,
    onToggleReminder: (ReminderEntity, Boolean) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.filteredReminders.isEmpty() && !uiState.isLoading) {
        EmptyRemindersState(
            filter = uiState.filter,
            modifier = modifier,
        )
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = uiState.filteredReminders,
                key = { it.id },
            ) { reminder ->
                ReminderCard(
                    reminder = reminder,
                    nowMillis = uiState.nowMillis,
                    onClick = { onEditReminder(reminder) },
                    onToggle = { enabled -> onToggleReminder(reminder, enabled) },
                    onDelete = { onDeleteReminder(reminder) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun EmptyRemindersState(
    filter: ReminderFilter,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (filter == ReminderFilter.DONE) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.TaskAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.empty_done_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_done_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_empty_reminders)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_empty_reminders,
                contentDescription = stringResource(R.string.empty_illustration_desc),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(24.dp)),
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
