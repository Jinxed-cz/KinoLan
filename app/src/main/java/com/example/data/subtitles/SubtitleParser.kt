package com.example.data.subtitles

import android.content.Context
import android.net.Uri
import com.example.model.SubtitleCue
import com.example.model.SubtitleEncoding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

data class LoadedSubtitleSource(
  val fileName: String,
  val rawBytes: ByteArray,
)

class SubtitleParser(
  private val context: Context,
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build(),
) {

  suspend fun loadFromUri(uri: Uri, displayName: String): Result<LoadedSubtitleSource> =
    withContext(Dispatchers.IO) {
      runCatching {
        val bytes =
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Cannot open subtitle stream")
        LoadedSubtitleSource(fileName = displayName, rawBytes = bytes)
      }
    }

  suspend fun loadFromUrl(url: String, fileName: String): Result<LoadedSubtitleSource> =
    withContext(Dispatchers.IO) {
      runCatching {
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
          val rawBytes = response.body?.bytes() ?: throw IllegalStateException("Empty subtitle body")
          val finalBytes =
            if (rawBytes.size >= 2 && rawBytes[0] == 0x1f.toByte() && rawBytes[1] == 0x8b.toByte()) {
              java.util.zip.GZIPInputStream(rawBytes.inputStream()).use { it.readBytes() }
            } else {
              rawBytes
            }
          LoadedSubtitleSource(fileName = fileName, rawBytes = finalBytes)
        }
      }
    }

  fun decodeAndParse(source: LoadedSubtitleSource, encoding: SubtitleEncoding): List<SubtitleCue> {
    val charset =
      runCatching { Charset.forName(encoding.charsetName) }.getOrElse { Charsets.UTF_8 }
    val rawText =
      String(source.rawBytes, charset)
        .removePrefix("\uFEFF")
        .replace("\r\n", "\n")
        .replace('\r', '\n')

    val lowerName = source.fileName.lowercase()
    return when {
      lowerName.endsWith(".ass") || lowerName.endsWith(".ssa") || rawText.contains("[Events]") ->
        parseAss(rawText)
      rawText.trimStart().startsWith("WEBVTT", ignoreCase = true) || lowerName.endsWith(".vtt") ->
        parseSrtOrVtt(rawText)
      else -> parseSrtOrVtt(rawText)
    }
  }

  fun findCueAt(cues: List<SubtitleCue>, positionMs: Long): SubtitleCue? {
    if (cues.isEmpty()) return null
    var low = 0
    var high = cues.lastIndex
    while (low <= high) {
      val mid = (low + high) ushr 1
      val cue = cues[mid]
      when {
        positionMs < cue.startMs -> high = mid - 1
        positionMs > cue.endMs -> low = mid + 1
        else -> return cue
      }
    }
    return null
  }

  private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    val blocks = text.split(Regex("\n\\s*\n"))
    val timeRegex =
      Regex("""(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[,.]\d{3}""")

    for (block in blocks) {
      val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
      if (lines.isEmpty()) continue
      val timeLineIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
      if (timeLineIdx == -1) continue

      val timeLine = lines[timeLineIdx]
      val parts = timeLine.split("-->")
      if (parts.size < 2) continue
      val startMs = parseTimestampMs(parts[0].trim())
      val endMs = parseTimestampMs(parts[1].trim().substringBefore(' '))
      if (startMs < 0 || endMs <= startMs) continue

      val bodyLines = lines.drop(timeLineIdx + 1)
      if (bodyLines.isEmpty()) continue
      val cleaned = cleanSubtitleText(bodyLines.joinToString("\n"))
      if (cleaned.isNotBlank()) {
        cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleaned))
      }
    }
    return cues.sortedBy { it.startMs }
  }

  private fun parseAss(text: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    for (line in text.lines()) {
      if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
      val payload = line.substringAfter(':').trim()
      val parts = payload.split(',', limit = 10)
      if (parts.size < 10) continue
      val startMs = parseAssTimeMs(parts[1].trim())
      val endMs = parseAssTimeMs(parts[2].trim())
      if (startMs < 0 || endMs <= startMs) continue
      val rawDialogue = parts[9].replace("\\N", "\n").replace("\\n", "\n")
      val cleaned = cleanSubtitleText(rawDialogue)
      if (cleaned.isNotBlank()) {
        cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleaned))
      }
    }
    return cues.sortedBy { it.startMs }
  }

  private fun parseTimestampMs(raw: String): Long {
    val normalized = raw.replace(',', '.')
    val sections = normalized.split(':')
    return try {
      when (sections.size) {
        3 -> {
          val h = sections[0].toLong()
          val m = sections[1].toLong()
          val secParts = sections[2].split('.')
          val s = secParts[0].toLong()
          val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
          ((h * 3600) + (m * 60) + s) * 1000L + ms
        }
        2 -> {
          val m = sections[0].toLong()
          val secParts = sections[1].split('.')
          val s = secParts[0].toLong()
          val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
          ((m * 60) + s) * 1000L + ms
        }
        else -> -1L
      }
    } catch (_: Exception) {
      -1L
    }
  }

  private fun parseAssTimeMs(raw: String): Long {
    val parts = raw.split(':')
    if (parts.size != 3) return -1L
    return try {
      val h = parts[0].toLong()
      val m = parts[1].toLong()
      val secParts = parts[2].split('.')
      val s = secParts[0].toLong()
      val cs = secParts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
      ((h * 3600) + (m * 60) + s) * 1000L + cs * 10L
    } catch (_: Exception) {
      -1L
    }
  }

  private fun cleanSubtitleText(raw: String): String {
    return raw
      .replace(Regex("""\{\\[^}]*\}"""), "")
      .replace(Regex("""<[^>]+>"""), "")
      .trim()
  }
}
