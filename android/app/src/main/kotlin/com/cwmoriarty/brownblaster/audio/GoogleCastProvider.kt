package com.cwmoriarty.brownblaster.audio

import android.annotation.SuppressLint
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class CastDevice(
    val id: String,
    val name: String,
    val modelName: String,
    val host: String,
    val port: Int,
)

data class CastState(
    val isAvailable: Boolean = true,
    val isConnected: Boolean = false,
    val connectedDeviceName: String? = null,
    val discoveredDevices: List<CastDevice> = emptyList(),
    val statusMessage: String = "Scanning local Wi-Fi for Chromecast devices…",
)

internal data class CastWireMessage(
    val sourceId: String,
    val destinationId: String,
    val namespace: String,
    val payloadUtf8: String,
) {
    fun encodeFramed(): ByteArray {
        val body = ByteArrayOutputStream(128)
        // field 1: protocol_version = 0 (CASTV2_1_0)
        body.write(0x08)
        body.write(0x00)
        appendStringField(2, sourceId, body)
        appendStringField(3, destinationId, body)
        appendStringField(4, namespace, body)
        // field 5: payload_type = 0 (STRING)
        body.write(0x28)
        body.write(0x00)
        appendStringField(6, payloadUtf8, body)

        val bodyBytes = body.toByteArray()
        val len = bodyBytes.size
        val framed = ByteArray(4 + len)
        framed[0] = ((len ushr 24) and 0xFF).toByte()
        framed[1] = ((len ushr 16) and 0xFF).toByte()
        framed[2] = ((len ushr 8) and 0xFF).toByte()
        framed[3] = (len and 0xFF).toByte()
        System.arraycopy(bodyBytes, 0, framed, 4, len)
        return framed
    }

    companion object {
        fun decode(data: ByteArray): CastWireMessage? {
            var idx = 0
            var sourceId = ""
            var destinationId = ""
            var namespace = ""
            var payloadUtf8 = ""

            while (idx < data.size) {
                val tagRes = readVarint(data, idx) ?: return null
                val tag = tagRes.first
                idx = tagRes.second
                val fieldNumber = tag ushr 3
                val wireType = tag and 0x07L

                when (wireType) {
                    0L -> {
                        val vRes = readVarint(data, idx) ?: return null
                        idx = vRes.second
                    }
                    2L -> {
                        val lenRes = readVarint(data, idx) ?: return null
                        val count = lenRes.first.toInt()
                        idx = lenRes.second
                        if (count < 0 || idx + count > data.size) return null
                        val str = String(data, idx, count, Charsets.UTF_8)
                        idx += count
                        when (fieldNumber) {
                            2L -> sourceId = str
                            3L -> destinationId = str
                            4L -> namespace = str
                            6L -> payloadUtf8 = str
                        }
                    }
                    else -> return null
                }
            }
            return CastWireMessage(
                sourceId = sourceId,
                destinationId = destinationId,
                namespace = namespace,
                payloadUtf8 = payloadUtf8,
            )
        }

        private fun appendStringField(field: Long, value: String, out: ByteArrayOutputStream) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            appendVarint((field shl 3) or 2L, out)
            appendVarint(bytes.size.toLong(), out)
            out.write(bytes)
        }

        private fun appendVarint(value: Long, out: ByteArrayOutputStream) {
            var v = value
            while (true) {
                if ((v and -0x80L) == 0L) {
                    out.write(v.toInt())
                    return
                }
                out.write(((v and 0x7FL) or 0x80L).toInt())
                v = v ushr 7
            }
        }

        private fun readVarint(data: ByteArray, startIdx: Int): Pair<Long, Int>? {
            var idx = startIdx
            var result = 0L
            var shift = 0
            while (idx < data.size) {
                val b = data[idx].toInt() and 0xFF
                idx++
                result = result or ((b and 0x7F).toLong() shl shift)
                if ((b and 0x80) == 0) {
                    return result to idx
                }
                shift += 7
                if (shift >= 64) return null
            }
            return null
        }
    }
}

private data class CastPayloadSnapshot(
    val isPlaying: Boolean,
    val volume: Float,
    val bandGains: FloatArray,
    val remainingSeconds: Int,
) {
    fun toJson(): String {
        val gains = JSONArray()
        for (g in bandGains) {
            gains.put(g.toDouble())
        }
        return JSONObject()
            .put("type", "STATE")
            .put("isPlaying", isPlaying)
            .put("volume", volume.toDouble())
            .put("bandGains", gains)
            .put("remainingSeconds", remainingSeconds)
            .toString()
    }
}

