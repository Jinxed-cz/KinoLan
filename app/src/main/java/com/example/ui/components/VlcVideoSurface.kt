package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

data class VlcTrackOption(
  val id: Int,
  val label: String,
  val isSelected: Boolean,
)

@Stable
class VlcPlaybackController {
  internal var mediaPlayer: MediaPlayer? = null
  internal var libVLC: LibVLC? = null

  var currentPositionMs: Long by mutableLongStateOf(0L)
    internal set
  var durationMs: Long by mutableLongStateOf(0L)
    internal set
  var isPlaying: Boolean by mutableStateOf(false)
    internal set
  var isBuffering: Boolean by mutableStateOf(true)
    internal set
  var audioTracks: List<VlcTrackOption> by mutableStateOf(emptyList())
    internal set
  var subtitleTracks: List<VlcTrackOption> by mutableStateOf(emptyList())
    internal set

  internal var lastRequestedSpuTrackId: Int = -1
  internal var lastMediaUri: String? = null
  internal var lastMuted: Boolean = false

  fun playPause() {
    val mp = mediaPlayer ?: return
    runCatching {
      if (mp.isPlaying) {
        mp.pause()
      } else {
        mp.play()
      }
    }
  }

  fun play() {
    runCatching { mediaPlayer?.play() }
  }

  fun pause() {
    runCatching { mediaPlayer?.pause() }
  }

  fun seekTo(positionMs: Long) {
    val mp = mediaPlayer ?: return
    val target = positionMs.coerceAtLeast(0L)
    runCatching {
      mp.time = target
      currentPositionMs = target
    }
  }

  fun setMuted(muted: Boolean) {
    lastMuted = muted
    runCatching { mediaPlayer?.volume = if (muted) 0 else 100 }
  }

  fun selectAudioTrack(trackId: Int) {
    val mp = mediaPlayer ?: return
    runCatching {
      mp.audioTrack = trackId
      refreshTracks()
    }
  }

  fun selectSubtitleTrack(trackId: Int) {
    lastRequestedSpuTrackId = trackId
    val mp = mediaPlayer ?: return
    runCatching {
      mp.spuTrack = trackId
      refreshTracks()
    }
  }

  fun reloadCurrent(resumePositionMs: Long) {
    val mp = mediaPlayer ?: return
    val vlc = libVLC ?: return
    val uriStr = lastMediaUri ?: return
    loadMedia(vlc, mp, uriStr, resumePositionMs, lastMuted)
  }

  internal fun loadMedia(
    vlc: LibVLC,
    mp: MediaPlayer,
    uriStr: String,
    startPositionMs: Long,
    muted: Boolean,
  ) {
    lastMediaUri = uriStr
    lastMuted = muted
    isBuffering = true
    currentPositionMs = startPositionMs.coerceAtLeast(0L)
    runCatching {
      val media = Media(vlc, Uri.parse(uriStr))
      media.setHWDecoderEnabled(true, false)
      media.addOption(":network-caching=1500")
      media.addOption(":file-caching=1000")
      media.addOption(":live-caching=1500")
      media.addOption(":clock-jitter=0")
      media.addOption(":clock-synchro=0")
      if (startPositionMs > 5_000L) {
        val startSec = startPositionMs / 1000L
        media.addOption(":start-time=$startSec")
      }
      mp.media = media
      media.release()
      mp.volume = if (muted) 0 else 100
      mp.play()
    }
  }

  internal fun refreshTracks() {
    val mp = mediaPlayer ?: return
    val activeAudioId = runCatching { mp.audioTrack }.getOrDefault(-1)
    val activeSpuId = runCatching { mp.spuTrack }.getOrDefault(-1)

    audioTracks =
      runCatching {
        mp.audioTracks
          ?.filter { it.id != -1 }
          ?.map { desc ->
            VlcTrackOption(
              id = desc.id,
              label = desc.name.ifBlank { "Audio #${desc.id}" },
              isSelected = desc.id == activeAudioId,
            )
          }
          ?: emptyList()
      }.getOrDefault(emptyList())

    subtitleTracks =
      runCatching {
        mp.spuTracks
          ?.filter { it.id != -1 }
          ?.map { desc ->
            VlcTrackOption(
              id = desc.id,
              label = desc.name.ifBlank { "Sub #${desc.id}" },
              isSelected = desc.id == activeSpuId,
            )
          }
          ?: emptyList()
      }.getOrDefault(emptyList())
  }
}

@Composable
fun rememberVlcPlaybackController(): VlcPlaybackController {
  return remember { VlcPlaybackController() }
}

