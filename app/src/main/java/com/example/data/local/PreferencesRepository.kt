package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AppSkin
import com.example.model.BreadcrumbSegment
import com.example.model.DlnaServer
import com.example.model.PlayerEngine
import com.example.model.SubtitleEncoding
import com.example.model.SubtitleLanguage
import com.example.model.SubtitleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kinolan_prefs")

data class LastFolderState(
  val server: DlnaServer,
  val containerId: String,
  val breadcrumbs: List<BreadcrumbSegment>,
)

data class AppPreferences(
  val skin: AppSkin = AppSkin.NORDIC_LIGHT,
  val language: AppLanguage = AppLanguage.CS,
  val openLastFolderOnStartup: Boolean = true,
  val subtitleSettings: SubtitleSettings = SubtitleSettings(),
  val manualServers: List<DlnaServer> = emptyList(),
  val lastFolderState: LastFolderState? = null,
  val playerEngine: PlayerEngine = PlayerEngine.AUTO,
)

class PreferencesRepository(private val context: Context) {
  private val json = Json { ignoreUnknownKeys = true }

  private object Keys {
    val SKIN = stringPreferencesKey("skin")
    val LANGUAGE = stringPreferencesKey("language")
    val OPEN_LAST_FOLDER = booleanPreferencesKey("open_last_folder")
    val SUBTITLE_ENABLED = booleanPreferencesKey("subtitle_enabled")
    val SUBTITLE_SIZE_SP = floatPreferencesKey("subtitle_size_sp")
    val SUBTITLE_ENCODING = stringPreferencesKey("subtitle_encoding")
    val SUBTITLE_BG_ALPHA = floatPreferencesKey("subtitle_bg_alpha")
    val SUBTITLE_LANG = stringPreferencesKey("subtitle_lang")
    val SUBTITLE_AUTO_SEARCH = booleanPreferencesKey("subtitle_auto_search")
    val MANUAL_SERVERS = stringPreferencesKey("manual_servers_json")
    val LAST_SERVER_JSON = stringPreferencesKey("last_server_json")
    val LAST_CONTAINER_ID = stringPreferencesKey("last_container_id")
    val LAST_BREADCRUMBS_JSON = stringPreferencesKey("last_breadcrumbs_json")
    val PLAYER_ENGINE = stringPreferencesKey("player_engine")
  }

