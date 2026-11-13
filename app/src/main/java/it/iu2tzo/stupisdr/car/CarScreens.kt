package it.iu2tzo.stupisdr.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.OnClickListener
import androidx.core.graphics.drawable.IconCompat
import it.iu2tzo.stupisdr.R
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import it.iu2tzo.stupisdr.Link
import it.iu2tzo.stupisdr.RxState
import it.iu2tzo.stupisdr.SdrEngine
import it.iu2tzo.stupisdr.ServerStore
import it.iu2tzo.stupisdr.ServiceFmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.util.Locale

internal val DIGITAL_VOICE = setOf("dmr", "dstar", "nxdn", "ysf", "p25", "m17")

/** Frequenza in MHz (da 1 MHz in su) oppure in kHz. */
internal fun freqText(hz: Double): String = ServiceFmt.freq(hz)

private fun limit(ctx: CarContext, type: Int, fallback: Int = 6): Int =
    runCatching { ctx.getCarService(ConstraintManager::class.java).getContentLimit(type) }.getOrDefault(fallback)

/**
 * Pagina 1: elenco dei server (nessuna connessione). Pagina 2 (collegato): logo, server, frequenza,
 * modulazione e tasti Bookmark e Impostazioni.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
class CarMainScreen(ctx: CarContext) : Screen(ctx) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        // all'apertura da Android Auto: collegamento al server preferito (o al primo dell'elenco)
        if (SdrEngine.state.value.link == Link.Idle) {
            SdrEngine.autoStartDone = true
            ServerStore(carContext).autoServer()?.let { SdrEngine.connect(it.url, it.name) }
        }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // Niente aggiornamenti continui (in guida l'host blocca l'app): solo collegamento, modo, profilo e bookmark;
                // frequenza, TS, squelch e chi parla si aggiornano quando l'utente torna alla pagina dopo un'azione.
                scope.launch {
                    SdrEngine.state
                        .map { s -> listOf(s.link, s.error, s.serverUrl, s.mode, s.profileId, s.profiles.size, s.bookmarks.size, Math.round(s.freq), s.squelch, s.dmrFilter, s.meta) }
                        .distinctUntilChanged()
                        .drop(1)
                        // in guida l'host limita la frequenza degli aggiornamenti: un solo aggiornamento a cose ferme (debounce 2 s)
                        .debounce(2000)
                        .collect { if (screenManager.top === this@CarMainScreen) invalidate() }   // niente template inutili se sopra c'è un'altra schermata
                }
            }

            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
    }

    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        // la prima pagina è sempre il ricevitore; solo senza server salvati c'è un messaggio
        if (s.link == Link.Idle && ServerStore(carContext).load().isEmpty()) {
            return MessageTemplate.Builder("Nessun server salvato. Aggiungi un server dall'app sul telefono.")
                .setTitle("StupiSDR").setHeaderAction(Action.APP_ICON).build()
        }
        return receiverTemplate(s)
    }

    // ── pagina 2: ricevitore (griglia: ogni comando è a un solo tocco) ───────
    // Regola dell'host (quota di 5 template per compito): un nuovo template NON consuma quota solo se ha lo stesso
    // tipo, lo stesso titolo e le stesse voci (numero e titoli). Quindi titolo e titoli delle voci sono sempre fissi
    // e i valori che cambiano (frequenza, preset, chi parla...) stanno solo nel testo sotto il titolo.
    private fun receiverTemplate(s: RxState): Template {
        val status = when (s.link) {
            Link.Connected -> null
            Link.Connecting -> s.error ?: "Connessione…"
            else -> s.error ?: "Errore di connessione"
        }
        // preset = bookmark del server (ordinati per frequenza); "attivo" = quello alla frequenza attuale
        val idx = s.bookmarks.indexOfFirst { Math.abs(it.freq - s.freq) < 1.0 }
        val presetName = if (idx >= 0) s.bookmarks[idx].name.take(7) else "—"
        val open = s.squelch <= -150
        val dmr = s.mode == "dmr"
        val dsp = SdrEngine.denoise.value
        val who = if (s.mode !in DIGITAL_VOICE) "—" else {
            val m = if (dmr) (s.meta[s.dmrPlaying] ?: s.meta.values.firstOrNull()) else s.meta.values.firstOrNull()
            val w = if (m == null) "" else listOf(m.where, m.who).filter { it.isNotBlank() }.joinToString(" · ")
            (if (dmr) "TS${s.dmrPlaying + 1} - " else "") + w.ifBlank { "In attesa…" }
        }
        val items = listOf(
            gridItem(carContext, "Sintonia", status ?: freqText(s.freq), iconRes = R.drawable.ic_grid_wave, listener = OnClickListener { invalidate() }),
            gridItem(carContext, "Preset - Modul.", "$presetName -${s.mode.uppercase()}", iconRes = R.drawable.ic_grid_wave, listener = OnClickListener { invalidate() }),
            gridItem(carContext, "Digitale", who, iconRes = R.drawable.ic_grid_wave, listener = OnClickListener { invalidate() }),
            gridItem(carContext, "Preset", if (s.bookmarks.isEmpty()) "Nessuno" else "${if (idx >= 0) idx + 1 else "—"}/${s.bookmarks.size}",
                listener = OnClickListener {
                    if (s.bookmarks.isNotEmpty()) SdrEngine.tuneBookmark(s.bookmarks[(idx + 1) % s.bookmarks.size])
                    invalidate()
                }),
            // pallino pieno = squelch attivo, vuoto = squelch aperto
            gridItem(carContext, "Squelch", if (open) "Aperto" else "${s.squelch} dB", on = !open, listener = OnClickListener {
                if (open) SdrEngine.setSquelchFromSmeter() else SdrEngine.setSquelch(-150)
                invalidate()
            }),
            // riduzione del rumore (DSP): pallino pieno = attiva
            gridItem(carContext, "DSP", if (dsp) "on" else "off", on = dsp, listener = OnClickListener {
                SdrEngine.setDenoise(!dsp)
                invalidate()
            }),
            gridItem(carContext, "Slot", if (dmr) "TS${s.dmrPlaying + 1}" else "—", listener = OnClickListener {
                if (dmr) SdrEngine.toggleDmrSlot()
                invalidate()
            }),
            gridItem(carContext, "Profilo", s.profile?.name ?: "—",
                listener = OnClickListener { screenManager.push(ProfileScreen(carContext)) }),
            gridItem(carContext, "Cambio server", s.serverName.ifBlank { s.serverUrl }.ifBlank { "Non connesso" },
                listener = OnClickListener { screenManager.push(ServerScreen(carContext)) }),
            gridItem(carContext, "Impostazioni", "auto ferma",
                listener = ParkedOnlyOnClickListener.create { screenManager.push(SettingsScreen(carContext)) }),
        )
        val max = limit(carContext, ConstraintManager.CONTENT_LIMIT_TYPE_GRID, 8)
        val list = ItemList.Builder()
        items.take(max).forEach { list.addItem(it) }
        return GridTemplate.Builder().setSingleList(list.build()).setTitle("StupiSDR")
            .setHeaderAction(Action.APP_ICON).build()
    }
}

/** Voce di griglia: la griglia (a differenza degli elenchi) resta utilizzabile a veicolo in movimento. */
internal fun gridItem(ctx: CarContext, title: String, text: String? = null, on: Boolean = false,
                      iconRes: Int? = null, listener: OnClickListener): GridItem {
    val icon = CarIcon.Builder(IconCompat.createWithResource(ctx,
        iconRes ?: if (on) R.drawable.ic_grid_item_on else R.drawable.ic_grid_item)).build()
    return GridItem.Builder().setTitle(title).also { if (!text.isNullOrBlank()) it.setText(text) }
        .setImage(icon, GridItem.IMAGE_TYPE_ICON).setOnClickListener(listener).build()
}