@Composable
fun VlcVideoSurface(
  controller: VlcPlaybackController,
  mediaUri: String,
  startPositionMs: Long,
  isMuted: Boolean,
  subtitlesEnabled: Boolean,
  hasExternalSubtitles: Boolean,
  onEnded: () -> Unit,
  onError: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val currentOnEnded by rememberUpdatedState(onEnded)
  val currentOnError by rememberUpdatedState(onError)
  val currentSubtitlesEnabled by rememberUpdatedState(subtitlesEnabled)
  val currentHasExternal by rememberUpdatedState(hasExternalSubtitles)

  val libVLC =
    remember(context) {
      val args =
        arrayListOf(
          "--network-caching=1500",
          "--file-caching=1000",
          "--live-caching=1500",
          "--avcodec-fast",
          "--drop-late-frames",
          "--skip-frames",
        )
      LibVLC(context, args)
    }

  val mediaPlayer =
    remember(libVLC) {
      MediaPlayer(libVLC).also { mp ->
        controller.libVLC = libVLC
        controller.mediaPlayer = mp
      }
    }

  val videoLayout =
    remember(context) {
      VLCVideoLayout(context).apply {
        layoutParams =
          FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
      }
    }

  DisposableEffect(mediaPlayer, videoLayout) {
    mediaPlayer.attachViews(videoLayout, null, true, false)

    val eventListener =
      MediaPlayer.EventListener { event ->
        when (event.type) {
          MediaPlayer.Event.Buffering -> {
            controller.isBuffering = event.buffering < 100f
          }
          MediaPlayer.Event.Opening -> {
            controller.isBuffering = true
          }
          MediaPlayer.Event.Playing -> {
            controller.isPlaying = true
            controller.isBuffering = false
            controller.refreshTracks()
            if (!currentSubtitlesEnabled || currentHasExternal) {
              runCatching { mediaPlayer.spuTrack = -1 }
            }
          }
          MediaPlayer.Event.Paused -> {
            controller.isPlaying = false
            controller.isBuffering = false
          }
          MediaPlayer.Event.Stopped -> {
            controller.isPlaying = false
          }
          MediaPlayer.Event.TimeChanged -> {
            val t = event.timeChanged
            if (t >= 0L) controller.currentPositionMs = t
          }
          MediaPlayer.Event.LengthChanged -> {
            val len = event.lengthChanged
            if (len >= 0L) controller.durationMs = len
          }
          MediaPlayer.Event.ESAdded,
          MediaPlayer.Event.ESDeleted,
          MediaPlayer.Event.ESSelected,
          -> {
            controller.refreshTracks()
            if (!currentSubtitlesEnabled || currentHasExternal) {
              runCatching { mediaPlayer.spuTrack = -1 }
            }
          }
          MediaPlayer.Event.EndReached -> {
            controller.isPlaying = false
            controller.isBuffering = false
            currentOnEnded()
          }
          MediaPlayer.Event.EncounteredError -> {
            controller.isPlaying = false
            controller.isBuffering = false
            currentOnError("LibVLC: Nelze přehrát tento mediální proud.")
          }
        }
      }

    mediaPlayer.setEventListener(eventListener)

    onDispose {
      runCatching {
        mediaPlayer.setEventListener(null)
        mediaPlayer.stop()
        mediaPlayer.detachViews()
        mediaPlayer.release()
      }
      runCatching { libVLC.release() }
      controller.mediaPlayer = null
      controller.libVLC = null
    }
  }

  LaunchedEffect(mediaUri, mediaPlayer) {
    controller.loadMedia(
      vlc = libVLC,
      mp = mediaPlayer,
      uriStr = mediaUri,
      startPositionMs = startPositionMs,
      muted = isMuted,
    )
  }

  LaunchedEffect(isMuted) {
    controller.setMuted(isMuted)
  }

  LaunchedEffect(subtitlesEnabled, hasExternalSubtitles, mediaPlayer) {
    runCatching {
      if (!subtitlesEnabled || hasExternalSubtitles) {
        val currentSpu = mediaPlayer.spuTrack
        if (currentSpu != -1) {
          controller.lastRequestedSpuTrackId = currentSpu
        }
        mediaPlayer.spuTrack = -1
      } else if (controller.lastRequestedSpuTrackId != -1) {
        mediaPlayer.spuTrack = controller.lastRequestedSpuTrackId
      } else {
        val firstAvailable = mediaPlayer.spuTracks?.firstOrNull { it.id != -1 }?.id ?: -1
        if (firstAvailable != -1) {
          mediaPlayer.spuTrack = firstAvailable
        }
      }
      controller.refreshTracks()
    }
  }

  AndroidView(
    factory = { videoLayout },
    modifier = modifier,
  )
}
