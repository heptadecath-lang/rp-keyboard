package dev.rpkeyboard

import android.os.Handler
import android.os.Looper
import kotlin.random.Random

/**
 * Печатает текст посимвольно, как человек: пауза 40–120 мс между символами
 * (масштабируется скоростью), дольше после запятых/точек, случайные микропаузы.
 * Стоп — мгновенно останавливает печать.
 */
class HumanTyper(
    private val speed: Settings.TypingSpeed,
    private val onChar: (Char) -> Unit,
    private val onDone: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var stopped = false
    @Volatile private var running = false

    val isRunning: Boolean get() = running

    fun stop() {
        stopped = true
        handler.removeCallbacksAndMessages(null)
        running = false
    }

    fun type(text: String) {
        stop()
        stopped = false
        running = true
        var index = 0
        val step = object : Runnable {
            override fun run() {
                if (stopped || index >= text.length) {
                    running = false
                    if (!stopped) onDone()
                    return
                }
                val ch = text[index]
                onChar(ch)
                index++
                val pause = pauseAfter(ch)
                handler.postDelayed(this, pause)
            }
        }
        handler.post(step)
    }

    private fun pauseAfter(ch: Char): Long {
        val base = speed.baseMs
        val jitter = Random.nextLong(0, 45)
        val extra = when (ch) {
            ',' -> 140L
            '.', '!', '?' -> 320L
            ':', ';' -> 200L
            ' ' -> 30L
            else -> 0L
        }
        // Случайная микропауза «задумался» примерно раз на 25 символов.
        val think = if (Random.nextInt(25) == 0) 260L else 0L
        return base + jitter + extra + think
    }
}
