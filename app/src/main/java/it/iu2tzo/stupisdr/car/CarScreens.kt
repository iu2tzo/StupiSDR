package it.iu2tzo.stupisdr.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import it.iu2tzo.stupisdr.Link
import it.iu2tzo.stupisdr.RxState
import it.iu2tzo.stupisdr.SdrEngine
import it.iu2tzo.stupisdr.ServerStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

/** Frequenza come 145.737.500 (Hz con punti). */
internal fun dottedHz(hz: Double): String {
    val s = Math.round(hz).toString().padStart(7, '0')
    return s.reversed().chunked(3).joinToString(".").reversed()
}

internal fun stepText(hz: Int) = if (hz >= 1000) "${hz / 1000.0}".removeSuffix(".0") + " kHz" else "$hz Hz"

/** Barra a 20 segmenti, scala -120...-30 dB come nell'app, con il valore in dB. */
internal fun gaugeBar(db: Float): String {
    val n = (((db + 120f) / 90f) * 20f).toInt().coerceIn(0, 20)
    return "▰".repeat(n) + "▱".repeat(20 - n)
}

private fun limit(ctx: CarContext, type: Int, fallback: Int = 6): Int =
    runCatching { ctx.getCarService(ConstraintManager::class.java).getContentLimit(type) }.getOrDefault(fallback)

/**
 * Schermata principale (pannello): titolo con server e stato, frequenza, modulazione con S-meter (dB e barra),
 * tasti - e + (frequenza) e tasto Impostazioni (elenco: profilo, bookmark, passo, disconnetti).
 * Senza connessione mostra l'elenco dei server salvati.
 */
class CarMainScreen(ctx: CarContext) : Screen(ctx) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // Cambiamenti veri (frequenza, modo, profilo, passo, collegamento...): aggiornamento subito.
                scope.launch {
                    SdrEngine.state
                        .map { s ->
                            listOf(s.link, s.error, s.serverName, s.serverVersion, Math.round(s.freq), s.mode,
                                s.profileId, s.profiles.size, s.bookmarks.size, s.step)
                        }
                        .distinctUntilChanged()
                        .drop(1)
                        .collect { invalidate() }
                }
                // S-meter: aggiornato al massimo ogni 3 secondi e solo se cambia di almeno 2 dB (meno rinfreschi).
                scope.launch {
                    var shown = Math.round(SdrEngine.state.value.smeterDb / 2f)
                    while (true) {
                        delay(3000)
                        val now = Math.round(SdrEngine.state.value.smeterDb / 2f)
                        if (now != shown) { shown = now; invalidate() }
                    }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
    }

    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        return if (s.link == Link.Idle) serversTemplate() else receiverTemplate(s)
    }

    // ── nessuna connessione: elenco dei server salvati ───────────────────────
    private fun serversTemplate(): Template {
        val servers = ServerStore(carContext).load()
        if (servers.isEmpty()) {
            return MessageTemplate.Builder("Nessun server salvato. Aggiungi un server dall'app sul telefono.")
                .setTitle("StupiSDR").setHeaderAction(Action.APP_ICON).build()
        }
        val list = ItemList.Builder()
        servers.take(limit(carContext, ConstraintManager.CONTENT_LIMIT_TYPE_LIST)).forEach { sv ->
            list.addItem(Row.Builder().setTitle(sv.name.ifBlank { sv.url }).addText(sv.url)
                .setOnClickListener { SdrEngine.connect(sv.url, sv.name) }.build())
        }
        return ListTemplate.Builder().setSingleList(list.build())
            .setTitle("StupiSDR · scegli un server").setHeaderAction(Action.APP_ICON).build()
    }

    // ── ricevitore: solo informazioni e tasti -/+; il resto è nelle Impostazioni ─────────────
    private fun receiverTemplate(s: RxState): Template {
        val status = when (s.link) {
            Link.Connected -> "Connesso"
            Link.Connecting -> s.error ?: "Connessione…"
            else -> s.error ?: "Errore di connessione"
        }
        val pane = Pane.Builder()
            // frequenza
            .addRow(Row.Builder().setTitle(dottedHz(s.freq) + " MHz").build())
            // modulazione, valore in dB e barra S-meter
            .addRow(Row.Builder().setTitle(s.mode.uppercase() + "  ·  " + String.format(Locale.US, "%.0f dB", s.smeterDb))
                .addText(gaugeBar(s.smeterDb)).build())
            // tasti - e + (frequenza, secondo il passo impostato)
            .addAction(Action.Builder().setTitle("−  ${stepText(s.step)}")
                .setOnClickListener { val c = SdrEngine.state.value; SdrEngine.tuneTo(c.freq - c.step) }.build())
            .addAction(Action.Builder().setTitle("+  ${stepText(s.step)}")
                .setOnClickListener { val c = SdrEngine.state.value; SdrEngine.tuneTo(c.freq + c.step) }.build())
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle("${s.serverName.ifBlank { s.serverUrl }} · $status")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(ActionStrip.Builder()
                .addAction(Action.Builder().setTitle("Impostazioni")
                    .setOnClickListener { screenManager.push(SettingsScreen(carContext)) }.build())
                .build())
            .build()
    }
}

