package cz.euroklicmapa.rideguide

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/** Voice setting of the ride guide (on by default, like a navigation app; can be turned off). */
object RideVoicePrefs {
    private const val FILE = "ride_guide"
    private const val KEY = "voice"

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }
}

/**
 * Spoken warnings like in a navigation app: lowers the music, says the sentence in Czech (or the phone's
 * language) and gives the audio back. Uses the phone's own speech engine; nothing is sent anywhere by the app.
 */
class RideVoice(context: Context, private val onUnavailable: () -> Unit = {}) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var ready = false
    private var focus: AudioFocusRequest? = null
    private var pending = 0
    private val queue = mutableListOf<String>()

    private lateinit var tts: TextToSpeech

    private fun onEngineReady(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (!ready) {
            onUnavailable()
            return
        }
        val czech = Locale.getDefault().language == "cs"
        val wanted = if (czech) Locale("cs", "CZ") else Locale.getDefault()
        val result = tts.setLanguage(wanted)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US)
        }
        queue.toList().also { queue.clear() }.forEach(::speak)
    }

    init {
        tts = TextToSpeech(app) { status -> onEngineReady(status) }
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished()

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished()
        })
    }

    fun speak(text: String) {
        if (!ready) {
            queue += text
            return
        }
        requestFocus()
        pending++
        // A short pause after the notification sound, so the two do not overlap.
        tts.playSilentUtterance(500, TextToSpeech.QUEUE_ADD, "pause-${UUID.randomUUID()}")
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, UUID.randomUUID().toString())
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
        abandonFocus()
    }

    private fun finished() {
        pending = (pending - 1).coerceAtLeast(0)
        if (pending == 0) abandonFocus()
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .build()
            focus = request
            audio.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audio.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focus?.let { audio.abandonAudioFocusRequest(it) }
            focus = null
        } else {
            @Suppress("DEPRECATION")
            audio.abandonAudioFocus(null)
        }
    }
}