  val preferencesFlow: Flow<AppPreferences> =
    context.dataStore.data.map { prefs ->
      val manualServers =
        prefs[Keys.MANUAL_SERVERS]?.let { raw ->
          runCatching { json.decodeFromString<List<DlnaServer>>(raw) }.getOrNull()
        } ?: emptyList()

      val lastServer =
        prefs[Keys.LAST_SERVER_JSON]?.let { raw ->
          runCatching { json.decodeFromString<DlnaServer>(raw) }.getOrNull()
        }
      val lastContainerId = prefs[Keys.LAST_CONTAINER_ID]
      val lastBreadcrumbs =
        prefs[Keys.LAST_BREADCRUMBS_JSON]?.let { raw ->
          runCatching { json.decodeFromString<List<BreadcrumbSegment>>(raw) }.getOrNull()
        } ?: emptyList()

      val lastFolder =
        if (lastServer != null && !lastContainerId.isNullOrBlank()) {
          LastFolderState(lastServer, lastContainerId, lastBreadcrumbs)
        } else {
          null
        }

      AppPreferences(
        skin = AppSkin.fromId(prefs[Keys.SKIN] ?: AppSkin.NORDIC_LIGHT.id),
        language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: AppLanguage.CS.code),
        openLastFolderOnStartup = prefs[Keys.OPEN_LAST_FOLDER] ?: true,
        subtitleSettings =
          SubtitleSettings(
            enabledByDefault = prefs[Keys.SUBTITLE_ENABLED] ?: false,
            fontSizeSp = prefs[Keys.SUBTITLE_SIZE_SP] ?: 22f,
            encoding =
              SubtitleEncoding.fromCharset(
                prefs[Keys.SUBTITLE_ENCODING] ?: SubtitleEncoding.WINDOWS_1250.charsetName,
              ),
            backgroundAlpha = prefs[Keys.SUBTITLE_BG_ALPHA] ?: 0.65f,
            preferredLanguage =
              SubtitleLanguage.fromCode(
                prefs[Keys.SUBTITLE_LANG] ?: SubtitleLanguage.CS.iso639_1,
              ),
            autoSearchOnline = prefs[Keys.SUBTITLE_AUTO_SEARCH] ?: true,
          ),
        manualServers = manualServers,
        lastFolderState = lastFolder,
        playerEngine = PlayerEngine.fromId(prefs[Keys.PLAYER_ENGINE] ?: PlayerEngine.AUTO.id),
      )
    }

  suspend fun setSkin(skin: AppSkin) {
    context.dataStore.edit { it[Keys.SKIN] = skin.id }
  }

  suspend fun setLanguage(language: AppLanguage) {
    context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
  }

  suspend fun setOpenLastFolderOnStartup(enabled: Boolean) {
    context.dataStore.edit { it[Keys.OPEN_LAST_FOLDER] = enabled }
  }

  suspend fun setPlayerEngine(engine: PlayerEngine) {
    context.dataStore.edit { it[Keys.PLAYER_ENGINE] = engine.id }
  }

  suspend fun setSubtitlesEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.SUBTITLE_ENABLED] = enabled }
  }

  suspend fun setSubtitleLanguage(language: SubtitleLanguage) {
    context.dataStore.edit { it[Keys.SUBTITLE_LANG] = language.iso639_1 }
  }

  suspend fun setAutoSearchSubtitles(enabled: Boolean) {
    context.dataStore.edit { it[Keys.SUBTITLE_AUTO_SEARCH] = enabled }
  }

  suspend fun updateSubtitleSettings(settings: SubtitleSettings) {
    context.dataStore.edit {
      it[Keys.SUBTITLE_ENABLED] = settings.enabledByDefault
      it[Keys.SUBTITLE_SIZE_SP] = settings.fontSizeSp
      it[Keys.SUBTITLE_ENCODING] = settings.encoding.charsetName
      it[Keys.SUBTITLE_BG_ALPHA] = settings.backgroundAlpha
      it[Keys.SUBTITLE_LANG] = settings.preferredLanguage.iso639_1
      it[Keys.SUBTITLE_AUTO_SEARCH] = settings.autoSearchOnline
    }
  }

  suspend fun addManualServer(server: DlnaServer) {
    context.dataStore.edit { prefs ->
      val current =
        prefs[Keys.MANUAL_SERVERS]?.let { raw ->
          runCatching { json.decodeFromString<List<DlnaServer>>(raw) }.getOrNull()
        } ?: emptyList()
      val updated = (current.filterNot { it.udn == server.udn } + server)
      prefs[Keys.MANUAL_SERVERS] = json.encodeToString(updated)
    }
  }

  suspend fun removeManualServer(udn: String) {
    context.dataStore.edit { prefs ->
      val current =
        prefs[Keys.MANUAL_SERVERS]?.let { raw ->
          runCatching { json.decodeFromString<List<DlnaServer>>(raw) }.getOrNull()
        } ?: emptyList()
      val updated = current.filterNot { it.udn == udn }
      prefs[Keys.MANUAL_SERVERS] = json.encodeToString(updated)
    }
  }

  suspend fun saveLastFolder(
    server: DlnaServer,
    containerId: String,
    breadcrumbs: List<BreadcrumbSegment>,
  ) {
    context.dataStore.edit { prefs ->
      prefs[Keys.LAST_SERVER_JSON] = json.encodeToString(server)
      prefs[Keys.LAST_CONTAINER_ID] = containerId
      prefs[Keys.LAST_BREADCRUMBS_JSON] = json.encodeToString(breadcrumbs)
    }
  }
}
