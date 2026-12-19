package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionDisabled
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.data.subtitles.SubtitleParser
import com.example.localization.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.PlayerEngine
import com.example.model.SubtitleEncoding
import com.example.model.SubtitleSearchResult
import com.example.model.SubtitleSettings
import com.example.ui.PlayerUiState
import com.example.ui.SleepTimerMode
import com.example.ui.SleepTimerState
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.VlcTrackOption
import com.example.ui.components.VlcVideoSurface
import com.example.ui.components.formatSleepSeconds
import com.example.ui.components.rememberVlcPlaybackController
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
  playerState: PlayerUiState,
  subtitleSettings: SubtitleSettings,
  sleepTimerState: SleepTimerState,
  language: AppLanguage,
  defaultEngine: PlayerEngine,
  subtitleParser: SubtitleParser,
  onToggleSubtitles: () -> Unit,
  onLoadExternalSubtitleUri: (Uri) -> Unit,
  onSearchSubtitlesOnline: (String) -> Unit,
  onAssignSubtitleResult: (SubtitleSearchResult) -> Unit,
  onChangeSubtitleEncoding: (SubtitleEncoding) -> Unit,
  onChangeSubtitleSize: (Float) -> Unit,
  onChangeSubtitleBgAlpha: (Float) -> Unit,
  onSetSleepTimerMinutes: (Int) -> Unit,
  onSetSleepTimerEndOfVideo: () -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleSleepTimerCloseApp: (Boolean) -> Unit,
  onVideoEndedWithSleepTimer: () -> Boolean,
  onNextTrack: () -> Boolean,
  onPreviousTrack: () -> Boolean,
  onSaveProgress: (String, Long, Long) -> Unit,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val currentItem = playerState.currentItem ?: return

  var activeEngine by remember(currentItem.uri, defaultEngine) {
    mutableStateOf(
      if (defaultEngine == PlayerEngine.LIBVLC) PlayerEngine.LIBVLC else PlayerEngine.EXO_FFMPEG,
    )
  }
  var didAutoFallback by remember(currentItem.uri) { mutableStateOf(false) }
  var pendingSeekMs by remember(currentItem.uri) { mutableLongStateOf(playerState.resumePositionMs) }
  var engineSwitchBanner by remember(currentItem.uri) { mutableStateOf<String?>(null) }

  var controlsVisible by remember { mutableStateOf(true) }
  var isFullscreen by remember { mutableStateOf(true) }
  var exoIsPlaying by remember { mutableStateOf(true) }
  var exoIsBuffering by remember { mutableStateOf(true) }
  var playbackError by remember { mutableStateOf<String?>(null) }
  var isMuted by remember { mutableStateOf(false) }
  var exoPositionMs by remember { mutableLongStateOf(0L) }
  var exoDurationMs by remember { mutableLongStateOf(0L) }
  var embeddedCueText by remember { mutableStateOf("") }
  var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
  var showSubtitleDialog by remember { mutableStateOf(false) }
  var showSleepTimerDialog by remember { mutableStateOf(false) }

  var exoPlayerRef by remember { mutableStateOf<ExoPlayer?>(null) }
  val vlcController = rememberVlcPlaybackController()

  val isVlcActive = activeEngine == PlayerEngine.LIBVLC
  val isPlaying = if (isVlcActive) vlcController.isPlaying else exoIsPlaying
  val isBuffering = if (isVlcActive) vlcController.isBuffering else exoIsBuffering
  val currentPositionMs = if (isVlcActive) vlcController.currentPositionMs else exoPositionMs
  val durationMs = if (isVlcActive) vlcController.durationMs else exoDurationMs

  val playerFocusRequester = remember { FocusRequester() }

  val subtitleFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onLoadExternalSubtitleUri(uri)
    }

  fun saveCurrentProgress() {
    val pos = if (isVlcActive) vlcController.currentPositionMs else (exoPlayerRef?.currentPosition ?: exoPositionMs)
    val dur = if (isVlcActive) vlcController.durationMs else (exoPlayerRef?.duration?.coerceAtLeast(0L) ?: exoDurationMs)
    onSaveProgress(currentItem.uri, pos, dur)
  }

  fun togglePlayPause() {
    if (isVlcActive) {
      vlcController.playPause()
    } else {
      exoPlayerRef?.let { if (it.isPlaying) it.pause() else it.play() }
    }
  }

  fun pauseActive() {
    if (isVlcActive) {
      vlcController.pause()
    } else {
      exoPlayerRef?.pause()
    }
  }

  fun seekToPosition(targetMs: Long) {
    val clamped = targetMs.coerceAtLeast(0L)
    if (isVlcActive) {
      vlcController.seekTo(clamped)
    } else {
      exoPlayerRef?.seekTo(clamped)
    }
  }

  fun toggleMute() {
    isMuted = !isMuted
    if (isVlcActive) {
      vlcController.setMuted(isMuted)
    } else {
      exoPlayerRef?.volume = if (isMuted) 0f else 1f
    }
  }

  fun switchEngine(target: PlayerEngine, autoFallback: Boolean = false) {
    if (target == activeEngine) return
    val posNow = if (isVlcActive) vlcController.currentPositionMs else (exoPlayerRef?.currentPosition ?: exoPositionMs)
    pendingSeekMs = posNow.coerceAtLeast(0L)
    playbackError = null
    embeddedCueText = ""
    currentTracks = Tracks.EMPTY
    if (autoFallback) {
      didAutoFallback = true
      engineSwitchBanner = strings.engineAutoSwitchedMsg
    } else {
      engineSwitchBanner = null
    }
    activeEngine = target
  }

  fun launchExternalPlayer() {
    pauseActive()
    val uri = runCatching { Uri.parse(currentItem.uri) }.getOrNull() ?: return
    val lowerUri = currentItem.uri.lowercase(Locale.ROOT)
    val isAudio =
      lowerUri.endsWith(".mp3") ||
        lowerUri.endsWith(".flac") ||
        lowerUri.endsWith(".wav") ||
        lowerUri.endsWith(".m4a") ||
        lowerUri.endsWith(".aac") ||
        lowerUri.endsWith(".ogg") ||
        lowerUri.endsWith(".wma")
    val mime = currentItem.mimeType?.takeIf { it.isNotBlank() } ?: if (isAudio) "audio/*" else "video/*"
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        putExtra("title", currentItem.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    val started =
      runCatching {
        context.startActivity(Intent.createChooser(intent, strings.openExternalPlayer))
        true
      }.getOrDefault(false)
    if (!started) {
      Toast.makeText(context, strings.noExternalPlayerMsg, Toast.LENGTH_LONG).show()
    }
  }

  // Keep pendingSeekMs in sync when switching media items
  LaunchedEffect(currentItem.uri) {
    pendingSeekMs = playerState.resumePositionMs
    playbackError = null
    embeddedCueText = ""
    runCatching { playerFocusRequester.requestFocus() }
  }

  // Sync updated resume position from Room if it arrives after item open
  LaunchedEffect(playerState.resumePositionMs) {
    if (playerState.resumePositionMs > 5_000L && currentPositionMs < 2_000L) {
      pendingSeekMs = playerState.resumePositionMs
      seekToPosition(playerState.resumePositionMs)
    }
  }

  // Auto-dismiss fallback banner
  LaunchedEffect(engineSwitchBanner) {
    if (engineSwitchBanner != null) {
      delay(4_500L)
      engineSwitchBanner = null
    }
  }

  // System immersive bars toggle
  DisposableEffect(isFullscreen) {
    val activity = context as? Activity
    val window = activity?.window
    if (window != null) {
      val controller = WindowCompat.getInsetsController(window, window.decorView)
      if (isFullscreen) {
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      } else {
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
    onDispose {
      val w = (context as? Activity)?.window
      if (w != null) {
        WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  // Auto-hide OSD controls ticker & ExoPlayer position polling
  LaunchedEffect(activeEngine, controlsVisible, isPlaying, showSubtitleDialog, showSleepTimerDialog) {
    var ticksSinceControlShow = 0
    while (true) {
      if (!isVlcActive) {
        exoPlayerRef?.let { exo ->
          exoPositionMs = exo.currentPosition.coerceAtLeast(0L)
          exoDurationMs = exo.duration.coerceAtLeast(0L)
        }
      }
      if (controlsVisible && isPlaying && !showSubtitleDialog && !showSleepTimerDialog) {
        ticksSinceControlShow += 1
        if (ticksSinceControlShow >= 22) { // ~4.4s
          controlsVisible = false
          ticksSinceControlShow = 0
        }
      } else {
        ticksSinceControlShow = 0
      }
      delay(200L)
    }
  }

  BackHandler {
    saveCurrentProgress()
    onClose()
  }

  val externalCueText =
    remember(playerState.subtitleCues, currentPositionMs, playerState.subtitlesEnabled) {
      if (!playerState.subtitlesEnabled || playerState.subtitleCues.isEmpty()) {
        ""
      } else {
        subtitleParser.findCueAt(playerState.subtitleCues, currentPositionMs)?.text.orEmpty()
      }
    }

  val displayedSubtitleText =
    when {
      !playerState.subtitlesEnabled -> ""
      externalCueText.isNotBlank() -> externalCueText
      !isVlcActive -> embeddedCueText
      else -> ""
    }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color.Black)
        .focusRequester(playerFocusRequester)
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
          when (keyEvent.key) {
            Key.Spacebar, Key.MediaPlayPause -> {
              togglePlayPause()
              controlsVisible = true
              true
            }
            Key.DirectionLeft, Key.J -> {
              seekToPosition(currentPositionMs - 10_000L)
              controlsVisible = true
              true
            }
            Key.DirectionRight, Key.L -> {
              seekToPosition(currentPositionMs + 10_000L)
              controlsVisible = true
              true
            }
            Key.S -> {
              onToggleSubtitles()
              controlsVisible = true
              true
            }
            Key.F -> {
              isFullscreen = !isFullscreen
              controlsVisible = true
              true
            }
            Key.M -> {
              toggleMute()
              controlsVisible = true
              true
            }
            Key.N -> {
              onNextTrack()
              true
            }
            Key.P -> {
              onPreviousTrack()
              true
            }
            Key.DirectionCenter, Key.Enter -> {
              if (!controlsVisible) {
                controlsVisible = true
                true
              } else {
                false
              }
            }
            Key.Escape, Key.Backspace -> {
              saveCurrentProgress()
              onClose()
              true
            }
            else -> false
          }
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          controlsVisible = !controlsVisible
        },
  ) {
    // Active video engine surface (mutually exclusive to avoid dual audio/decoder contention)
    if (isVlcActive) {
      VlcVideoSurface(
        controller = vlcController,
        mediaUri = currentItem.uri,
        startPositionMs = pendingSeekMs,
        isMuted = isMuted,
        subtitlesEnabled = playerState.subtitlesEnabled,
        hasExternalSubtitles = playerState.subtitleCues.isNotEmpty(),
        onEnded = {
          onSaveProgress(currentItem.uri, 0L, vlcController.durationMs.coerceAtLeast(1L))
          if (!onVideoEndedWithSleepTimer()) {
            onNextTrack()
          }
        },
        onError = { msg ->
          playbackError = msg
        },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      ExoFfmpegVideoSurface(
        mediaUri = currentItem.uri,
        mimeType = currentItem.mimeType,
        startPositionMs = pendingSeekMs,
        isMuted = isMuted,
        subtitlesEnabled = playerState.subtitlesEnabled,
        hasExternalSubtitles = playerState.subtitleCues.isNotEmpty(),
        onPlayerReady = { exo -> exoPlayerRef = exo },
        onPlayerDisposed = { pos, dur ->
          onSaveProgress(currentItem.uri, pos, dur)
          exoPlayerRef = null
        },
        onIsPlayingChanged = { exoIsPlaying = it },
        onBufferingChanged = { exoIsBuffering = it },
        onEmbeddedCueChanged = { embeddedCueText = it },
        onTracksChanged = { currentTracks = it },
        onEnded = { dur ->
          onSaveProgress(currentItem.uri, 0L, dur.coerceAtLeast(1L))
          if (!onVideoEndedWithSleepTimer()) {
            onNextTrack()
          }
        },
        onError = { error ->
          if (defaultEngine == PlayerEngine.AUTO && !didAutoFallback) {
            switchEngine(PlayerEngine.LIBVLC, autoFallback = true)
          } else {
            exoIsBuffering = false
            playbackError = error.localizedMessage ?: strings.playbackError
          }
        },
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Subtitle Rendering Overlay (External multi-encoding + ExoPlayer embedded)
    if (displayedSubtitleText.isNotBlank()) {
      Box(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .padding(
              start = 24.dp,
              end = 24.dp,
              bottom = if (controlsVisible) 136.dp else 44.dp,
            ),
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.Black.copy(alpha = subtitleSettings.backgroundAlpha),
        ) {
          Text(
            text = displayedSubtitleText,
            color = Color.White,
            fontSize = subtitleSettings.fontSizeSp.sp,
            lineHeight = (subtitleSettings.fontSizeSp * 1.28f).sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }
    }

    // Auto-fallback toast banner
    AnimatedVisibility(
      visible = engineSwitchBanner != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 74.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Icon(
            Icons.Default.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = engineSwitchBanner.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }

    // Buffering indicator
    if (isBuffering && playbackError == null) {
      CircularProgressIndicator(
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.align(Alignment.Center).size(52.dp),
      )
    }

    // Playback error overlay with engine switch + external player fallback
    playbackError?.let { err ->
      val alternateEngine = if (isVlcActive) PlayerEngine.EXO_FFMPEG else PlayerEngine.LIBVLC
      val alternateLabel = if (isVlcActive) "Exo+FFmpeg" else "LibVLC"
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        modifier = Modifier.align(Alignment.Center).padding(24.dp),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(strings.playbackError, style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(6.dp))
          Text(
            err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(14.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                playbackError = null
                if (isVlcActive) {
                  vlcController.reloadCurrent(currentPositionMs)
                } else {
                  exoPlayerRef?.prepare()
                  exoPlayerRef?.play()
                }
              },
            ) {
              Text(strings.retry)
            }
            FilledTonalButton(
              onClick = { switchEngine(alternateEngine) },
              modifier = Modifier.testTag("error_switch_engine_button"),
            ) {
              Text(strings.switchEngineButton(alternateLabel))
            }
            FilledTonalButton(
              onClick = { launchExternalPlayer() },
              modifier = Modifier.testTag("error_external_player_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text(strings.openExternalPlayer)
            }
            OutlinedButton(onClick = onClose) {
              Text(strings.closePlayer)
            }
          }
        }
      }
    }

    // OSD Overlay Controls
    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.78f),
                    Color.Transparent,
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.86f),
                  ),
              ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        // TOP BAR
        Row(
          modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            IconButton(
              onClick = {
                saveCurrentProgress()
                onClose()
              },
              modifier = Modifier.testTag("player_back_button"),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.closePlayer,
                tint = Color.White,
              )
            }
            Spacer(Modifier.width(6.dp))
            Column {
              Text(
                text = currentItem.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val engineTag = if (isVlcActive) "LibVLC" else "Exo+FFmpeg"
              val metaLine =
                listOfNotNull(
                  currentItem.sourceLabel.takeIf { it.isNotBlank() },
                  engineTag,
                ).joinToString(" • ")
              Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
              )
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Engine quick toggle (Exo+FFmpeg <-> LibVLC)
            FilledTonalButton(
              onClick = {
                val target = if (isVlcActive) PlayerEngine.EXO_FFMPEG else PlayerEngine.LIBVLC
                switchEngine(target)
              },
              modifier = Modifier.testTag("player_engine_toggle_button"),
            ) {
              Icon(
                Icons.Default.Memory,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (isVlcActive) "VLC" else "FFmpeg")
            }

            // Open in external player
            IconButton(
              onClick = { launchExternalPlayer() },
              modifier = Modifier.testTag("player_external_button"),
            ) {
              Icon(
                Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = strings.openExternalPlayer,
                tint = Color.White,
              )
            }

            // Manual subtitle toggle button (persists across videos)
            Button(
              onClick = onToggleSubtitles,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor =
                    if (playerState.subtitlesEnabled) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      Color.White.copy(alpha = 0.2f)
                    },
                  contentColor =
                    if (playerState.subtitlesEnabled) {
                      MaterialTheme.colorScheme.onPrimary
                    } else {
                      Color.White
                    },
                ),
              modifier = Modifier.testTag("player_one_click_subtitles_button"),
            ) {
              Icon(
                imageVector =
                  if (playerState.subtitlesEnabled) {
                    Icons.Default.ClosedCaption
                  } else {
                    Icons.Default.ClosedCaptionDisabled
                  },
                contentDescription = strings.playerSubtitles,
              )
              Spacer(Modifier.width(6.dp))
              val subBadge =
                when {
                  playerState.subtitlesEnabled -> strings.subtitlesOn
                  playerState.subtitleCues.isNotEmpty() -> "${strings.subtitlesOff} (✓)"
                  else -> strings.subtitlesOff
                }
              Text(subBadge, maxLines = 1)
            }

            FilledTonalButton(
              onClick = { showSubtitleDialog = true },
              modifier = Modifier.testTag("player_subtitle_settings_button"),
            ) {
              Icon(Icons.Default.Tune, contentDescription = strings.subtitleSettingsTitle)
            }

            FilledTonalButton(
              onClick = { showSleepTimerDialog = true },
              modifier = Modifier.testTag("player_sleep_timer_button"),
            ) {
              Icon(Icons.Default.Bedtime, contentDescription = strings.sleepTimerTitle)
              if (sleepTimerState.mode != SleepTimerMode.OFF) {
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    if (sleepTimerState.mode == SleepTimerMode.END_OF_VIDEO) {
                      strings.sleepTimerEndOfVideo
                    } else {
                      formatSleepSeconds(sleepTimerState.remainingSeconds)
                    },
                )
              }
            }
          }
        }

        // BOTTOM TRANSPORT CONTROLS
        Column(
          modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
        ) {
          val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
          var draggingPosition by remember { mutableFloatStateOf(-1f) }
          val sliderValue =
            if (draggingPosition >= 0f) draggingPosition else currentPositionMs.toFloat().coerceAtMost(sliderMax)

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = formatTimeMs(sliderValue.toLong()),
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )
            Slider(
              value = sliderValue,
              onValueChange = { draggingPosition = it },
              onValueChangeFinished = {
                if (draggingPosition >= 0f) {
                  seekToPosition(draggingPosition.toLong())
                  draggingPosition = -1f
                }
              },
              valueRange = 0f..sliderMax,
              modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            Text(
              text = formatTimeMs(durationMs),
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              IconButton(onClick = { onPreviousTrack() }, enabled = playerState.currentIndex > 0) {
                Icon(Icons.Default.SkipPrevious, contentDescription = strings.prevTrack, tint = Color.White)
              }
              IconButton(onClick = { seekToPosition(currentPositionMs - 10_000L) }) {
                Icon(Icons.Default.Replay10, contentDescription = strings.seekBack10, tint = Color.White)
              }
              IconButton(
                onClick = { togglePlayPause() },
                modifier = Modifier.size(52.dp).testTag("player_play_pause_button"),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = "Play/Pause",
                  tint = Color.White,
                  modifier = Modifier.size(34.dp),
                )
              }
              IconButton(onClick = { seekToPosition(currentPositionMs + 10_000L) }) {
                Icon(Icons.Default.Forward10, contentDescription = strings.seekForward10, tint = Color.White)
              }
              IconButton(
                onClick = { onNextTrack() },
                enabled = playerState.currentIndex + 1 < playerState.queue.size,
              ) {
                Icon(Icons.Default.SkipNext, contentDescription = strings.nextTrack, tint = Color.White)
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = { toggleMute() }) {
                Icon(
                  if (isMuted) {
                    Icons.AutoMirrored.Filled.VolumeOff
                  } else {
                    Icons.AutoMirrored.Filled.VolumeUp
                  },
                  contentDescription = "Mute",
                  tint = Color.White,
                )
              }
              IconButton(onClick = { isFullscreen = !isFullscreen }) {
                Icon(
                  if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                  contentDescription = strings.fullscreen,
                  tint = Color.White,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showSubtitleDialog) {
    SubtitleAndTrackDialog(
      mediaTitle = currentItem.title,
      subtitleSettings = subtitleSettings,
      language = language,
      externalSubName = playerState.externalSubtitlesName,
      assignedSubtitleUrl = playerState.assignedSubtitleUrl,
      isSearchingSubtitles = playerState.isSearchingSubtitles,
      subtitleSearchResults = playerState.subtitleSearchResults,
      isVlcActive = isVlcActive,
      tracks = currentTracks,
      vlcAudioTracks = vlcController.audioTracks,
      vlcSubtitleTracks = vlcController.subtitleTracks,
      onLoadExternalFile = {
        subtitleFileLauncher.launch(arrayOf("*/*"))
      },
      onSearchOnline = onSearchSubtitlesOnline,
      onAssignResult = onAssignSubtitleResult,
      onChangeEncoding = onChangeSubtitleEncoding,
      onChangeSize = onChangeSubtitleSize,
      onChangeBgAlpha = onChangeSubtitleBgAlpha,
      onSelectAudioTrack = { group, trackIndex ->
        exoPlayerRef?.let { exo ->
          exo.trackSelectionParameters =
            exo.trackSelectionParameters
              .buildUpon()
              .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
              .build()
        }
      },
      onSelectEmbeddedTextTrack = { group, trackIndex ->
        exoPlayerRef?.let { exo ->
          exo.trackSelectionParameters =
            exo.trackSelectionParameters
              .buildUpon()
              .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
              .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
              .build()
        }
      },
      onSelectVlcAudioTrack = { trackId -> vlcController.selectAudioTrack(trackId) },
      onSelectVlcSubtitleTrack = { trackId -> vlcController.selectSubtitleTrack(trackId) },
      onDismiss = { showSubtitleDialog = false },
    )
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

@OptIn(UnstableApi::class)
@Composable
private fun ExoFfmpegVideoSurface(
  mediaUri: String,
  mimeType: String?,
  startPositionMs: Long,
  isMuted: Boolean,
  subtitlesEnabled: Boolean,
  hasExternalSubtitles: Boolean,
  onPlayerReady: (ExoPlayer) -> Unit,
  onPlayerDisposed: (Long, Long) -> Unit,
  onIsPlayingChanged: (Boolean) -> Unit,
  onBufferingChanged: (Boolean) -> Unit,
  onEmbeddedCueChanged: (String) -> Unit,
  onTracksChanged: (Tracks) -> Unit,
  onEnded: (Long) -> Unit,
  onError: (PlaybackException) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  val exoPlayer = remember {
    val okHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val httpFactory =
      OkHttpDataSource.Factory(okHttpClient)
        .setUserAgent("KinoLAN/1.0 ExoPlayer-FFmpeg")
    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

    val loadControl =
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          15_000,
          60_000,
          1_200,
          2_500,
        )
        .build()

    // EXTENSION_RENDERER_MODE_ON automatically enables the bundled Jellyfin FFmpeg decoder
    // for AC3, E-AC3, DTS, TrueHD, WMA, FLAC, Opus, Vorbis, etc.
    val renderersFactory =
      DefaultRenderersFactory(context)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

    ExoPlayer.Builder(context, renderersFactory)
      .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
      .setLoadControl(loadControl)
      .build()
      .apply {
        playWhenReady = true
        volume = if (isMuted) 0f else 1f
      }
  }

  DisposableEffect(exoPlayer) {
    onPlayerReady(exoPlayer)
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          onIsPlayingChanged(playing)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          onBufferingChanged(playbackState == Player.STATE_BUFFERING)
          if (playbackState == Player.STATE_ENDED) {
            onEnded(exoPlayer.duration.coerceAtLeast(1L))
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          onError(error)
        }

        override fun onCues(cueGroup: CueGroup) {
          onEmbeddedCueChanged(
            cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n"),
          )
        }

        override fun onTracksChanged(tracks: Tracks) {
          onTracksChanged(tracks)
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      onPlayerDisposed(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  LaunchedEffect(mediaUri, mimeType, exoPlayer) {
    onBufferingChanged(true)
    val builder = MediaItem.Builder().setUri(mediaUri)
    if (!mimeType.isNullOrBlank()) {
      builder.setMimeType(mimeType)
    }
    exoPlayer.setMediaItem(builder.build())
    if (startPositionMs > 5_000L) {
      exoPlayer.seekTo(startPositionMs)
    }
    exoPlayer.prepare()
    exoPlayer.playWhenReady = true
  }

  LaunchedEffect(isMuted, exoPlayer) {
    exoPlayer.volume = if (isMuted) 0f else 1f
  }

  LaunchedEffect(subtitlesEnabled, hasExternalSubtitles, exoPlayer) {
    exoPlayer.trackSelectionParameters =
      exoPlayer.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled || hasExternalSubtitles)
        .build()
  }

  AndroidView(
    factory = { ctx ->
      PlayerView(ctx).apply {
        useController = false
        player = exoPlayer
        layoutParams =
          FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
      }
    },
    update = { view ->
      if (view.player !== exoPlayer) view.player = exoPlayer
    },
    modifier = modifier,
  )
}

@OptIn(UnstableApi::class)
@Composable
private fun SubtitleAndTrackDialog(
  mediaTitle: String,
  subtitleSettings: SubtitleSettings,
  language: AppLanguage,
  externalSubName: String?,
  assignedSubtitleUrl: String?,
  isSearchingSubtitles: Boolean,
  subtitleSearchResults: List<SubtitleSearchResult>,
  isVlcActive: Boolean,
  tracks: Tracks,
  vlcAudioTracks: List<VlcTrackOption>,
  vlcSubtitleTracks: List<VlcTrackOption>,
  onLoadExternalFile: () -> Unit,
  onSearchOnline: (String) -> Unit,
  onAssignResult: (SubtitleSearchResult) -> Unit,
  onChangeEncoding: (SubtitleEncoding) -> Unit,
  onChangeSize: (Float) -> Unit,
  onChangeBgAlpha: (Float) -> Unit,
  onSelectAudioTrack: (Tracks.Group, Int) -> Unit,
  onSelectEmbeddedTextTrack: (Tracks.Group, Int) -> Unit,
  onSelectVlcAudioTrack: (Int) -> Unit,
  onSelectVlcSubtitleTrack: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
  val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
  var searchQuery by remember(mediaTitle) { mutableStateOf(mediaTitle) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.subtitleSettingsTitle) },
    text = {
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().height(420.dp),
      ) {
        item {
          FilledTonalButton(
            onClick = onLoadExternalFile,
            modifier = Modifier.fillMaxWidth().testTag("load_external_subtitles_button"),
          ) {
            Icon(Icons.Default.Subtitles, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.loadExternalSubtitles)
          }
          if (!externalSubName.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = "${strings.externalSubtitles}: $externalSubName",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        // Online + LAN Auto Subtitle Search Section
        item {
          val langLabel =
            if (language == AppLanguage.CS) {
              subtitleSettings.preferredLanguage.labelCs
            } else {
              subtitleSettings.preferredLanguage.labelEn
            }
          Text(
            text = "${strings.searchSubtitlesOnline} ($langLabel)",
            style = MaterialTheme.typography.titleSmall,
          )
          Spacer(Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text(strings.subtitleSearchHint) },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("subtitle_search_input"),
            )
            Button(
              onClick = { onSearchOnline(searchQuery) },
              enabled = !isSearchingSubtitles,
              modifier = Modifier.testTag("subtitle_search_button"),
            ) {
              if (isSearchingSubtitles) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.Default.Search, contentDescription = strings.searchSubtitlesOnline)
              }
            }
          }
        }

        if (isSearchingSubtitles) {
          item {
            Text(
              text = strings.searchingSubtitles,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        } else if (subtitleSearchResults.isNotEmpty()) {
          item {
            Text(
              text = strings.subtitleResultsTitle,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          items(subtitleSearchResults, key = { it.id + it.downloadUrl }) { result ->
            val isAssigned = result.downloadUrl == assignedSubtitleUrl
            Surface(
              shape = MaterialTheme.shapes.small,
              color =
                if (isAssigned) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                  MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clickable { onAssignResult(result) },
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = result.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${result.sourceName} • ${result.languageCode.uppercase()} • ${result.format.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isAssigned) {
                  Spacer(Modifier.width(8.dp))
                  Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = strings.subtitleAssignedBadge,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        } else {
          item {
            Text(
              text = strings.subtitleSearchEmpty,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item {
          Text(
            text = "${strings.subtitleSize}: ${subtitleSettings.fontSizeSp.toInt()} sp",
            style = MaterialTheme.typography.titleSmall,
          )
          Slider(
            value = subtitleSettings.fontSizeSp,
            onValueChange = onChangeSize,
            valueRange = 14f..40f,
          )
        }

        item {
          Text(
            text = "${strings.subtitleBackground}: ${(subtitleSettings.backgroundAlpha * 100).toInt()}%",
            style = MaterialTheme.typography.titleSmall,
          )
          Slider(
            value = subtitleSettings.backgroundAlpha,
            onValueChange = onChangeBgAlpha,
            valueRange = 0f..0.9f,
          )
        }

        item {
          Text(strings.subtitleEncoding, style = MaterialTheme.typography.titleSmall)
        }
        items(SubtitleEncoding.entries) { encoding ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier
                .fillMaxWidth()
                .clickable { onChangeEncoding(encoding) }
                .padding(vertical = 2.dp),
          ) {
            RadioButton(
              selected = subtitleSettings.encoding == encoding,
              onClick = { onChangeEncoding(encoding) },
            )
            Text(
              text = if (language == AppLanguage.CS) encoding.labelCs else encoding.labelEn,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }

        if (isVlcActive) {
          if (vlcAudioTracks.isNotEmpty()) {
            item {
              Spacer(Modifier.height(4.dp))
              Text(strings.audioTrack, style = MaterialTheme.typography.titleSmall)
            }
            items(vlcAudioTracks, key = { "vlc_a_${it.id}" }) { track ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { onSelectVlcAudioTrack(track.id) }
                    .padding(vertical = 2.dp),
              ) {
                RadioButton(
                  selected = track.isSelected,
                  onClick = { onSelectVlcAudioTrack(track.id) },
                )
                Text(track.label, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
          if (vlcSubtitleTracks.isNotEmpty()) {
            item {
              Spacer(Modifier.height(4.dp))
              Text(strings.embeddedSubtitles, style = MaterialTheme.typography.titleSmall)
            }
            items(vlcSubtitleTracks, key = { "vlc_s_${it.id}" }) { track ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { onSelectVlcSubtitleTrack(track.id) }
                    .padding(vertical = 2.dp),
              ) {
                RadioButton(
                  selected = track.isSelected,
                  onClick = { onSelectVlcSubtitleTrack(track.id) },
                )
                Text(track.label, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        } else {
          if (audioGroups.isNotEmpty()) {
            item {
              Spacer(Modifier.height(4.dp))
              Text(strings.audioTrack, style = MaterialTheme.typography.titleSmall)
            }
            audioGroups.forEach { group ->
              for (idx in 0 until group.length) {
                val format = group.getTrackFormat(idx)
                val label =
                  listOfNotNull(
                    format.label,
                    format.language?.uppercase(),
                    format.sampleMimeType?.substringAfter('/'),
                  ).joinToString(" • ").ifBlank { "Audio #${idx + 1}" }
                item {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAudioTrack(group, idx) }
                        .padding(vertical = 2.dp),
                  ) {
                    RadioButton(
                      selected = group.isTrackSelected(idx),
                      onClick = { onSelectAudioTrack(group, idx) },
                    )
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }
          }

          if (textGroups.isNotEmpty()) {
            item {
              Spacer(Modifier.height(4.dp))
              Text(strings.embeddedSubtitles, style = MaterialTheme.typography.titleSmall)
            }
            textGroups.forEach { group ->
              for (idx in 0 until group.length) {
                val format = group.getTrackFormat(idx)
                val label =
                  listOfNotNull(format.label, format.language?.uppercase())
                    .joinToString(" • ")
                    .ifBlank { "Track #${idx + 1}" }
                item {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEmbeddedTextTrack(group, idx) }
                        .padding(vertical = 2.dp),
                  ) {
                    RadioButton(
                      selected = group.isTrackSelected(idx),
                      onClick = { onSelectEmbeddedTextTrack(group, idx) },
                    )
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss) { Text(strings.confirm) }
    },
  )
}

private fun formatTimeMs(ms: Long): String {
  if (ms <= 0L) return "00:00"
  val totalSec = ms / 1000L
  val h = totalSec / 3600L
  val m = (totalSec % 3600L) / 60L
  val s = totalSec % 60L
  return if (h > 0) {
    String.format(Locale.US, "%d:%02d:%02d", h, m, s)
  } else {
    String.format(Locale.US, "%02d:%02d", m, s)
  }
}
