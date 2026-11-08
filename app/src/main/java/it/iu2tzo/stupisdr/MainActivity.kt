package it.iu2tzo.stupisdr

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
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
            SdrTheme { App() }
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