internal fun gridScreen(ctx: CarContext, title: String, items: List<GridItem>, empty: String, root: Boolean = false): Template {
    val max = limit(ctx, ConstraintManager.CONTENT_LIMIT_TYPE_GRID, 6)
    val list = ItemList.Builder()
    items.take(max).forEach { list.addItem(it) }
    if (items.isEmpty()) list.setNoItemsMessage(empty)
    return GridTemplate.Builder().setSingleList(list.build()).setTitle(title)
        .setHeaderAction(if (root) Action.APP_ICON else Action.BACK).build()
}

/** Impostazioni (solo a veicolo fermo): frequenza manuale, modulazione e passo. */
class SettingsScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val items = listOf(
            gridItem(carContext, "Frequenza", freqText(s.freq),
                listener = ParkedOnlyOnClickListener.create { screenManager.push(FrequencyScreen(carContext)) }),
            gridItem(carContext, "Modulazione", s.mode.uppercase(),
                listener = ParkedOnlyOnClickListener.create { screenManager.push(ModeScreen(carContext)) }),
            gridItem(carContext, "Passo", stepText(s.step),
                listener = ParkedOnlyOnClickListener.create { screenManager.push(StepScreen(carContext)) }),
        )
        return gridScreen(carContext, "Impostazioni", items, "")
    }
}

