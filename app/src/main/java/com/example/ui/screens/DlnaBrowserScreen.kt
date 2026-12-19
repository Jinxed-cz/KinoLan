package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.data.media.VideoFrameModel
import com.example.localization.LocalAppStrings
import com.example.model.DlnaNode
import com.example.model.DlnaServer
import com.example.model.MediaType
import com.example.model.PlaybackItem
import com.example.ui.BrowserUiState
import com.example.ui.components.TvInteractiveCard

@Composable
fun DlnaBrowserScreen(
  state: BrowserUiState,
  playlists: List<PlaylistEntity>,
  videoImageLoader: ImageLoader,
  isWideScreen: Boolean,
  onScanServers: () -> Unit,
  onAddManualServer: (String, String?) -> Unit,
  onRemoveManualServer: (DlnaServer) -> Unit,
  onSelectServer: (DlnaServer) -> Unit,
  onOpenFolder: (DlnaNode) -> Unit,
  onNavigateBreadcrumb: (Int) -> Unit,
  onNavigateUp: () -> Boolean,
  onBackToServers: () -> Unit,
  onRefreshFolder: () -> Unit,
  onFilterQueryChange: (String) -> Unit,
  onPlayNode: (DlnaNode) -> Unit,
  onOpenLocalUri: (Uri) -> Unit,
  onAddToPlaylist: (PlaylistEntity, PlaybackItem) -> Unit,
  onCreatePlaylistAndAdd: (String, PlaybackItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var showManualDialog by remember { mutableStateOf(false) }
  var nodeForPlaylist by remember { mutableStateOf<DlnaNode?>(null) }

  val localFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onOpenLocalUri(uri)
    }

  if (state.activeServer != null) {
    BackHandler {
      onNavigateUp()
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    if (state.activeServer == null) {
      ServerDiscoveryView(
        state = state,
        isWideScreen = isWideScreen,
        onScanServers = onScanServers,
        onShowAddManual = { showManualDialog = true },
        onOpenLocalFile = {
          localFileLauncher.launch(arrayOf("video/*", "audio/*"))
        },
        onSelectServer = onSelectServer,
        onRemoveManualServer = onRemoveManualServer,
      )
    } else {
      FolderContentsView(
        state = state,
        videoImageLoader = videoImageLoader,
        isWideScreen = isWideScreen,
        onNavigateBreadcrumb = onNavigateBreadcrumb,
        onNavigateUp = { onNavigateUp() },
        onBackToServers = onBackToServers,
        onRefreshFolder = onRefreshFolder,
        onFilterQueryChange = onFilterQueryChange,
        onOpenFolder = onOpenFolder,
        onPlayNode = onPlayNode,
        onRequestAddToPlaylist = { nodeForPlaylist = it },
      )
    }
  }

  if (showManualDialog) {
    AddManualServerDialog(
      isLoading = state.isAddingServer,
      error = state.addServerError,
      onDismiss = { showManualDialog = false },
      onConfirm = { host, name ->
        onAddManualServer(host, name)
        showManualDialog = false
      },
    )
  }

  nodeForPlaylist?.let { node ->
    val playbackItem =
      PlaybackItem(
        id = node.id,
        title = node.title,
        uri = node.mediaUrl.orEmpty(),
        thumbnailUrl = node.thumbnailUrl,
        subtitleUrl = node.subtitleUrl,
        mimeType = node.mimeType,
        durationMs = node.durationMs,
        sourceLabel = state.activeServer?.friendlyName ?: "DLNA",
      )
    PickPlaylistDialog(
      playlists = playlists,
      onDismiss = { nodeForPlaylist = null },
      onSelectPlaylist = { playlist ->
        onAddToPlaylist(playlist, playbackItem)
        nodeForPlaylist = null
      },
      onCreatePlaylist = { newName ->
        onCreatePlaylistAndAdd(newName, playbackItem)
        nodeForPlaylist = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerDiscoveryView(
  state: BrowserUiState,
  isWideScreen: Boolean,
  onScanServers: () -> Unit,
  onShowAddManual: () -> Unit,
  onOpenLocalFile: () -> Unit,
  onSelectServer: (DlnaServer) -> Unit,
  onRemoveManualServer: (DlnaServer) -> Unit,
) {
  val strings = LocalAppStrings.current
  val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
  val heroDrawable =
    if (isLightTheme) {
      R.drawable.img_cinema_hero_light_1797698033254
    } else {
      R.drawable.img_cinema_hero
    }
  val buttonShape = RoundedCornerShape(12.dp)

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = if (isWideScreen) 280.dp else 300.dp),
    contentPadding =
      PaddingValues(
        horizontal = if (isWideScreen) 24.dp else 16.dp,
        vertical = if (isWideScreen) 20.dp else 16.dp,
      ),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    // Responsive hero banner (no fixed height so text never clips at large font scales)
    item(span = { GridItemSpan(maxLineSpan) }) {
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isLightTheme) 1.dp else 2.dp,
        shadowElevation = if (isLightTheme) 3.dp else 0.dp,
        border =
          BorderStroke(
            width = 1.dp,
            brush =
              Brush.linearGradient(
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = if (isLightTheme) 0.35f else 0.65f),
                  MaterialTheme.colorScheme.secondary.copy(alpha = if (isLightTheme) 0.25f else 0.45f),
                ),
              ),
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = if (isWideScreen) 184.dp else 156.dp),
        ) {
          Image(
            painter = painterResource(id = heroDrawable),
            contentDescription = strings.serversTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
          )
          Box(
            modifier =
              Modifier
                .matchParentSize()
                .background(
                  Brush.horizontalGradient(
                    colors =
                      if (isLightTheme) {
                        listOf(
                          Color.White.copy(alpha = 0.88f),
                          Color.White.copy(alpha = 0.56f),
                          Color.Transparent,
                        )
                      } else {
                        listOf(
                          MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                          MaterialTheme.colorScheme.background.copy(alpha = 0.62f),
                          Color.Transparent,
                        )
                      },
                  ),
                ),
          )
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = if (isWideScreen) 28.dp else 20.dp, vertical = 22.dp)
                .align(Alignment.CenterStart),
          ) {
            Surface(
              shape = RoundedCornerShape(50),
              color =
                if (state.isScanning) {
                  MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                } else {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                },
              border =
                BorderStroke(
                  1.dp,
                  if (state.isScanning) {
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                  } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                  },
                ),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(7.dp)
                      .clip(CircleShape)
                      .background(
                        if (state.isScanning) {
                          MaterialTheme.colorScheme.tertiary
                        } else {
                          MaterialTheme.colorScheme.primary
                        },
                      ),
                )
                Text(
                  text =
                    if (state.isScanning) {
                      "UPnP / DLNA • ${strings.scanningLan}"
                    } else {
                      "UPnP / DLNA • ${state.discoveredServers.size} ONLINE"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (state.isScanning) {
                      MaterialTheme.colorScheme.tertiary
                    } else {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Spacer(Modifier.height(12.dp))
            Text(
              text = strings.serversTitle,
              style =
                if (isWideScreen) {
                  MaterialTheme.typography.headlineLarge
                } else {
                  MaterialTheme.typography.headlineSmall
                },
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = strings.serversSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Responsive wrapping action bar (never squishes or wraps text mid-word inside buttons)
    item(span = { GridItemSpan(maxLineSpan) }) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onScanServers,
          enabled = !state.isScanning,
          shape = buttonShape,
          modifier = Modifier.heightIn(min = 48.dp).testTag("scan_servers_button"),
        ) {
          if (state.isScanning) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = strings.scanningLan,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = strings.scanLan,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        FilledTonalButton(
          onClick = onShowAddManual,
          shape = buttonShape,
          modifier = Modifier.heightIn(min = 48.dp).testTag("add_manual_server_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = strings.addServerManual,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onOpenLocalFile,
          shape = buttonShape,
          modifier = Modifier.heightIn(min = 48.dp).testTag("open_local_file_button"),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = strings.openLocalFile,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    if (state.discoveredServers.isEmpty() && state.isScanning) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
          shadowElevation = if (isLightTheme) 1.dp else 0.dp,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
              text = strings.scanningLan,
              style = MaterialTheme.typography.titleMedium,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else if (state.discoveredServers.isEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
          shadowElevation = if (isLightTheme) 2.dp else 0.dp,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
              modifier = Modifier.size(64.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Router,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(32.dp),
                )
              }
            }
            Spacer(Modifier.height(16.dp))
            Text(
              text = strings.noServersFoundTitle,
              style = MaterialTheme.typography.titleLarge,
              textAlign = TextAlign.Center,
              modifier = Modifier.widthIn(max = 460.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text = strings.noServersFoundDesc,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.widthIn(max = 480.dp),
            )
            Spacer(Modifier.height(18.dp))
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = onScanServers,
                shape = buttonShape,
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.scanLan, maxLines = 1, softWrap = false)
              }
              FilledTonalButton(
                onClick = onShowAddManual,
                shape = buttonShape,
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.addServerManual, maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }
    } else {
      items(state.discoveredServers, key = { it.udn }) { server ->
        TvInteractiveCard(
          onClick = { onSelectServer(server) },
          containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isLightTheme) 0.96f else 0.88f),
          modifier = Modifier.fillMaxWidth().testTag("server_card_${server.hostAddress}"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color =
                if (server.isServiio) {
                  MaterialTheme.colorScheme.secondaryContainer
                } else {
                  MaterialTheme.colorScheme.primaryContainer
                },
              modifier = Modifier.size(52.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Cast,
                  contentDescription = server.friendlyName,
                  tint =
                    if (server.isServiio) {
                      MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
              }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = server.friendlyName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(3.dp))
              Text(
                text = server.hostAddress,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (server.isServiio || server.isManual) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  if (server.isServiio) {
                    BadgeChip(
                      text = strings.serviioBadge,
                      container = MaterialTheme.colorScheme.secondaryContainer,
                      content = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                  if (server.isManual) {
                    BadgeChip(
                      text = strings.manualBadge,
                      container = MaterialTheme.colorScheme.primaryContainer,
                      content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
              }
            }

            if (server.isManual) {
              IconButton(onClick = { onRemoveManualServer(server) }) {
                Icon(
                  Icons.Default.DeleteOutline,
                  contentDescription = strings.delete,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FolderContentsView(
  state: BrowserUiState,
  videoImageLoader: ImageLoader,
  isWideScreen: Boolean,
  onNavigateBreadcrumb: (Int) -> Unit,
  onNavigateUp: () -> Unit,
  onBackToServers: () -> Unit,
  onRefreshFolder: () -> Unit,
  onFilterQueryChange: (String) -> Unit,
  onOpenFolder: (DlnaNode) -> Unit,
  onPlayNode: (DlnaNode) -> Unit,
  onRequestAddToPlaylist: (DlnaNode) -> Unit,
) {
  val strings = LocalAppStrings.current
  val filteredNodes =
    remember(state.nodes, state.filterQuery) {
      val q = state.filterQuery.trim()
      val list =
        if (q.isEmpty()) {
          state.nodes
        } else {
          state.nodes.filter { it.title.contains(q, ignoreCase = true) }
        }
      // Guarantee folders strictly precede loose files even after filtering
      val folders = list.filter { it.isFolder }
      val files = list.filter { !it.isFolder }
      folders + files
    }

  val folders = remember(filteredNodes) { filteredNodes.filter { it.isFolder } }
  val files = remember(filteredNodes) { filteredNodes.filter { !it.isFolder } }

  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
    // Adaptive Top Navigation Bar: compact icon buttons on phones so breadcrumbs never collapse
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (isWideScreen) {
        FilledTonalButton(
          onClick = onNavigateUp,
          modifier = Modifier.heightIn(min = 48.dp).testTag("folder_up_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToParent)
          Spacer(Modifier.width(4.dp))
          Text(strings.backToParent, maxLines = 1, softWrap = false)
        }

        OutlinedButton(
          onClick = onBackToServers,
          modifier = Modifier.heightIn(min = 48.dp).testTag("change_server_button"),
        ) {
          Icon(Icons.Default.Router, contentDescription = strings.changeServer)
          Spacer(Modifier.width(4.dp))
          Text(strings.changeServer, maxLines = 1, softWrap = false)
        }
      } else {
        IconButton(
          onClick = onNavigateUp,
          modifier = Modifier.testTag("folder_up_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backToParent)
        }

        IconButton(
          onClick = onBackToServers,
          modifier = Modifier.testTag("change_server_button"),
        ) {
          Icon(Icons.Default.Router, contentDescription = strings.changeServer)
        }
      }

      LazyRow(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        itemsIndexed(state.breadcrumbs) { index, crumb ->
          AssistChip(
            onClick = { onNavigateBreadcrumb(index) },
            label = {
              Text(
                text = crumb.title,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            },
          )
          if (index < state.breadcrumbs.lastIndex) {
            Icon(
              Icons.Default.ChevronRight,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      IconButton(onClick = onRefreshFolder) {
        Icon(Icons.Default.Refresh, contentDescription = strings.retry)
      }
    }

    Spacer(Modifier.height(8.dp))

    // Filter + Folders-first hint
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = state.filterQuery,
        onValueChange = onFilterQueryChange,
        placeholder = { Text(strings.searchInFolder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (state.filterQuery.isNotEmpty()) {
            IconButton(onClick = { onFilterQueryChange("") }) {
              Icon(Icons.Default.Close, contentDescription = strings.cancel)
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.weight(1f).testTag("folder_filter_input"),
      )

      if (isWideScreen) {
        Text(
          text = "${strings.foldersFirstHint} • ${strings.itemsCount(filteredNodes.size)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(Modifier.height(10.dp))

    when {
      state.isLoadingFolder -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text(strings.loadingFolder, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }

      state.folderError != null -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = strings.errorLoadingFolder,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = state.folderError,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRefreshFolder) {
              Text(strings.retry)
            }
          }
        }
      }

      filteredNodes.isEmpty() -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              Icons.Default.FolderOpen,
              contentDescription = null,
              modifier = Modifier.size(48.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(strings.emptyFolderTitle, style = MaterialTheme.typography.titleMedium)
            Text(
              strings.emptyFolderDesc,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      else -> {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = if (isWideScreen) 240.dp else 300.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          // 1) FOLDERS FIRST
          items(folders, key = { "dir_${it.id}" }) { folder ->
            TvInteractiveCard(
              onClick = { onOpenFolder(folder) },
              modifier = Modifier.fillMaxWidth().testTag("dlna_folder_${folder.id}"),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Folder,
                      contentDescription = strings.folderLabel,
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = folder.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (folder.childCount > 0) {
                    Text(
                      text = strings.itemsCount(folder.childCount),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Icon(
                  Icons.Default.ChevronRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // 2) MEDIA FILES WITH VIDEO THUMBNAILS
          items(files, key = { "file_${it.id}" }) { file ->
            MediaFileCard(
              node = file,
              videoImageLoader = videoImageLoader,
              onPlay = { onPlayNode(file) },
              onAddToPlaylist = { onRequestAddToPlaylist(file) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MediaFileCard(
  node: DlnaNode,
  videoImageLoader: ImageLoader,
  onPlay: () -> Unit,
  onAddToPlaylist: () -> Unit,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current

  TvInteractiveCard(
    onClick = onPlay,
    modifier = Modifier.fillMaxWidth().testTag("dlna_file_${node.id}"),
  ) {
    Column {
      // Video / Media Thumbnail Preview directly in list
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        val thumbModel: Any? =
          when {
            !node.thumbnailUrl.isNullOrBlank() -> node.thumbnailUrl
            node.mediaType == MediaType.VIDEO && !node.mediaUrl.isNullOrBlank() ->
              VideoFrameModel(node.mediaUrl)
            else -> null
          }

        if (thumbModel != null) {
          AsyncImage(
            model =
              ImageRequest.Builder(context)
                .data(thumbModel)
                .crossfade(true)
                .build(),
            imageLoader = videoImageLoader,
            contentDescription = node.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector =
                when (node.mediaType) {
                  MediaType.VIDEO -> Icons.Default.VideoFile
                  MediaType.AUDIO -> Icons.Default.AudioFile
                  MediaType.IMAGE -> Icons.Default.Image
                  MediaType.SUBTITLE -> Icons.Default.Subtitles
                  MediaType.OTHER -> Icons.Default.Movie
                },
              contentDescription = node.title,
              tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
              modifier = Modifier.size(44.dp),
            )
          }
        }

        // Play indicator overlay
        Surface(
          shape = RoundedCornerShape(50),
          color = Color.Black.copy(alpha = 0.58f),
          modifier = Modifier.align(Alignment.Center).size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              Icons.Default.PlayArrow,
              contentDescription = strings.play,
              tint = Color.White,
            )
          }
        }

        // Duration badge
        if (node.durationFormatted.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.78f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
          ) {
            Text(
              text = node.durationFormatted,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }

        // Subtitle badge if DLNA server advertised captions
        if (!node.subtitleUrl.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
          ) {
            Text(
              text = "SUB",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }

      Column(modifier = Modifier.padding(12.dp)) {
        Text(
          text = node.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          val metaParts =
            listOfNotNull(
              node.mimeType.substringAfter('/').uppercase().takeIf { it.isNotBlank() && it != "*" },
              formatBytes(node.sizeBytes).takeIf { it.isNotBlank() },
            )
          Text(
            text = metaParts.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )

          IconButton(
            onClick = onAddToPlaylist,
          ) {
            Icon(
              Icons.AutoMirrored.Filled.PlaylistAdd,
              contentDescription = strings.addToPlaylist,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BadgeChip(text: String, container: Color, content: Color) {
  Surface(shape = RoundedCornerShape(6.dp), color = container) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = content,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}

@Composable
private fun AddManualServerDialog(
  isLoading: Boolean,
  error: String?,
  onDismiss: () -> Unit,
  onConfirm: (String, String?) -> Unit,
) {
  val strings = LocalAppStrings.current
  var host by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.addServerDialogTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = host,
          onValueChange = { host = it },
          label = { Text(strings.addServerHostHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("manual_server_host_input"),
        )
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings.addServerNameHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("manual_server_name_input"),
        )
        if (!error.isNullOrBlank()) {
          Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(host, name.takeIf { it.isNotBlank() }) },
        enabled = host.isNotBlank() && !isLoading,
      ) {
        Text(strings.add)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

@Composable
fun PickPlaylistDialog(
  playlists: List<PlaylistEntity>,
  onDismiss: () -> Unit,
  onSelectPlaylist: (PlaylistEntity) -> Unit,
  onCreatePlaylist: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var newName by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.choosePlaylist) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (playlists.isNotEmpty()) {
          LazyColumn(modifier = Modifier.height(180.dp)) {
            items(playlists, key = { it.id }) { pl ->
              Surface(
                shape = MaterialTheme.shapes.small,
                tonalElevation = 2.dp,
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable { onSelectPlaylist(pl) },
              ) {
                Text(
                  text = pl.name,
                  style = MaterialTheme.typography.bodyLarge,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }
        }
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text(strings.newPlaylist) },
          placeholder = { Text(strings.playlistNameHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { if (newName.isNotBlank()) onCreatePlaylist(newName) },
        enabled = newName.isNotBlank(),
      ) {
        Text(strings.add)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}

fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return ""
  val kb = 1024.0
  val mb = kb * 1024
  val gb = mb * 1024
  return when {
    bytes >= gb -> String.format("%.2f GB", bytes / gb)
    bytes >= mb -> String.format("%.1f MB", bytes / mb)
    bytes >= kb -> String.format("%.0f KB", bytes / kb)
    else -> "$bytes B"
  }
}
