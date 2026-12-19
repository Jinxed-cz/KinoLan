package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.localization.LocalAppStrings
import com.example.ui.components.TvInteractiveCard

@Composable
fun PlaylistsScreen(
  playlists: List<PlaylistEntity>,
  selectedPlaylistId: Long?,
  selectedItems: List<PlaylistItemEntity>,
  isWideScreen: Boolean,
  onSelectPlaylist: (Long) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onRenamePlaylist: (Long, String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onMoveItem: (List<PlaylistItemEntity>, Int, Int) -> Unit,
  onRemoveItem: (Long) -> Unit,
  onPlayPlaylist: (List<PlaylistItemEntity>, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var showCreateDialog by remember { mutableStateOf(false) }
  var playlistToRename by remember { mutableStateOf<PlaylistEntity?>(null) }

  Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(strings.playlistsTitle, style = MaterialTheme.typography.headlineMedium)
      Button(
        onClick = { showCreateDialog = true },
        modifier = Modifier.testTag("new_playlist_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(strings.newPlaylist)
      }
    }

    Spacer(Modifier.height(14.dp))

    if (playlists.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
          )
          Spacer(Modifier.height(12.dp))
          Text(strings.emptyPlaylistsTitle, style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(6.dp))
          Text(
            strings.emptyPlaylistsDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else if (isWideScreen) {
      // Adaptive List-Detail layout for TV & Tablets
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        LazyColumn(
          modifier = Modifier.weight(0.38f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(playlists, key = { it.id }) { pl ->
            PlaylistHeaderCard(
              playlist = pl,
              selected = pl.id == selectedPlaylistId,
              onSelect = { onSelectPlaylist(pl.id) },
              onRename = { playlistToRename = pl },
              onDelete = { onDeletePlaylist(pl.id) },
            )
          }
        }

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
          tonalElevation = 1.dp,
          modifier = Modifier.weight(0.62f).fillMaxHeight(),
        ) {
          PlaylistItemsPane(
            selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId },
            items = selectedItems,
            onPlayAll = { onPlayPlaylist(selectedItems, 0) },
            onPlayFrom = { idx -> onPlayPlaylist(selectedItems, idx) },
            onMoveItem = { idx, delta -> onMoveItem(selectedItems, idx, delta) },
            onRemoveItem = onRemoveItem,
          )
        }
      }
    } else {
      // Compact stacked layout for phones
      Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyColumn(
          modifier = Modifier.weight(0.42f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(playlists, key = { it.id }) { pl ->
            PlaylistHeaderCard(
              playlist = pl,
              selected = pl.id == selectedPlaylistId,
              onSelect = { onSelectPlaylist(pl.id) },
              onRename = { playlistToRename = pl },
              onDelete = { onDeletePlaylist(pl.id) },
            )
          }
        }

        HorizontalDivider()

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
          tonalElevation = 1.dp,
          modifier = Modifier.weight(0.58f).fillMaxWidth(),
        ) {
          PlaylistItemsPane(
            selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId },
            items = selectedItems,
            onPlayAll = { onPlayPlaylist(selectedItems, 0) },
            onPlayFrom = { idx -> onPlayPlaylist(selectedItems, idx) },
            onMoveItem = { idx, delta -> onMoveItem(selectedItems, idx, delta) },
            onRemoveItem = onRemoveItem,
          )
        }
      }
    }
  }

  if (showCreateDialog) {
    PlaylistNameDialog(
      title = strings.newPlaylist,
      initialValue = "",
      onDismiss = { showCreateDialog = false },
      onConfirm = { name ->
        onCreatePlaylist(name)
        showCreateDialog = false
      },
    )
  }

  playlistToRename?.let { pl ->
    PlaylistNameDialog(
      title = strings.renamePlaylist,
      initialValue = pl.name,
      onDismiss = { playlistToRename = null },
      onConfirm = { name ->
        onRenamePlaylist(pl.id, name)
        playlistToRename = null
      },
    )
  }
}

@Composable
private fun PlaylistHeaderCard(
  playlist: PlaylistEntity,
  selected: Boolean,
  onSelect: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  TvInteractiveCard(
    onClick = onSelect,
    selected = selected,
    modifier = Modifier.fillMaxWidth().testTag("playlist_card_${playlist.id}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        Icons.Default.PlaylistPlay,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
      Spacer(Modifier.width(10.dp))
      Text(
        text = playlist.name,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onRename) {
        Icon(Icons.Default.Edit, contentDescription = strings.renamePlaylist, modifier = Modifier.size(19.dp))
      }
      IconButton(onClick = onDelete) {
        Icon(Icons.Default.Delete, contentDescription = strings.deletePlaylist, modifier = Modifier.size(19.dp))
      }
    }
  }
}

@Composable
private fun PlaylistItemsPane(
  selectedPlaylist: PlaylistEntity?,
  items: List<PlaylistItemEntity>,
  onPlayAll: () -> Unit,
  onPlayFrom: (Int) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (Long) -> Unit,
) {
  val strings = LocalAppStrings.current
  Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
    if (selectedPlaylist == null) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = strings.choosePlaylist,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      return
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = selectedPlaylist.name,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (items.isNotEmpty()) {
        FilledTonalButton(onClick = onPlayAll, modifier = Modifier.testTag("play_all_playlist_button")) {
          Icon(Icons.Default.PlayArrow, contentDescription = null)
          Spacer(Modifier.width(4.dp))
          Text(strings.playAll)
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    if (items.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = strings.emptyPlaylistItems,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        itemsIndexed(items, key = { _, item -> item.id }) { idx, item ->
          TvInteractiveCard(
            onClick = { onPlayFrom(idx) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${idx + 1}.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(28.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (item.sourceLabel.isNotBlank()) {
                  Text(
                    text = item.sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              IconButton(onClick = { onMoveItem(idx, -1) }, enabled = idx > 0) {
                Icon(Icons.Default.ArrowUpward, contentDescription = strings.moveUp, modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { onMoveItem(idx, 1) }, enabled = idx < items.lastIndex) {
                Icon(Icons.Default.ArrowDownward, contentDescription = strings.moveDown, modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { onRemoveItem(item.id) }) {
                Icon(Icons.Default.Delete, contentDescription = strings.remove, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlaylistNameDialog(
  title: String,
  initialValue: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var name by remember { mutableStateOf(initialValue) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(strings.playlistNameHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name) },
        enabled = name.isNotBlank(),
      ) {
        Text(strings.confirm)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
