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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.collectAsState
import it.iu2tzo.stupisdr.car.DrivingState
import androidx.compose.foundation.layout.fillMaxSize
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
            val parked by DrivingState.parked.collectAsState()
            SdrTheme {
                // Interfaccia completa solo senza Android Auto o con l'auto ferma da 30 s; in marcia solo i dati essenziali.
                if (projecting && !parked) DrivingScreen() else App()
            }
        }
    }

    /** Schermata del telefono con l'auto in marcia: frequenza, preset (se scelto) e modo, nient'altro. */
    @androidx.compose.runtime.Composable
    private fun DrivingScreen() {
        val s by SdrEngine.state.collectAsState()
        val fg = MaterialTheme.colorScheme.onBackground
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.link == Link.Connected) {
                Text(ServiceFmt.freq(s.freq), color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall)
                s.activeBookmark?.let { Text(it, color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall) }
                Text(s.mode.uppercase(), color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(32.dp))
            }
            Text("Usa lo schermo dell'auto", color = fg, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        }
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
