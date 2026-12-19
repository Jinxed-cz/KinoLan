package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import com.example.data.media.VideoThumbnailFetcher
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.model.MainSection
import com.example.ui.MainViewModel
import com.example.ui.components.FuturisticBackdrop
import com.example.ui.screens.DlnaBrowserScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.KinoLanTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: MainViewModel = viewModel()
      KinoLanApp(viewModel = viewModel)
    }
  }
}

@Composable
fun KinoLanApp(viewModel: MainViewModel) {
  val context = LocalContext.current
  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val currentSection by viewModel.currentSection.collectAsStateWithLifecycle()
  val browserState by viewModel.browserState.collectAsStateWithLifecycle()
  val playerState by viewModel.playerState.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
  val selectedPlaylistItems by viewModel.selectedPlaylistItems.collectAsStateWithLifecycle()
  val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(Unit) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.sleepTimerExpiredEvents.collect { shouldCloseApp ->
      if (shouldCloseApp) {
        (context as? Activity)?.finish()
      }
    }
  }

  val videoImageLoader =
    remember(context) {
      ImageLoader.Builder(context)
        .components { add(VideoThumbnailFetcher.Factory(context)) }
        .crossfade(true)
        .build()
    }

  val strings = stringsFor(prefs.language)

  KinoLanTheme(skin = prefs.skin) {
    CompositionLocalProvider(LocalAppStrings provides strings) {
      if (playerState.isOpen) {
        PlayerScreen(
          playerState = playerState,
          subtitleSettings = prefs.subtitleSettings,
          sleepTimerState = sleepTimerState,
          language = prefs.language,
          defaultEngine = prefs.playerEngine,
          subtitleParser = viewModel.subtitleParser,
          onToggleSubtitles = { viewModel.toggleSubtitles() },
          onLoadExternalSubtitleUri = viewModel::loadExternalSubtitleUri,
          onSearchSubtitlesOnline = viewModel::searchSubtitlesForCurrentVideo,
          onAssignSubtitleResult = viewModel::assignSubtitleSearchResult,
          onChangeSubtitleEncoding = viewModel::updateSubtitleEncoding,
          onChangeSubtitleSize = viewModel::updateSubtitleFontSize,
          onChangeSubtitleBgAlpha = viewModel::updateSubtitleBackgroundAlpha,
          onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
          onSetSleepTimerEndOfVideo = viewModel::setSleepTimerEndOfVideo,
          onCancelSleepTimer = viewModel::cancelSleepTimer,
          onToggleSleepTimerCloseApp = viewModel::setSleepTimerCloseApp,
          onVideoEndedWithSleepTimer = viewModel::onVideoEndedWithSleepTimer,
          onNextTrack = viewModel::nextInQueue,
          onPreviousTrack = viewModel::previousInQueue,
          onSaveProgress = viewModel::savePlaybackProgress,
          onClose = viewModel::closePlayer,
        )
      } else {
        FuturisticBackdrop {
          BoxWithConstraints(
            modifier =
              Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { event ->
                  if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                  when (event.key) {
                    Key.One -> {
                      viewModel.selectSection(MainSection.SERVERS)
                      true
                    }
                    Key.Two -> {
                      viewModel.selectSection(MainSection.PLAYLISTS)
                      true
                    }
                    Key.Three -> {
                      viewModel.selectSection(MainSection.SETTINGS)
                      true
                    }
                    else -> false
                  }
                },
          ) {
            val isWideScreen = maxWidth >= 700.dp

            val navItems =
              listOf(
                Triple(MainSection.SERVERS, strings.navServers, Icons.Default.Router),
                Triple(
                  MainSection.PLAYLISTS,
                  strings.navPlaylists,
                  Icons.AutoMirrored.Filled.QueueMusic,
                ),
                Triple(MainSection.SETTINGS, strings.navSettings, Icons.Default.Settings),
              )

            Scaffold(
              containerColor = Color.Transparent,
              contentWindowInsets = WindowInsets.safeDrawing,
              snackbarHost = { SnackbarHost(snackbarHostState) },
              bottomBar = {
                if (!isWideScreen) {
                  NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 2.dp,
                    modifier = Modifier.navigationBarsPadding(),
                  ) {
                    navItems.forEach { (section, label, icon) ->
                      NavigationBarItem(
                        selected = currentSection == section,
                        onClick = { viewModel.selectSection(section) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = {
                          Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                          )
                        },
                        modifier = Modifier.testTag("nav_${section.name.lowercase()}"),
                      )
                    }
                  }
                }
              },
            ) { innerPadding ->
              Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isWideScreen) {
                  NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier.fillMaxHeight(),
                    header = {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 14.dp),
                      ) {
                        Surface(
                          shape = MaterialTheme.shapes.medium,
                          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                          modifier = Modifier.size(46.dp),
                        ) {
                          Box(contentAlignment = Alignment.Center) {
                            Icon(
                              painter = painterResource(id = R.drawable.ic_launcher_foreground),
                              contentDescription = strings.appName,
                              tint = Color.Unspecified,
                              modifier = Modifier.size(36.dp),
                            )
                          }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                          text = strings.appName,
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.primary,
                          maxLines = 1,
                          softWrap = false,
                        )
                      }
                    },
                  ) {
                    navItems.forEach { (section, label, icon) ->
                      NavigationRailItem(
                        selected = currentSection == section,
                        onClick = { viewModel.selectSection(section) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = {
                          Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                          )
                        },
                        modifier = Modifier.testTag("rail_${section.name.lowercase()}"),
                      )
                    }
                  }
                  VerticalDivider(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    thickness = 1.dp,
                  )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                  when (currentSection) {
                    MainSection.SERVERS ->
                      DlnaBrowserScreen(
                        state = browserState,
                        playlists = playlists,
                        videoImageLoader = videoImageLoader,
                        isWideScreen = isWideScreen,
                        onScanServers = viewModel::scanLanServers,
                        onAddManualServer = viewModel::addManualServer,
                        onRemoveManualServer = viewModel::removeManualServer,
                        onSelectServer = viewModel::openServer,
                        onOpenFolder = viewModel::openFolder,
                        onNavigateBreadcrumb = viewModel::navigateToBreadcrumb,
                        onNavigateUp = viewModel::navigateUpFolder,
                        onBackToServers = viewModel::backToServerList,
                        onRefreshFolder = viewModel::refreshCurrentFolder,
                        onFilterQueryChange = viewModel::setFolderFilterQuery,
                        onPlayNode = viewModel::playDlnaNode,
                        onOpenLocalUri = viewModel::playLocalUri,
                        onAddToPlaylist = viewModel::addItemToPlaylist,
                        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAdd,
                      )

                    MainSection.PLAYLISTS ->
                      PlaylistsScreen(
                        playlists = playlists,
                        selectedPlaylistId = selectedPlaylistId,
                        selectedItems = selectedPlaylistItems,
                        isWideScreen = isWideScreen,
                        onSelectPlaylist = viewModel::selectPlaylist,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onMoveItem = viewModel::movePlaylistItem,
                        onRemoveItem = viewModel::removePlaylistItem,
                        onPlayPlaylist = viewModel::playPlaylist,
                      )

                    MainSection.SETTINGS ->
                      SettingsScreen(
                        preferences = prefs,
                        sleepTimerState = sleepTimerState,
                        onSelectSkin = viewModel::setSkin,
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleOpenLastFolder = viewModel::setOpenLastFolderOnStartup,
                        onToggleSubtitlesDefault = viewModel::setSubtitlesEnabledByDefault,
                        onChangeSubtitleSize = viewModel::updateSubtitleFontSize,
                        onChangeSubtitleEncoding = viewModel::updateSubtitleEncoding,
                        onSelectSubtitleLanguage = viewModel::setPreferredSubtitleLanguage,
                        onToggleAutoSearchSubtitles = viewModel::setAutoSearchSubtitles,
                        onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                        onSetSleepTimerEndOfVideo = viewModel::setSleepTimerEndOfVideo,
                        onCancelSleepTimer = viewModel::cancelSleepTimer,
                        onToggleSleepTimerCloseApp = viewModel::setSleepTimerCloseApp,
                        onSelectPlayerEngine = viewModel::setPlayerEngine,
                      )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
