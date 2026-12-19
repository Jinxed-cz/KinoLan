package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC, id ASC")
  fun observeItemsForPlaylist(playlistId: Long): Flow<List<PlaylistItemEntity>>

  @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
  fun observeItemCount(playlistId: Long): Flow<Int>

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
  suspend fun getMaxSortOrder(playlistId: Long): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Query("UPDATE playlists SET name = :name WHERE id = :id")
  suspend fun renamePlaylist(id: Long, name: String)

  @Query("DELETE FROM playlists WHERE id = :id")
  suspend fun deletePlaylist(id: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylistItem(item: PlaylistItemEntity): Long

  @Update
  suspend fun updatePlaylistItems(items: List<PlaylistItemEntity>)

  @Query("DELETE FROM playlist_items WHERE id = :itemId")
  suspend fun deletePlaylistItem(itemId: Long)
}

@Dao
interface MediaProgressDao {
  @Query("SELECT * FROM media_progress WHERE mediaUrl = :url LIMIT 1")
  suspend fun getProgress(url: String): MediaProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProgress(progress: MediaProgressEntity)
}

@Dao
interface MediaSubtitleDao {
  @Query("SELECT * FROM media_subtitles WHERE mediaUrl = :url LIMIT 1")
  suspend fun getAssignedSubtitle(url: String): MediaSubtitleEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAssignedSubtitle(entity: MediaSubtitleEntity)
}
