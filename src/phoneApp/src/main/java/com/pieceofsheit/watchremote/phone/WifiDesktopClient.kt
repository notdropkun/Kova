package com.pieceofsheit.watchremote.phone

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pieceofsheit.watchremote.shared.BeaconGeneratedTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DiscoveredDesktop(
    val host: String,
    val name: String,
    val port: Int,
    val width: Int,
    val height: Int,
)

enum class DesktopLinkState {
    Idle,
    Discovering,
    Connecting,
    Connected,
    Error,
}

data class DesktopUiState(
    val link: DesktopLinkState = DesktopLinkState.Idle,
    val discovered: List<DiscoveredDesktop> = emptyList(),
    val connectedHost: String? = null,
    val pcName: String? = null,
    val screenWidth: Int = 1920,
    val screenHeight: Int = 1080,
    val statusNote: String? = null,
)

/**
 * Wi-Fi-only LAN client for Kova PC remote screen mirror and desktop control.
 */
object WifiDesktopClient {
    const val DISCOVERY_PORT = 41742
    const val STREAM_PORT = 41743

    private const val MSG_FRAME: Byte = 0x01
    private const val MSG_HELLO: Byte = 0x02

    private const val CMD_POINTER: Byte = 0x10
    private const val CMD_REL_MOVE: Byte = 0x11
    private const val CMD_SCROLL: Byte = 0x12
    private const val CMD_TEXT: Byte = 0x13
    private const val CMD_ACTION: Byte = 0x14
    private const val CMD_FILE: Byte = 0x15

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(DesktopUiState())
    val state: StateFlow<DesktopUiState> = _state.asStateFlow()

    private val _frame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = _frame.asStateFlow()

    private var discoverJob: Job? = null
    private var sessionJob: Job? = null
    @Volatile
    private var outStream: DataOutputStream? = null
    private val writeLock = Any()

