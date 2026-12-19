package com.example.data.dlna

import android.util.Xml
import com.example.model.DlnaNode
import com.example.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.Collator
import java.util.Locale
import java.util.concurrent.TimeUnit

class DlnaSoapClient(
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build(),
) {

  private data class ResourceEntry(
    val url: String,
    val protocolInfo: String,
    val duration: String,
    val size: Long,
  )

  private val czechCollator: Collator =
    Collator.getInstance(Locale("cs", "CZ")).apply { strength = Collator.PRIMARY }

  suspend fun browseDirectory(
    controlUrl: String,
    objectId: String = "0",
    maxItems: Int = 600,
  ): Result<List<DlnaNode>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val collected = mutableListOf<DlnaNode>()
        var startIndex = 0
        val pageSize = 200
        var totalMatches = Int.MAX_VALUE

        while (collected.size < maxItems && startIndex < totalMatches) {
          val soapBody = buildBrowseEnvelope(objectId, startIndex, pageSize)
          val request =
            Request.Builder()
              .url(controlUrl)
              .header("Content-Type", "text/xml; charset=\"utf-8\"")
              .header(
                "SOAPACTION",
                "\"urn:schemas-upnp-org:service:ContentDirectory:1#Browse\"",
              )
              .post(soapBody.toRequestBody("text/xml; charset=utf-8".toMediaType()))
              .build()

          val responseXml =
            okHttpClient.newCall(request).execute().use { response ->
              if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
              }
              response.body?.string().orEmpty()
            }

          val parsedPage = parseSoapBrowseResponse(responseXml)
          if (parsedPage.didlXml.isBlank()) break

          val nodes = parseDidlLite(parsedPage.didlXml)
          if (nodes.isEmpty()) break

          collected.addAll(nodes)
          totalMatches =
            if (parsedPage.totalMatches > 0) parsedPage.totalMatches else collected.size
          val returned = if (parsedPage.numberReturned > 0) parsedPage.numberReturned else nodes.size
          startIndex += returned
          if (returned <= 0) break
        }

        // Mandatory user rule: Folders FIRST, then loose media files!
        collected.sortedWith { a, b ->
          when {
            a.isFolder && !b.isFolder -> -1
            !a.isFolder && b.isFolder -> 1
            else -> czechCollator.compare(a.title, b.title)
          }
        }
      }
    }

  private fun buildBrowseEnvelope(objectId: String, startingIndex: Int, requestedCount: Int): String {
    val safeId =
      objectId
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    return """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:Browse xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1">
      <ObjectID>$safeId</ObjectID>
      <BrowseFlag>BrowseDirectChildren</BrowseFlag>
      <Filter>*</Filter>
      <StartingIndex>$startingIndex</StartingIndex>
      <RequestedCount>$requestedCount</RequestedCount>
      <SortCriteria></SortCriteria>
    </u:Browse>
  </s:Body>
</s:Envelope>"""
  }

  private data class SoapPageResult(
    val didlXml: String,
    val numberReturned: Int,
    val totalMatches: Int,
  )

  private fun parseSoapBrowseResponse(xml: String): SoapPageResult {
    var didl = ""
    var numberReturned = 0
    var totalMatches = 0

    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(StringReader(xml))

    var eventType = parser.eventType
    var currentTag = ""
    while (eventType != XmlPullParser.END_DOCUMENT) {
      when (eventType) {
        XmlPullParser.START_TAG -> currentTag = parser.name.substringAfter(':').lowercase()
        XmlPullParser.TEXT -> {
          val text = parser.text.orEmpty()
          when (currentTag) {
            "result" -> didl += text
            "numberreturned" -> text.trim().toIntOrNull()?.let { numberReturned = it }
            "totalmatches" -> text.trim().toIntOrNull()?.let { totalMatches = it }
          }
        }
        XmlPullParser.END_TAG -> currentTag = ""
      }
      eventType = parser.next()
    }
    return SoapPageResult(didl.trim(), numberReturned, totalMatches)
  }

  internal fun parseDidlLite(didlXml: String): List<DlnaNode> {
    val results = mutableListOf<DlnaNode>()
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(StringReader(didlXml))

    var inContainer = false
    var inItem = false
    var currentId = ""
    var currentParentId = ""
    var currentChildCount = 0
    var currentTitle = ""
    var currentClass = ""
    var currentThumb: String? = null
    var currentSubtitleUrl: String? = null

    val itemResources = mutableListOf<ResourceEntry>()
    var currentResProtocol = ""
    var currentResDuration = ""
    var currentResSize = 0L
    var currentTag = ""

    var eventType = parser.eventType
    while (eventType != XmlPullParser.END_DOCUMENT) {
      when (eventType) {
        XmlPullParser.START_TAG -> {
          val rawName = parser.name.lowercase()
          val shortName = rawName.substringAfter(':')
          currentTag = shortName

          when (shortName) {
            "container" -> {
              inContainer = true
              inItem = false
              currentId = parser.getAttributeValue(null, "id").orEmpty()
              currentParentId = parser.getAttributeValue(null, "parentID").orEmpty()
              currentChildCount =
                parser.getAttributeValue(null, "childCount")?.toIntOrNull() ?: 0
              currentTitle = ""
              currentClass = ""
              currentThumb = null
              currentSubtitleUrl = null
              itemResources.clear()
            }
            "item" -> {
              inItem = true
              inContainer = false
              currentId = parser.getAttributeValue(null, "id").orEmpty()
              currentParentId = parser.getAttributeValue(null, "parentID").orEmpty()
              currentChildCount = 0
              currentTitle = ""
              currentClass = ""
              currentThumb = null
              currentSubtitleUrl = null
              itemResources.clear()
            }
            "res" -> {
              currentResProtocol = parser.getAttributeValue(null, "protocolInfo").orEmpty()
              currentResDuration = parser.getAttributeValue(null, "duration").orEmpty()
              currentResSize = parser.getAttributeValue(null, "size")?.toLongOrNull() ?: 0L
            }
          }
        }

        XmlPullParser.TEXT -> {
          val text = parser.text?.trim().orEmpty()
          if (text.isNotEmpty() && (inContainer || inItem)) {
            when (currentTag) {
              "title" -> if (currentTitle.isEmpty()) currentTitle = text
              "class" -> if (currentClass.isEmpty()) currentClass = text
              "albumarturi" -> if (currentThumb == null) currentThumb = text
              "captioninfoex", "captioninfo" -> {
                if (currentSubtitleUrl == null && text.startsWith("http", ignoreCase = true)) {
                  currentSubtitleUrl = text
                }
              }
              "res" -> {
                val pInfo = currentResProtocol.lowercase()
                if (pInfo.contains("image/jpeg") || pInfo.contains("image/png")) {
                  if (currentThumb == null && !currentClass.contains("imageItem", ignoreCase = true)) {
                    currentThumb = text
                  } else {
                    itemResources.add(
                      ResourceEntry(text, currentResProtocol, currentResDuration, currentResSize),
                    )
                  }
                } else if (pInfo.contains("text/srt") ||
                  pInfo.contains("text/vtt") ||
                  pInfo.contains("smi") ||
                  text.endsWith(".srt", ignoreCase = true) ||
                  text.endsWith(".vtt", ignoreCase = true)
                ) {
                  if (currentSubtitleUrl == null) currentSubtitleUrl = text
                } else {
                  itemResources.add(
                    ResourceEntry(text, currentResProtocol, currentResDuration, currentResSize),
                  )
                }
              }
            }
          }
        }

        XmlPullParser.END_TAG -> {
          val shortName = parser.name.substringAfter(':').lowercase()
          if (shortName == "container" && inContainer) {
            results.add(
              DlnaNode(
                id = currentId,
                parentId = currentParentId,
                title = currentTitle.ifBlank { currentId },
                isFolder = true,
                childCount = currentChildCount,
                thumbnailUrl = currentThumb,
                mediaType = MediaType.OTHER,
              ),
            )
            inContainer = false
          } else if (shortName == "item" && inItem) {
            val primaryRes = selectPrimaryResource(itemResources, currentClass)
            val protocol = primaryRes?.protocolInfo.orEmpty()
            val mimeType = extractMimeType(protocol, primaryRes?.url.orEmpty())
            val mediaType = classifyMedia(currentClass, mimeType, primaryRes?.url.orEmpty())
            val durationMs = parseDurationMs(primaryRes?.duration.orEmpty())
            val thumb =
              currentThumb
                ?: if (mediaType == MediaType.IMAGE) primaryRes?.url else null

            results.add(
              DlnaNode(
                id = currentId,
                parentId = currentParentId,
                title = currentTitle.ifBlank { currentId },
                isFolder = false,
                mediaUrl = primaryRes?.url,
                thumbnailUrl = thumb,
                subtitleUrl = currentSubtitleUrl,
                durationMs = durationMs,
                durationFormatted = formatDuration(durationMs),
                sizeBytes = primaryRes?.size ?: 0L,
                mimeType = mimeType,
                protocolInfo = protocol,
                mediaType = mediaType,
              ),
            )
            inItem = false
          }
          currentTag = ""
        }
      }
      eventType = parser.next()
    }

    return results
  }

  private fun selectPrimaryResource(
    entries: List<ResourceEntry>,
    upnpClass: String,
  ): ResourceEntry? {
    if (entries.isEmpty()) return null
    val wantVideo = upnpClass.contains("video", ignoreCase = true)
    val wantAudio = upnpClass.contains("audio", ignoreCase = true)
    return entries.firstOrNull { entry ->
      val p = entry.protocolInfo.lowercase()
      when {
        wantVideo -> p.contains("video/")
        wantAudio -> p.contains("audio/")
        else -> true
      }
    } ?: entries.firstOrNull()
  }

  private fun extractMimeType(protocolInfo: String, url: String): String {
    val parts = protocolInfo.split(':')
    if (parts.size >= 3 && parts[2].contains('/')) {
      return parts[2].substringBefore(';').trim()
    }
    val lower = url.lowercase()
    return when {
      lower.endsWith(".mp4") || lower.endsWith(".m4v") -> "video/mp4"
      lower.endsWith(".mkv") -> "video/x-matroska"
      lower.endsWith(".avi") -> "video/x-msvideo"
      lower.endsWith(".webm") -> "video/webm"
      lower.endsWith(".ts") -> "video/mp2t"
      lower.endsWith(".m3u8") -> "application/x-mpegURL"
      lower.endsWith(".mp3") -> "audio/mpeg"
      lower.endsWith(".flac") -> "audio/flac"
      else -> "video/*"
    }
  }

  private fun classifyMedia(upnpClass: String, mimeType: String, url: String): MediaType {
    val lowerClass = upnpClass.lowercase()
    val lowerMime = mimeType.lowercase()
    val lowerUrl = url.lowercase().substringBefore('?')
    return when {
      lowerUrl.endsWith(".srt") || lowerUrl.endsWith(".vtt") ||
        lowerUrl.endsWith(".ass") || lowerUrl.endsWith(".ssa") ||
        lowerUrl.endsWith(".sub") || lowerMime.startsWith("text/") ||
        lowerMime.contains("subrip") ->
        MediaType.SUBTITLE
      lowerClass.contains("video") || lowerMime.startsWith("video/") ||
        lowerUrl.endsWith(".mkv") || lowerUrl.endsWith(".mp4") || lowerUrl.endsWith(".avi") ||
        lowerUrl.endsWith(".mov") || lowerUrl.endsWith(".webm") || lowerUrl.endsWith(".ts") ->
        MediaType.VIDEO
      lowerClass.contains("audio") || lowerClass.contains("music") || lowerMime.startsWith("audio/") ||
        lowerUrl.endsWith(".mp3") || lowerUrl.endsWith(".flac") || lowerUrl.endsWith(".aac") ->
        MediaType.AUDIO
      lowerClass.contains("image") || lowerClass.contains("photo") || lowerMime.startsWith("image/") ->
        MediaType.IMAGE
      else -> MediaType.OTHER
    }
  }

  private fun parseDurationMs(raw: String): Long {
    if (raw.isBlank()) return 0L
    val parts = raw.trim().split(':')
    return try {
      when (parts.size) {
        3 -> {
          val h = parts[0].toLong()
          val m = parts[1].toLong()
          val secParts = parts[2].split('.')
          val s = secParts[0].toLong()
          val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
          ((h * 3600) + (m * 60) + s) * 1000L + ms
        }
        2 -> {
          val m = parts[0].toLong()
          val s = parts[1].substringBefore('.').toLong()
          ((m * 60) + s) * 1000L
        }
        else -> 0L
      }
    } catch (_: Exception) {
      0L
    }
  }

  private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }
}
