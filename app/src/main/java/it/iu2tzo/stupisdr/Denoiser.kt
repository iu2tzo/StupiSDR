package it.iu2tzo.stupisdr

import android.util.Log

/** Ponte verso la libreria nativa stupidsp (SpeexDSP, Xiph.Org, licenza BSD-3, in third_party/speexdsp). */
object SpeexNative {
    val loaded: Boolean = try {
        System.loadLibrary("stupidsp"); true
    } catch (e: UnsatisfiedLinkError) {
        Log.w("SpeexNative", "libreria nativa non disponibile: ${e.message}"); false
    }

    @JvmStatic external fun create(frame: Int, rate: Int, suppressDb: Int): Long
    @JvmStatic external fun process(handle: Long, block: ShortArray, offset: Int)
    @JvmStatic external fun destroy(handle: Long)
}

/**
 * Riduzione del rumore di fondo dell'audio mono demodulato (preprocessore di SpeexDSP). Lavora a blocchi da 20 ms:
 * i campioni che non completano un blocco aspettano il giro successivo, quindi l'uscita di una chiamata può avere
 * meno campioni dell'ingresso (in media pari, con un ritardo massimo di 20 ms). Solo sul thread audio.
 */
class Denoiser(private val rate: Int) {
    private val frame = rate / 50
    private val state = if (SpeexNative.loaded) SpeexNative.create(frame, rate, SUPPRESS_DB) else 0L
    private var carry = ShortArray(0)

    fun process(pcm: ShortArray): ShortArray {
        if (state == 0L) return pcm
        val all = if (carry.isEmpty()) pcm else carry + pcm
        val whole = all.size / frame * frame
        val out = all.copyOf(whole)
        var i = 0
        while (i < whole) { SpeexNative.process(state, out, i); i += frame }
        carry = all.copyOfRange(whole, all.size)
        return out
    }

    fun release() { if (state != 0L) SpeexNative.destroy(state) }

    private companion object {
        /** Attenuazione massima del rumore, in dB (negativa). */
        const val SUPPRESS_DB = -25
    }
}
