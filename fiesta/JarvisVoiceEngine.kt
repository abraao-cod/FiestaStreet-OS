package com.fiestastreetos.fiesta

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Voz do Jarvis em pt-BR (TTS do Android, sem internet) + som de alerta.
 *
 * O alerta de temperatura dispara tudo junto: aviso visual + som + voz.
 * A voz só repete o mesmo alerta depois de [JarvisVoice.ALERT_REPEAT_INTERVAL_MS].
 * Tudo protegido com runCatching: se o TTS não existir na multimídia, o
 * resto do alerta (visual + som) continua funcionando.
 */
class JarvisVoiceEngine(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var onSpeakingChanged: ((Boolean) -> Unit)? = null
    private var tone: ToneGenerator? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    runCatching {
                        val locale = Locale.forLanguageTag(JarvisVoice.LANGUAGE_TAG)
                        val res = tts?.setLanguage(locale)
                        if (res == TextToSpeech.LANG_MISSING_DATA ||
                            res == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            tts?.setLanguage(Locale("pt", "BR"))
                        }
                        tts?.setSpeechRate(JarvisVoice.SPEECH_RATE)
                    }
                }
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    onSpeakingChanged?.invoke(true)
                }

                override fun onDone(utteranceId: String?) {
                    onSpeakingChanged?.invoke(false)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    onSpeakingChanged?.invoke(false)
                }
            })
        }
    }

    /** Observa quando a voz começa/termina de falar (para animar a boca). */
    fun observeSpeaking(listener: (Boolean) -> Unit) {
        onSpeakingChanged = listener
    }

    /** Fala um texto em pt-BR. Sem efeito se o TTS não estiver pronto. */
    fun speak(text: String) {
        runCatching {
            if (!ready) return
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "fiesta-${System.currentTimeMillis()}")
        }
    }

    /** Para a fala imediatamente. */
    fun stop() {
        runCatching { tts?.stop() }
        onSpeakingChanged?.invoke(false)
    }

    /** Bipe de alerta (som do sistema, sem arquivo de áudio). */
    fun beep() {
        runCatching {
            if (tone == null) {
                tone = ToneGenerator(AudioManager.STREAM_ALARM, 80)
            }
            tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
        }
    }

    /** Libera TTS e som. Chamar ao sair da tela do Fiesta. */
    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        runCatching { tone?.release() }
        tts = null
        tone = null
    }
}
