package it.iu2tzo.stupisdr

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

/** Riproduce l'audio PCM del server su un thread dedicato (la rete non si blocca mai sulla scheda audio). */
class AudioPlayer {
    private class Chunk(val pcm: ShortArray, val rate: Int, val channels: Int)

    private val queue = LinkedBlockingQueue<Chunk>(64)
    @Volatile private var running = true
    @Volatile var volume = 1f
        set(v) { field = v; track?.setVolume(v * duck) }
    /** Attenuazione imposta dal focus audio (0 = muto, 1 = nessuna). */
    @Volatile var duck = 1f
        set(v) { field = v; track?.setVolume(volume * v) }
    /** Dice se applicare la riduzione del rumore (interruttore acceso e modo analogico); valutata a ogni blocco. */
    @Volatile var denoiseOn: () -> Boolean = { false }
    private var denoiser: Denoiser? = null
    private var denoiserRate = 0
    private var track: AudioTrack? = null
    private var rate = 0
    private var channels = 0

    private val worker = thread(name = "stupisdr-audio", isDaemon = true) {
        while (running) {
            val c = try { queue.take() } catch (_: InterruptedException) { break }
            if (c.pcm.isEmpty()) continue
            if (track == null || c.rate != rate || c.channels != channels) open(c.rate, c.channels)
            var pcm = c.pcm
            if (c.channels == 1 && denoiseOn()) {
                if (denoiser == null || denoiserRate != c.rate) {
                    denoiser?.release(); denoiser = Denoiser(c.rate); denoiserRate = c.rate
                }
                pcm = denoiser!!.process(pcm)
            } else if (denoiser != null) {
                denoiser?.release(); denoiser = null
            }
            if (pcm.isNotEmpty()) track?.write(pcm, 0, pcm.size)
        }
        denoiser?.release(); denoiser = null
        release()
    }

    fun push(pcm: ShortArray, rate: Int, channels: Int) {
        // coda piena = ritardo accumulato: scarta il più vecchio per restare "dal vivo"
        if (!queue.offer(Chunk(pcm, rate, channels))) {
            queue.poll(); queue.offer(Chunk(pcm, rate, channels))
        }
    }

    private fun open(r: Int, ch: Int) {
        release()
        val mask = if (ch == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val min = AudioTrack.getMinBufferSize(r, mask, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(r).setChannelMask(mask).build())
            .setBufferSizeInBytes(maxOf(min * 2, r * ch * 2 / 2)) // circa 0,5 s
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        t.setVolume(volume * duck)
        t.play()
        track = t; rate = r; channels = ch
    }

    private fun release() {
        track?.let { try { it.stop() } catch (_: Exception) {}; it.release() }
        track = null; rate = 0; channels = 0
    }

    fun clear() { queue.clear() }

    fun stop() {
        running = false
        queue.clear()
        worker.interrupt()
    }
}
