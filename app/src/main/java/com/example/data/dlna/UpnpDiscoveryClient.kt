package com.example.data.dlna

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Xml
import com.example.model.DlnaServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit

class UpnpDiscoveryClient(
  private val context: Context,
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .build(),
) {

  suspend fun discoverServers(timeoutMs: Int = 2600): List<DlnaServer> =
    withContext(Dispatchers.IO) {
      val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val multicastLock = wifiManager?.createMulticastLock("KinoLAN_SSDP_Lock")
      val locations = linkedSetOf<String>()

      try {
        multicastLock?.setReferenceCounted(false)
        multicastLock?.acquire()

        val searchTargets = listOf(
          "urn:schemas-upnp-org:device:MediaServer:1",
          "urn:schemas-upnp-org:service:ContentDirectory:1",
          "ssdp:all",
        )

        DatagramSocket(null).use { socket ->
          socket.reuseAddress = true
          socket.broadcast = true
          socket.bind(InetSocketAddress(0))
          socket.soTimeout = 450

          val multicastAddr = InetAddress.getByName("239.255.255.250")
          for (st in searchTargets) {
            val payload =
              buildString {
                append("M-SEARCH * HTTP/1.1\r\n")
                append("HOST: 239.255.255.250:1900\r\n")
                append("MAN: \"ssdp:discover\"\r\n")
                append("MX: 2\r\n")
                append("ST: $st\r\n")
                append("USER-AGENT: Android/14 UPnP/1.1 KinoLAN/1.0\r\n")
                append("\r\n")
              }.toByteArray(Charsets.UTF_8)

            val packet = DatagramPacket(payload, payload.size, multicastAddr, 1900)
            runCatching { socket.send(packet) }
          }

          val deadline = System.currentTimeMillis() + timeoutMs
          val buffer = ByteArray(4096)
          while (System.currentTimeMillis() < deadline) {
            val receivePacket = DatagramPacket(buffer, buffer.size)
            try {
              socket.receive(receivePacket)
              val message = String(receivePacket.data, 0, receivePacket.length, Charsets.UTF_8)
              val stHeader = extractHeader(message, "ST") ?: extractHeader(message, "NT") ?: ""
              val location = extractHeader(message, "LOCATION")
              if (!location.isNullOrBlank() &&
                (stHeader.contains("MediaServer", ignoreCase = true) ||
                  stHeader.contains("ContentDirectory", ignoreCase = true) ||
                  location.contains("device", ignoreCase = true) ||
                  location.contains("desc", ignoreCase = true) ||
                  location.contains("8895"))
              ) {
                locations.add(location.trim())
              }
            } catch (_: SocketTimeoutException) {
              // Keep polling until deadline
            } catch (_: Exception) {
              break
            }
          }
        }
      } catch (_: Exception) {
        // Network or socket error
      } finally {
        runCatching {
          if (multicastLock?.isHeld == true) {
            multicastLock.release()
          }
        }
      }

      if (locations.isEmpty()) return@withContext emptyList()

      coroutineScope {
        locations
          .map { url -> async { fetchAndParseDevice(url, isManual = false) } }
          .awaitAll()
          .filterNotNull()
          .distinctBy { it.udn.ifBlank { it.controlUrl } }
          .sortedWith(compareByDescending<DlnaServer> { it.isServiio }.thenBy { it.friendlyName })
      }
    }

  suspend fun probeManualServer(rawInput: String, customName: String? = null): DlnaServer? =
    withContext(Dispatchers.IO) {
      val trimmed = rawInput.trim()
      if (trimmed.isBlank()) return@withContext null

      val candidates =
        if (trimmed.startsWith("http://", ignoreCase = true) ||
          trimmed.startsWith("https://", ignoreCase = true)
        ) {
          val uri = runCatching { URI(trimmed) }.getOrNull()
          if (uri != null && (uri.path.isNullOrBlank() || uri.path == "/")) {
            buildCandidateUrls(uri.host ?: trimmed, if (uri.port > 0) uri.port else null)
          } else {
            listOf(trimmed)
          }
        } else if (trimmed.contains(":")) {
          val parts = trimmed.split(":")
          val host = parts[0]
          val port = parts.getOrNull(1)?.toIntOrNull()
          buildCandidateUrls(host, port)
        } else {
          buildCandidateUrls(trimmed, null)
        }

      for (url in candidates) {
        val parsed = fetchAndParseDevice(url, isManual = true)
        if (parsed != null) {
          return@withContext if (!customName.isNullOrBlank()) {
            parsed.copy(friendlyName = customName.trim())
          } else {
            parsed
          }
        }
      }
      null
    }

  private fun buildCandidateUrls(host: String, explicitPort: Int?): List<String> {
    if (explicitPort != null) {
      return listOf(
        "http://$host:$explicitPort/deviceDescription/ALL",
        "http://$host:$explicitPort/deviceDescription.xml",
        "http://$host:$explicitPort/rootDesc.xml",
        "http://$host:$explicitPort/description.xml",
        "http://$host:$explicitPort/DeviceDescription.xml",
      )
    }
    return listOf(
      "http://$host:8895/deviceDescription/ALL", // Serviio
      "http://$host:8895/deviceDescription",
      "http://$host:8200/rootDesc.xml", // MiniDLNA
      "http://$host:5001/UPnP/desc.xml", // Universal Media Server
      "http://$host:32469/DeviceDescription.xml", // Plex DLNA
      "http://$host:9000/dev0/desc.xml", // Twonky
      "http://$host:50001/desc/device.xml", // Synology Media Server
      "http://$host:49152/description.xml",
      "http://$host:8080/description.xml",
    )
  }

  suspend fun fetchAndParseDevice(locationUrl: String, isManual: Boolean): DlnaServer? =
    withContext(Dispatchers.IO) {
      try {
        val request =
          Request.Builder()
            .url(locationUrl)
            .header("User-Agent", "KinoLAN/1.0 Android UPnP")
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@withContext null
          val xml = response.body?.string().orEmpty()
          if (xml.isBlank()) return@withContext null
          parseDeviceDescriptionXml(xml, locationUrl, isManual)
        }
      } catch (_: Exception) {
        null
      }
    }

  internal fun parseDeviceDescriptionXml(
    xml: String,
    locationUrl: String,
    isManual: Boolean,
  ): DlnaServer? {
    var friendlyName = ""
    var manufacturer = ""
    var modelName = ""
    var udn = ""
    var urlBase = ""
    var deviceType = ""

    var inService = false
    var currentServiceType = ""
    var currentControlUrl = ""
    var contentDirectoryControlUrl = ""

    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(StringReader(xml))

    var eventType = parser.eventType
    var currentTag = ""

    while (eventType != XmlPullParser.END_DOCUMENT) {
      when (eventType) {
        XmlPullParser.START_TAG -> {
          currentTag = parser.name.lowercase()
          if (currentTag == "service") {
            inService = true
            currentServiceType = ""
            currentControlUrl = ""
          }
        }
        XmlPullParser.TEXT -> {
          val text = parser.text?.trim().orEmpty()
          if (text.isNotEmpty()) {
            when (currentTag) {
              "urlbase" -> if (urlBase.isEmpty()) urlBase = text
              "devicetype" -> if (deviceType.isEmpty()) deviceType = text
              "friendlyname" -> if (friendlyName.isEmpty()) friendlyName = text
              "manufacturer" -> if (manufacturer.isEmpty()) manufacturer = text
              "modelname" -> if (modelName.isEmpty()) modelName = text
              "udn" -> if (udn.isEmpty()) udn = text
              "servicetype" -> if (inService) currentServiceType = text
              "controlurl" -> if (inService) currentControlUrl = text
            }
          }
        }
        XmlPullParser.END_TAG -> {
          val tagName = parser.name.lowercase()
          if (tagName == "service") {
            if (currentServiceType.contains("ContentDirectory", ignoreCase = true) &&
              currentControlUrl.isNotBlank()
            ) {
              contentDirectoryControlUrl = currentControlUrl
            }
            inService = false
          }
          currentTag = ""
        }
      }
      eventType = parser.next()
    }

    if (contentDirectoryControlUrl.isBlank()) return null

    val baseUri = runCatching { URI(if (urlBase.isNotBlank()) urlBase else locationUrl) }.getOrNull()
    val resolvedControlUrl =
      if (contentDirectoryControlUrl.startsWith("http://", ignoreCase = true) ||
        contentDirectoryControlUrl.startsWith("https://", ignoreCase = true)
      ) {
        contentDirectoryControlUrl
      } else if (baseUri != null) {
        baseUri.resolve(contentDirectoryControlUrl).toString()
      } else {
        contentDirectoryControlUrl
      }

    val host = baseUri?.host ?: locationUrl
    val isServiio =
      friendlyName.contains("Serviio", ignoreCase = true) ||
        manufacturer.contains("Serviio", ignoreCase = true) ||
        modelName.contains("Serviio", ignoreCase = true) ||
        locationUrl.contains(":8895")

    return DlnaServer(
      udn = udn.ifBlank { resolvedControlUrl },
      friendlyName = friendlyName.ifBlank { host },
      manufacturer = manufacturer,
      modelName = modelName,
      locationUrl = locationUrl,
      controlUrl = resolvedControlUrl,
      hostAddress = host,
      isServiio = isServiio,
      isManual = isManual,
    )
  }

  private fun extractHeader(rawMessage: String, headerName: String): String? {
    val lines = rawMessage.split("\r\n", "\n")
    for (line in lines) {
      val idx = line.indexOf(':')
      if (idx > 0) {
        val name = line.substring(0, idx).trim()
        if (name.equals(headerName, ignoreCase = true)) {
          return line.substring(idx + 1).trim()
        }
      }
    }
    return null
  }
}
