package app.snorelog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Tiny loudness bar chart for list rows. [data] are dBFS values; drawn bars are downsampled to what fits. */
class WaveView(c: Context) : View(c) {
    var data: FloatArray = FloatArray(0)
        set(v) { field = v; bars = null; invalidate() }
    var progress = -1f // 0..1 while playing, otherwise negative
        set(v) { field = v; invalidate() }
    var on = 0
    var off = 0
    private var bars: FloatArray? = null
    private var barsW = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    private fun build(n: Int): FloatArray {
        val out = FloatArray(n)
        if (data.isEmpty()) return out
        for (i in 0 until n) {
            val a = i * data.size / n
            val b = maxOf(a + 1, (i + 1) * data.size / n).coerceAtMost(data.size)
            var m = -100f
            for (k in a until b) if (data[k] > m) m = data[k]
            out[i] = ((m + 70f) / 60f).coerceIn(0.08f, 1f)
        }
        return out
    }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val step = 4f * d
        val n = (width / step).toInt().coerceAtLeast(1)
        if (bars == null || barsW != n) { bars = build(n); barsW = n }
        val b = bars!!
        val mid = height / 2f
        for (i in b.indices) {
            val h = b[i] * height
            p.color = if (progress >= 0f && i.toFloat() / n <= progress) on else off
            val x = i * step
            r.set(x, mid - h / 2f, x + 2.5f * d, mid + h / 2f)
            cv.drawRoundRect(r, d, d, p)
        }
    }
}
