package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

data class VideoFrameModel(
  val uri: String,
)

class VideoThumbnailFetcher(
  private val context: Context,
  private val data: VideoFrameModel,
  private val options: Options,
) : Fetcher {

  override suspend fun fetch(): FetchResult? =
    extractionSemaphore.withPermit {
      withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
          if (data.uri.startsWith("http://", ignoreCase = true) ||
            data.uri.startsWith("https://", ignoreCase = true)
          ) {
            retriever.setDataSource(data.uri, emptyMap())
          } else {
            retriever.setDataSource(context, Uri.parse(data.uri))
          }
          val bitmap: Bitmap =
            retriever.getFrameAtTime(2_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
              ?: retriever.frameAtTime
              ?: return@withContext null

          DrawableResult(
            drawable = bitmap.toDrawable(context.resources),
            isSampled = true,
            dataSource = DataSource.DISK,
          )
        } catch (_: Throwable) {
          null
        } finally {
          runCatching { retriever.release() }
        }
      }
    }

  class Factory(private val context: Context) : Fetcher.Factory<VideoFrameModel> {
    override fun create(
      data: VideoFrameModel,
      options: Options,
      imageLoader: ImageLoader,
    ): Fetcher = VideoThumbnailFetcher(context, data, options)
  }

  private companion object {
    val extractionSemaphore = Semaphore(2)
  }
}