    fun discoverOnce() {
        discoverJob?.cancel()
        discoverJob = scope.launch {
            _state.value = _state.value.copy(
                link = if (_state.value.link == DesktopLinkState.Connected) DesktopLinkState.Connected else DesktopLinkState.Discovering,
                statusNote = "Scanning Wi-Fi for ${BeaconGeneratedTokens.APP_NAME} PC…",
            )
            val found = linkedMapOf<String, DiscoveredDesktop>()
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 700
                    val probe = "KOVA_DISCOVER_V1".toByteArray(Charsets.UTF_8)
                    val targets = broadcastAddresses()
                    repeat(2) {
                        for (addr in targets) {
                            runCatching {
                                sock.send(DatagramPacket(probe, probe.size, addr, DISCOVERY_PORT))
                            }
                        }
                        val deadline = System.currentTimeMillis() + 900L
                        val buf = ByteArray(1024)
                        while (System.currentTimeMillis() < deadline) {
                            val pkt = DatagramPacket(buf, buf.size)
                            try {
                                sock.receive(pkt)
                                val raw = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                                val obj = JSONObject(raw)
                                if (obj.optString("app") == "kova") {
                                    val host = pkt.address.hostAddress ?: continue
                                    found[host] = DiscoveredDesktop(
                                        host = host,
                                        name = obj.optString("name", host),
                                        port = obj.optInt("port", STREAM_PORT),
                                        width = obj.optInt("width", 1920),
                                        height = obj.optInt("height", 1080),
                                    )
                                }
                            } catch (_: Exception) {
                                break
                            }
                        }
                    }
                }
            }
            val list = found.values.toList()
            _state.value = _state.value.copy(
                link = if (_state.value.link == DesktopLinkState.Connected) DesktopLinkState.Connected else DesktopLinkState.Idle,
                discovered = list,
                statusNote = if (list.isEmpty()) "No PC found on Wi-Fi. Open ${BeaconGeneratedTokens.APP_NAME} on PC." else "${list.size} PC(s) ready on Wi-Fi",
            )
        }
    }

    fun connect(host: String, port: Int = STREAM_PORT, pcName: String? = null) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return
        sessionJob?.cancel()
        sessionJob = scope.launch {
            _state.value = _state.value.copy(
                link = DesktopLinkState.Connecting,
                connectedHost = cleanHost,
                pcName = pcName ?: cleanHost,
                statusNote = "Connecting to $cleanHost…",
            )
            try {
                Socket().use { socket ->
                    socket.tcpNoDelay = true
                    socket.connect(InetSocketAddress(cleanHost, port), 4000)
                    val input = DataInputStream(BufferedInputStream(socket.getInputStream(), 65536))
                    val output = DataOutputStream(socket.getOutputStream())
                    outStream = output
                    _state.value = _state.value.copy(
                        link = DesktopLinkState.Connected,
                        connectedHost = cleanHost,
                        statusNote = "Live Wi-Fi mirror",
                    )

                    while (isActive) {
                        val type = input.readByte()
                        val len = input.readInt()
                        if (len < 0 || len > 16 * 1024 * 1024) break
                        val payload = ByteArray(len)
                        input.readFully(payload)

                        when (type) {
                            MSG_HELLO -> {
                                val obj = JSONObject(String(payload, Charsets.UTF_8))
                                _state.value = _state.value.copy(
                                    pcName = obj.optString("name", cleanHost),
                                    screenWidth = obj.optInt("width", 1920),
                                    screenHeight = obj.optInt("height", 1080),
                                )
                            }
                            MSG_FRAME -> if (payload.size > 4) {
                                val bmp = BitmapFactory.decodeByteArray(payload, 4, payload.size - 4)
                                if (bmp != null) _frame.value = bmp
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    link = DesktopLinkState.Error,
                    statusNote = e.message ?: "Wi-Fi connection lost",
                )
            } finally {
                outStream = null
                _frame.value = null
                if (_state.value.link == DesktopLinkState.Connected || _state.value.link == DesktopLinkState.Connecting) {
                    _state.value = _state.value.copy(
                        link = DesktopLinkState.Idle,
                        statusNote = "Disconnected",
                    )
                }
            }
        }
    }

    fun disconnect() {
        sessionJob?.cancel()
        sessionJob = null
        outStream = null
        _frame.value = null
        _state.value = _state.value.copy(
            link = DesktopLinkState.Idle,
            statusNote = "Disconnected",
        )
    }

    fun sendPointer(normX: Float, normY: Float, action: Byte) {
        val nx = (normX.coerceIn(0f, 1f) * 10000f).toInt()
        val ny = (normY.coerceIn(0f, 1f) * 10000f).toInt()
        val buf = ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(nx)
        buf.putInt(ny)
        buf.put(action)
        sendPacket(CMD_POINTER, buf.array())
    }

    fun sendRelMove(dx: Int, dy: Int) {
        val cDx = dx.coerceIn(-32000, 32000)
        val cDy = dy.coerceIn(-32000, 32000)
        val payload = byteArrayOf(
            ((cDx shr 8) and 0xFF).toByte(),
            (cDx and 0xFF).toByte(),
            ((cDy shr 8) and 0xFF).toByte(),
            (cDy and 0xFF).toByte(),
        )
        sendPacket(CMD_REL_MOVE, payload)
    }

    fun sendScroll(dy: Int) {
        val cDy = dy.coerceIn(-2000, 2000)
        sendPacket(CMD_SCROLL, byteArrayOf(((cDy shr 8) and 0xFF).toByte(), (cDy and 0xFF).toByte()))
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        sendPacket(CMD_TEXT, text.toByteArray(Charsets.UTF_8))
    }

    fun sendAction(action: String) {
        sendPacket(CMD_ACTION, action.toByteArray(Charsets.UTF_8))
    }

    fun sendFile(name: String, bytes: ByteArray) {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val payload = ByteArray(2 + nameBytes.size + bytes.size)
        payload[0] = ((nameBytes.size shr 8) and 0xFF).toByte()
        payload[1] = (nameBytes.size and 0xFF).toByte()
        System.arraycopy(nameBytes, 0, payload, 2, nameBytes.size)
        System.arraycopy(bytes, 0, payload, 2 + nameBytes.size, bytes.size)
        sendPacket(CMD_FILE, payload)
    }

    private fun sendPacket(type: Byte, payload: ByteArray) {
        val out = outStream ?: return
        scope.launch {
            synchronized(writeLock) {
                runCatching {
                    out.writeByte(type.toInt())
                    out.writeInt(payload.size)
                    if (payload.isNotEmpty()) out.write(payload)
                    out.flush()
                }
            }
        }
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val out = linkedSetOf<InetAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (ia in nif.interfaceAddresses) {
                    val bcast = ia.broadcast
                    if (bcast is Inet4Address) out.add(bcast)
                }
            }
        }
        runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
        return out.toList()
    }
}
