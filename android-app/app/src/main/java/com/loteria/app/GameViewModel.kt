package com.loteria.app

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class Player(
    val id: Int,
    val name: String,
    val avatar: Int,
    val host: Boolean,
    val score: Int = 0,
    val place: Int = 0,      // solo al final (podio por puntos)
    val photo: Boolean = false,
    val line: Int = 0,       // orden en que canto linea (0 = todavia no)
    val full: Int = 0,       // orden en que lleno la tabla (0 = todavia no)
)

enum class Phase { CONNECT, LOBBY, PLAYING, FINISHED }

/** Alguien canto Loteria valida: se muestra a todos como celebracion. */
data class Celebration(
    val key: Long,
    val id: Int,
    val name: String,
    val avatar: Int,
    val kind: String,        // "line" | "full"
    val order: Int,          // 1 = el primero en cantar ese tipo
    val pattern: String,
    val bonus: Int,
    val isMe: Boolean,
) {
    val isFull: Boolean get() = kind == "full"
}

data class UiState(
    val phase: Phase = Phase.CONNECT,
    val connecting: Boolean = false,
    val myId: Int = -1,
    val players: List<Player> = emptyList(),
    val minPlayers: Int = 3,
    val maxPlayers: Int = 6,
    val board: List<Int> = emptyList(),
    val dealKey: Long = 0L,          // cambia en cada partida -> dispara la animacion de reparto
    val firstMs: Int = 5000,
    val photos: Map<Int, ImageBitmap> = emptyMap(),
    val called: List<Int> = emptyList(),
    val marked: Set<Int> = emptySet(),
    val currentCard: Int = 0,
    val verse: String = "",
    val drawMs: Int = 5000,
    val celebration: Celebration? = null,
    val ranking: List<Player> = emptyList(),
    val finishReason: String = "",
    val message: String? = null,
    val musicOn: Boolean = true,
    val voiceOn: Boolean = true,
) {
    val me: Player? get() = players.firstOrNull { it.id == myId }
    val isHost: Boolean get() = me?.host == true
    val myPlace: Int get() = me?.place ?: 0
    val myScore: Int get() = me?.score ?: 0
    val myLine: Int get() = me?.line ?: 0
    val myFull: Int get() = me?.full ?: 0
}

