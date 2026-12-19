package com.example.data.subtitles

import com.example.model.DlnaNode
import com.example.model.MediaType
import com.example.model.SubtitleLanguage
import com.example.model.SubtitleSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ParsedMediaTitle(
  val cleanTitle: String,
  val year: Int? = null,
  val season: Int? = null,
  val episode: Int? = null,
) {
  val isSeries: Boolean
    get() = season != null && episode != null
}

class OnlineSubtitleSearcher(
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(7, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build(),
) {
  private val json = Json { ignoreUnknownKeys = true }

  fun parseMediaFilename(rawTitle: String): ParsedMediaTitle {
    var working = rawTitle
      .substringAfterLast('/')
      .replace(Regex("""\.(mkv|mp4|avi|mov|webm|ts|m4v|wmv|flv)$""", RegexOption.IGNORE_CASE), "")

    // Detect SxxExx or 1x02
    val seMatch =
      Regex("""(?:[Ss](\d{1,2})[ ._-]?[Ee](\d{1,2})|(\d{1,2})x(\d{1,2}))""")
        .find(working)
    val season = seMatch?.let { (it.groupValues[1].ifEmpty { it.groupValues[3] }).toIntOrNull() }
    val episode = seMatch?.let { (it.groupValues[2].ifEmpty { it.groupValues[4] }).toIntOrNull() }
    if (seMatch != null) {
      working = working.substring(0, seMatch.range.first)
    }

    // Detect Year (1920..2035)
    val yearMatch = Regex("""\b(19\d{2}|20[0-3]\d)\b""").find(working)
    val year = yearMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
    if (yearMatch != null) {
      working = working.substring(0, yearMatch.range.first)
    }

    // Strip release tags like 1080p, BluRay, WEB-DL, x264, CZ, EN, etc.
    working =
      working
        .replace(Regex("""[\[\(].*?[\]\)]"""), " ")
        .replace(
          Regex(
            """\b(2160p|1080p|720p|480p|4k|uhd|hdr|bluray|bdrip|brrip|web-dl|webrip|hdtv|dvdrip|x264|x265|h264|h265|hevc|aac|ac3|dts|atmos|cz|sk|en|dub|dabing|titulky|multi)\b""",
            RegexOption.IGNORE_CASE,
          ),
          " ",
        )
        .replace(Regex("""[._]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    return ParsedMediaTitle(
      cleanTitle = working.ifBlank { rawTitle },
      year = year,
      season = season,
      episode = episode,
    )
  }

  /**
   * Matches sibling subtitle files from the same DLNA/LAN folder based on filename stem and preferred language.
   */
  fun findMatchingLanSiblingSubtitles(
    targetNodeTitle: String,
    folderNodes: List<DlnaNode>,
    preferredLanguage: SubtitleLanguage,
  ): List<SubtitleSearchResult> {
    val targetStem =
      targetNodeTitle
        .replace(Regex("""\.(mkv|mp4|avi|mov|webm|ts|m4v)$""", RegexOption.IGNORE_CASE), "")
        .lowercase()
        .trim()
    val cleanTarget = parseMediaFilename(targetNodeTitle).cleanTitle.lowercase()

    val subNodes =
      folderNodes.filter { !it.isFolder && it.mediaType == MediaType.SUBTITLE && !it.mediaUrl.isNullOrBlank() }

    return subNodes
      .mapNotNull { sub ->
        val subLower = sub.title.lowercase()
        val matchesFile =
          subLower.startsWith(targetStem) ||
            (cleanTarget.length >= 3 && subLower.contains(cleanTarget))
        if (!matchesFile) return@mapNotNull null

        val matchesPreferredLang =
          preferredLanguage.iso639_2.any { code ->
            subLower.contains(".$code.") || subLower.endsWith(".$code") || subLower.contains("_$code")
          } ||
            subLower.contains(".${preferredLanguage.iso639_1}.")

        val score =
          (if (matchesPreferredLang) 10 else 0) +
            (if (subLower.startsWith(targetStem)) 5 else 0)

        score to
          SubtitleSearchResult(
            id = "lan_${sub.id}",
            title = sub.title,
            languageCode = if (matchesPreferredLang) preferredLanguage.iso639_1 else "lan",
            downloadUrl = sub.mediaUrl.orEmpty(),
            sourceName = "DLNA / LAN",
            format = subLower.substringAfterLast('.', "srt"),
          )
      }
      .sortedByDescending { it.first }
      .map { it.second }
  }

  /**
   * Keyless online search:
   * 1) Resolves IMDb ID via Cinemeta public catalog API
   * 2) Queries OpenSubtitles v3 Stremio endpoint for that IMDb ID & filters by preferredLanguage
   */
  suspend fun searchOnlineSubtitles(
    rawQuery: String,
    preferredLanguage: SubtitleLanguage,
  ): Result<List<SubtitleSearchResult>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val parsed = parseMediaFilename(rawQuery)
        val catalogType = if (parsed.isSeries) "series" else "movie"
        val imdbId =
          resolveImdbId(parsed.cleanTitle, parsed.year, catalogType)
            ?: resolveImdbId(parsed.cleanTitle, parsed.year, if (catalogType == "movie") "series" else "movie")
            ?: return@runCatching emptyList()

        val subtitleObjectId =
          if (parsed.isSeries && parsed.season != null && parsed.episode != null) {
            "$imdbId:${parsed.season}:${parsed.episode}"
          } else {
            imdbId
          }

        val primaryType = if (parsed.isSeries) "series" else "movie"
        val subs = queryOpenSubtitlesV3(primaryType, subtitleObjectId, parsed.cleanTitle, preferredLanguage)
        if (subs.isNotEmpty()) {
          subs
        } else {
          // Fallback try alternate media type if ambiguous
          val altType = if (primaryType == "movie") "series" else "movie"
          queryOpenSubtitlesV3(altType, subtitleObjectId, parsed.cleanTitle, preferredLanguage)
        }
      }
    }

  private fun resolveImdbId(title: String, year: Int?, type: String): String? {
    val encoded = URLEncoder.encode(title, "UTF-8")
    val url = "https://v3-cinemeta.strem.io/catalog/$type/top/search=$encoded.json"
    val request = Request.Builder().url(url).header("User-Agent", "KinoLAN/1.0").get().build()
    okHttpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return null
      val body = response.body?.string().orEmpty()
      if (body.isBlank()) return null
      val root = json.parseToJsonElement(body).jsonObject
      val metas = root["metas"]?.jsonArray ?: return null
      if (metas.isEmpty()) return null

      // Prefer exact year match if present
      if (year != null) {
        val yearMatch =
          metas.firstOrNull { elem ->
            val obj = elem.jsonObject
            val releaseInfo = obj["releaseInfo"]?.jsonPrimitive?.content.orEmpty()
            releaseInfo.contains(year.toString())
          }
        if (yearMatch != null) {
          return yearMatch.jsonObject["imdb_id"]?.jsonPrimitive?.content
            ?: yearMatch.jsonObject["id"]?.jsonPrimitive?.content
        }
      }

      val first = metas.first().jsonObject
      return first["imdb_id"]?.jsonPrimitive?.content
        ?: first["id"]?.jsonPrimitive?.content
    }
  }

  private fun queryOpenSubtitlesV3(
    type: String,
    id: String,
    displayTitle: String,
    preferredLanguage: SubtitleLanguage,
  ): List<SubtitleSearchResult> {
    val url = "https://opensubtitles-v3.strem.io/subtitles/$type/$id.json"
    val request = Request.Builder().url(url).header("User-Agent", "KinoLAN/1.0").get().build()
    okHttpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return emptyList()
      val body = response.body?.string().orEmpty()
      if (body.isBlank()) return emptyList()

      val root = json.parseToJsonElement(body).jsonObject
      val subtitles = root["subtitles"]?.jsonArray ?: return emptyList()
      val acceptedLangCodes = preferredLanguage.iso639_2.map { it.lowercase() }.toSet()

      return subtitles
        .mapNotNull { item ->
          val obj = item.jsonObject
          val subId = obj["id"]?.jsonPrimitive?.content.orEmpty()
          val subUrl = obj["url"]?.jsonPrimitive?.content.orEmpty()
          val lang = obj["lang"]?.jsonPrimitive?.content.orEmpty().lowercase()
          val format = obj["format"]?.jsonPrimitive?.content ?: "srt"
          if (subUrl.isBlank() || lang !in acceptedLangCodes) return@mapNotNull null

          SubtitleSearchResult(
            id = subId.ifBlank { subUrl },
            title = "$displayTitle (${preferredLanguage.labelCs})",
            languageCode = lang,
            downloadUrl = subUrl,
            sourceName = "OpenSubtitles",
            format = format,
          )
        }
        .take(15)
    }
  }
}
