package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.dlna.DlnaSoapClient
import com.example.data.dlna.UpnpDiscoveryClient
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.MediaProgressEntity
import com.example.data.local.MediaSubtitleEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.PreferencesRepository
import com.example.data.subtitles.LoadedSubtitleSource
import com.example.data.subtitles.OnlineSubtitleSearcher
import com.example.data.subtitles.SubtitleParser
import com.example.localization.stringsFor
import com.example.model.AppLanguage
import com.example.model.AppSkin
import com.example.model.BreadcrumbSegment
import com.example.model.DlnaNode
import com.example.model.DlnaServer
import com.example.model.MainSection
import com.example.model.MediaType
import com.example.model.PlaybackItem
import com.example.model.PlayerEngine
import com.example.model.SubtitleCue
import com.example.model.SubtitleEncoding
import com.example.model.SubtitleLanguage
import com.example.model.SubtitleSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SleepTimerMode {
  OFF,
  COUNTDOWN,
  END_OF_VIDEO,
}

data class SleepTimerState(
  val mode: SleepTimerMode = SleepTimerMode.OFF,
  val remainingSeconds: Long = 0L,
  val closeAppOnExpire: Boolean = true,
)

data class BrowserUiState(
  val discoveredServers: List<DlnaServer> = emptyList(),
  val isScanning: Boolean = false,
  val activeServer: DlnaServer? = null,
  val breadcrumbs: List<BreadcrumbSegment> = emptyList(),
  val nodes: List<DlnaNode> = emptyList(),
  val filterQuery: String = "",
  val isLoadingFolder: Boolean = false,
  val folderError: String? = null,
  val addServerError: String? = null,
  val isAddingServer: Boolean = false,
)

