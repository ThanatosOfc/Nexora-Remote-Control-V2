package com.nexora.remote

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import javax.xml.XMLConstants
import java.net.URLEncoder
import javax.xml.parsers.DocumentBuilderFactory

/** Local-network Roku ECP client. No Roku account, cloud service, or third-party SDK is used. */
class RokuClient(context: Context) {
    private val appContext = context.applicationContext
    private val timeoutMs = 3500

    data class RokuDevice(
        val ip: String,
        val name: String,
        val model: String = "",
        val modelNumber: String = "",
        val serial: String = "",
        val softwareVersion: String = "",
        val supportsFindRemote: Boolean = false,
        val supportsTvPower: Boolean = false,
        val supportsAudioVolume: Boolean = false
    ) {
        override fun toString(): String = "$name  •  $ip"
    }

    data class RokuApp(val id: String, val name: String)

    suspend fun discover(): List<RokuDevice> = withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, RokuDevice>()
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("nexora-roku-ssdp").apply {
            setReferenceCounted(false)
            acquire()
        }
        val socket = DatagramSocket().apply { soTimeout = 500 }
        try {
            val query = buildString {
                append("M-SEARCH * HTTP/1.1\r\n")
                append("HOST: 239.255.255.250:1900\r\n")
                append("MAN: \"ssdp:discover\"\r\n")
                append("MX: 2\r\n")
                append("ST: roku:ecp\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)
            socket.send(DatagramPacket(query, query.size, InetAddress.getByName("239.255.255.250"), 1900))
            val deadline = System.currentTimeMillis() + 3500
            while (System.currentTimeMillis() < deadline) {
                try {
                    val buffer = ByteArray(8192)
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val response = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val location = response.lineSequence().firstOrNull {
                        it.substringBefore(':').trim().equals("location", ignoreCase = true)
                    }?.substringAfter(':', "")?.trim()
                    val ip = location?.let { runCatching { URL(it).host }.getOrNull() }
                        ?.takeIf { it.isNotBlank() } ?: packet.address.hostAddress
                    if (!found.containsKey(ip)) {
                        runCatching { queryDevice(ip) }.onSuccess { found[ip] = it }
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue until the discovery window expires.
                }
            }
        } finally {
            socket.close()
            runCatching { lock.release() }
        }
        found.values.sortedBy { it.name.lowercase() }
    }

    suspend fun queryDevice(ip: String): RokuDevice = withContext(Dispatchers.IO) {
        val document = parseXml(request(ip, "/query/device-info"))
        fun value(vararg names: String): String {
            for (name in names) {
                val node = document.getElementsByTagName(name).item(0)
                if (node != null) return node.textContent.orEmpty().trim()
            }
            return ""
        }
        RokuDevice(
            ip = ip,
            name = value("user-device-name", "friendly-device-name", "default-device-name").ifBlank { "Roku" },
            model = value("model-name"),
            modelNumber = value("model-number"),
            serial = value("serial-number"),
            softwareVersion = value("software-version"),
            supportsFindRemote = value("supports-find-remote").equals("true", true),
            supportsTvPower = value("supports-tv-power-control").equals("true", true),
            supportsAudioVolume = value("supports-audio-volume-control").equals("true", true)
        )
    }

    suspend fun keypress(ip: String, key: String) = withContext(Dispatchers.IO) {
        request(ip, "/keypress/${encodePath(key)}", "POST", "")
    }

    suspend fun keydown(ip: String, key: String) = withContext(Dispatchers.IO) {
        request(ip, "/keydown/${encodePath(key)}", "POST", "")
    }

    suspend fun keyup(ip: String, key: String) = withContext(Dispatchers.IO) {
        request(ip, "/keyup/${encodePath(key)}", "POST", "")
    }

    suspend fun typeText(ip: String, text: String) = withContext(Dispatchers.IO) {
        // ECP expects one Lit_ key per Unicode code point while an on-screen text field is active.
        text.codePoints().forEach { codePoint ->
            val character = String(Character.toChars(codePoint))
            request(ip, "/keypress/Lit_${encodePath(character)}", "POST", "")
        }
    }

    suspend fun apps(ip: String): List<RokuApp> = withContext(Dispatchers.IO) {
        val document = parseXml(request(ip, "/query/apps"))
        val nodes = document.getElementsByTagName("app")
        (0 until nodes.length).mapNotNull { index ->
            val element = nodes.item(index) as? Element ?: return@mapNotNull null
            val id = element.getAttribute("id").trim()
            val name = element.textContent.orEmpty().trim()
            if (id.isBlank() || name.isBlank()) null else RokuApp(id, name)
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun launch(ip: String, appId: String) = withContext(Dispatchers.IO) {
        request(ip, "/launch/${encodePath(appId)}", "POST", "")
    }

    private fun parseXml(xml: String) = DocumentBuilderFactory.newInstance().apply {
        runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { isXIncludeAware = false }
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))

    private fun encodePath(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun request(ip: String, path: String, method: String = "GET", body: String? = null): String {
        require(ip.matches(Regex("[A-Za-z0-9.:-]+"))) { "Endereço IP inválido" }
        val connection = (URL("http://$ip:8060$path").openConnection() as HttpURLConnection)
        connection.requestMethod = method
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "NexoraRemoteControl/1.0")
        connection.setRequestProperty("Accept", "application/xml,text/xml,*/*")
        if (body != null && method != "GET") {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.use { input ->
                val output = ByteArrayOutputStream()
                input.copyTo(output)
                output.toString("UTF-8")
            }.orEmpty()
            if (status !in 200..299) {
                val detail = response.take(180).ifBlank { "sem detalhes" }
                throw IOException("Roku respondeu HTTP $status ($detail)")
            }
            return response
        } catch (error: IOException) {
            if (error.message?.startsWith("Roku respondeu") == true) throw error
            throw IOException("Não foi possível acessar $ip:8060. Confira a rede e a opção Control by mobile apps.", error)
        } finally {
            connection.disconnect()
        }
    }
}
