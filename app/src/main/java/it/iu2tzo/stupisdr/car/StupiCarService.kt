package it.iu2tzo.stupisdr.car

import android.content.Intent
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
    // TODO prima di distribuire: sostituire con un elenco di host consentiti (certificati di Android Auto).
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    companion object {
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
