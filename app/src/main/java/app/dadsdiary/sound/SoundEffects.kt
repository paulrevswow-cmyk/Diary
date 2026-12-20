package app.dadsdiary.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import app.dadsdiary.settings.AppSettings
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Plays the app's sound effects, if Dad has turned them on in Q Branch (they're off to start
 * with), and never while the phone is on silent or vibrate.
 */
object SoundEffects {
    private val made = ConcurrentHashMap<Sfx, ShortArray>()
    private val player = Executors.newSingleThreadExecutor { r -> Thread(r, "sound-effects").apply { isDaemon = true } }

    fun play(context: Context, sfx: Sfx) {
        val app = context.applicationContext
        if (!AppSettings.get(app).soundEffects.value) return
        val audio = app.getSystemService(AudioManager::class.java)
        if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        player.execute {
            runCatching {
                val samples = made.getOrPut(sfx) { Synth.make(sfx) }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(Synth.RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                // Let it finish, then free it. Sounds queue one after another on this thread.
                Thread.sleep(samples.size * 1000L / Synth.RATE + 60)
                track.release()
            }
        }
    }
}
