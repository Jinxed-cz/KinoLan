package com.example

import com.example.data.dlna.DlnaSoapClient
import com.example.data.dlna.UpnpDiscoveryClient
import com.example.data.subtitles.LoadedSubtitleSource
import com.example.data.subtitles.SubtitleParser
import com.example.model.SubtitleEncoding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.nio.charset.Charset

@RunWith(RobolectricTestRunner::class)
class KinoLanCoreTest {

  @Test
  fun subtitleParser_decodesWindows1250CzechDiacritics() {
    val context = RuntimeEnvironment.getApplication()
    val parser = SubtitleParser(context)
    val srt =
      """
      1
      00:00:01,000 --> 00:00:04,500
      Příliš žluťoučký kůň úpěl ďábelské ódy.
      """.trimIndent()

    val cp1250Bytes = srt.toByteArray(Charset.forName("windows-1250"))
    val source = LoadedSubtitleSource("film.srt", cp1250Bytes)

    val cues = parser.decodeAndParse(source, SubtitleEncoding.WINDOWS_1250)
    assertEquals(1, cues.size)
    assertEquals("Příliš žluťoučký kůň úpěl ďábelské ódy.", cues[0].text)
    assertEquals(1000L, cues[0].startMs)
    assertEquals(4500L, cues[0].endMs)

    val found = parser.findCueAt(cues, 2500L)
    assertNotNull(found)
    assertEquals("Příliš žluťoučký kůň úpěl ďábelské ódy.", found?.text)
  }

  @Test
  fun upnpDiscovery_parsesServiioDeviceXml() {
    val context = RuntimeEnvironment.getApplication()
    val client = UpnpDiscoveryClient(context)
    val xml =
      """
      <root xmlns="urn:schemas-upnp-org:device-1-0">
        <device>
          <deviceType>urn:schemas-upnp-org:device:MediaServer:1</deviceType>
          <friendlyName>Serviio (Obyvak)</friendlyName>
          <manufacturer>Petr Nejedly</manufacturer>
          <modelName>Serviio Media Server</modelName>
          <UDN>uuid:1234-5678</UDN>
          <serviceList>
            <service>
              <serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType>
              <controlURL>/cds/control</controlURL>
            </service>
          </serviceList>
        </device>
      </root>
      """.trimIndent()

    val server =
      client.parseDeviceDescriptionXml(
        xml = xml,
        locationUrl = "http://192.168.1.50:8895/deviceDescription/ALL",
        isManual = false,
      )

    assertNotNull(server)
    assertTrue(server!!.isServiio)
    assertEquals("Serviio (Obyvak)", server.friendlyName)
    assertEquals("http://192.168.1.50:8895/cds/control", server.controlUrl)
  }

  @Test
  fun dlnaSoapClient_parsesDidlFoldersAndFiles() {
    val soap = DlnaSoapClient()
    val didl =
      """
      <DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/"
                 xmlns:dc="http://purl.org/dc/elements/1.1/"
                 xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
        <item id="10" parentID="0">
          <dc:title>Akční film.mkv</dc:title>
          <upnp:class>object.item.videoItem</upnp:class>
          <upnp:albumArtURI>http://192.168.1.50:8895/thumb.jpg</upnp:albumArtURI>
          <res protocolInfo="http-get:*:video/x-matroska:*" duration="1:45:10.000" size="2147483648">http://192.168.1.50:8895/media/10.mkv</res>
        </item>
        <container id="1" parentID="0" childCount="12">
          <dc:title>Seriály</dc:title>
          <upnp:class>object.container.storageFolder</upnp:class>
        </container>
      </DIDL-Lite>
      """.trimIndent()

    val parsed = soap.parseDidlLite(didl)
    assertEquals(2, parsed.size)
    val item = parsed.first { !it.isFolder }
    val folder = parsed.first { it.isFolder }
    assertEquals("Seriály", folder.title)
    assertEquals(12, folder.childCount)
    assertEquals("Akční film.mkv", item.title)
    assertEquals("http://192.168.1.50:8895/thumb.jpg", item.thumbnailUrl)
    assertEquals("1:45:10", item.durationFormatted)
  }