class GameViewModel : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var messageJob: Job? = null
    private var celebrationJob: Job? = null
    private var profileJob: Job? = null

    fun connect(ip: String, name: String, avatar: Int, photo: String?) {
        if (_state.value.connecting) return
        val url = buildUrl(ip)
        val playerName = name.trim().ifEmpty { "Jugador" }
        _state.update { it.copy(connecting = true, message = null) }

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: Exception) {
            fail("La IP no es valida")
            return
        }

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(
                    JSONObject().put("t", "join").put("role", "player")
                        .put("name", playerName).put("avatar", avatar).put("photo", photo ?: "").toString(),
                )
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket === socket) handle(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === socket) fail("No se pudo conectar a $url")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === socket && _state.value.phase != Phase.CONNECT) fail("Se cerro la conexion con el servidor")
            }
        })
    }

    /**
     * Acepta IP de red local o URL publica (tunel / nube):
     *  192.168.1.20            -> ws://192.168.1.20:8080
     *  192.168.1.20:9000       -> ws://192.168.1.20:9000
     *  algo.trycloudflare.com  -> wss://algo.trycloudflare.com
     *  https://algo.com        -> wss://algo.com
     */
    private fun buildUrl(input: String): String {
        val raw = input.trim().trimEnd('/').ifEmpty { "192.168.1.2" }
        return when {
            raw.startsWith("ws://") || raw.startsWith("wss://") -> raw
            raw.startsWith("https://") -> "wss://" + raw.removePrefix("https://")
            raw.startsWith("http://") -> "ws://" + raw.removePrefix("http://")
            raw.any { it.isLetter() } && raw != "localhost" -> "wss://$raw"
            raw.contains(":") -> "ws://$raw"
            else -> "ws://$raw:8080"
        }
    }

    private fun fail(msg: String) {
        socket?.cancel()
        socket = null
        _state.update { UiState(musicOn = it.musicOn, voiceOn = it.voiceOn, message = msg) }
        clearMessageLater()
    }

    private fun handle(text: String) {
        val o = try { JSONObject(text) } catch (e: Exception) { return }
        when (o.optString("t")) {
            "welcome" -> _state.update { it.copy(phase = Phase.LOBBY, connecting = false, myId = o.getInt("id")) }

            "lobby" -> {
                val players = parsePlayers(o.getJSONArray("players"))
                val backToLobby = o.optString("state") == "lobby"
                _state.update {
                    var s = it.copy(players = players, minPlayers = o.optInt("min", 3), maxPlayers = o.optInt("max", 6))
                    if (backToLobby && it.phase != Phase.CONNECT && it.phase != Phase.LOBBY) {
                        s = s.copy(
                            phase = Phase.LOBBY, board = emptyList(), called = emptyList(), marked = emptySet(),
                            currentCard = 0, verse = "", celebration = null, ranking = emptyList(),
                        )
                    }
                    s
                }
            }

            "start" -> _state.update {
                it.copy(
                    phase = Phase.PLAYING,
                    board = parseInts(o.getJSONArray("board")),
                    players = parsePlayers(o.getJSONArray("players")),
                    dealKey = System.currentTimeMillis(),
                    firstMs = o.optInt("firstMs", 5000),
                    called = emptyList(), marked = emptySet(), currentCard = 0, verse = "",
                    celebration = null, ranking = emptyList(),
                )
            }

            "card" -> {
                val c = o.getInt("card")
                _state.update {
                    it.copy(called = it.called + c, currentCard = c, verse = o.optString("verse"), drawMs = o.optInt("ms", 5000))
                }
            }

            "scores" -> {
                val players = parsePlayers(o.getJSONArray("players"))
                _state.update { it.copy(players = players) }
            }

            "claim" -> {
                val id = o.getInt("id")
                val c = Celebration(
                    key = System.nanoTime(),
                    id = id,
                    name = o.optString("name"),
                    avatar = o.optInt("avatar"),
                    kind = o.optString("kind", "line"),
                    order = o.optInt("order", 1),
                    pattern = o.optString("pattern"),
                    bonus = o.optInt("bonus"),
                    isMe = id == _state.value.myId,
                )
                _state.update { it.copy(players = parsePlayers(o.getJSONArray("players")), celebration = c) }
                celebrationJob?.cancel()
                celebrationJob = viewModelScope.launch {
                    delay(4300)
                    _state.update { s -> if (s.celebration?.key == c.key) s.copy(celebration = null) else s }
                }
            }

            "final" -> {
                celebrationJob?.cancel()
                val ranking = parsePlayers(o.getJSONArray("ranking"))
                _state.update {
                    it.copy(phase = Phase.FINISHED, ranking = ranking, finishReason = o.optString("reason"), celebration = null)
                }
            }

            "photo" -> {
                val id = o.optInt("id")
                val bmp = decodePhoto(o.optString("photo"))
                _state.update { if (bmp == null) it.copy(photos = it.photos - id) else it.copy(photos = it.photos + (id to bmp)) }
            }

            "toast" -> showMessage(o.optString("msg"))
            "error" -> fail(o.optString("msg", "Error del servidor"))
        }
    }

    private fun parsePlayers(a: JSONArray) = List(a.length()) {
        val p = a.getJSONObject(it)
        Player(
            id = p.getInt("id"),
            name = p.getString("name"),
            avatar = p.optInt("avatar"),
            host = p.optBoolean("host"),
            score = p.optInt("score"),
            place = p.optInt("place"),
            photo = p.optBoolean("photo"),
            line = p.optInt("line"),
            full = p.optInt("full"),
        )
    }

    private fun decodePhoto(dataUrl: String): ImageBitmap? {
        if (dataUrl.isBlank()) return null
        return try {
            val bytes = Base64.decode(dataUrl.substringAfter("base64,"), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (e: Exception) { null }
    }

    private fun parseInts(a: JSONArray) = List(a.length()) { a.getInt(it) }

    private fun send(o: JSONObject) { socket?.send(o.toString()) }

    // ------------------------------------------------------------ acciones

    fun startGame() = send(JSONObject().put("t", "start"))

    /** Cambia el avatar en el lobby (se manda de inmediato). Elegir un avatar quita la foto. */
    fun setAvatar(avatar: Int) {
        _state.update { s ->
            s.copy(players = s.players.map { if (it.id == s.myId) it.copy(avatar = avatar, photo = false) else it }, photos = s.photos - s.myId)
        }
        send(JSONObject().put("t", "profile").put("avatar", avatar).put("photo", ""))
    }

    /** Foto de perfil como data URL JPEG (ya recortada y comprimida). */
    fun setPhoto(dataUrl: String) {
        val bmp = decodePhoto(dataUrl) ?: return
        _state.update { s ->
            s.copy(players = s.players.map { if (it.id == s.myId) it.copy(photo = true) else it }, photos = s.photos + (s.myId to bmp))
        }
        send(JSONObject().put("t", "profile").put("photo", dataUrl))
    }

    /** Cambia el nombre en el lobby (con pequeño retraso para no mandar cada letra). */
    fun setName(name: String) {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            delay(450)
            send(JSONObject().put("t", "profile").put("name", name.trim().ifEmpty { "Jugador" }))
        }
    }

    enum class TapResult { MARKED, ALREADY, NOT_CALLED, LOCKED }

    fun tapCard(card: Int): TapResult {
        val s = _state.value
        if (s.phase != Phase.PLAYING || card !in s.board) return TapResult.LOCKED
        if (card in s.marked) return TapResult.ALREADY
        if (card !in s.called) {
            showMessage("Esa carta todavia no ha salido")
            return TapResult.NOT_CALLED
        }
        _state.update { it.copy(marked = it.marked + card) }
        send(JSONObject().put("t", "mark").put("card", card))
        return TapResult.MARKED
    }

    /** true si se envio (hay figura que todavia no cantas); false si no. */
    fun shoutLoteria(): Boolean {
        val s = _state.value
        if (s.phase != Phase.PLAYING) return false
        val idx = s.board.mapIndexedNotNull { i, c -> if (c in s.marked) i else null }.toSet()
        if (Patterns.claimable(idx, s.myLine, s.myFull) == null) {
            showMessage(if (s.myLine > 0 && s.myFull == 0) "Ya cantaste linea. Ahora ve por la tabla llena" else "Todavia no tienes una figura completa")
            return false
        }
        send(JSONObject().put("t", "loteria"))
        return true
    }

    fun backToLobby() = send(JSONObject().put("t", "reset"))
    fun toggleMusic() = _state.update { it.copy(musicOn = !it.musicOn) }
    fun toggleVoice() = _state.update { it.copy(voiceOn = !it.voiceOn) }

    fun leave() {
        socket?.close(1000, null)
        socket = null
        _state.update { UiState(musicOn = it.musicOn, voiceOn = it.voiceOn) }
    }

    private fun showMessage(msg: String) {
        _state.update { it.copy(message = msg) }
        clearMessageLater()
    }

    private fun clearMessageLater() {
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(2600)
            _state.update { it.copy(message = null) }
        }
    }

    override fun onCleared() {
        socket?.cancel()
        client.dispatcher.executorService.shutdown()
    }
}
