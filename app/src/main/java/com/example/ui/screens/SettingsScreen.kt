package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.localization.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.AppSkin
import com.example.model.PlayerEngine
import com.example.model.SubtitleEncoding
import com.example.model.SubtitleLanguage
import com.example.ui.SleepTimerMode
import com.example.ui.SleepTimerState
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.formatSleepSeconds
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  preferences: AppPreferences,
  sleepTimerState: SleepTimerState,
  onSelectSkin: (AppSkin) -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
  onToggleOpenLastFolder: (Boolean) -> Unit,
  onToggleSubtitlesDefault: (Boolean) -> Unit,
  onChangeSubtitleSize: (Float) -> Unit,
  onChangeSubtitleEncoding: (SubtitleEncoding) -> Unit,
  onSelectSubtitleLanguage: (SubtitleLanguage) -> Unit,
  onToggleAutoSearchSubtitles: (Boolean) -> Unit,
  onSetSleepTimerMinutes: (Int) -> Unit,
  onSetSleepTimerEndOfVideo: () -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleSleepTimerCloseApp: (Boolean) -> Unit,
  onSelectPlayerEngine: (PlayerEngine) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var showSleepTimerDialog by remember { mutableStateOf(false) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    item {
      Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium)
    }

    // Appearance / Skin Selector (Dark & Light variants)
    item {
      SettingsSectionCard(icon = Icons.Default.Palette, title = strings.appearanceSection) {
        Text(
          text = strings.skinLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val skins =
            listOf(
              AppSkin.MIDNIGHT_CINEMA to strings.skinMidnightCinema,
              AppSkin.AURORA_DARK to strings.skinAuroraDark,
              AppSkin.NORDIC_LIGHT to strings.skinNordicLight,
              AppSkin.SYSTEM to strings.skinSystem,
            )
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            skins.forEach { (skin, label) ->
              FilterChip(
                selected = preferences.skin == skin,
                onClick = { onSelectSkin(skin) },
                label = { Text(label) },
                modifier = Modifier.testTag("skin_chip_${skin.id}"),
              )
            }
          }
        }
      }
    }

    // Language Selector (Default Czech)
    item {
      SettingsSectionCard(icon = Icons.Default.Language, title = strings.languageSection) {
        Text(
          text = strings.languageLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          FilterChip(
            selected = preferences.language == AppLanguage.CS,
            onClick = { onSelectLanguage(AppLanguage.CS) },
            label = { Text("Čeština (Výchozí)") },
            modifier = Modifier.testTag("lang_cs_chip"),
          )
          FilterChip(
            selected = preferences.language == AppLanguage.EN,
            onClick = { onSelectLanguage(AppLanguage.EN) },
            label = { Text("English") },
            modifier = Modifier.testTag("lang_en_chip"),
          )
        }
      }
    }

    // Startup Behavior: Open Last Folder
    item {
      SettingsSectionCard(icon = Icons.Default.FolderOpen, title = strings.startupSection) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(strings.openLastFolderLabel, style = MaterialTheme.typography.titleMedium)
            Text(
              strings.openLastFolderDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.openLastFolderOnStartup,
            onCheckedChange = onToggleOpenLastFolder,
            modifier = Modifier.testTag("open_last_folder_switch"),
          )
        }
      }
    }

    // Player Engine & Format Decoders
    item {
      SettingsSectionCard(icon = Icons.Default.Memory, title = strings.playerEngineSection) {
        Text(
          text = strings.playerEngineDesc,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        val engineOptions =
          listOf(
            Triple(PlayerEngine.AUTO, strings.engineAutoLabel, strings.engineAutoDesc),
            Triple(PlayerEngine.EXO_FFMPEG, strings.engineExoLabel, strings.engineExoDesc),
            Triple(PlayerEngine.LIBVLC, strings.engineVlcLabel, strings.engineVlcDesc),
          )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          engineOptions.forEach { (engine, label, desc) ->
            val selected = preferences.playerEngine == engine
            Surface(
              shape = MaterialTheme.shapes.medium,
              color =
                if (selected) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
              border =
                if (selected) {
                  BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                } else {
                  null
                },
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable { onSelectPlayerEngine(engine) }
                  .testTag("engine_option_${engine.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                RadioButton(
                  selected = selected,
                  onClick = { onSelectPlayerEngine(engine) },
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = label, style = MaterialTheme.typography.titleSmall)
                  Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Subtitle Defaults
    item {
      SettingsSectionCard(icon = Icons.Default.Subtitles, title = strings.subtitleDefaultsSection) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              strings.subtitlesEnabledDefaultLabel,
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              strings.subtitlesRememberDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.subtitleSettings.enabledByDefault,
            onCheckedChange = onToggleSubtitlesDefault,
          )
        }

        Spacer(Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(strings.subtitleAutoSearchLabel, style = MaterialTheme.typography.titleSmall)
            Text(
              strings.subtitleAutoSearchDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.subtitleSettings.autoSearchOnline,
            onCheckedChange = onToggleAutoSearchSubtitles,
            modifier = Modifier.testTag("auto_search_subtitles_switch"),
          )
        }

        Spacer(Modifier.height(10.dp))

        Text(strings.subtitlePreferredLanguageLabel, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SubtitleLanguage.entries.forEach { subLang ->
            FilterChip(
              selected = preferences.subtitleSettings.preferredLanguage == subLang,
              onClick = { onSelectSubtitleLanguage(subLang) },
              label = {
                Text(if (preferences.language == AppLanguage.CS) subLang.labelCs else subLang.labelEn)
              },
              modifier = Modifier.testTag("sub_lang_chip_${subLang.iso639_1}"),
            )
          }
        }

        Spacer(Modifier.height(10.dp))

        Text(
          text = "${strings.subtitleSize}: ${preferences.subtitleSettings.fontSizeSp.toInt()} sp",
          style = MaterialTheme.typography.titleSmall,
        )
        Slider(
          value = preferences.subtitleSettings.fontSizeSp,
          onValueChange = onChangeSubtitleSize,
          valueRange = 14f..40f,
        )

        Spacer(Modifier.height(6.dp))
        Text(strings.subtitleEncoding, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          SubtitleEncoding.entries.forEach { enc ->
            FilterChip(
              selected = preferences.subtitleSettings.encoding == enc,
              onClick = { onChangeSubtitleEncoding(enc) },
              label = {
                Text(if (preferences.language == AppLanguage.CS) enc.labelCs else enc.labelEn)
              },
            )
          }
        }
      }
    }

    // Sleep Timer
    item {
      SettingsSectionCard(icon = Icons.Default.Bedtime, title = strings.sleepTimerTitle) {
        val statusText =
          when (sleepTimerState.mode) {
            SleepTimerMode.OFF -> strings.sleepTimerOff
            SleepTimerMode.END_OF_VIDEO -> strings.sleepTimerEndOfVideo
            SleepTimerMode.COUNTDOWN ->
              strings.sleepTimerRemaining(formatSleepSeconds(sleepTimerState.remainingSeconds))
          }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium,
            color =
              if (sleepTimerState.mode != SleepTimerMode.OFF) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
          Button(
            onClick = { showSleepTimerDialog = true },
            modifier = Modifier.testTag("settings_sleep_timer_button"),
          ) {
            Text(strings.sleepTimerTitle)
          }
        }
      }
    }

    // Keyboard Shortcuts & TV Remote Cheat-Sheet
    item {
      SettingsSectionCard(icon = Icons.Default.Keyboard, title = strings.shortcutsSection) {
        val shortcutLines =
          listOf(
            strings.shortcutPlayPause,
            strings.shortcutSeek,
            strings.shortcutSubtitles,
            strings.shortcutFullscreen,
            strings.shortcutMute,
            strings.shortcutNextPrev,
            strings.shortcutTabs,
            strings.shortcutBack,
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          shortcutLines.forEach { line ->
            Text(
              text = "• $line",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showSleepTimerDialog) {
    SleepTimerDialog(
      sleepTimerState = sleepTimerState,
      onSelectMinutes = onSetSleepTimerMinutes,
      onSelectEndOfVideo = onSetSleepTimerEndOfVideo,
      onCancelTimer = onCancelSleepTimer,
      onToggleCloseApp = onToggleSleepTimerCloseApp,
      onDismiss = { showSleepTimerDialog = false },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  icon: ImageVector,
  title: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    border =
      BorderStroke(
        1.dp,
        Brush.linearGradient(
          listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
          ),
        ),
      ),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
      }
      Spacer(Modifier.height(12.dp))
      content()
    }
  }
}