/**
 * Dependency-free Google Cast v2 sender over Android NsdManager (_googlecast._tcp) + TLS port 8009.
 * Launches the published BrownBlaster custom receiver (App ID 19158F09 -> https://cast.brownblaster.app/).
 */
class GoogleCastProvider(
    context: Context,
    private val onConnectionChanged: (Boolean) -> Unit,
) {
    companion object {
        private const val TAG = "BrownBlasterCast"
        const val CAST_APP_ID = "19158F09"
        const val CUSTOM_NAMESPACE = "urn:x-cast:com.cwmoriarty.brownblaster"
        private const val CONNECTION_NS = "urn:x-cast:com.google.cast.tp.connection"
        private const val HEARTBEAT_NS = "urn:x-cast:com.google.cast.tp.heartbeat"
        private const val RECEIVER_NS = "urn:x-cast:com.google.cast.receiver"
        private const val SERVICE_TYPE = "_googlecast._tcp."
        private const val SENDER_ID = "sender-0"
        private const val RECEIVER_ID = "receiver-0"
    }

    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resolveExecutor = Executors.newSingleThreadExecutor()

    private val _state = MutableStateFlow(CastState())
    val state: StateFlow<CastState> = _state.asStateFlow()

    private val devicesByServiceName = ConcurrentHashMap<String, CastDevice>()
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val activeInfoCallbacks = ConcurrentHashMap<String, Any>()
    private var multicastLock: WifiManager.MulticastLock? = null

    @Volatile private var socket: SSLSocket? = null
    @Volatile private var outputStream: OutputStream? = null
    @Volatile private var transportId: String? = null
    private val writeLock = Any()
    private val requestId = AtomicInteger(1)
    private var readerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var throttleJob: Job? = null
    @Volatile private var pendingPayload: CastPayloadSnapshot? = null
    @Volatile private var lastSendMs: Long = 0L

    fun startDiscovery() {
        val manager = nsdManager ?: run {
            _state.update { it.copy(isAvailable = false, statusMessage = "Local network discovery unavailable") }
            return
        }
        if (discoveryListener != null) return

        acquireMulticastLock()
        _state.update {
            if (it.discoveredDevices.isEmpty()) {
                it.copy(statusMessage = "Scanning local Wi-Fi for Chromecast devices…")
            } else {
                it
            }
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                scope.launch {
                    delay(2500)
                    if (devicesByServiceName.isEmpty() && !_state.value.isConnected) {
                        _state.update {
                            if (it.discoveredDevices.isEmpty()) {
                                it.copy(statusMessage = "No Chromecast devices found on this Wi-Fi network")
                            } else {
                                it
                            }
                        }
                    }
                }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_googlecast")) return
                resolveService(manager, serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                devicesByServiceName.remove(serviceInfo.serviceName)
                unregisterInfoCallback(manager, serviceInfo.serviceName)
                publishDiscoveredDevices()
            }

            override fun onDiscoveryStopped(serviceType: String) {}

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "Cast discovery failed: $errorCode")
                discoveryListener = null
                releaseMulticastLock()
                _state.update { it.copy(statusMessage = "Unable to scan local Wi-Fi for Cast devices") }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryListener = null
                releaseMulticastLock()
            }
        }

        discoveryListener = listener
        try {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (t: Throwable) {
            Log.w(TAG, "discoverServices failed", t)
            discoveryListener = null
            releaseMulticastLock()
            _state.update { it.copy(statusMessage = "Unable to scan local Wi-Fi for Cast devices") }
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager
        val listener = discoveryListener
        discoveryListener = null
        if (manager != null && listener != null) {
            try {
                manager.stopServiceDiscovery(listener)
            } catch (_: Throwable) {
            }
            for (name in activeInfoCallbacks.keys.toList()) {
                unregisterInfoCallback(manager, name)
            }
        }
        releaseMulticastLock()
    }

    private fun resolveService(manager: NsdManager, serviceInfo: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
                override fun onServiceUpdated(info: NsdServiceInfo) {
                    val host = info.hostAddresses.firstOrNull()?.hostAddress ?: return
                    recordResolvedService(info, host)
                }

                override fun onServiceLost() {
                    devicesByServiceName.remove(serviceInfo.serviceName)
                    publishDiscoveredDevices()
                }

                override fun onServiceInfoCallbackUnregistered() {}
            }
            val prev = activeInfoCallbacks.put(serviceInfo.serviceName, callback)
            if (prev is NsdManager.ServiceInfoCallback) {
                try {
                    manager.unregisterServiceInfoCallback(prev)
                } catch (_: Throwable) {
                }
            }
            try {
                manager.registerServiceInfoCallback(serviceInfo, resolveExecutor, callback)
            } catch (t: Throwable) {
                Log.w(TAG, "registerServiceInfoCallback failed", t)
            }
        } else {
            resolveExecutor.execute {
                val latch = java.util.concurrent.CountDownLatch(1)
                @Suppress("DEPRECATION")
                manager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                            latch.countDown()
                        }

                        override fun onServiceResolved(info: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = info.host?.hostAddress
                            if (host != null) {
                                recordResolvedService(info, host)
                            }
                            latch.countDown()
                        }
                    },
                )
                try {
                    latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    private fun unregisterInfoCallback(manager: NsdManager, serviceName: String) {
        val cb = activeInfoCallbacks.remove(serviceName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && cb is NsdManager.ServiceInfoCallback) {
            try {
                manager.unregisterServiceInfoCallback(cb)
            } catch (_: Throwable) {
            }
        }
    }

    private fun recordResolvedService(info: NsdServiceInfo, host: String) {
        val attrs = info.attributes
        val id = attrs["id"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() } ?: info.serviceName
        val friendlyName = attrs["fn"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() } ?: info.serviceName
        val modelName = attrs["md"]?.toString(Charsets.UTF_8)?.takeIf { it.isNotBlank() } ?: "Google Cast"
        val port = if (info.port > 0) info.port else 8009

        devicesByServiceName[info.serviceName] = CastDevice(
            id = id,
            name = friendlyName,
            modelName = modelName,
            host = host,
            port = port,
        )
        publishDiscoveredDevices()
    }

    private fun publishDiscoveredDevices() {
        val sorted = devicesByServiceName.values
            .distinctBy { it.id }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        _state.update { current ->
            val msg = when {
                current.isConnected -> current.statusMessage
                sorted.isEmpty() -> "No Chromecast devices found on this Wi-Fi network"
                sorted.size == 1 -> "1 Cast device available"
                else -> "${sorted.size} Cast devices available"
            }
            current.copy(discoveredDevices = sorted, statusMessage = msg)
        }
    }

    fun connect(device: CastDevice) {
        disconnect()
        _state.update {
            it.copy(
                connectedDeviceName = device.name,
                statusMessage = "Connecting to ${device.name}…",
            )
        }

        readerJob = scope.launch {
            try {
                val sslSocket = createCastSslSocket(device.host, device.port)
                socket = sslSocket
                outputStream = sslSocket.outputStream

                sendConnect(RECEIVER_ID)
                sendLaunch(CAST_APP_ID)
                startHeartbeat()

                val input = DataInputStream(sslSocket.inputStream)
                while (isActive && socket === sslSocket) {
                    val length = input.readInt()
                    if (length <= 0 || length >= 262_144) break
                    val body = ByteArray(length)
                    input.readFully(body)
                    val msg = CastWireMessage.decode(body) ?: continue
                    handleIncomingMessage(msg, device.name)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Cast socket closed: ${t.message}")
            } finally {
                handleDisconnected("Cast connection closed")
            }
        }
    }

    fun disconnect() {
        throttleJob?.cancel()
        throttleJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        val activeTransport = transportId
        if (activeTransport != null) {
            runCatching { sendClose(activeTransport) }
        }
        val activeSocket = socket
        socket = null
        outputStream = null
        transportId = null
        readerJob?.cancel()
        readerJob = null
        runCatching { activeSocket?.close() }

        val wasConnected = _state.value.isConnected
        _state.update {
            it.copy(
                isConnected = false,
                connectedDeviceName = null,
                statusMessage = if (it.discoveredDevices.isEmpty()) {
                    "No Chromecast devices found on this Wi-Fi network"
                } else {
                    "${it.discoveredDevices.size} Cast device${if (it.discoveredDevices.size == 1) "" else "s"} available"
                },
            )
        }
        if (wasConnected) {
            onConnectionChanged(false)
        }
    }

    fun sendCastState(isPlaying: Boolean, volume: Float, bandGains: FloatArray, remainingSeconds: Int) {
        pendingPayload = CastPayloadSnapshot(
            isPlaying = isPlaying,
            volume = volume,
            bandGains = bandGains.copyOf(),
            remainingSeconds = remainingSeconds,
        )
        if (!_state.value.isConnected || transportId == null) return

        val now = System.currentTimeMillis()
        if (now - lastSendMs >= 35L) {
            scope.launch { flushPendingState() }
        } else if (throttleJob == null) {
            throttleJob = scope.launch {
                delay(40L)
                throttleJob = null
                flushPendingState()
            }
        }
    }

    private fun flushPendingState() {
        val tId = transportId ?: return
        val payload = pendingPayload ?: return
        if (!_state.value.isConnected) return
        lastSendMs = System.currentTimeMillis()
        sendWireMessage(
            CastWireMessage(
                sourceId = SENDER_ID,
                destinationId = tId,
                namespace = CUSTOM_NAMESPACE,
                payloadUtf8 = payload.toJson(),
            ),
        )
    }

    private fun sendConnect(destination: String) {
        sendWireMessage(
            CastWireMessage(
                sourceId = SENDER_ID,
                destinationId = destination,
                namespace = CONNECTION_NS,
                payloadUtf8 = """{"type":"CONNECT"}""",
            ),
        )
    }

    private fun sendClose(destination: String) {
        sendWireMessage(
            CastWireMessage(
                sourceId = SENDER_ID,
                destinationId = destination,
                namespace = CONNECTION_NS,
                payloadUtf8 = """{"type":"CLOSE"}""",
            ),
        )
    }

    private fun sendLaunch(appId: String) {
        val reqId = requestId.getAndIncrement()
        sendWireMessage(
            CastWireMessage(
                sourceId = SENDER_ID,
                destinationId = RECEIVER_ID,
                namespace = RECEIVER_NS,
                payloadUtf8 = """{"type":"LAUNCH","appId":"$appId","requestId":$reqId}""",
            ),
        )
    }

    private fun sendWireMessage(message: CastWireMessage) {
        val out = outputStream ?: return
        val framed = message.encodeFramed()
        synchronized(writeLock) {
            runCatching {
                out.write(framed)
                out.flush()
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && socket != null) {
                delay(5_000L)
                if (socket == null) break
                sendWireMessage(
                    CastWireMessage(
                        sourceId = SENDER_ID,
                        destinationId = RECEIVER_ID,
                        namespace = HEARTBEAT_NS,
                        payloadUtf8 = """{"type":"PING"}""",
                    ),
                )
            }
        }
    }

    private fun handleIncomingMessage(msg: CastWireMessage, deviceName: String) {
        if (msg.namespace == HEARTBEAT_NS && msg.payloadUtf8.contains("\"PING\"")) {
            sendWireMessage(
                CastWireMessage(
                    sourceId = SENDER_ID,
                    destinationId = msg.sourceId,
                    namespace = HEARTBEAT_NS,
                    payloadUtf8 = """{"type":"PONG"}""",
                ),
            )
            return
        }

        if (msg.namespace == RECEIVER_NS) {
            val json = runCatching { JSONObject(msg.payloadUtf8) }.getOrNull() ?: return
            when (json.optString("type")) {
                "LAUNCH_ERROR" -> {
                    handleDisconnected("Cast launch failed")
                    return
                }
                "RECEIVER_STATUS" -> {
                    val status = json.optJSONObject("status") ?: return
                    val apps = status.optJSONArray("applications") ?: return
                    for (i in 0 until apps.length()) {
                        val app = apps.optJSONObject(i) ?: continue
                        if (app.optString("appId") == CAST_APP_ID) {
                            val newTransport = app.optString("transportId")
                            if (newTransport.isNotBlank() && newTransport != transportId) {
                                transportId = newTransport
                                sendConnect(newTransport)
                                _state.update {
                                    it.copy(
                                        isConnected = true,
                                        connectedDeviceName = deviceName,
                                        statusMessage = "Connected to $deviceName",
                                    )
                                }
                                onConnectionChanged(true)
                                flushPendingState()
                            }
                            break
                        }
                    }
                }
            }
        }
    }

    private fun handleDisconnected(reason: String) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        throttleJob?.cancel()
        throttleJob = null
        val s = socket
        socket = null
        outputStream = null
        transportId = null
        runCatching { s?.close() }

        val wasConnected = _state.value.isConnected
        _state.update {
            it.copy(
                isConnected = false,
                connectedDeviceName = null,
                statusMessage = reason,
            )
        }
        if (wasConnected) {
            onConnectionChanged(false)
        }
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun createCastSslSocket(host: String, port: Int): SSLSocket {
        // Chromecast devices present local self-signed peer certificates on LAN port 8009.
        // This TrustManager is scoped solely to the Cast device socket, never installed globally.
        val trustLocalCast = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            },
        )
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustLocalCast, SecureRandom())
        val sock = sslContext.socketFactory.createSocket() as SSLSocket
        sock.connect(InetSocketAddress(InetAddress.getByName(host), port), 8_000)
        sock.startHandshake()
        return sock
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        runCatching {
            val lock = wifiManager?.createMulticastLock("BrownBlasterCastMdns")
            lock?.setReferenceCounted(false)
            lock?.acquire()
            multicastLock = lock
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }
}
