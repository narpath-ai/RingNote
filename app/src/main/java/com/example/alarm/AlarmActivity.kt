package com.example.alarm

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.CrispIvoryText
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.RingNoteTheme
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberBright
import com.example.ui.theme.SlateMutedText
import kotlinx.coroutines.delay

class AlarmActivity : ComponentActivity() {

    private var activePayload by mutableStateOf<ActiveAlarmPayload?>(null)

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AlarmConstants.ACTION_ALARM_STOPPED) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()

        val fallbackTitle = getString(R.string.alarm_default_title)
        activePayload = ActiveAlarmPayload.fromIntent(intent, fallbackTitle)

        val filter = IntentFilter(AlarmConstants.ACTION_ALARM_STOPPED)
        ContextCompat.registerReceiver(
            this,
            stopReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            RingNoteTheme(darkTheme = true) {
                val payload = activePayload ?: ActiveAlarmPayload(
                    reminderId = -1L,
                    title = fallbackTitle,
                    notes = "",
                    triggerAtMillis = System.currentTimeMillis(),
                    vibrate = true,
                    snoozeMinutes = 5,
                    ringtoneUri = "",
                )
                AlarmRingingScreen(
                    payload = payload,
                    onDismiss = { sendServiceAction(AlarmConstants.ACTION_DISMISS_ALARM, payload) },
                    onSnooze = { sendServiceAction(AlarmConstants.ACTION_SNOOZE_ALARM, payload) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val fallbackTitle = getString(R.string.alarm_default_title)
        activePayload = ActiveAlarmPayload.fromIntent(intent, fallbackTitle)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(stopReceiver) }
        super.onDestroy()
    }

    private fun sendServiceAction(action: String, payload: ActiveAlarmPayload) {
        val serviceIntent = Intent(this, AlarmRingingService::class.java).apply {
            this.action = action
            payload.writeToIntent(this)
        }
        runCatching { startService(serviceIntent) }
        finish()
    }

    @Suppress("DEPRECATION")
    private fun configureLockScreenWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
    }
}

@Composable
private fun AlarmRingingScreen(
    payload: ActiveAlarmPayload,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(500L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ring_motion")
    val ringScale by infiniteTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_scale",
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_alpha",
    )
    val bellAngle by infiniteTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(180, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bell_angle",
    )

    val backgroundBrush = Brush.radialGradient(
        colors = listOf(
            SignalAmber.copy(alpha = 0.34f),
            ObsidianCanvas,
        ),
        radius = 900f,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Status Pill & Current Time
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SignalAmber.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, SignalAmberBright.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = if (payload.isTest) {
                            "ALARM PREVIEW"
                        } else if (payload.isSnooze) {
                            "SNOOZED ALARM"
                        } else {
                            stringResource(R.string.alarm_ringing_badge)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalAmberBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }

                Text(
                    text = AlarmTimeCalculator.formatTime(nowMillis),
                    style = MaterialTheme.typography.displayLarge,
                    color = CrispIvoryText,
                    modifier = Modifier.testTag("alarm_current_time"),
                )

                Text(
                    text = "${AlarmTimeCalculator.formatHeaderDate(nowMillis)} · Ringing ${
                        AlarmTimeCalculator.formatElapsedDuration(nowMillis - payload.startedAtMillis)
                    }",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMutedText,
                    textAlign = TextAlign.Center,
                )
            }

            // Center Bell Pulse + Prominent Reminder Name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(164.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .scale(ringScale)
                            .alpha(ringAlpha)
                            .background(SignalAmberBright, CircleShape),
                    )
                    Surface(
                        shape = CircleShape,
                        color = ObsidianSurfaceElevated,
                        border = BorderStroke(2.dp, SignalAmberBright),
                        modifier = Modifier.size(96.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = stringResource(R.string.cd_alarm_bell),
                                tint = SignalAmberBright,
                                modifier = Modifier
                                    .size(46.dp)
                                    .rotate(bellAngle),
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = payload.title,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = CrispIvoryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alarm_reminder_name"),
                    )

                    if (payload.notes.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurfaceElevated.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        ) {
                            Text(
                                text = payload.notes,
                                style = MaterialTheme.typography.bodyLarge,
                                color = SlateMutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }

            // Bottom Action Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalAmberBright,
                        contentColor = ObsidianCanvas,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("alarm_dismiss_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlarmOff,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.action_dismiss),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ObsidianSurfaceElevated.copy(alpha = 0.7f),
                        contentColor = CrispIvoryText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("alarm_snooze_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Snooze,
                            contentDescription = null,
                            tint = SignalAmberBright,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.action_snooze_minutes, payload.snoozeMinutes),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}
