package it.iu2tzo.stupisdr

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.collectAsState
import it.iu2tzo.stupisdr.car.DrivingState
import it.iu2tzo.stupisdr.car.DIGITAL_VOICE
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import it.iu2tzo.stupisdr.ui.App
import it.iu2tzo.stupisdr.ui.SdrTheme

class MainActivity : ComponentActivity() {
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* l'audio funziona anche senza */ }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SdrEngine.init(applicationContext)
        if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            val dark = it.iu2tzo.stupisdr.ui.isDark()
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            // Linee guida Android Auto: con il telefono collegato all'auto (proiezione) la UI del telefono
            // non deve richiedere interazione; si mostra un blocco e si usa lo schermo dell'auto.
            DisposableEffect(Unit) {
                val live = androidx.car.app.connection.CarConnection(applicationContext).type
                val obs = androidx.lifecycle.Observer<Int> {
                    DrivingState.setProjecting(it == androidx.car.app.connection.CarConnection.CONNECTION_TYPE_PROJECTION)
                }
                live.observeForever(obs)
                onDispose { live.removeObserver(obs) }
            }
            val projecting by DrivingState.projecting.collectAsState()
            val passenger by DrivingState.passenger.collectAsState()
            SdrTheme {
                // Android Auto collegato: solo i dati essenziali, finché non si dichiara di essere un passeggero.
                if (projecting && !passenger) DrivingScreen() else App()
            }
        }
    }

    /** Schermata del telefono con l'auto in marcia: frequenza, preset (se scelto) e modo, nient'altro. */
    @androidx.compose.runtime.Composable
    private fun DrivingScreen() {
        val s by SdrEngine.state.collectAsState()
        var asking by remember { mutableStateOf(false) }
        if (asking) androidx.compose.material3.AlertDialog(
            onDismissRequest = { asking = false },
            modifier = Modifier.fillMaxWidth(0.94f),
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            title = { Text("Attenzione") },
            text = { Text("Non puoi usare il telefono mentre guidi.\n\nPer usare l'app con il telefono collegato all'auto devi confermare di essere un passeggero.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { asking = false; DrivingState.declarePassenger() }) { Text("Confermo che sono un passeggero") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { asking = false }) { Text("Torna indietro") } },
        )
        val fg = MaterialTheme.colorScheme.onBackground
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.link == Link.Connected) {
                Text(ServiceFmt.freq(s.freq), color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(8.dp))
                s.activeBookmark?.let { Text(it, color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium) }
                Text(s.mode.uppercase(), color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                if (s.mode in DIGITAL_VOICE) {
                    // modi digitali: timeslot (solo DMR) e chi sta modulando, come nella voce "Digitale" dell'auto
                    val dmr = s.mode == "dmr"
                    val m = if (dmr) (s.meta[s.dmrPlaying] ?: s.meta.values.firstOrNull()) else s.meta.values.firstOrNull()
                    val who = if (m == null) "" else listOf(m.where, m.who).filter { it.isNotBlank() }.joinToString(" · ")
                    Spacer(Modifier.height(16.dp))
                    if (dmr) Text("TS${s.dmrPlaying + 1}", color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                    Text(who.ifBlank { "In attesa…" }, color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(40.dp))
            }
            Text("Usa lo schermo dell'auto", color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
        }
        androidx.compose.material3.OutlinedButton(onClick = { asking = true },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(32.dp)) { Text("Sono un passeggero") }
        }
    }

    override fun onStop() {
        super.onStop()
        DrivingState.resetPassenger()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Chiusura voluta (indietro dalla lista server): niente servizio, niente notifica, processo terminato.
        if (isFinishing && SdrEngine.state.value.link == Link.Idle &&
            it.iu2tzo.stupisdr.car.StupiCarService.activeSessions.get() <= 0) {
            ReceiverService.stop(applicationContext)
            getSystemService(android.app.NotificationManager::class.java).cancelAll()
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}