/** Impostazioni: profilo, bookmark, passo di sintonia, disconnessione. */
class SettingsScreen(ctx: CarContext) : Screen(ctx) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                scope.launch {
                    SdrEngine.state
                        .map { s -> listOf(s.link, s.profileId, s.profiles.size, s.bookmarks.size, s.step) }
                        .distinctUntilChanged()
                        .drop(1)
                        .collect { invalidate() }
                }
            }

            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
    }

    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val profileName = s.profiles.firstOrNull { it.id == s.profileId }?.name ?: "—"
        val list = ItemList.Builder()
            .addItem(Row.Builder().setTitle("Profilo").addText(profileName)
                .setOnClickListener { screenManager.push(ProfileScreen(carContext)) }.build())
            .addItem(Row.Builder().setTitle("Bookmark").addText("${s.bookmarks.size} sul server")
                .setOnClickListener { screenManager.push(BookmarkScreen(carContext)) }.build())
            .addItem(Row.Builder().setTitle("Passo di sintonia").addText(stepText(s.step) + " · tocca per cambiare")
                .setOnClickListener {
                    val st = SdrEngine.steps
                    SdrEngine.setStep(st[(st.indexOf(SdrEngine.state.value.step) + 1) % st.size])
                }.build())
            .addItem(Row.Builder().setTitle("Disconnetti il server")
                .setOnClickListener { SdrEngine.disconnect(); screenManager.popToRoot() }.build())
            .build()
        return ListTemplate.Builder().setSingleList(list).setTitle("Impostazioni")
            .setHeaderAction(Action.BACK).build()
    }
}

/** Elenco dei profili del ricevitore: la scelta cambia il profilo sul server. */
class ProfileScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val list = ItemList.Builder()
        s.profiles.take(limit(carContext, ConstraintManager.CONTENT_LIMIT_TYPE_LIST)).forEach { p ->
            list.addItem(Row.Builder().setTitle(p.name + if (p.id == s.profileId) "  ✓" else "")
                .setOnClickListener { SdrEngine.selectProfile(p.id); screenManager.pop() }.build())
        }
        if (s.profiles.isEmpty()) list.setNoItemsMessage("Nessun profilo disponibile")
        return ListTemplate.Builder().setSingleList(list.build()).setTitle("Profilo")
            .setHeaderAction(Action.BACK).build()
    }
}

/** Elenco dei bookmark del server (ordinati per frequenza): la scelta imposta frequenza e modulazione. */
class BookmarkScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val list = ItemList.Builder()
        s.bookmarks.take(limit(carContext, ConstraintManager.CONTENT_LIMIT_TYPE_LIST)).forEach { b ->
            list.addItem(Row.Builder().setTitle(b.name)
                .addText(String.format(Locale.US, "%.4f MHz · %s", b.freq / 1e6, b.mod.uppercase()))
                .setOnClickListener { SdrEngine.tuneBookmark(b); screenManager.pop() }.build())
        }
        if (s.bookmarks.isEmpty()) list.setNoItemsMessage("Nessun bookmark sul server")
        return ListTemplate.Builder().setSingleList(list.build()).setTitle("Bookmark")
            .setHeaderAction(Action.BACK).build()
    }
}

