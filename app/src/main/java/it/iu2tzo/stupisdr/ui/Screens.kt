package it.iu2tzo.stupisdr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import it.iu2tzo.stupisdr.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.clip
import it.iu2tzo.stupisdr.ServiceFmt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.iu2tzo.stupisdr.Link
import it.iu2tzo.stupisdr.Palette
import it.iu2tzo.stupisdr.SavedServer
import it.iu2tzo.stupisdr.RxState
import it.iu2tzo.stupisdr.SdrEngine
import it.iu2tzo.stupisdr.ServerStore
import java.util.Locale
import kotlin.math.abs

// ═════════════════════════════════════════════════════════════════════════════
// Radice: lista server oppure ricevitore, a seconda dello stato di connessione
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun App() {
    val st by SdrEngine.state.collectAsState()
    val appCtx = LocalContext.current
    // all'avvio, con un server preferito, ci si collega subito (una volta sola); tornando indietro si vede l'elenco
    LaunchedEffect(Unit) {
        if (!SdrEngine.autoStartDone) {
            SdrEngine.autoStartDone = true
            if (SdrEngine.state.value.link == Link.Idle)
                ServerStore(appCtx).preferred()?.let { SdrEngine.connect(it.url, it.name) }
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (st.link == Link.Idle) ServerListScreen() else ReceiverScreen()
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// Elenco server
// ═════════════════════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerListScreen() {
    val ctx = LocalContext.current
    val store = remember { ServerStore(ctx) }
    var servers by remember { mutableStateOf(store.load()) }
    var preferred by remember { mutableStateOf(store.preferredUrl) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedServer?>(null) }
    var deleting by remember { mutableStateOf<SavedServer?>(null) }
    var appSettings by remember { mutableStateOf(false) }
    val activity = ctx as? android.app.Activity
    BackHandler { SdrEngine.disconnect(); activity?.finishAndRemoveTask() }
    if (appSettings) AlertDialog(onDismissRequest = { appSettings = false },
        modifier = Modifier.fillMaxWidth(0.94f),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        confirmButton = { TextButton(onClick = { appSettings = false }) { Text("Chiudi") } },
        title = { Text("Impostazioni") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                ThemeChooser()
                // la versione sta sempre in fondo
                Text("Versione ${it.iu2tzo.stupisdr.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        })

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF0B1220))) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null,
                        Modifier.size(64.dp).scale(1.45f))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("StupiSDR", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("OpenWebRX Client", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { appSettings = true }) { Icon(Icons.Filled.Settings, "Impostazioni") }
            }
            Spacer(Modifier.height(20.dp))

            if (servers.isEmpty()) {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(24.dp)) {
                        Text("Nessun server salvato", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text("Aggiungi il tuo OpenWebRX+ privato, ad esempio\nhttp://192.168.1.50:8073\no https://owrx.tuodominio.it",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                Text("Tocca per connetterti, tieni premuto per modificare, la stella imposta il server preferito (collegamento automatico)",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
                    items(servers, key = { it.url }) { s ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).combinedClickable(
                                onClick = { SdrEngine.connect(s.url, s.name) },
                                onLongClick = { editing = s }),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                            ListItem(
                                headlineContent = { Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(s.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val fav = preferred == s.url
                                        IconButton(onClick = {
                                            store.preferredUrl = if (fav) null else s.url; preferred = store.preferredUrl
                                        }) {
                                            Icon(if (fav) Icons.Filled.Star else Icons.Outlined.Star,
                                                contentDescription = if (fav) "Togli dai preferiti" else "Imposta come preferito",
                                                tint = if (fav) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { deleting = s }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Elimina")
                                        }
                                    }
                                },
                                colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            )
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Aggiungi server") },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
    }

    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            modifier = Modifier.fillMaxWidth(0.94f),
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            title = { Text("Eliminare il server?") },
            text = { Text("${d.name.ifBlank { d.url }}\n${d.url}") },
            confirmButton = { TextButton(onClick = { servers = store.remove(d); preferred = store.preferredUrl; deleting = null }) { Text("Elimina") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annulla") } },
        )
    }

    if (adding) AddServerDialog(
        initial = null,
        onDismiss = { adding = false },
        onSave = { name, url ->
            // solo salvataggio: si possono aggiungere più server, scegliere il preferito e poi connettersi
            servers = store.add(SavedServer(name, url)); adding = false
        })

    editing?.let { old ->
        AddServerDialog(
            initial = old,
            onDismiss = { editing = null },
            onSave = { name, url ->
                servers = store.replace(old, SavedServer(name, url)); editing = null
                store.replacePreferred(old, SavedServer(name, url)); preferred = store.preferredUrl
            })
    }
}

/** Dialogo per aggiungere (initial = null) o modificare un server salvato. */
@Composable
private fun AddServerDialog(initial: SavedServer?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }
    val ok = url.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.94f),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(if (initial == null) "Nuovo server" else "Modifica server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome (facoltativo)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(url, { url = it }, label = { Text("Indirizzo") },
                    placeholder = { Text("192.168.1.50:8073") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Text("Senza schema l'app usa http. Per TLS scrivi https://…",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                val u = url.trim().let { if ("://" in it) it else "http://$it" }
                onSave(name.ifBlank { u.substringAfter("://").trimEnd('/') }, u.trimEnd('/'))
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

// ═════════════════════════════════════════════════════════════════════════════
// Ricevitore
// ═════════════════════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiverScreen() {
    val st by SdrEngine.state.collectAsState()
    var sheet by remember { mutableStateOf(false) }
    var profiles by remember { mutableStateOf(false) }
    var freqDialog by remember { mutableStateOf(false) }
    var bookmarks by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }

    BackHandler { SdrEngine.disconnect() }
    LaunchedEffect(Unit) { SdrEngine.events.collect { snack.showSnackbar(it) } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // ── barra superiore ─────────────────────────────────────────
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { SdrEngine.disconnect() }) { Icon(Icons.Filled.ArrowBack, "Disconnetti") }
                Column(Modifier.weight(1f)) {
                    Text(st.serverName.ifBlank { st.serverUrl }, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(when (st.link) {
                        Link.Connecting -> st.error ?: "Connessione…"
                        Link.Connected -> "Connesso" + if (st.serverVersion.isNotBlank()) " · OpenWebRX ${st.serverVersion}" else ""
                        else -> "Errore"
                    }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { sheet = true }) { Icon(Icons.Filled.Settings, "Impostazioni") }
            }

            if (st.link == Link.Error) {
                ErrorPanel(st.error ?: "Errore sconosciuto")
            } else {
                // ── profilo del ricevitore e bookmark del server ────────
                if (st.profiles.isNotEmpty() || st.bookmarks.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (st.profiles.isNotEmpty())
                            FilledTonalButton(onClick = { profiles = true }, modifier = Modifier.weight(1f)) {
                                Text(st.profile?.name ?: "Profilo",
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Text("  ▾")
                            }
                        if (st.bookmarks.isNotEmpty())
                            FilledTonalButton(onClick = { bookmarks = true }, modifier = Modifier.weight(1f)) {
                                Text(st.activeBookmark ?: "Bookmark (${st.bookmarks.size})", maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Text("  ▾")
                            }
                    }
                }
                // ── frequenza ───────────────────────────────────────────
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(ServiceFmt.freq(st.freq),
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 40.sp,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().clickableNoRipple { freqDialog = true })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(st.mode.uppercase(), style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        SMeter(st.smeterDb, Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        Text(String.format(Locale.US, "%.0f dB", st.smeterDb), style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace)
                    }
                }

                // ── modi digitali: TG/room e chi modula (per DMR anche TS1/TS2) ──
                if (st.mode in DIGITAL_VOICE) DigitalRow(st)

                // ── spettro e cascata ───────────────────────────────────
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)
                    .androidxClip(RoundedCornerShape(20.dp))) {
                    WaterfallView(Modifier.fillMaxSize())
                    if (st.link == Link.Connecting) CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                // ── comandi ─────────────────────────────────────────────
                Controls()
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
    }

    if (sheet) SettingsSheet { sheet = false }
    if (profiles) ProfileSheet { profiles = false }
    if (bookmarks) BookmarkSheet { bookmarks = false }
    if (freqDialog) FrequencyDialog(st.freq) { freqDialog = false }
}

private val DIGITAL_VOICE = setOf("dmr", "dstar", "nxdn", "ysf", "p25", "m17")

/** Riga dei modi digitali: TG/room e nome di chi modula; per DMR a fianco il tasto per scegliere TS1/TS2 (con gli slot che modulano). */
@Composable
private fun DigitalRow(st: RxState) {
    // DMR: mostra lo slot riprodotto; con filtro "entrambi" e un solo slot attivo, quello attivo
    val m = if (st.mode == "dmr") (st.meta[st.dmrPlaying] ?: st.meta.values.firstOrNull()) else st.meta.values.firstOrNull()
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (m == null) Text("In attesa…", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                if (m.where.isNotBlank()) Text(m.where, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                if (m.who.isNotBlank()) Text(m.who, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (st.mode == "dmr")
            FilledTonalButton(onClick = { SdrEngine.toggleDmrSlot() }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                // slot riprodotto (TS1 o TS2) + un pallino per slot, senza bordo: verde = sta modulando, nero = muto
                Text("TS${st.dmrPlaying + 1}")
                Spacer(Modifier.width(6.dp))
                for (slot in 0..1) {
                    val talking = slot in st.meta.keys
                    Box(Modifier.padding(start = if (slot == 0) 0.dp else 4.dp).size(10.dp)
                        .background(if (talking) Color(0xFF2ECC40) else Color.Black, CircleShape))
                }
            }
    }
}

@Composable
private fun ErrorPanel(msg: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Card(shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Impossibile collegarsi", style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.height(8.dp))
                Text(msg, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { SdrEngine.disconnect() }) { Text("Indietro") }
            Button(onClick = { SdrEngine.retryNow() }) { Text("Riprova") }
        }
    }
}

@Composable
private fun SMeter(db: Float, modifier: Modifier) {
    val p = ((db + 120f) / 90f).coerceIn(0f, 1f)
    LinearProgressIndicator(progress = { p }, modifier = modifier.height(8.dp),
        color = if (p > 0.8f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp, drawStopIndicator = {})
}

@Composable
private fun Controls() {
    val st by SdrEngine.state.collectAsState()
    val step = st.step
    val onStep: (Int) -> Unit = { SdrEngine.setStep(it) }
    val steps = SdrEngine.steps
    Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // modi
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(st.modes.filter { it.underlying == null && it.id !in HIDDEN_MODES }, key = { it.id }) { m ->
                    FilterChip(selected = st.mode == m.id, onClick = { SdrEngine.setMode(m.id) },
                        label = { Text(m.name) })
                }
            }
            // passo + pulsanti di sintonia
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { SdrEngine.tuneTo(st.freq - step) }, modifier = Modifier.weight(1f)) { Text("−") }
                OutlinedButton(onClick = { onStep(steps[(steps.indexOf(step) + 1) % steps.size]) },
                    modifier = Modifier.weight(1.6f)) { Text("Passo " + stepLabel(step)) }
                FilledTonalButton(onClick = { SdrEngine.tuneTo(st.freq + step) }, modifier = Modifier.weight(1f)) { Text("+") }
            }
        }
    }
}

private val HIDDEN_MODES = setOf("iq")

private fun stepLabel(hz: Int) = if (hz >= 1000) "${hz / 1000.0}".removeSuffix(".0") + " kHz" else "$hz Hz"

// ── foglio impostazioni ──────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(onDismiss: () -> Unit) {
    val st by SdrEngine.state.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 24.dp).padding(bottom = 32.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Audio", style = MaterialTheme.typography.titleMedium)
            Text("Volume", style = MaterialTheme.typography.labelMedium)
            Slider(st.volume, { SdrEngine.setVolume(it) }, valueRange = 0f..1f)
            Text("Squelch: " + if (st.squelch <= -150) "spento" else "${st.squelch} dB", style = MaterialTheme.typography.labelMedium)
            Slider(if (st.squelch <= -150) -150f else st.squelch.toFloat(),
                { SdrEngine.setSquelch(if (it <= -145f) -150 else it.toInt()) }, valueRange = -150f..0f)
            FilledTonalButton(onClick = { SdrEngine.setSquelchFromSmeter() }, modifier = Modifier.fillMaxWidth()) {
                Text("Imposta al livello attuale + 2 dB (${"%.0f".format(st.smeterDb)} dB)")
            }
            val denoise by SdrEngine.denoise.collectAsState()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Riduzione del rumore", style = MaterialTheme.typography.bodyLarge)
                    Text("Solo modi analogici (NFM, AM, SSB, CW)", style = MaterialTheme.typography.labelMedium)
                }
                Switch(checked = denoise, onCheckedChange = { SdrEngine.setDenoise(it) })
            }

            Spacer(Modifier.height(8.dp))
            Text("Tema", style = MaterialTheme.typography.titleMedium)
            ThemeChooser()

            Spacer(Modifier.height(8.dp))
            Text("Larghezza di banda", style = MaterialTheme.typography.titleMedium)
            val bw = (st.highCut - st.lowCut).coerceAtLeast(0)
            Text("$bw Hz", style = MaterialTheme.typography.labelMedium)
            Slider(bw.toFloat(), { v ->
                val newBw = v.toInt().coerceAtLeast(100)
                if (st.lowCut < 0 && st.highCut > 0) {                 // simmetrica (AM/FM)
                    SdrEngine.setBandwidth(-newBw / 2, newBw / 2)
                } else if (st.highCut <= 0) {                          // LSB: fissa il lato alto
                    SdrEngine.setBandwidth(st.highCut - newBw, st.highCut)
                } else {                                               // USB/CW: fissa il lato basso
                    SdrEngine.setBandwidth(st.lowCut, st.lowCut + newBw)
                }
            }, valueRange = 100f..(if (abs(st.lowCut) > 20000 || st.highCut > 20000) 200000f else 20000f))

            Spacer(Modifier.height(8.dp))
            Text("Cascata", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Palette.all.forEachIndexed { i, p ->
                    SegmentedButton(selected = st.palette == i, onClick = { SdrEngine.setPalette(i) },
                        shape = SegmentedButtonDefaults.itemShape(i, Palette.all.size)) { Text(p.name, maxLines = 1, fontSize = 12.sp) }
                }
            }
            Text("Contrasto: ${st.rangeDb.toInt()} dB", style = MaterialTheme.typography.labelMedium)
            Slider(st.rangeDb, { SdrEngine.setRange(it) }, valueRange = 20f..90f)
            TextButton(onClick = { SdrEngine.resetView() }) { Text("Reimposta zoom") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(onDismiss: () -> Unit) {
    val st by SdrEngine.state.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 32.dp).navigationBarsPadding()) {
            Text("Profilo del ricevitore", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Text("Cambiare profilo riconfigura la radio per tutti gli utenti collegati.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp))
            LazyColumn {
                items(st.profiles, key = { it.id }) { p ->
                    ListItem(
                        headlineContent = { Text(p.name) },
                        modifier = Modifier.clickableNoRipple { SdrEngine.selectProfile(p.id); onDismiss() },
                        trailingContent = { if (p.id == st.profile?.id) Text("●", color = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarkSheet(onDismiss: () -> Unit) {
    val st by SdrEngine.state.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 32.dp).navigationBarsPadding()) {
            Text("Bookmark del server", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            LazyColumn {
                items(st.bookmarks) { b ->
                    ListItem(
                        headlineContent = { Text(b.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(ServiceFmt.freq(b.freq) + " · " + b.mod.uppercase()) },
                        modifier = Modifier.clickableNoRipple { SdrEngine.tuneBookmark(b); onDismiss() },
                        trailingContent = { if (Math.abs(b.freq - st.freq) < 1.0) Text("●", color = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
    }
}

/** Finestra per digitare la frequenza: propone quella attuale, nell'unità in cui viene visualizzata. */
@Composable
private fun FrequencyDialog(current: Double, onDismiss: () -> Unit) {
    val units = listOf("GHz" to 1e9, "MHz" to 1e6, "kHz" to 1e3)
    var unit by remember { mutableStateOf(when { current >= 1e9 -> 0; current >= 1e6 -> 1; else -> 2 }) }
    var text by remember {
        val txt = String.format(Locale.US, "%.6f", current / units[unit].second).trimEnd('0').trimEnd('.')
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(txt, androidx.compose.ui.text.TextRange(0, txt.length)))
    }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val value = text.text.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.94f),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        title = { Text("Frequenza") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow {
                    units.forEachIndexed { i, (l, _) ->
                        SegmentedButton(selected = unit == i, onClick = { unit = i },
                            shape = SegmentedButtonDefaults.itemShape(i, units.size)) { Text(l) }
                    }
                }
                OutlinedTextField(text, { text = it.copy(text = it.text.replace(',', '.')) }, singleLine = true,
                    modifier = Modifier.androidxFocus(focus),
                    label = { Text("Frequenza in ${units[unit].first}") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = {
                SdrEngine.tuneTo(value!! * units[unit].second); onDismiss()
            }) { Text("Sintonizza") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

private fun Modifier.androidxFocus(r: androidx.compose.ui.focus.FocusRequester) =
    this.then(Modifier.focusRequester(r))

@Composable
private fun ThemeChooser() {
    val mode by SdrEngine.theme.collectAsState()
    val items = listOf(SdrEngine.ThemeMode.System to "Sistema", SdrEngine.ThemeMode.Light to "Chiaro", SdrEngine.ThemeMode.Dark to "Scuro")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        items.forEachIndexed { i, (m, label) ->
            SegmentedButton(selected = mode == m, onClick = { SdrEngine.setTheme(m) },
                shape = SegmentedButtonDefaults.itemShape(i, items.size)) { Text(label, maxLines = 1) }
        }
    }
}