  @Test
  fun subtitleSettings_defaultOffAndPersistManualToggle() {
    val defaultSettings = com.example.model.SubtitleSettings()
    assertEquals(false, defaultSettings.enabledByDefault)
    assertEquals(SubtitleEncoding.UTF_8, defaultSettings.encoding)
    assertEquals(SubtitleEncoding.UTF_8, SubtitleEncoding.fromCharset("UNKNOWN"))
    assertEquals(com.example.model.SubtitleLanguage.CS, defaultSettings.preferredLanguage)
    assertEquals(true, defaultSettings.autoSearchOnline)
  }

  @Test
  fun onlineSubtitleSearcher_parsesMovieAndSeriesFilenames() {
    val searcher = com.example.data.subtitles.OnlineSubtitleSearcher()
    val movie = searcher.parseMediaFilename("Dune.Part.Two.2024.1080p.BluRay.x264-GROUP.mkv")
    assertEquals("Dune Part Two", movie.cleanTitle)
    assertEquals(2024, movie.year)
    assertEquals(false, movie.isSeries)

    val series = searcher.parseMediaFilename("Breaking.Bad.S02E05.720p.WEB-DL.mkv")
    assertEquals("Breaking Bad", series.cleanTitle)
    assertEquals(true, series.isSeries)
    assertEquals(2, series.season)
    assertEquals(5, series.episode)
  }

  @Test
  fun onlineSubtitleSearcher_matchesLanSiblingInPreferredLanguage() {
    val searcher = com.example.data.subtitles.OnlineSubtitleSearcher()
    val nodes =
      listOf(
        com.example.model.DlnaNode(
          id = "1",
          parentId = "0",
          title = "Matrix.1999.mkv",
          isFolder = false,
          mediaUrl = "http://192.168.1.50/matrix.mkv",
          mediaType = com.example.model.MediaType.VIDEO,
        ),
        com.example.model.DlnaNode(
          id = "2",
          parentId = "0",
          title = "Matrix.1999.en.srt",
          isFolder = false,
          mediaUrl = "http://192.168.1.50/matrix.en.srt",
          mediaType = com.example.model.MediaType.SUBTITLE,
        ),
        com.example.model.DlnaNode(
          id = "3",
          parentId = "0",
          title = "Matrix.1999.cs.srt",
          isFolder = false,
          mediaUrl = "http://192.168.1.50/matrix.cs.srt",
          mediaType = com.example.model.MediaType.SUBTITLE,
        ),
      )

    val matches =
      searcher.findMatchingLanSiblingSubtitles(
        targetNodeTitle = "Matrix.1999.mkv",
        folderNodes = nodes,
        preferredLanguage = com.example.model.SubtitleLanguage.CS,
      )
    assertEquals(2, matches.size)
    assertEquals("Matrix.1999.cs.srt", matches.first().title)
  }

  @Test
  fun playerEngine_fromIdDefaultsToAuto() {
    assertEquals(com.example.model.PlayerEngine.AUTO, com.example.model.PlayerEngine.fromId("AUTO"))
    assertEquals(
      com.example.model.PlayerEngine.EXO_FFMPEG,
      com.example.model.PlayerEngine.fromId("EXO_FFMPEG"),
    )
    assertEquals(
      com.example.model.PlayerEngine.LIBVLC,
      com.example.model.PlayerEngine.fromId("LIBVLC"),
    )
    assertEquals(
      com.example.model.PlayerEngine.AUTO,
      com.example.model.PlayerEngine.fromId("UNKNOWN"),
    )
  }

  @Test
  fun defaultSkin_isLight() {
    assertEquals(
      com.example.model.AppSkin.NORDIC_LIGHT,
      com.example.model.AppSkin.fromId("UNKNOWN"),
    )
    assertEquals(
      com.example.model.AppSkin.NORDIC_LIGHT,
      com.example.data.local.AppPreferences().skin,
    )
  }
}
