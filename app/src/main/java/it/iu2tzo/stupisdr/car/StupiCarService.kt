package it.iu2tzo.stupisdr.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import it.iu2tzo.stupisdr.SdrEngine

/**
 * Integrazione con Android Auto (libreria Car App, categoria IoT, interfaccia a template).
 * Le schermate leggono e comandano lo stesso `SdrEngine` dell'app sul telefono.
 */
class StupiCarService : CarAppService() {
    /**
     * Build di debug (DHU, prove): accetta qualsiasi host. Build di release: solo Android Auto,
     * riconosciuto da nome del pacchetto e impronta SHA-256 del certificato di firma.
     */
    override fun createHostValidator(): HostValidator {
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        return HostValidator.Builder(applicationContext)
            .addAllowedHost(GEARHEAD_PACKAGE, GEARHEAD_SHA256)
            .build()
    }

    companion object {
        private const val GEARHEAD_PACKAGE = "com.google.android.projection.gearhead"
        /** Certificato di firma di Android Auto (letto dal pacchetto installato, versione 18.0.664264). */
        private const val GEARHEAD_SHA256 = "1ca8dcc0bed3cbd872d2cb791200c0292ca9975768a82d676b8b424fb65b5295"

        /** Sessioni Android Auto aperte: finché ce n'è una, l'app sul telefono non deve terminare il processo. */
        val activeSessions = java.util.concurrent.atomic.AtomicInteger(0)
    }

    override fun onCreateSession(): Session = object : Session() {
        init {
            lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onCreate(owner: androidx.lifecycle.LifecycleOwner) { activeSessions.incrementAndGet() }
                override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) { activeSessions.decrementAndGet() }
            })
        }

        override fun onCreateScreen(intent: Intent): Screen {
            SdrEngine.init(applicationContext)
            return CarMainScreen(carContext)
        }
    }
}
