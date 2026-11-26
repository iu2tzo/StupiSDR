package it.iu2tzo.stupisdr.car

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stato "auto in marcia" per l'app sul telefono (linee guida Android Auto VI-1).
 * Con il telefono in proiezione l'interfaccia completa torna disponibile solo se la velocità dell'auto
 * resta a zero per [PARKED_AFTER_MS]; se la velocità non arriva dall'host si resta in modalità ridotta.
 */
object DrivingState {
    private const val PARKED_AFTER_MS = 30_000L
    /** Sotto questa velocità (m/s, pari a 0,1 km/h) l'auto è considerata ferma. */
    private const val STOPPED_BELOW_MS = 0.1f / 3.6f

    private val main = Handler(Looper.getMainLooper())

    private val _projecting = MutableStateFlow(false)
    /** Telefono collegato ad Android Auto (aggiornato da `CarConnection`). */
    val projecting: StateFlow<Boolean> = _projecting.asStateFlow()

    private val _parked = MutableStateFlow(false)
    /** Velocità a zero da almeno 30 secondi. */
    val parked: StateFlow<Boolean> = _parked.asStateFlow()

    private val becomeParked = Runnable { _parked.value = true }
    private var timerRunning = false

    fun setProjecting(on: Boolean) {
        _projecting.value = on
        if (!on) unknownSpeed()
    }

    /** Nuova velocità dall'auto in m/s (richiamabile da qualsiasi thread). */
    fun onSpeed(metersPerSecond: Float) = main.post {
        if (metersPerSecond < STOPPED_BELOW_MS) {
            if (!timerRunning && !_parked.value) { timerRunning = true; main.postDelayed(becomeParked, PARKED_AFTER_MS) }
        } else stopTimer(parked = false)
    }

    /** Velocità non disponibile (nessun dato, sessione chiusa): prudenza, come se l'auto fosse in marcia. */
    fun unknownSpeed() = main.post { stopTimer(parked = false) }

    private fun stopTimer(parked: Boolean) {
        main.removeCallbacks(becomeParked)
        timerRunning = false
        _parked.value = parked
    }
}
