package it.iu2tzo.stupisdr

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import kotlin.math.log10

enum class Link { Idle, Connecting, Connected, Error }

data class ProfileInfo(val id: String, val name: String)
data class ModeInfo(val id: String, val name: String, val low: Int?, val high: Int?, val underlying: String? = null)

data class Bookmark(val name: String, val freq: Double, val mod: String)

/** Chi sta modulando su un canale digitale (per DMR uno per timeslot): `who` = nominativo/nome, `where` = TG, room o destinatario. */
data class SlotMeta(val who: String, val where: String)

data class RxState(
    val bookmarks: List<Bookmark> = emptyList(),
    /** Passo di sintonia in Hz: i tocchi sulla cascata si agganciano ai suoi multipli. */
    val step: Int = 1000,
    val link: Link = Link.Idle,
    val error: String? = null,
    val serverName: String = "",
    val serverUrl: String = "",
    val serverVersion: String = "",
    val centerFreq: Double = 0.0,
    val sampRate: Double = 0.0,
    val offset: Double = 0.0,
    val mode: String = "am",
    val lowCut: Int = -4000,
    val highCut: Int = 4000,
    val squelch: Int = -150,
    val smeterDb: Float = -130f,
    val profiles: List<ProfileInfo> = emptyList(),
    val profileId: String = "",
    val modes: List<ModeInfo> = emptyList(),
    val volume: Float = 1f,
    val palette: Int = 0,
    val rangeDb: Float = 50f,
    val lastRowMs: Long = 0,
    /** Metadati dei modi digitali: chiave = timeslot (0 = TS1, 1 = TS2; sempre 0 per i protocolli senza slot). */
    val meta: Map<Int, SlotMeta> = emptyMap(),
    /** Filtro timeslot DMR inviato al server: 1 = solo TS1, 2 = solo TS2, 3 = entrambi. */
    val dmrFilter: Int = 3,
    /** Nome del bookmark scelto dall'elenco; torna null a ogni cambio di frequenza fatto in altro modo. */
    val activeBookmark: String? = null,
) {
    val freq: Double get() = centerFreq + offset
    val profileMin: Double get() = centerFreq - sampRate / 2
    val profileMax: Double get() = centerFreq + sampRate / 2
    /** Timeslot DMR riprodotto (0 = TS1, 1 = TS2): con filtro "entrambi" vale TS2. */
    /** Profilo attivo; se l'id arriva senza il prefisso "sdr|" (o viceversa) vale il confronto sulla sola parte finale. */
    val profile: ProfileInfo?
        get() = profiles.firstOrNull { it.id == profileId }
            ?: profileId.takeIf { it.isNotEmpty() }?.let { pid -> profiles.firstOrNull { it.id.substringAfter('|') == pid.substringAfter('|') } }
    val dmrPlaying: Int get() = if (dmrFilter == 1) 0 else 1
}

object ServiceFmt {
    fun mhz(hz: Double): String = String.format(java.util.Locale.US, "%.4f MHz", hz / 1e6)

    /** Frequenza leggibile: GHz con 6 decimali, MHz con 4, kHz con 2. */
    fun freq(hz: Double): String = when {
        hz >= 1e9 -> String.format(java.util.Locale.US, "%.6f GHz", hz / 1e9)
        hz >= 1e6 -> String.format(java.util.Locale.US, "%.4f MHz", hz / 1e6)
        else -> String.format(java.util.Locale.US, "%.2f kHz", hz / 1e3)
    }
}

/** Finestra visibile sulla cascata (Hz assoluti). */
data class ViewWindow(val start: Double = 0.0, val span: Double = 0.0)

/** Stato condiviso tra interfaccia e servizio in primo piano: un solo ricevitore alla volta. */
object SdrEngine : OwrxClient.Callbacks {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context

    private val _state = MutableStateFlow(RxState())
    val state: StateFlow<RxState> = _state.asStateFlow()

    private val _view = MutableStateFlow(ViewWindow())
    val view: StateFlow<ViewWindow> = _view.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    /** Contatore incrementato a ogni riga FFT: la cascata lo legge nella fase di disegno. */
    val rowTick = MutableStateFlow(0)

    val waterfall = WaterfallBuffer()

    private var client: OwrxClient? = null
    private var player: AudioPlayer? = null
    private var started = false
    private var userStopped = true
    private var retries = 0
    private var lastTuneSent = 0L
    private var lastUrl = ""
    private var lastName = ""

    enum class ThemeMode { System, Light, Dark }