data class PlayerUiState(
  val isOpen: Boolean = false,
  val queue: List<PlaybackItem> = emptyList(),
  val currentIndex: Int = 0,
  val subtitlesEnabled: Boolean = false,
  val externalSubtitlesName: String? = null,
  val assignedSubtitleUrl: String? = null,
  val subtitleCues: List<SubtitleCue> = emptyList(),
  val resumePositionMs: Long = 0L,
  val isSearchingSubtitles: Boolean = false,
  val subtitleSearchResults: List<SubtitleSearchResult> = emptyList(),
) {
  val currentItem: PlaybackItem?
    get() = queue.getOrNull(currentIndex)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = PreferencesRepository(application)
  private val db = AppDatabase.getInstance(application)
  private val playlistDao = db.playlistDao()
  private val progressDao = db.mediaProgressDao()
  private val subtitleDao = db.mediaSubtitleDao()
  private val discoveryClient = UpnpDiscoveryClient(application)
  private val soapClient = DlnaSoapClient()
  val subtitleParser = SubtitleParser(application)
  val subtitleSearcher = OnlineSubtitleSearcher()

  val preferences: StateFlow<AppPreferences> =
    prefsRepo.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppPreferences(),
    )

  val playlists: StateFlow<List<PlaylistEntity>> =
    playlistDao
      .observePlaylists()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _currentSection = MutableStateFlow(MainSection.SERVERS)
  val currentSection: StateFlow<MainSection> = _currentSection.asStateFlow()

  private val _browserState = MutableStateFlow(BrowserUiState())
  val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

  private val _playerState = MutableStateFlow(PlayerUiState())
  val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

  private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
  val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

  private val _selectedPlaylistItems = MutableStateFlow<List<PlaylistItemEntity>>(emptyList())
  val selectedPlaylistItems: StateFlow<List<PlaylistItemEntity>> =
    _selectedPlaylistItems.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  private val _sleepTimerState = MutableStateFlow(SleepTimerState())
  val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

  private val _sleepTimerExpiredEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
  val sleepTimerExpiredEvents: SharedFlow<Boolean> = _sleepTimerExpiredEvents.asSharedFlow()

  private var sleepTimerJob: Job? = null
  private var loadedSubtitleSource: LoadedSubtitleSource? = null

  init {
    viewModelScope.launch {
      val initialPrefs = prefsRepo.preferencesFlow.first()
      _playerState.update {
        it.copy(subtitlesEnabled = initialPrefs.subtitleSettings.enabledByDefault)
      }
      if (initialPrefs.openLastFolderOnStartup && initialPrefs.lastFolderState != null) {
        val last = initialPrefs.lastFolderState
        openFolderInternal(
          server = last.server,
          containerId = last.containerId,
          breadcrumbs = last.breadcrumbs.ifEmpty { listOf(BreadcrumbSegment("0", last.server.friendlyName)) },
          saveLast = false,
        )
      }
      scanLanServers()
    }
  }

  fun selectSection(section: MainSection) {
    _currentSection.value = section
  }

  fun scanLanServers() {
    if (_browserState.value.isScanning) return
    viewModelScope.launch {
      _browserState.update { it.copy(isScanning = true) }
      val found = discoveryClient.discoverServers()
      val manual = preferences.value.manualServers
      val merged =
        (found + manual)
          .distinctBy { it.udn.ifBlank { it.controlUrl } }
          .sortedWith(compareByDescending<DlnaServer> { it.isServiio }.thenBy { it.friendlyName })
      _browserState.update { it.copy(discoveredServers = merged, isScanning = false) }
    }
  }

  fun addManualServer(hostOrUrl: String, customName: String?) {
    viewModelScope.launch {
      _browserState.update { it.copy(isAddingServer = true, addServerError = null) }
      val server = discoveryClient.probeManualServer(hostOrUrl, customName)
      if (server != null) {
        prefsRepo.addManualServer(server)
        val merged =
          (_browserState.value.discoveredServers + server)
            .distinctBy { it.udn.ifBlank { it.controlUrl } }
        _browserState.update {
          it.copy(discoveredServers = merged, isAddingServer = false, addServerError = null)
        }
        openServer(server)
      } else {
        val strings = stringsFor(preferences.value.language)
        _browserState.update {
          it.copy(isAddingServer = false, addServerError = strings.errorLoadingFolder)
        }
      }
    }
  }

  fun removeManualServer(server: DlnaServer) {
    viewModelScope.launch {
      prefsRepo.removeManualServer(server.udn)
      _browserState.update { state ->
        state.copy(
          discoveredServers = state.discoveredServers.filterNot { it.udn == server.udn },
          activeServer = if (state.activeServer?.udn == server.udn) null else state.activeServer,
        )
      }
    }
  }

  fun openServer(server: DlnaServer) {
    val rootCrumbs = listOf(BreadcrumbSegment("0", server.friendlyName))
    viewModelScope.launch {
      openFolderInternal(server, "0", rootCrumbs, saveLast = true)
    }
  }

  fun openFolder(node: DlnaNode) {
    val server = _browserState.value.activeServer ?: return
    if (!node.isFolder) return
    val nextCrumbs = _browserState.value.breadcrumbs + BreadcrumbSegment(node.id, node.title)
    viewModelScope.launch {
      openFolderInternal(server, node.id, nextCrumbs, saveLast = true)
    }
  }

  fun navigateToBreadcrumb(index: Int) {
    val server = _browserState.value.activeServer ?: return
    val crumbs = _browserState.value.breadcrumbs
    if (index !in crumbs.indices) return
    val sliced = crumbs.take(index + 1)
    viewModelScope.launch {
      openFolderInternal(server, sliced.last().containerId, sliced, saveLast = true)
    }
  }

  fun navigateUpFolder(): Boolean {
    val crumbs = _browserState.value.breadcrumbs
    return when {
      crumbs.size > 1 -> {
        navigateToBreadcrumb(crumbs.lastIndex - 1)
        true
      }
      _browserState.value.activeServer != null -> {
        backToServerList()
        true
      }
      else -> false
    }
  }

  fun backToServerList() {
    _browserState.update {
      it.copy(
        activeServer = null,
        breadcrumbs = emptyList(),
        nodes = emptyList(),
        filterQuery = "",
        folderError = null,
      )
    }
  }

  fun refreshCurrentFolder() {
    val server = _browserState.value.activeServer ?: return
    val crumbs = _browserState.value.breadcrumbs
    val containerId = crumbs.lastOrNull()?.containerId ?: "0"
    viewModelScope.launch {
      openFolderInternal(server, containerId, crumbs, saveLast = false)
    }
  }

  fun setFolderFilterQuery(query: String) {
    _browserState.update { it.copy(filterQuery = query) }
  }

  private suspend fun openFolderInternal(
    server: DlnaServer,
    containerId: String,
    breadcrumbs: List<BreadcrumbSegment>,
    saveLast: Boolean,
  ) {
    _browserState.update {
      it.copy(
        activeServer = server,
        breadcrumbs = breadcrumbs,
        isLoadingFolder = true,
        folderError = null,
        filterQuery = "",
      )
    }
    if (saveLast) {
      prefsRepo.saveLastFolder(server, containerId, breadcrumbs)
    }

    val result = soapClient.browseDirectory(server.controlUrl, containerId)
    result
      .onSuccess { nodes ->
        _browserState.update {
          it.copy(nodes = nodes, isLoadingFolder = false, folderError = null)
        }
      }
      .onFailure { err ->
        _browserState.update {
          it.copy(
            nodes = emptyList(),
            isLoadingFolder = false,
            folderError = err.message ?: "Error",
          )
        }
      }
  }

  // Playback & Persistent Manual Subtitle State
  fun playDlnaNode(node: DlnaNode) {
    val playableNodes =
      _browserState.value.nodes.filter {
        !it.isFolder && !it.mediaUrl.isNullOrBlank() &&
          (it.mediaType == MediaType.VIDEO || it.mediaType == MediaType.AUDIO)
      }
    val queue =
      playableNodes.map {
        PlaybackItem(
          id = it.id,
          title = it.title,
          uri = it.mediaUrl.orEmpty(),
          thumbnailUrl = it.thumbnailUrl,
          subtitleUrl = it.subtitleUrl,
          mimeType = it.mimeType,
          durationMs = it.durationMs,
          sourceLabel = _browserState.value.activeServer?.friendlyName ?: "DLNA",
        )
      }
    val startIdx = queue.indexOfFirst { it.id == node.id }.coerceAtLeast(0)
    if (queue.isEmpty() && !node.mediaUrl.isNullOrBlank()) {
      startPlayback(
        listOf(
          PlaybackItem(
            id = node.id,
            title = node.title,
            uri = node.mediaUrl,
            thumbnailUrl = node.thumbnailUrl,
            subtitleUrl = node.subtitleUrl,
            mimeType = node.mimeType,
            durationMs = node.durationMs,
            sourceLabel = _browserState.value.activeServer?.friendlyName ?: "DLNA",
          ),
        ),
        0,
      )
    } else if (queue.isNotEmpty()) {
      startPlayback(queue, startIdx)
    }
  }

  fun playLocalUri(uri: Uri) {
    val name = resolveDisplayName(uri) ?: "Místní médium"
    startPlayback(
      listOf(
        PlaybackItem(
          id = uri.toString(),
          title = name,
          uri = uri.toString(),
          sourceLabel = "Zařízení",
        ),
      ),
      0,
    )
  }

  fun startPlayback(queue: List<PlaybackItem>, startIndex: Int) {
    if (queue.isEmpty()) return
    val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
    val item = queue[safeIndex]

    viewModelScope.launch {
      val savedProgress = progressDao.getProgress(item.uri)?.positionMs ?: 0L
      val currentPrefs = prefsRepo.preferencesFlow.first()
      val lastSubtitleState = currentPrefs.subtitleSettings.enabledByDefault
      val preferredLang = currentPrefs.subtitleSettings.preferredLanguage
      val autoSearch = currentPrefs.subtitleSettings.autoSearchOnline
      val previouslyAssigned = subtitleDao.getAssignedSubtitle(item.uri)

      loadedSubtitleSource = null
      _playerState.value =
        PlayerUiState(
          isOpen = true,
          queue = queue,
          currentIndex = safeIndex,
          subtitlesEnabled = lastSubtitleState,
          externalSubtitlesName = null,
          assignedSubtitleUrl = null,
          subtitleCues = emptyList(),
          resumePositionMs = savedProgress,
          isSearchingSubtitles = false,
          subtitleSearchResults = emptyList(),
        )

      val lanCandidates =
        subtitleSearcher.findMatchingLanSiblingSubtitles(
          targetNodeTitle = item.title,
          folderNodes = _browserState.value.nodes,
          preferredLanguage = preferredLang,
        )
      if (lanCandidates.isNotEmpty()) {
        _playerState.update { it.copy(subtitleSearchResults = lanCandidates) }
      }

      var loadedImmediate = false
      if (previouslyAssigned != null) {
        loadedImmediate =
          loadSubtitleFromUrl(
            url = previouslyAssigned.subtitleUrl,
            fileName = previouslyAssigned.subtitleTitle,
          )
      } else if (!item.subtitleUrl.isNullOrBlank()) {
        loadedImmediate = loadSubtitleFromUrl(item.subtitleUrl, "${item.title}.srt")
      } else if (lanCandidates.isNotEmpty()) {
        val topLan = lanCandidates.first()
        loadedImmediate = loadSubtitleFromUrl(topLan.downloadUrl, topLan.title)
        if (loadedImmediate) {
          subtitleDao.upsertAssignedSubtitle(
            MediaSubtitleEntity(
              mediaUrl = item.uri,
              subtitleUrl = topLan.downloadUrl,
              subtitleTitle = topLan.title,
              languageCode = topLan.languageCode,
            ),
          )
        }
      }

      if (autoSearch) {
        runSubtitleSearchInternal(
          mediaUri = item.uri,
          query = item.title,
          preferredLang = preferredLang,
          autoAssignTopIfNoneLoaded = !loadedImmediate,
        )
      }
    }
  }

  fun skipToQueueIndex(index: Int) {
    val queue = _playerState.value.queue
    if (index !in queue.indices) return
    startPlayback(queue, index)
  }

  fun nextInQueue(): Boolean {
    val state = _playerState.value
    if (state.currentIndex + 1 < state.queue.size) {
      skipToQueueIndex(state.currentIndex + 1)
      return true
    }
    return false
  }

  fun previousInQueue(): Boolean {
    val state = _playerState.value
    if (state.currentIndex > 0) {
      skipToQueueIndex(state.currentIndex - 1)
      return true
    }
    return false
  }

  fun closePlayer() {
    _playerState.update { it.copy(isOpen = false) }
  }

  fun savePlaybackProgress(mediaUrl: String, positionMs: Long, durationMs: Long) {
    if (mediaUrl.isBlank() || durationMs <= 0L) return
    viewModelScope.launch {
      progressDao.upsertProgress(
        MediaProgressEntity(
          mediaUrl = mediaUrl,
          positionMs = if (positionMs > durationMs - 5000L) 0L else positionMs,
          durationMs = durationMs,
        ),
      )
    }
  }

  fun toggleSubtitles(): Boolean {
    val next = !_playerState.value.subtitlesEnabled
    _playerState.update { it.copy(subtitlesEnabled = next) }
    viewModelScope.launch {
      prefsRepo.setSubtitlesEnabled(next)
    }
    return next
  }

  fun loadExternalSubtitleUri(uri: Uri) {
    val fileName = resolveDisplayName(uri) ?: "titulky.srt"
    viewModelScope.launch {
      val strings = stringsFor(preferences.value.language)
      subtitleParser
        .loadFromUri(uri, fileName)
        .onSuccess { src ->
          loadedSubtitleSource = src
          val cues = subtitleParser.decodeAndParse(src, preferences.value.subtitleSettings.encoding)
          prefsRepo.setSubtitlesEnabled(true)
          _playerState.update {
            it.copy(
              subtitlesEnabled = true,
              externalSubtitlesName = src.fileName,
              subtitleCues = cues,
            )
          }
          _snackbarEvents.tryEmit(strings.subtitleLoaded(src.fileName))
        }
        .onFailure {
          _snackbarEvents.tryEmit(strings.subtitleLoadFailed)
        }
    }
  }

  private suspend fun loadSubtitleFromUrl(url: String, fileName: String): Boolean {
    return subtitleParser
      .loadFromUrl(url, fileName)
      .map { src ->
        loadedSubtitleSource = src
        val cues = subtitleParser.decodeAndParse(src, preferences.value.subtitleSettings.encoding)
        _playerState.update {
          it.copy(
            externalSubtitlesName = src.fileName,
            assignedSubtitleUrl = url,
            subtitleCues = cues,
          )
        }
        true
      }
      .getOrDefault(false)
  }

  fun searchSubtitlesForCurrentVideo(customQuery: String? = null) {
    val item = _playerState.value.currentItem ?: return
    val query = customQuery?.trim()?.takeIf { it.isNotBlank() } ?: item.title
    val preferredLang = preferences.value.subtitleSettings.preferredLanguage
    viewModelScope.launch {
      runSubtitleSearchInternal(
        mediaUri = item.uri,
        query = query,
        preferredLang = preferredLang,
        autoAssignTopIfNoneLoaded = false,
      )
    }
  }

  fun assignSubtitleSearchResult(result: SubtitleSearchResult) {
    val item = _playerState.value.currentItem ?: return
    val strings = stringsFor(preferences.value.language)
    viewModelScope.launch {
      val ok = loadSubtitleFromUrl(result.downloadUrl, "${result.title}.${result.format}")
      if (ok) {
        subtitleDao.upsertAssignedSubtitle(
          MediaSubtitleEntity(
            mediaUrl = item.uri,
            subtitleUrl = result.downloadUrl,
            subtitleTitle = result.title,
            languageCode = result.languageCode,
          ),
        )
        prefsRepo.setSubtitlesEnabled(true)
        _playerState.update { it.copy(subtitlesEnabled = true) }
        _snackbarEvents.tryEmit(strings.subtitleLoaded(result.title))
      } else {
        _snackbarEvents.tryEmit(strings.subtitleLoadFailed)
      }
    }
  }

  private suspend fun runSubtitleSearchInternal(
    mediaUri: String,
    query: String,
    preferredLang: SubtitleLanguage,
    autoAssignTopIfNoneLoaded: Boolean,
  ) {
    _playerState.update { it.copy(isSearchingSubtitles = true) }
    val lanMatches =
      subtitleSearcher.findMatchingLanSiblingSubtitles(
        targetNodeTitle = query,
        folderNodes = _browserState.value.nodes,
        preferredLanguage = preferredLang,
      )
    val onlineMatches =
      subtitleSearcher.searchOnlineSubtitles(query, preferredLang).getOrDefault(emptyList())
    val combined = (lanMatches + onlineMatches).distinctBy { it.downloadUrl }

    _playerState.update {
      it.copy(
        isSearchingSubtitles = false,
        subtitleSearchResults = combined,
      )
    }

    if (autoAssignTopIfNoneLoaded && combined.isNotEmpty() && _playerState.value.currentItem?.uri == mediaUri) {
      val top = combined.first()
      val loaded = loadSubtitleFromUrl(top.downloadUrl, "${top.title}.${top.format}")
      if (loaded) {
        subtitleDao.upsertAssignedSubtitle(
          MediaSubtitleEntity(
            mediaUrl = mediaUri,
            subtitleUrl = top.downloadUrl,
            subtitleTitle = top.title,
            languageCode = top.languageCode,
          ),
        )
      }
    }
  }

  fun setPreferredSubtitleLanguage(language: SubtitleLanguage) {
    viewModelScope.launch { prefsRepo.setSubtitleLanguage(language) }
    val currentItem = _playerState.value.currentItem
    if (_playerState.value.isOpen && currentItem != null) {
      viewModelScope.launch {
        runSubtitleSearchInternal(
          mediaUri = currentItem.uri,
          query = currentItem.title,
          preferredLang = language,
          autoAssignTopIfNoneLoaded = false,
        )
      }
    }
  }

  fun setAutoSearchSubtitles(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setAutoSearchSubtitles(enabled) }
  }

  fun updateSubtitleEncoding(encoding: SubtitleEncoding) {
    val updated = preferences.value.subtitleSettings.copy(encoding = encoding)
    viewModelScope.launch { prefsRepo.updateSubtitleSettings(updated) }
    loadedSubtitleSource?.let { src ->
      val reparsed = subtitleParser.decodeAndParse(src, encoding)
      _playerState.update { it.copy(subtitleCues = reparsed) }
    }
  }

  fun updateSubtitleFontSize(sizeSp: Float) {
    val updated = preferences.value.subtitleSettings.copy(fontSizeSp = sizeSp)
    viewModelScope.launch { prefsRepo.updateSubtitleSettings(updated) }
  }

  fun updateSubtitleBackgroundAlpha(alpha: Float) {
    val updated = preferences.value.subtitleSettings.copy(backgroundAlpha = alpha)
    viewModelScope.launch { prefsRepo.updateSubtitleSettings(updated) }
  }

  fun setSubtitlesEnabledByDefault(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setSubtitlesEnabled(enabled) }
    _playerState.update { it.copy(subtitlesEnabled = enabled) }
  }

  // Playlists
  fun selectPlaylist(playlistId: Long) {
    _selectedPlaylistId.value = playlistId
    viewModelScope.launch {
      playlistDao.observeItemsForPlaylist(playlistId).collect { items ->
        if (_selectedPlaylistId.value == playlistId) {
          _selectedPlaylistItems.value = items
        }
      }
    }
  }

  fun createPlaylist(name: String) {
    val trimmed = name.trim()
    if (trimmed.isBlank()) return
    viewModelScope.launch {
      val id = playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
      selectPlaylist(id)
    }
  }

  fun createPlaylistAndAdd(name: String, item: PlaybackItem) {
    val trimmed = name.trim()
    if (trimmed.isBlank()) return
    viewModelScope.launch {
      val id = playlistDao.insertPlaylist(PlaylistEntity(name = trimmed))
      selectPlaylist(id)
      playlistDao.insertPlaylistItem(
        PlaylistItemEntity(
          playlistId = id,
          title = item.title,
          mediaUrl = item.uri,
          thumbnailUrl = item.thumbnailUrl,
          subtitleUrl = item.subtitleUrl,
          mimeType = item.mimeType,
          durationMs = item.durationMs,
          sourceLabel = item.sourceLabel,
          sortOrder = 0,
        ),
      )
      val strings = stringsFor(preferences.value.language)
      _snackbarEvents.tryEmit(strings.addedToPlaylist(trimmed))
    }
  }

  fun renamePlaylist(id: Long, newName: String) {
    val trimmed = newName.trim()
    if (trimmed.isBlank()) return
    viewModelScope.launch { playlistDao.renamePlaylist(id, trimmed) }
  }

  fun deletePlaylist(id: Long) {
    viewModelScope.launch {
      playlistDao.deletePlaylist(id)
      if (_selectedPlaylistId.value == id) {
        _selectedPlaylistId.value = null
        _selectedPlaylistItems.value = emptyList()
      }
    }
  }

  fun addItemToPlaylist(playlist: PlaylistEntity, item: PlaybackItem) {
    viewModelScope.launch {
      val maxOrder = playlistDao.getMaxSortOrder(playlist.id)
      playlistDao.insertPlaylistItem(
        PlaylistItemEntity(
          playlistId = playlist.id,
          title = item.title,
          mediaUrl = item.uri,
          thumbnailUrl = item.thumbnailUrl,
          subtitleUrl = item.subtitleUrl,
          mimeType = item.mimeType,
          durationMs = item.durationMs,
          sourceLabel = item.sourceLabel,
          sortOrder = maxOrder + 1,
        ),
      )
      val strings = stringsFor(preferences.value.language)
      _snackbarEvents.tryEmit(strings.addedToPlaylist(playlist.name))
    }
  }

  fun movePlaylistItem(items: List<PlaylistItemEntity>, index: Int, delta: Int) {
    val targetIndex = index + delta
    if (index !in items.indices || targetIndex !in items.indices) return
    val mutable = items.toMutableList()
    val swapped = mutable.removeAt(index)
    mutable.add(targetIndex, swapped)
    val reindexed = mutable.mapIndexed { idx, entity -> entity.copy(sortOrder = idx) }
    viewModelScope.launch { playlistDao.updatePlaylistItems(reindexed) }
  }

  fun removePlaylistItem(itemId: Long) {
    viewModelScope.launch { playlistDao.deletePlaylistItem(itemId) }
  }

  fun playPlaylist(items: List<PlaylistItemEntity>, startIndex: Int = 0) {
    if (items.isEmpty()) return
    val queue =
      items.map {
        PlaybackItem(
          id = "pl_${it.id}",
          title = it.title,
          uri = it.mediaUrl,
          thumbnailUrl = it.thumbnailUrl,
          subtitleUrl = it.subtitleUrl,
          mimeType = it.mimeType,
          durationMs = it.durationMs,
          sourceLabel = it.sourceLabel,
        )
      }
    startPlayback(queue, startIndex)
  }

  // Settings
  fun setSkin(skin: AppSkin) {
    viewModelScope.launch { prefsRepo.setSkin(skin) }
  }

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch { prefsRepo.setLanguage(language) }
  }

  fun setOpenLastFolderOnStartup(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setOpenLastFolderOnStartup(enabled) }
  }

  fun setPlayerEngine(engine: PlayerEngine) {
    viewModelScope.launch { prefsRepo.setPlayerEngine(engine) }
  }

  // Sleep Timer
  fun setSleepTimerMinutes(minutes: Int) {
    sleepTimerJob?.cancel()
    val totalSec = (minutes.coerceAtLeast(1) * 60L)
    _sleepTimerState.update {
      it.copy(mode = SleepTimerMode.COUNTDOWN, remainingSeconds = totalSec)
    }
    val strings = stringsFor(preferences.value.language)
    _snackbarEvents.tryEmit(strings.sleepTimerSetMinutesMsg(minutes))
    sleepTimerJob =
      viewModelScope.launch {
        var remaining = totalSec
        while (remaining > 0L) {
          delay(1000L)
          remaining -= 1L
          _sleepTimerState.update { it.copy(remainingSeconds = remaining) }
        }
        triggerSleepTimerExpiration()
      }
  }

  fun setSleepTimerEndOfVideo() {
    sleepTimerJob?.cancel()
    _sleepTimerState.update {
      it.copy(mode = SleepTimerMode.END_OF_VIDEO, remainingSeconds = 0L)
    }
    val strings = stringsFor(preferences.value.language)
    _snackbarEvents.tryEmit(strings.sleepTimerSetEndOfVideoMsg)
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    _sleepTimerState.update {
      it.copy(mode = SleepTimerMode.OFF, remainingSeconds = 0L)
    }
  }

  fun setSleepTimerCloseApp(closeApp: Boolean) {
    _sleepTimerState.update { it.copy(closeAppOnExpire = closeApp) }
  }

  fun onVideoEndedWithSleepTimer(): Boolean {
    return if (_sleepTimerState.value.mode == SleepTimerMode.END_OF_VIDEO) {
      triggerSleepTimerExpiration()
      true
    } else {
      false
    }
  }

  private fun triggerSleepTimerExpiration() {
    val closeApp = _sleepTimerState.value.closeAppOnExpire
    sleepTimerJob?.cancel()
    _sleepTimerState.value =
      SleepTimerState(mode = SleepTimerMode.OFF, remainingSeconds = 0L, closeAppOnExpire = closeApp)
    _playerState.update { it.copy(isOpen = false) }
    val strings = stringsFor(preferences.value.language)
    _snackbarEvents.tryEmit(strings.sleepTimerExpiredMsg)
    _sleepTimerExpiredEvents.tryEmit(closeApp)
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return runCatching {
      getApplication<Application>().contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment
  }
}
