package it.iu2tzo.stupisdr

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

/** Client del protocollo WebSocket di OpenWebRX / OpenWebRX+ (un solo socket multiplexato). */
class OwrxClient(private val cb: Callbacks) {

    interface Callbacks {
        fun onReady(serverVersion: String)
        fun onJson(type: String, msg: JSONObject)
        fun onFft(row: FloatArray)
        /** Campioni PCM 16 bit; se channels==2 sono interleaved. */
        fun onAudio(pcm: ShortArray, rate: Int, channels: Int)
        fun onClosed(reason: String, wasReady: Boolean)
    }

    @Volatile var fftCompressed = true
    @Volatile var audioCompressed = true
    @Volatile var outputRate = 12000
    @Volatile var hdOutputRate = 48000

    private var ws: WebSocket? = null
    private var ready = false
    private var closedByUs = false
    private val fftCodec = ImaAdpcm()
    private val audioCodec = ImaAdpcm()
    private val hdCodec = ImaAdpcm()
    private val hdStereoCodec = ImaAdpcm()

    fun connect(baseUrl: String) {
        closedByUs = false
        val url = wsUrl(baseUrl)
        val req = Request.Builder().url(url).header("User-Agent", "StupiSDR/0.1").build()
        ws = http.newWebSocket(req, Listener())
    }

    fun send(json: JSONObject) { ws?.send(json.toString()) }

    fun close() {
        closedByUs = true
        ws?.close(1000, null)
        ws = null
    }

    private inner class Listener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send("SERVER DE CLIENT client=stupisdr type=receiver")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                if (text.startsWith("CLIENT DE SERVER")) {
                    val version = Regex("version=(\\S+)").find(text)?.groupValues?.get(1)?.removePrefix("v") ?: ""
                    ready = true
                    send(JSONObject().put("type", "connectionproperties").put("params",
                        JSONObject().put("output_rate", outputRate).put("hd_output_rate", hdOutputRate)))
                    send(JSONObject().put("type", "dspcontrol").put("action", "start"))
                    cb.onReady(version)
                    return
                }
                val j = JSONObject(text)
                val type = j.optString("type")
                if (type == "config") {
                    val v = j.optJSONObject("value")
                    if (v != null) {
                        if (v.has("fft_compression")) fftCompressed = v.optString("fft_compression") == "adpcm"
                        if (v.has("audio_compression")) audioCompressed = v.optString("audio_compression") == "adpcm"
                    }
                }
                cb.onJson(type, j)
            } catch (_: Exception) { /* messaggio non valido: ignorato */ }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (bytes.size < 2) return
            val b = bytes.toByteArray()
            try {
                when (b[0].toInt()) {
                    1 -> cb.onFft(decodeFft(b))
                    2 -> {
                        val pcm = if (audioCompressed) audioCodec.decodeMono(b, 1) else pcm16(b)
                        if (pcm.isNotEmpty()) cb.onAudio(pcm, outputRate, 1)
                    }
                    4 -> {
                        val pcm = if (audioCompressed) hdCodec.decodeMono(b, 1) else pcm16(b)
                        if (pcm.isNotEmpty()) cb.onAudio(pcm, hdOutputRate, 1)
                    }
                    6 -> {
                        val pcm = if (audioCompressed) hdStereoCodec.decodeStereo(b, 1) else pcm16(b)
                        if (pcm.isNotEmpty()) cb.onAudio(pcm, hdOutputRate, 2)
                    }
                }
            } catch (_: Exception) { }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            finish(describe(t))
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            finish(if (reason.isNotBlank()) reason else "Connessione chiusa ($code)")
        }
    }

    private fun finish(reason: String) {
        if (closedByUs) return
        val wasReady = ready
        ready = false
        closedByUs = true
        cb.onClosed(reason, wasReady)
    }

    private fun decodeFft(b: ByteArray): FloatArray {
        if (!fftCompressed) {
            val n = (b.size - 1) / 4
            val bb = ByteBuffer.wrap(b, 1, n * 4).order(ByteOrder.LITTLE_ENDIAN)
            return FloatArray(n) { bb.float }
        }
        fftCodec.reset()
        val all = fftCodec.decodePlain(b, 1)
        val n = (all.size - ImaAdpcm.FFT_PAD).coerceAtLeast(0)
        return FloatArray(n) { all[it + ImaAdpcm.FFT_PAD] / 100f }
    }

    private fun pcm16(b: ByteArray): ShortArray {
        val n = (b.size - 1) / 2
        val bb = ByteBuffer.wrap(b, 1, n * 2).order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray(n) { bb.short }
    }

    companion object {
        private val http: OkHttpClient = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .build()

        /** http(s)://host:porta[/percorso] → ws(s)://host:porta[/percorso]/ws/ ; lo schema segue http/https, mai la porta. */
        fun wsUrl(input: String): String {
            var s = input.trim().trimEnd('/')
            if (!Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(s)) s = "http://$s"
            s = s.replaceFirst(Regex("^http", RegexOption.IGNORE_CASE), "ws")  // http→ws, https→wss
            return "$s/ws/"
        }

        fun describe(t: Throwable): String {
            val m = t.message.orEmpty()
            return when {
                t is javax.net.ssl.SSLException || "certificate" in m.lowercase() ->
                    "Certificato TLS non valido o non attendibile. $m"
                "failed to connect" in m.lowercase() || "refused" in m.lowercase() ->
                    "Server non raggiungibile. Controlla indirizzo e porta."
                m.isBlank() -> t.javaClass.simpleName
                else -> m
            }
        }
    }
}
