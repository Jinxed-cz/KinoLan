package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_items",
  foreignKeys =
    [
      ForeignKey(
        entity = PlaylistEntity::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE,
      ),
    ],
  indices = [Index("playlistId")],
)
data class PlaylistItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val playlistId: Long,
  val title: String,
  val mediaUrl: String,
  val thumbnailUrl: String? = null,
  val subtitleUrl: String? = null,
  val mimeType: String? = null,
  val durationMs: Long = 0L,
  val sourceLabel: String = "",
  val sortOrder: Int = 0,
)

@Entity(tableName = "media_progress")
data class MediaProgressEntity(
  @PrimaryKey val mediaUrl: String,
  val positionMs: Long,
  val durationMs: Long,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "media_subtitles")
data class MediaSubtitleEntity(
  @PrimaryKey val mediaUrl: String,
  val subtitleUrl: String,
  val subtitleTitle: String,
  val languageCode: String,
  val updatedAt: Long = System.currentTimeMillis(),
)
