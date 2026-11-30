package com.example.data.socket

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CopyOnWriteArrayList

enum class SocketEventType {
    SALE_RECORDED,
    STOCK_ADDED,
    PRODUCT_UPDATED,
    EMPLOYEE_ADDED,
    HUB_STARTED,
    CLIENT_CONNECTED
}

data class BarSocketEvent(
    val type: SocketEventType,
    val title: String,
    val detail: String,
    val actor: String,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun toJsonLine(): String {
        return JSONObject().apply {
            put("type", type.name)
            put("title", title)
            put("detail", detail)
            put("actor", actor)
            put("timestampMillis", timestampMillis)
        }.toString()
    }

    companion object {
        fun fromJsonLine(line: String): BarSocketEvent? {
            return try {
                val obj = JSONObject(line)
                val typeRaw = obj.optString("type", SocketEventType.PRODUCT_UPDATED.name)
                val type = SocketEventType.entries.firstOrNull { it.name == typeRaw }
                    ?: SocketEventType.PRODUCT_UPDATED
                BarSocketEvent(
                    type = type,
                    title = obj.optString("title", ""),
                    detail = obj.optString("detail", ""),
                    actor = obj.optString("actor", "System"),
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class SocketHubState(
    val isHubRunning: Boolean = false,
    val isClientConnected: Boolean = false,
    val localIpAddress: String = "127.0.0.1",
    val port: Int = 9876,
    val connectedClientsCount: Int = 0,
    val recentEvents: List<BarSocketEvent> = emptyList(),
    val statusMessage: String = "Socket standby"
)

class BarSocketService {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverJob: Job? = null
    private var clientJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null

    private val connectedWriters = CopyOnWriteArrayList<PrintWriter>()

    private val _state = MutableStateFlow(
        SocketHubState(localIpAddress = resolveLocalIpAddress())
    )
    val state: StateFlow<SocketHubState> = _state.asStateFlow()

    private val _incomingEvents = MutableSharedFlow<BarSocketEvent>(extraBufferCapacity = 32)
    val incomingEvents: SharedFlow<BarSocketEvent> = _incomingEvents.asSharedFlow()

    fun startHubServer(port: Int = 9876) {
        if (serverJob?.isActive == true && _state.value.port == port) return
        stopHubServer()

        serverJob = scope.launch {
            try {
                val server = ServerSocket(port)
                serverSocket = server
                val ip = resolveLocalIpAddress()
                _state.update {
                    it.copy(
                        isHubRunning = true,
                        localIpAddress = ip,
                        port = port,
                        statusMessage = "Socket Live on $ip:$port"
                    )
                }
                appendEvent(
                    BarSocketEvent(
                        type = SocketEventType.HUB_STARTED,
                        title = "Socket Hub Live",
                        detail = "Listening for bartender terminals on $ip:$port",
                        actor = "Hub"
                    )
                )

                while (isActive && !server.isClosed) {
                    val client = server.accept()
                    handleAcceptedClient(client)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Socket server stopped: ${e.message}")
                _state.update {
                    it.copy(
                        isHubRunning = false,
                        connectedClientsCount = 0,
                        statusMessage = "Socket offline (${e.localizedMessage ?: "closed"})"
                    )
                }
            }
        }
    }

    private fun handleAcceptedClient(client: Socket) {
        scope.launch {
            var writer: PrintWriter? = null
            try {
                writer = PrintWriter(client.getOutputStream(), true)
                connectedWriters.add(writer)
                _state.update {
                    it.copy(connectedClientsCount = connectedWriters.size)
                }
                appendEvent(
                    BarSocketEvent(
                        type = SocketEventType.CLIENT_CONNECTED,
                        title = "Terminal Connected",
                        detail = "Bartender terminal joined from ${client.inetAddress.hostAddress}",
                        actor = "Socket"
                    )
                )

                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                while (isActive && !client.isClosed) {
                    val line = reader.readLine() ?: break
                    val event = BarSocketEvent.fromJsonLine(line)
                    if (event != null) {
                        appendEvent(event)
                        _incomingEvents.emit(event)
                        // Relay to all connected socket clients
                        broadcastRawLine(line, exclude = writer)
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Socket client disconnected: ${e.message}")
            } finally {
                if (writer != null) {
                    connectedWriters.remove(writer)
                }
                _state.update {
                    it.copy(connectedClientsCount = connectedWriters.size)
                }
                try {
                    client.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun connectClient(host: String, port: Int) {
        clientJob?.cancel()
        clientJob = scope.launch {
            try {
                disconnectClientInternal()
                val socket = Socket(host, port)
                clientSocket = socket
                clientWriter = PrintWriter(socket.getOutputStream(), true)
                _state.update {
                    it.copy(
                        isClientConnected = true,
                        statusMessage = "Connected to Hub $host:$port"
                    )
                }
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val event = BarSocketEvent.fromJsonLine(line)
                    if (event != null) {
                        appendEvent(event)
                        _incomingEvents.emit(event)
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Client socket standby: ${e.message}")
                _state.update {
                    it.copy(
                        isClientConnected = false,
                        statusMessage = if (_state.value.isHubRunning) {
                            "Socket Live on ${_state.value.localIpAddress}:${_state.value.port}"
                        } else {
                            "Local device sync active"
                        }
                    )
                }
            }
        }
    }

    fun emitEvent(event: BarSocketEvent) {
        appendEvent(event)
        scope.launch {
            _incomingEvents.emit(event)
            val jsonLine = event.toJsonLine()
            broadcastRawLine(jsonLine)
            try {
                clientWriter?.println(jsonLine)
            } catch (_: Exception) {
            }
        }
    }

    private fun broadcastRawLine(line: String, exclude: PrintWriter? = null) {
        connectedWriters.forEach { writer ->
            if (writer !== exclude) {
                try {
                    writer.println(line)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun appendEvent(event: BarSocketEvent) {
        _state.update { current ->
            val updated = (listOf(event) + current.recentEvents).take(25)
            current.copy(recentEvents = updated)
        }
    }

    fun stopHubServer() {
        serverJob?.cancel()
        serverJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        connectedWriters.clear()
        _state.update {
            it.copy(
                isHubRunning = false,
                connectedClientsCount = 0,
                statusMessage = "Socket Hub stopped"
            )
        }
    }

    private fun disconnectClientInternal() {
        try {
            clientWriter?.close()
        } catch (_: Exception) {
        }
        clientWriter = null
        try {
            clientSocket?.close()
        } catch (_: Exception) {
        }
        clientSocket = null
        _state.update { it.copy(isClientConnected = false) }
    }

    private fun resolveLocalIpAddress(): String {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val hostAddress = addr.hostAddress
                        if (!hostAddress.isNullOrBlank()) return hostAddress
                    }
                }
            }
            "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    companion object {
        private const val TAG = "BarSocketService"
    }
}
