package tech.nordicproject.loom.data

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@Serializable
data class ConnectPlaybackState(
    val track: ApiTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
)

sealed class ConnectEvent {
    data object Connected : ConnectEvent()
    data object Disconnected : ConnectEvent()
    data class DevicesUpdated(val devices: List<ApiConnectDevice>) : ConnectEvent()
    data class StateSync(val fromDeviceId: String, val state: ConnectPlaybackState) : ConnectEvent()
    data class TransferPlayback(
        val targetDeviceId: String,
        val play: Boolean,
        val devices: List<ApiConnectDevice>,
    ) : ConnectEvent()

    data class Command(
        val command: String,
        val payload: JsonObject,
    ) : ConnectEvent()
}

class LoomConnectClient(
    private val token: String,
    val deviceId: String,
) {
    val deviceName: String = run {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val full = if (model.startsWith(mfg, ignoreCase = true)) model else "$mfg $model".trim()
        val clean = full.replaceFirstChar { it.uppercase() }.ifBlank { "Android" }
        "$clean • Loom Android"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var backoffMs = 2_000L

    private val _events = MutableSharedFlow<ConnectEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ConnectEvent> = _events.asSharedFlow()

    fun start() {
        if (stopped.get()) return
        openSocket()
    }

    private fun openSocket() {
        if (stopped.get()) return
        val encodedTok = URLEncoder.encode(token, "UTF-8")
        val wsUrl = DEFAULT_API_URL
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/connect/ws?token=$encodedTok"

        val req = Request.Builder()
            .url(wsUrl)
            .header("User-Agent", "LoomAndroid/1.0")
            .build()

        webSocket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                backoffMs = 2_000L
                val reg = buildJsonObject {
                    put("type", "register")
                    put("deviceId", deviceId)
                    put("deviceName", deviceName)
                    put("deviceType", "mobile")
                }
                ws.send(reg.toString())
                _events.tryEmit(ConnectEvent.Connected)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                webSocket = null
                _events.tryEmit(ConnectEvent.Disconnected)
                scheduleReconnect()
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                webSocket = null
                _events.tryEmit(ConnectEvent.Disconnected)
                scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        if (stopped.get()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val wait = backoffMs
            backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
            delay(wait)
            if (isActive && !stopped.get()) {
                openSocket()
            }
        }
    }

    private fun handleServerMessage(raw: String) {
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "devices_updated" -> {
                    val el = obj["devices"] ?: return
                    val devices = json.decodeFromJsonElement<List<ApiConnectDevice>>(el)
                    _events.tryEmit(ConnectEvent.DevicesUpdated(devices))
                }

                "state_sync" -> {
                    val fromId = obj["fromDeviceId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val payloadEl = obj["payload"] ?: return
                    val state = json.decodeFromJsonElement<ConnectPlaybackState>(payloadEl)
                    _events.tryEmit(ConnectEvent.StateSync(fromId, state))
                }

                "transfer_playback" -> {
                    val targetId = obj["targetDeviceId"]?.jsonPrimitive?.contentOrNull ?: return
                    val play = obj["play"]?.jsonPrimitive?.booleanOrNull ?: true
                    val devices = obj["devices"]?.let {
                        runCatching { json.decodeFromJsonElement<List<ApiConnectDevice>>(it) }.getOrNull()
                    }.orEmpty()
                    _events.tryEmit(ConnectEvent.TransferPlayback(targetId, play, devices))
                }

                "command" -> {
                    val cmd = obj["command"]?.jsonPrimitive?.contentOrNull ?: return
                    val payload = obj["payload"]?.jsonObject ?: buildJsonObject {}
                    _events.tryEmit(ConnectEvent.Command(cmd, payload))
                }
            }
        }
    }

    fun sendStateSync(state: ConnectPlaybackState) {
        val ws = webSocket ?: return
        runCatching {
            val msg = buildJsonObject {
                put("type", "state_sync")
                put("payload", json.encodeToJsonElement(state))
            }
            ws.send(json.encodeToString(msg))
        }
    }

    fun sendCommand(
        targetDeviceId: String,
        command: String,
        payload: JsonObject = buildJsonObject {},
    ) {
        val ws = webSocket ?: return
        runCatching {
            val msg = buildJsonObject {
                put("type", "command")
                put("targetDeviceId", targetDeviceId)
                put("command", command)
                put("payload", payload)
            }
            ws.send(json.encodeToString(msg))
        }
    }

    fun shutdown() {
        stopped.set(true)
        reconnectJob?.cancel()
        runCatching { webSocket?.close(1000, "logout") }
        webSocket = null
        scope.cancel()
    }
}
