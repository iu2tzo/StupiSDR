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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Locale

internal val DIGITAL_VOICE = setOf("dmr", "dstar", "nxdn", "ysf", "p25", "m17")

/** Frequenza in MHz (da 1 MHz in su) oppure in kHz. */
internal fun freqText(hz: Double): String {
    val mhz = hz / 1e6
    return if (mhz >= 1) String.format(Locale.US, "%.4f MHz", mhz) else String.format(Locale.US, "%.2f kHz", hz / 1e3)
}

private fun limit(ctx: CarContext, type: Int, fallback: Int = 6): Int =
    runCatching { ctx.getCarService(ConstraintManager::class.java).getContentLimit(type) }.getOrDefault(fallback)

/**
 * Pagina 1: elenco dei server (nessuna connessione). Pagina 2 (collegato): logo, server, frequenza,
 * modulazione e tasti Bookmark e Impostazioni.
 */
class CarMainScreen(ctx: CarContext) : Screen(ctx) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // Aggiornamento solo per cambiamenti veri (frequenza, modo, profilo, collegamento...).
                scope.launch {
                    SdrEngine.state
                        .map { s -> listOf(s.link, s.error, s.serverName, Math.round(s.freq), s.mode, s.profileId, s.bookmarks.size, s.meta, s.dmrFilter) }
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

    /**
     * Riga unica: titolo = frequenza + modulazione (in DMR anche TS); sotto, come testo normale, nei modi
     * digitali TG/room e chi modula ("In attesa…" se nessuno), poi il profilo e il bookmark alla frequenza attuale.
     */
    private fun infoRow(s: RxState): Row {
        val mode = s.mode.uppercase() + if (s.mode == "dmr") " · TS${s.dmrPlaying + 1}" else ""
        val lines = ArrayList<String>()
        if (s.mode in DIGITAL_VOICE) {
            val m = if (s.mode == "dmr") (s.meta[s.dmrPlaying] ?: s.meta.values.firstOrNull()) else s.meta.values.firstOrNull()
            lines += if (m == null) "In attesa…" else listOf(m.where, m.who).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "In attesa…" }
        }
        lines += "Profilo: " + (s.profiles.firstOrNull { it.id == s.profileId }?.name ?: "—")
        // bookmark "selezionato" = quello alla frequenza attuale
        lines += "Bookmark: " + (s.bookmarks.firstOrNull { Math.abs(it.freq - s.freq) < 1.0 }?.name ?: "Nessun bookmark")
        // un solo testo con righe a capo: il numero di testi per riga è limitato dalla libreria
        return Row.Builder().setTitle(freqText(s.freq) + " · " + mode).addText(lines.joinToString("\n")).build()
    }

    // ── pagina 2: ricevitore ─────────────────────────────────────────────────
    private fun receiverTemplate(s: RxState): Template {
        val name = s.serverName.ifBlank { s.serverUrl }
        val status = when (s.link) {
            Link.Connected -> null
            Link.Connecting -> s.error ?: "Connessione…"
            else -> s.error ?: "Errore di connessione"
        }
        val pane = Pane.Builder()
            .addRow(infoRow(s))
            .addAction(Action.Builder().setTitle("Bookmark")
                .setOnClickListener { screenManager.push(BookmarkScreen(carContext)) }.build())
            .addAction(Action.Builder().setTitle("Impostazioni")
                .setOnClickListener { screenManager.push(SettingsScreen(carContext)) }.build())
            .build()
        return PaneTemplate.Builder(pane)
            .setTitle(if (status == null) name else "$name · $status")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}

/** Pagina 3: frequenza manuale (solo a veicolo fermo), passo di sintonia, profilo, disconnessione. */
class SettingsScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val profileName = s.profiles.firstOrNull { it.id == s.profileId }?.name ?: "—"
        val list = ItemList.Builder()
            .addItem(Row.Builder().setTitle("Frequenza").addText(freqText(s.freq) + " · solo a veicolo fermo")
                .setOnClickListener(ParkedOnlyOnClickListener.create { screenManager.push(FrequencyScreen(carContext)) })
                .build())
            .addItem(Row.Builder().setTitle("Passo di sintonia").addText(stepText(s.step) + " · solo a veicolo fermo")
                .setOnClickListener(ParkedOnlyOnClickListener.create { screenManager.push(StepScreen(carContext)) }).build())
            .also { b ->
                if (s.mode == "dmr") b.addItem(Row.Builder().setTitle("Time slot").addText("TS${s.dmrPlaying + 1}")
                    .setOnClickListener { screenManager.push(SlotScreen(carContext)) }.build())
            }
            .addItem(Row.Builder().setTitle("Profilo").addText(profileName)
                .setOnClickListener { screenManager.push(ProfileScreen(carContext)) }.build())
            .addItem(Row.Builder().setTitle("Disconnetti il server")
                .setOnClickListener { SdrEngine.disconnect(); screenManager.popToRoot() }.build())
            .build()
        return ListTemplate.Builder().setSingleList(list).setTitle("Impostazioni")
            .setHeaderAction(Action.BACK).build()
    }
}

internal fun stepText(hz: Int) = if (hz >= 1000) "${hz / 1000.0}".removeSuffix(".0") + " kHz" else "$hz Hz"

/** Elenco dei time slot DMR: la scelta torna alla pagina 2. */
class SlotScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val cur = SdrEngine.state.value.dmrPlaying + 1
        val list = ItemList.Builder()
        for (ts in 1..2) list.addItem(Row.Builder().setTitle("TS$ts" + if (ts == cur) "  ✓" else "")
            .setOnClickListener { SdrEngine.setDmrSlot(ts); screenManager.popToRoot() }.build())
        return ListTemplate.Builder().setSingleList(list.build()).setTitle("Time slot")
            .setHeaderAction(Action.BACK).build()
    }
}

/** Elenco dei passi di sintonia: la scelta torna alla pagina 2. */
class StepScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val cur = SdrEngine.state.value.step
        val list = ItemList.Builder()
        SdrEngine.steps.forEach { st ->
            list.addItem(Row.Builder().setTitle(stepText(st) + if (st == cur) "  ✓" else "")
                .setOnClickListener { SdrEngine.setStep(st); screenManager.popToRoot() }.build())
        }
        return ListTemplate.Builder().setSingleList(list.build()).setTitle("Passo di sintonia")
            .setHeaderAction(Action.BACK).build()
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

/** Elenco dei profili del ricevitore: la scelta cambia il profilo sul server. */
class ProfileScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val s = SdrEngine.state.value
        val list = ItemList.Builder()
        s.profiles.take(limit(carContext, ConstraintManager.CONTENT_LIMIT_TYPE_LIST)).forEach { p ->
            list.addItem(Row.Builder().setTitle(p.name + if (p.id == s.profileId) "  ✓" else "")
                .setOnClickListener { SdrEngine.selectProfile(p.id); screenManager.popToRoot() }.build())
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
                .setOnClickListener { SdrEngine.tuneBookmark(b); screenManager.popToRoot() }.build())
        }
        if (s.bookmarks.isEmpty()) list.setNoItemsMessage("Nessun bookmark sul server")
        return ListTemplate.Builder().setSingleList(list.build()).setTitle("Bookmark")
            .setHeaderAction(Action.BACK).build()
    }
}