/** Modulazioni disponibili sul server: la scelta torna alla pagina principale. */
class ModeScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val items = s.modes.map { m ->
            gridItem(carContext, m.name.ifBlank { m.id.uppercase() }, if (m.id == s.mode) "attiva" else "", on = m.id == s.mode,
                listener = OnClickListener { SdrEngine.setMode(m.id); screenManager.popToRoot() })
        }
        return gridScreen(carContext, "Modulazione", items, "Nessuna modulazione disponibile")
    }
}

internal fun stepText(hz: Int) = if (hz >= 1000) "${hz / 1000.0}".removeSuffix(".0") + " kHz" else "$hz Hz"

/** Passi di sintonia: la scelta torna alla pagina 2. */
class StepScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val cur = SdrEngine.state.value.step
        val items = SdrEngine.steps.map { st ->
            gridItem(carContext, stepText(st), if (st == cur) "Attivo" else "Seleziona", on = st == cur,
                listener = OnClickListener { SdrEngine.setStep(st); screenManager.popToRoot() })
        }
        return gridScreen(carContext, "Passo di sintonia", items, "")
    }
}

/**
 * Inserimento manuale della frequenza con la tastiera dell'auto: sotto 1000 è MHz (es. 145.5),
 * da 1000 in su è kHz (es. 7100). Dopo l'invio torna alla pagina 2.
 */
class FrequencyScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {}
            override fun onSearchSubmitted(searchText: String) {
                val v = searchText.trim().replace(',', '.').toDoubleOrNull()
                if (v != null && v > 0) {
                    SdrEngine.tuneTo(if (v < 1000) v * 1e6 else v * 1e3)
                    screenManager.popToRoot()
                }
            }
        }
        return SearchTemplate.Builder(callback).setSearchHint("MHz (145.5) o kHz (7100)")
            .setShowKeyboardByDefault(true).setHeaderAction(Action.BACK).build()
    }
}

/** Server salvati sul telefono (griglia): la scelta collega e torna alla pagina principale. */
class ServerScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val cur = SdrEngine.state.value.serverUrl
        val items = ServerStore(carContext).load().map { sv ->
            gridItem(carContext, sv.name.ifBlank { sv.url }, if (sv.url == cur) "Attivo" else "Connetti", on = sv.url == cur,
                listener = OnClickListener {
                    if (sv.url != cur || SdrEngine.state.value.link == Link.Idle) SdrEngine.connect(sv.url, sv.name)
                    screenManager.pop()
                })
        }
        return gridScreen(carContext, "Cambio server", items, "Nessun server salvato")
    }
}

/** Profili del ricevitore (griglia): la scelta cambia il profilo sul server e torna alla pagina principale. */
class ProfileScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val items = s.profiles.map { p ->
            gridItem(carContext, p.name, if (p.id == s.profile?.id) "Attivo" else "Seleziona", on = p.id == s.profile?.id,
                listener = OnClickListener { SdrEngine.selectProfile(p.id); screenManager.popToRoot() })
        }
        return gridScreen(carContext, "Profilo", items, "Nessun profilo disponibile")
    }
}
