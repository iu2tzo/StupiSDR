package it.iu2tzo.stupisdr

import android.graphics.Bitmap
import android.graphics.Color

/** Tavolozze: nome + punti di colore (posizione 0..1, 0xRRGGBB) interpolati in una LUT da 256 voci. */
class Palette(val name: String, stops: List<Pair<Float, Int>>) {
    val lut = IntArray(256) { i ->
        val t = i / 255f
        var k = 0
        while (k < stops.size - 2 && t > stops[k + 1].first) k++
        val (p0, c0) = stops[k]; val (p1, c1) = stops[k + 1]
        val f = ((t - p0) / (p1 - p0)).coerceIn(0f, 1f)
        fun ch(shift: Int) = ((((c0 shr shift) and 0xFF) * (1 - f) + ((c1 shr shift) and 0xFF) * f)).toInt()
        Color.rgb(ch(16), ch(8), ch(0))
    }

    companion object {
        val all = listOf(
            Palette("Aurora", listOf(0f to 0x02030F, 0.25f to 0x1B2A8F, 0.5f to 0x16C5D6,
                0.75f to 0x9BF06A, 0.9f to 0xFFE45C, 1f to 0xFFFFFF)),
            Palette("Fuoco", listOf(0f to 0x000000, 0.25f to 0x3B0A5E, 0.5f to 0xC2262E,
                0.75f to 0xFF9A1F, 1f to 0xFFF6C8)),
            Palette("Ghiaccio", listOf(0f to 0x03070F, 0.4f to 0x0B3A73, 0.7f to 0x4CC2FF, 1f to 0xF2FBFF)),
            Palette("Grigio", listOf(0f to 0x000000, 1f to 0xFFFFFF)),
        )
    }
}

/**
 * Cascata come buffer circolare in una Bitmap: ogni riga FFT scrive una sola riga di pixel,
 * il disegno mostra la più recente in alto. La riga copre sempre l'intero profilo del server;
 * zoom e pan sono solo una finestra sul buffer.
 */
class WaterfallBuffer {
    val height = 512
    var width = 0; private set
    var bitmap: Bitmap? = null; private set
    var head = 0; private set
    @Volatile var palette: Palette = Palette.all[0]
    @Volatile var rangeDb = 50f
    var spectrum = FloatArray(0); private set

    private var floor = Float.NaN
    private var rowPixels = IntArray(0)
    private val sample = FloatArray(256)

    val lock = Any()

    fun clear() = synchronized(lock) { bitmap?.eraseColor(Color.BLACK); floor = Float.NaN }

    fun addRow(row: FloatArray) {
        if (row.isEmpty()) return
        synchronized(lock) {
            val w = minOf(row.size, MAX_W)
            if (w != width || bitmap == null) {
                width = w
                bitmap?.recycle()
                bitmap = Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.BLACK) }
                rowPixels = IntArray(w); spectrum = FloatArray(w); head = 0
            }
            // decimazione a massimo di bin per pixel
            val bins = row.size
            for (x in 0 until w) {
                val a = (x.toLong() * bins / w).toInt()
                val b = maxOf(a + 1, ((x + 1).toLong() * bins / w).toInt()).coerceAtMost(bins)
                var m = row[a]
                for (i in a + 1 until b) if (row[i] > m) m = row[i]
                spectrum[x] = m
            }
            // pavimento di rumore: 20° percentile di un campione della riga, mediato nel tempo
            val step = maxOf(1, w / sample.size)
            var n = 0
            var i = 0
            while (i < w && n < sample.size) { sample[n++] = spectrum[i]; i += step }
            java.util.Arrays.sort(sample, 0, n)
            val est = sample[(n * 0.2f).toInt().coerceIn(0, n - 1)]
            floor = if (floor.isNaN()) est else floor + (est - floor) * 0.08f
            val lo = floor - 6f
            val scale = 255f / maxOf(rangeDb, 10f)
            val lut = palette.lut
            for (x in 0 until w) rowPixels[x] = lut[((spectrum[x] - lo) * scale).toInt().coerceIn(0, 255)]
            head = (head - 1 + height) % height
            bitmap!!.setPixels(rowPixels, 0, w, 0, head, w, 1)
        }
    }

    /** Livello minimo/massimo (dB) attualmente mappato ai colori, per la scala dello spettro. */
    fun levelRange(): Pair<Float, Float> =
        if (floor.isNaN()) -100f to -50f else (floor - 6f) to (floor - 6f + maxOf(rangeDb, 10f))

    companion object { const val MAX_W = 4096 }
}