    private val _theme = MutableStateFlow(ThemeMode.System)
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()
    private val prefs get() = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        _denoise.value = prefs.getBoolean("denoise", false)
        _theme.value = runCatching { ThemeMode.valueOf(prefs.getString("theme", "System")!!) }.getOrDefault(ThemeMode.System)
    }

    private val _denoise = MutableStateFlow(false)
    /** Riduzione del rumore (SpeexDSP) sull'audio dei modi analogici. */
    val denoise: StateFlow<Boolean> = _denoise.asStateFlow()

    fun setDenoise(on: Boolean) {
        _denoise.value = on
        prefs.edit().putBoolean("denoise", on).apply()
    }

    /** Modi analogici sui quali la riduzione del rumore ha senso (la voce digitale è già pulita, il resto non è voce). */
    private val denoiseModes = setOf("nfm", "am", "sam", "lsb", "usb", "cw")

    fun setTheme(m: ThemeMode) {
        _theme.value = m
        prefs.edit().putString("theme", m.name).apply()
    }

    /** Imposta lo squelch al livello letto ora dallo S-meter + 2 dB. */
    fun setSquelchFromSmeter() {
        setSquelch(Math.round(_state.value.smeterDb + 2f).coerceIn(-149, 0))
    }

    // ── ciclo di vita ───────────────────────────────────────────────────────
    /** Il collegamento automatico al server preferito avviene una sola volta per processo. */
    @Volatile var autoStartDone = false

    fun connect(url: String, name: String) {
        disconnectInternal()
        userStopped = false; retries = 0
        lastUrl = url; lastName = name
        open()
        ReceiverService.start(app)
    }

    private fun open() {
        started = false
        waterfall.clear()
        player = AudioPlayer().also {
            it.volume = _state.value.volume; it.duck = duck
            it.denoiseOn = { _denoise.value && _state.value.mode in denoiseModes }
        }
        _state.update { it.copy(link = Link.Connecting, error = null, serverName = lastName, serverUrl = lastUrl,
            profiles = emptyList(), modes = emptyList(), smeterDb = -130f, meta = emptyMap(), dmrFilter = 3, activeBookmark = null) }
        dmrManual = null
        client = OwrxClient(this).also { it.connect(lastUrl) }
    }

    fun disconnect() {
        userStopped = true
        disconnectInternal()
        _state.update { it.copy(link = Link.Idle, error = null) }
        ReceiverService.stop(app)
    }

    private fun disconnectInternal() {
        main.removeCallbacksAndMessages(null)
        client?.close(); client = null
        player?.stop(); player = null
        started = false
    }

    fun retryNow() {
        if (lastUrl.isBlank()) return
        connect(lastUrl, lastName)
    }

    // ── callback dal client (thread di rete) ────────────────────────────────
    override fun onReady(serverVersion: String) {
        retries = 0
        _state.update { it.copy(link = Link.Connected, serverVersion = serverVersion) }
    }

    override fun onFft(row: FloatArray) {
        waterfall.addRow(row)
        rowTick.value = rowTick.value + 1
    }

    override fun onAudio(pcm: ShortArray, rate: Int, channels: Int) { player?.push(pcm, rate, channels) }

    override fun onClosed(reason: String, wasReady: Boolean) {
        main.post {
            player?.stop(); player = null; client = null
            if (userStopped) return@post
            if (wasReady && retries < MAX_RETRIES) {
                retries++
                _state.update { it.copy(link = Link.Connecting, error = "Connessione persa, riprovo ($retries/$MAX_RETRIES)…") }
                main.postDelayed({ if (!userStopped) open() }, 3000L * retries)
            } else {
                _state.update { it.copy(link = Link.Error, error = reason) }
                ReceiverService.stop(app)
            }
        }
    }

    override fun onJson(type: String, msg: JSONObject) {
        when (type) {
            "config" -> msg.optJSONObject("value")?.let(::onConfig)
            "profiles" -> {
                val arr = msg.optJSONArray("value") ?: return
                val list = List(arr.length()) { val o = arr.getJSONObject(it); ProfileInfo(o.optString("id"), o.optString("name")) }
                _state.update { it.copy(profiles = list) }
            }
            "modes" -> {
                val arr = msg.optJSONArray("value") ?: return
                val list = ArrayList<ModeInfo>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val bp = o.optJSONObject("bandpass")
                    val und = o.optJSONArray("underlying")?.optString(0)
                    list += ModeInfo(o.optString("modulation"), o.optString("name"),
                        bp?.optInt("low_cut"), bp?.optInt("high_cut"),
                        if (o.optString("type") == "digimode") und else null)
                }
                _state.update { it.copy(modes = list) }
            }
            "bookmarks" -> {
                val arr = msg.optJSONArray("value") ?: return
                val list = ArrayList<Bookmark>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val f = o.optDouble("frequency", Double.NaN)
                    if (f.isNaN()) continue
                    list += Bookmark(o.optString("name").ifBlank { ServiceFmt.freq(f) }, f, o.optString("modulation"))
                }
                _state.update { it.copy(bookmarks = list.sortedBy { b -> b.freq }) }
            }
            "metadata" -> msg.optJSONObject("value")?.let(::onMeta)
            "smeter" -> {
                val v = msg.optDouble("value", 0.0)
                if (v > 0) _state.update { it.copy(smeterDb = (10 * log10(v)).toFloat()) }
            }
            "receiver_details" -> {
                val n = msg.optJSONObject("value")?.optString("receiver_name").orEmpty()
                if (n.isNotBlank() && n != "[Callsign]") _state.update { it.copy(serverName = n) }
            }
            "backoff" -> {
                userStopped = true
                main.post { disconnectInternal()
                    _state.update { it.copy(link = Link.Error, error = "Il server ha rifiutato la connessione: ${msg.optString("reason")}") }
                    ReceiverService.stop(app) }
            }
            "log_message", "sdr_error", "demodulator_error" -> {
                val t = msg.optString("value"); if (t.isNotBlank()) _events.tryEmit(t)
            }
        }
    }

    /** Frequenza di partenza (Hz assoluti) indicata dal server col profilo: va riapplicata se il centro arriva dopo. */
    private var pendingStart: Double? = null
    /** Finestra in cui, dopo un cambio profilo, nuovi centro/larghezza ricalcolano offset e vista. */
    private var settleUntil = 0L

    private fun onConfig(v: JSONObject) {
        val profileSwitch = v.has("profile_id") || v.has("sdr_id")
        val first = !started
        val before = _state.value
        _state.update { s ->
            var n = s
            if (v.has("center_freq")) n = n.copy(centerFreq = v.optDouble("center_freq"))
            if (v.has("samp_rate")) n = n.copy(sampRate = v.optDouble("samp_rate"))
            if (v.has("profile_id")) {
                val sdr = v.optString("sdr_id", "")
                n = n.copy(profileId = if (sdr.isNotEmpty()) "$sdr|${v.optString("profile_id")}" else v.optString("profile_id"))
            }
            n
        }
        val after = _state.value
        // il server manda centro, larghezza e profilo anche in messaggi separati e in ordine qualsiasi
        val geometry = after.centerFreq != before.centerFreq || after.sampRate != before.sampRate
        if (profileSwitch) pendingStart = null
        if (v.has("start_freq")) pendingStart = v.optDouble("start_freq")
        else if (v.has("start_offset_freq")) pendingStart = after.centerFreq + v.optDouble("start_offset_freq")
        val now = System.currentTimeMillis()
        if (first || profileSwitch) {
            val s0 = _state.value
            var mode = if (v.has("start_mod")) v.optString("start_mod") else s0.mode
            val info = s0.modes.firstOrNull { it.id == mode }
            val demod = info?.underlying ?: mode   // digimode → audio del demodulatore sottostante
            val di = s0.modes.firstOrNull { it.id == demod }
            val (lo, hi) = bandpassFor(demod, di)
            val off = pendingStart?.let { it - s0.centerFreq } ?: 0.0
            val sq = if (v.has("initial_squelch_level")) v.optInt("initial_squelch_level", -150) else s0.squelch
            _state.update { it.copy(mode = demod, lowCut = lo, highCut = hi, offset = clampOffset(off, it.sampRate), squelch = sq, activeBookmark = null) }
            waterfall.clear()
            resetView()
            sendDemod()
            resetDigital()
            client?.send(JSONObject().put("type", "dspcontrol").put("action", "start"))
            started = true
            settleUntil = now + 5000
        } else if (geometry) {
            // nuovo centro/larghezza (anche da soli): le righe vecchie e la vista non valgono più
            val s = _state.value
            val inSettle = now < settleUntil
            val off = if (inSettle) (pendingStart?.let { it - s.centerFreq } ?: 0.0) else s.offset
            _state.update { it.copy(offset = clampOffset(off, it.sampRate), activeBookmark = null) }
            waterfall.clear()
            resetView()
            if (inSettle) sendParams("offset_freq" to _state.value.offset.toLong())
        }
    }

    // ── modi digitali: metadati e timeslot DMR ──────────────────────────────
    /** Timeslot scelto (1 o 2): dalla prima portante dopo un cambio canale/modo (automatico, una volta sola) o a mano; si azzera a ogni nuovo canale o modo. */
    private var dmrManual: Int? = null

    private fun onMeta(v: JSONObject) {
        val proto = v.optString("protocol").uppercase()
        val slot = if (proto == "DMR") (v.optString("slot").toIntOrNull() ?: 0).coerceIn(0, 1) else 0
        fun str(o: JSONObject?, k: String): String? {
            val t = o?.opt(k)?.toString()?.trim().orEmpty()
            return t.takeIf { it.isNotEmpty() && it != "null" }
        }
        val add = v.optJSONObject("additional")
        val name = listOfNotNull(str(add, "callsign"), str(add, "fname") ?: str(add, "name"))
        val who = if (name.isNotEmpty()) name.joinToString(" ")
            else str(v, "source") ?: str(v, "ourcall") ?: str(v, "callsign")
        val target = str(v, "target_name") ?: str(v, "room") ?: str(v, "target") ?: str(v, "destination") ?: str(v, "yourcall")
        val where = when {
            target == null -> null
            proto == "DMR" && str(v, "target_name") == null ->
                if (v.optString("type") == "direct") "ID $target" else "TG $target"
            else -> target
        }
        _state.update { st ->
            val m = st.meta.toMutableMap()
            if (who == null && where == null) m.remove(slot) else m[slot] = SlotMeta(who.orEmpty(), where.orEmpty())
            st.copy(meta = m)
        }
        updateDmrFilter()
    }

    /**
     * DMR: dopo un cambio di frequenza/modo si ascoltano entrambi gli slot; alla prima portante (primo metadato) si sceglie
     * UNA volta lo slot che modula (se sono entrambi, TS2) e da lì in poi la scelta resta quella, cambia solo a mano.
     */
    private fun updateDmrFilter() {
        val s = _state.value
        if (s.mode != "dmr") return
        val active = s.meta.keys
        val want = dmrManual ?: if (active.isEmpty()) 3 else {
            val first = if (active.size == 1) (if (0 in active) 1 else 2) else 2
            dmrManual = first       // la scelta automatica avviene una sola volta
            first
        }
        if (want != s.dmrFilter) {
            _state.update { it.copy(dmrFilter = want) }
            sendParams("dmr_filter" to want)
        }
    }

    /** Sceglie il timeslot DMR (1 o 2) e lo mantiene finché non cambia canale o modo. */
    fun setDmrSlot(ts: Int) { dmrManual = ts.coerceIn(1, 2); updateDmrFilter() }

    /** Tasto TS1/TS2: passa all'altro timeslot e lo mantiene finché non cambia canale o modo. */
    fun toggleDmrSlot() {
        dmrManual = if (_state.value.dmrPlaying == 0) 2 else 1
        updateDmrFilter()
    }

    /** Nuovo canale o modo: dimentica i metadati e la scelta del timeslot, ascolta entrambi gli slot. */
    private fun resetDigital() {
        dmrManual = null
        _state.update { it.copy(meta = emptyMap(), dmrFilter = 3) }
        if (_state.value.mode == "dmr") sendParams("dmr_filter" to 3)
    }

    private fun bandpassFor(mode: String, info: ModeInfo?): Pair<Int, Int> {
        if (info?.low != null && info.high != null) return info.low to info.high
        return when (mode) {
            "usb" -> 150 to 2750; "lsb" -> -2750 to -150; "cw" -> 700 to 900
            "nfm" -> -4000 to 4000; "wfm" -> -75000 to 75000
            else -> -4000 to 4000
        }
    }

    private fun clampOffset(off: Double, sr: Double): Double {
        if (sr <= 0) return off
        val lim = sr / 2 - 500
        return off.coerceIn(-lim, lim)
    }

    // ── comandi dall'interfaccia ────────────────────────────────────────────
    private fun sendDemod() {
        val s = _state.value
        client?.send(JSONObject().put("type", "dspcontrol").put("params", JSONObject()
            .put("low_cut", s.lowCut).put("high_cut", s.highCut)
            .put("offset_freq", s.offset.toLong()).put("mod", s.mode)
            .put("squelch_level", s.squelch)))
    }

    private fun sendParams(vararg kv: Pair<String, Any>) {
        val p = JSONObject(); kv.forEach { p.put(it.first, it.second) }
        client?.send(JSONObject().put("type", "dspcontrol").put("params", p))
    }

    /** Sintonizza una frequenza assoluta (Hz) dentro il profilo corrente. `final=false` limita l'invio durante il trascinamento. */
    fun tuneTo(freqHz: Double, final: Boolean = true) {
        val s = _state.value
        if (s.sampRate <= 0) return
        val off = clampOffset(freqHz - s.centerFreq, s.sampRate)
        if (off != s.offset) {
            _state.update { it.copy(offset = off, activeBookmark = null) }
            resetDigital()
        }
        val now = System.currentTimeMillis()
        if (final || now - lastTuneSent > 60) {
            lastTuneSent = now
            sendParams("offset_freq" to off.toLong())
        }
    }

    /** Passi di sintonia disponibili (Hz). */
    val steps = listOf(100, 500, 1000, 5000, 9000, 12500, 25000)

    fun setStep(hz: Int) { _state.update { it.copy(step = hz) } }

    /** Sintonia da tocco sulla cascata: la frequenza si aggancia al multiplo più vicino del passo. */
    fun tuneSnapped(freqHz: Double, final: Boolean = true) {
        val step = _state.value.step.coerceAtLeast(1)
        tuneTo(Math.round(freqHz / step) * step.toDouble(), final)
    }

    /** Sintonizza un bookmark del server: frequenza esatta e modulazione del bookmark. */
    fun tuneBookmark(b: Bookmark) {
        val s = _state.value
        val info = s.modes.firstOrNull { it.id == b.mod }
        val demod = info?.underlying ?: b.mod            // digimode → demodulatore sottostante
        val known = s.modes.any { it.id == demod }
        val di = s.modes.firstOrNull { it.id == demod }
        val (lo, hi) = if (known) bandpassFor(demod, di) else s.lowCut to s.highCut
        val off = clampOffset(b.freq - s.centerFreq, s.sampRate)
        _state.update { it.copy(mode = if (known) demod else it.mode, lowCut = lo, highCut = hi, offset = off, activeBookmark = b.name) }
        sendParams("mod" to _state.value.mode, "low_cut" to lo, "high_cut" to hi, "offset_freq" to off.toLong())
        resetDigital()
        // porta in vista la frequenza se è fuori dalla finestra di zoom
        val v = _view.value
        if (v.span > 0 && (b.freq < v.start || b.freq > v.start + v.span)) setView(b.freq - v.span / 2, v.span)
    }

    fun setMode(id: String) {
        val s = _state.value
        val info = s.modes.firstOrNull { it.id == id }
        val (lo, hi) = bandpassFor(id, info)
        _state.update { it.copy(mode = id, lowCut = lo, highCut = hi) }
        sendParams("mod" to id, "low_cut" to lo, "high_cut" to hi)
        resetDigital()
    }

    fun setBandwidth(low: Int, high: Int) {
        _state.update { it.copy(lowCut = low, highCut = high) }
        sendParams("low_cut" to low, "high_cut" to high)
    }

    fun setSquelch(db: Int) {
        _state.update { it.copy(squelch = db) }
        sendParams("squelch_level" to db)
    }

    fun selectProfile(id: String) {
        client?.send(JSONObject().put("type", "selectprofile").put("params", JSONObject().put("profile", id)))
    }

    @Volatile private var duck = 1f

    /** Attenuazione dovuta al focus audio (0 = muto): vale anche per i lettori creati dopo. */
    fun setDuck(d: Float) { duck = d; player?.duck = d }

    fun setVolume(v: Float) {
        _state.update { it.copy(volume = v) }
        player?.volume = v
    }

    fun setPalette(i: Int) {
        waterfall.palette = Palette.all[i]
        _state.update { it.copy(palette = i) }
    }

    fun setRange(db: Float) {
        waterfall.rangeDb = db
        _state.update { it.copy(rangeDb = db) }
    }

    // ── finestra di visualizzazione ─────────────────────────────────────────
    fun resetView() {
        val s = _state.value
        _view.value = ViewWindow(s.profileMin, s.sampRate)
    }

    fun setView(start: Double, span: Double) {
        val s = _state.value
        if (s.sampRate <= 0) return
        val sp = span.coerceIn(minOf(s.sampRate, 5_000.0), s.sampRate)
        val st = start.coerceIn(s.profileMin, s.profileMax - sp)
        _view.value = ViewWindow(st, sp)
    }

    private const val MAX_RETRIES = 5
}
