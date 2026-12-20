package app.dadsdiary.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The app's sounds. */
enum class Sfx { Stamp, Fanfare, BigFanfare, Ricochet, Beep, Boom }

/**
 * Makes each sound from scratch as 16-bit mono samples, so the app ships no audio files. Pure
 * maths, so it can be tested.
 */
object Synth {
    const val RATE = 22_050

    fun make(sfx: Sfx): ShortArray = when (sfx) {
        Sfx.Stamp -> stamp()
        Sfx.Fanfare -> fanfare(listOf(523.25 to 0.11, 659.25 to 0.11, 783.99 to 0.11, 1046.5 to 0.45))
        Sfx.BigFanfare -> fanfare(
            listOf(523.25 to 0.1, 659.25 to 0.1, 783.99 to 0.1, 1046.5 to 0.25, 783.99 to 0.1, 1046.5 to 0.7),
        )
        Sfx.Ricochet -> ricochet()
        Sfx.Beep -> beep()
        Sfx.Boom -> boom()
    }

    /** A rubber stamp hitting paper: a low thud and a little slap. */
    private fun stamp(): ShortArray = render(0.28) { t, rnd ->
        val f = 50 + 90 * exp(-t * 30)
        val thud = sin(2 * PI * f * t) * exp(-t * 14)
        val slap = (rnd.nextDouble() * 2 - 1) * exp(-t * 90) * 0.5
        thud + slap
    }

    /** Brassy notes, each with a quick attack and gentle fade. */
    private fun fanfare(notes: List<Pair<Double, Double>>): ShortArray {
        val parts = notes.map { (freq, len) ->
            render(len, gain = 0.55) { t, _ ->
                val env = min(1.0, t / 0.015) * exp(-t * (1.6 / len))
                val w = 2 * PI * freq * t
                (sin(w) + 0.5 * sin(2 * w) + 0.3 * sin(3 * w) + 0.15 * sin(4 * w)) / 1.95 * env
            }
        }
        return parts.reduce { a, b -> a + b }
    }

    /** A bullet glancing off: a crack, then a falling whine. */
    private fun ricochet(): ShortArray = render(0.55, gain = 0.6) { t, rnd ->
        val crack = (rnd.nextDouble() * 2 - 1) * exp(-t * 120)
        // Pitch falls from about 2,600 Hz to 700 Hz; the phase is the integral of that sweep.
        val phase = 2 * PI * (700 * t + 1900 / 5.0 * (1 - exp(-5 * t)))
        val whine = sin(phase + 0.6 * sin(2 * PI * 23 * t)) * exp(-t * 4.5) * min(1.0, t / 0.02)
        crack * 0.7 + whine * 0.8
    }

    /** A countdown pip. */
    private fun beep(): ShortArray = render(0.14, gain = 0.45) { t, _ ->
        val env = min(1.0, t / 0.005) * min(1.0, (0.14 - t) / 0.04)
        sin(2 * PI * 880 * t) * env
    }

    /** A big, soft explosion: rumbling noise and a deep sine, dying away. */
    private fun boom(): ShortArray {
        var low = 0.0
        return render(1.6, gain = 0.9) { t, rnd ->
            low += (rnd.nextDouble() * 2 - 1 - low) * 0.06 // one-pole low-pass: rumble, not hiss
            val env = min(1.0, t / 0.01) * exp(-t * 2.8)
            (low * 3.0 + sin(2 * PI * (38 + 30 * exp(-t * 6)) * t) * 0.6) * env
        }
    }

    /** Samples for [seconds], from [wave] (roughly −1 to 1), scaled by [gain] and clipped. */
    private fun render(seconds: Double, gain: Double = 0.8, wave: (Double, Random) -> Double): ShortArray {
        val n = (seconds * RATE).toInt()
        val rnd = Random(7)
        return ShortArray(n) { i ->
            val v = (wave(i.toDouble() / RATE, rnd) * gain).coerceIn(-1.0, 1.0)
            (v * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
