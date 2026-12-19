package app.stride.recording

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log

/**
 * Speaks short cues (one per kilometre) over whatever is playing, ducking it while talking.
 * The speech engine starts on first use; anything said before it's ready is queued.
 */
class AudioCues(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<String>()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    fun say(text: String) {
        if (tts == null) tts = TextToSpeech(context.applicationContext) { status -> onReady(status == TextToSpeech.SUCCESS) }
        if (ready) speak(text) else pending.addLast(text)
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
        audio.abandonAudioFocusRequest(focus)
    }

    private fun onReady(ok: Boolean) {
        val engine = tts ?: return
        ready = ok
        if (!ok) {
            Log.w(TAG, "Text-to-speech isn't available; audio cues are silent")
            pending.clear()
            return
        }
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = release()

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = release()
        })
        while (pending.isNotEmpty()) speak(pending.removeFirst())
    }

    private fun speak(text: String) {
        audio.requestAudioFocus(focus)
        tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "cue-${System.nanoTime()}")
    }

    private fun release() {
        if (tts?.isSpeaking != true) audio.abandonAudioFocusRequest(focus)
    }

    companion object {
        private const val TAG = "AudioCues"

        /** "Kilometre 3. Split 5 minutes 12 seconds. Total time 15 minutes 40 seconds." */
        fun split(number: Int, splitMs: Long, totalMs: Long): String =
            "Kilometre $number. Split ${duration(splitMs)}. Total time ${duration(totalMs)}."

        fun duration(ms: Long): String {
            val total = (ms + 500) / 1000
            val h = total / 3600
            val m = total % 3600 / 60
            val s = total % 60
            return buildList {
                if (h > 0) add(unit(h, "hour"))
                if (m > 0) add(unit(m, "minute"))
                if (s > 0 || (h == 0L && m == 0L)) add(unit(s, "second"))
            }.joinToString(" ")
        }

        private fun unit(n: Long, word: String) = if (n == 1L) "1 $word" else "$n ${word}s"
    }
}
