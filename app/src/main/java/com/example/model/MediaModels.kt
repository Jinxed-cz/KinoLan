package com.example.model

import kotlinx.serialization.Serializable

enum class AppSkin(val id: String) {
  MIDNIGHT_CINEMA("MIDNIGHT_CINEMA"),
  AURORA_DARK("AURORA_DARK"),
  NORDIC_LIGHT("NORDIC_LIGHT"),
  SYSTEM("SYSTEM");

  companion object {
    fun fromId(id: String): AppSkin = entries.firstOrNull { it.id == id } ?: NORDIC_LIGHT
  }
}

enum class AppLanguage(val code: String) {
  CS("cs"),
  EN("en");

  companion object {
    fun fromCode(code: String): AppLanguage = entries.firstOrNull { it.code == code } ?: CS
  }
}

enum class SubtitleEncoding(val charsetName: String, val labelCs: String, val labelEn: String) {
  UTF_8("UTF-8", "UTF-8 (Výchozí / Univerzální)", "UTF-8 (Default / Universal)"),
  WINDOWS_1250("windows-1250", "Windows-1250 (Středoevropské)", "Windows-1250 (Central European)"),
  ISO_8859_2("ISO-8859-2", "ISO-8859-2 (Latin 2)", "ISO-8859-2 (Latin 2)"),
  WINDOWS_1251("windows-1251", "Windows-1251 (Cyrilice)", "Windows-1251 (Cyrillic)"),
  UTF_16("UTF-16", "UTF-16", "UTF-16");

  companion object {
    fun fromCharset(name: String): SubtitleEncoding =
      entries.firstOrNull { it.charsetName.equals(name, ignoreCase = true) } ?: UTF_8
  }
}

enum class SubtitleLanguage(
  val iso639_1: String,
  val iso639_2: List<String>,
  val labelCs: String,
  val labelEn: String,
) {
  CS("cs", listOf("cze", "ces", "cs", "cz"), "Čeština", "Czech"),
  SK("sk", listOf("slo", "slk", "sk"), "Slovenčina", "Slovak"),
  EN("en", listOf("eng", "en"), "Angličtina", "English"),
  DE("de", listOf("ger", "deu", "de"), "Němčina", "German"),
  PL("pl", listOf("pol", "pl"), "Polština", "Polish");

  companion object {
    fun fromCode(code: String): SubtitleLanguage =
      entries.firstOrNull { it.iso639_1.equals(code, ignoreCase = true) } ?: CS
  }
}

data class SubtitleSettings(
  val enabledByDefault: Boolean = false,
  val fontSizeSp: Float = 22f,
  val encoding: SubtitleEncoding = SubtitleEncoding.UTF_8,
  val backgroundAlpha: Float = 0.65f,
  val preferredLanguage: SubtitleLanguage = SubtitleLanguage.CS,
  val autoSearchOnline: Boolean = true,
)

enum class MediaType {
  VIDEO,
  AUDIO,
  IMAGE,
  SUBTITLE,
  OTHER,
}

@Serializable
data class DlnaServer(
  val udn: String,
  val friendlyName: String,
  val manufacturer: String = "",
  val modelName: String = "",
  val locationUrl: String,
  val controlUrl: String,
  val hostAddress: String,
  val isServiio: Boolean = false,
  val isManual: Boolean = false,
)

@Serializable
data class BreadcrumbSegment(
  val containerId: String,
  val title: String,
)

data class DlnaNode(
  val id: String,
  val parentId: String,
  val title: String,
  val isFolder: Boolean,
  val childCount: Int = 0,
  val mediaUrl: String? = null,
  val thumbnailUrl: String? = null,
  val subtitleUrl: String? = null,
  val durationMs: Long = 0L,
  val durationFormatted: String = "",
  val sizeBytes: Long = 0L,
  val mimeType: String = "",
  val protocolInfo: String = "",
  val mediaType: MediaType = MediaType.OTHER,
)

data class PlaybackItem(
  val id: String,
  val title: String,
  val uri: String,
  val thumbnailUrl: String? = null,
  val subtitleUrl: String? = null,
  val mimeType: String? = null,
  val durationMs: Long = 0L,
  val sourceLabel: String = "",
)

data class SubtitleCue(
  val startMs: Long,
  val endMs: Long,
  val text: String,
)

data class SubtitleSearchResult(
  val id: String,
  val title: String,
  val languageCode: String,
  val downloadUrl: String,
  val sourceName: String,
  val format: String = "srt",
)

enum class PlayerEngine(val id: String) {
  AUTO("AUTO"),
  EXO_FFMPEG("EXO_FFMPEG"),
  LIBVLC("LIBVLC");

  companion object {
    fun fromId(id: String): PlayerEngine = entries.firstOrNull { it.id == id } ?: AUTO
  }
}

enum class MainSection {
  SERVERS,
  PLAYLISTS,
  SETTINGS,
}
