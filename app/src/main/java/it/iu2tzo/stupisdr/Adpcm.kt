package it.iu2tzo.stupisdr

/**
 * Decoder IMA-ADPCM nel formato usato dal protocollo WebSocket di OpenWebRX.
 * Scritto a partire dalla descrizione del formato (nibble basso poi alto, parola "SYNC"
 * + stato del codec ogni 1000 byte), non copiato da altre app.
 */
class ImaAdpcm {
    private class State { var stepIndex = 0; var predictor = 0; var step = 0 }

    private val ch1 = State()
    private val ch2 = State()
    private var phase = 0
    private var synced = 0
    private val syncBuf = ByteArray(8)
    private var syncIdx = 0
    private var syncCounter = 0

    fun reset() {
        for (s in arrayOf(ch1, ch2)) { s.stepIndex = 0; s.predictor = 0; s.step = 0 }
        phase = 0; synced = 0; syncIdx = 0; syncCounter = 0
    }

    private fun nibble(n: Int, s: State): Int {
        s.stepIndex = (s.stepIndex + INDEX_TABLE[n]).coerceIn(0, 88)
        var diff = s.step shr 3
        if (n and 1 != 0) diff += s.step shr 2
        if (n and 2 != 0) diff += s.step shr 1
        if (n and 4 != 0) diff += s.step
        if (n and 8 != 0) diff = -diff
        s.predictor = (s.predictor + diff).coerceIn(-32768, 32767)
        s.step = STEP_TABLE[s.stepIndex]
        return s.predictor
    }

    /** Flusso semplice senza sync (righe FFT): nibble basso, poi nibble alto. */
    fun decodePlain(data: ByteArray, off: Int): ShortArray {
        val n = data.size - off
        val out = ShortArray(n * 2)
        for (i in 0 until n) {
            val b = data[off + i].toInt() and 0xFF
            out[i * 2] = nibble(b and 0x0F, ch1).toShort()
            out[i * 2 + 1] = nibble(b shr 4, ch1).toShort()
        }
        return out
    }

    /** Audio mono con parole di sincronizzazione. */
    fun decodeMono(data: ByteArray, off: Int): ShortArray {
        val out = ShortArray((data.size - off) * 2)
        var oi = 0
        var i = off
        while (i < data.size) {
            val b = data[i].toInt() and 0xFF
            when (phase) {
                0 -> {
                    if (b != SYNC[synced++]) synced = 0
                    if (synced == 4) { syncIdx = 0; phase = 1 }
                }
                1 -> {
                    syncBuf[syncIdx++] = data[i]
                    if (syncIdx == 4) {
                        ch1.stepIndex = s16(syncBuf, 0)
                        ch1.predictor = s16(syncBuf, 2)
                        syncCounter = 1000
                        phase = 2
                    }
                }
                else -> {
                    out[oi++] = nibble(b and 0x0F, ch1).toShort()
                    out[oi++] = nibble(b shr 4, ch1).toShort()
                    if (syncCounter-- == 0) { synced = 0; phase = 0 }
                }
            }
            i++
        }
        return out.copyOf(oi)
    }

    /** Audio stereo (HD) con sync: restituisce campioni interleaved L,R,L,R… */
    fun decodeStereo(data: ByteArray, off: Int): ShortArray {
        val out = ShortArray((data.size - off) * 2)
        var oi = 0
        var i = off
        while (i < data.size) {
            val b = data[i].toInt() and 0xFF
            when (phase) {
                0 -> {
                    if (b != SYNC[synced++]) synced = 0
                    if (synced == 4) { syncIdx = 0; phase = 1 }
                }
                1 -> {
                    syncBuf[syncIdx++] = data[i]
                    if (syncIdx == 8) {
                        ch1.stepIndex = s16(syncBuf, 0); ch1.predictor = s16(syncBuf, 2)
                        ch2.stepIndex = s16(syncBuf, 4); ch2.predictor = s16(syncBuf, 6)
                        syncCounter = 1000
                        phase = 2
                    }
                }
                else -> {
                    if (i + 1 >= data.size) { i++; continue }
                    val l0 = nibble(b and 0x0F, ch1); val l1 = nibble(b shr 4, ch1)
                    i++
                    val b2 = data[i].toInt() and 0xFF
                    val r0 = nibble(b2 and 0x0F, ch2); val r1 = nibble(b2 shr 4, ch2)
                    if (oi + 3 < out.size) {
                        out[oi++] = l0.toShort(); out[oi++] = r0.toShort()
                        out[oi++] = l1.toShort(); out[oi++] = r1.toShort()
                    }
                    if (syncCounter-- == 0) { synced = 0; phase = 0 }
                }
            }
            i++
        }
        return out.copyOf(oi)
    }

    private fun s16(b: ByteArray, o: Int): Int =
        ((b[o].toInt() and 0xFF) or (b[o + 1].toInt() shl 8)).toShort().toInt()

    companion object {
        private val SYNC = intArrayOf(0x53, 0x59, 0x4E, 0x43) // "SYNC"
        private val INDEX_TABLE = intArrayOf(-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8)
        private val STEP_TABLE = intArrayOf(
            7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
            50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253,
            279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166,
            1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428,
            4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289,
            16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
        )
        /** Campioni di padding all'inizio di ogni riga FFT compressa. */
        const val FFT_PAD = 10
    }
}
