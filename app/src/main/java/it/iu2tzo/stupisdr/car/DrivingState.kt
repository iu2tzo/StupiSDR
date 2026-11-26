package it.iu2tzo.stupisdr.car

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Blocco dell'app sul telefono con Android Auto collegato (linee guida Android Auto VI-1).
 * Con il telefono in proiezione l'interfaccia si limita a frequenza, preset e modo; l'app torna usabile solo
 * se chi la usa dichiara di essere un passeggero. La dichiarazione non viene salvata: vale solo finché
 * l'app resta aperta e si perde a ogni nuova connessione e a ogni riapertura.
 */
object DrivingState {
    private val _projecting = MutableStateFlow(false)
    /** Telefono collegato ad Android Auto (aggiornato da `CarConnection`). */
    val projecting: StateFlow<Boolean> = _projecting.asStateFlow()

    private val _passenger = MutableStateFlow(false)
    /** L'utente ha dichiarato di essere un passeggero (solo per questa apertura dell'app). */
    val passenger: StateFlow<Boolean> = _passenger.asStateFlow()

    fun setProjecting(on: Boolean) {
        if (_projecting.value != on) _passenger.value = false
        _projecting.value = on
    }

    fun declarePassenger() { _passenger.value = true }

    /** Da richiamare quando l'app esce dallo schermo: alla riapertura la dichiarazione va ripetuta. */
    fun resetPassenger() { _passenger.value = false }
}
