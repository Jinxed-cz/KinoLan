package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.ui.SleepTimerMode
import com.example.ui.SleepTimerState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
  sleepTimerState: SleepTimerState,
  onSelectMinutes: (Int) -> Unit,
  onSelectEndOfVideo: () -> Unit,
  onCancelTimer: () -> Unit,
  onToggleCloseApp: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var customMinutes by remember { mutableFloatStateOf(30f) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.sleepTimerTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (sleepTimerState.mode != SleepTimerMode.OFF) {
          val statusLabel =
            when (sleepTimerState.mode) {
              SleepTimerMode.END_OF_VIDEO -> strings.sleepTimerEndOfVideo
              SleepTimerMode.COUNTDOWN ->
                strings.sleepTimerRemaining(formatSleepSeconds(sleepTimerState.remainingSeconds))
              SleepTimerMode.OFF -> strings.sleepTimerOff
            }
          Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(15, 30, 45, 60, 90).forEach { mins ->
            FilterChip(
              selected = false,
              onClick = {
                onSelectMinutes(mins)
                onDismiss()
              },
              label = { Text(strings.sleepTimerMinutes(mins)) },
              modifier = Modifier.testTag("sleep_timer_${mins}m"),
            )
          }
          FilterChip(
            selected = sleepTimerState.mode == SleepTimerMode.END_OF_VIDEO,
            onClick = {
              onSelectEndOfVideo()
              onDismiss()
            },
            label = { Text(strings.sleepTimerEndOfVideo) },
            modifier = Modifier.testTag("sleep_timer_end_of_video"),
          )
        }

        Column {
          Text(
            text = strings.sleepTimerMinutes(customMinutes.toInt()),
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = customMinutes,
            onValueChange = { customMinutes = it },
            valueRange = 5f..180f,
          )
          Button(
            onClick = {
              onSelectMinutes(customMinutes.toInt())
              onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("${strings.confirm} (${strings.sleepTimerMinutes(customMinutes.toInt())})")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = strings.sleepTimerCloseAppLabel,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Switch(
            checked = sleepTimerState.closeAppOnExpire,
            onCheckedChange = onToggleCloseApp,
          )
        }
      }
    },
    confirmButton = {
      if (sleepTimerState.mode != SleepTimerMode.OFF) {
        TextButton(
          onClick = {
            onCancelTimer()
            onDismiss()
          },
        ) {
          Text(strings.sleepTimerCancel)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

fun formatSleepSeconds(totalSeconds: Long): String {
  val sec = totalSeconds.coerceAtLeast(0L)
  val h = sec / 3600L
  val m = (sec % 3600L) / 60L
  val s = sec % 60L
  return if (h > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", h, m, s)
  } else {
    String.format(Locale.US, "%02d:%02d", m, s)
  }
}
