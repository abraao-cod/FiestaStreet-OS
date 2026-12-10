package com.fiestastreetos.fiesta

/**
 * Voz do Jarvis em pt-BR.
 *
 * O alerta de temperatura (a partir de 110 °C) dispara tudo junto: aviso
 * visual + som + voz do Jarvis falando. As frases vêm de
 * `JarvisMoodResolver.phrase(...)`; este objeto só define como a voz deve
 * se comportar. A implementação usa o TTS (Text-to-Speech) do Android em
 * pt-BR, já presente na multimídia — nada de serviço externo nem de
 * internet.
 */
object JarvisVoice {

    /** Idioma da voz. */
    const val LANGUAGE_TAG = "pt-BR"

    /** Velocidade de fala (1.0 = normal). */
    const val SPEECH_RATE = 1.0f

    /** O alerta de temperatura sempre fala, mesmo com a música tocando. */
    const val ALERT_INTERRUPTS_MUSIC = true

    /**
     * A voz só repete o mesmo alerta depois deste intervalo, para não ficar
     * falando sem parar com a temperatura alta.
     */
    const val ALERT_REPEAT_INTERVAL_MS = 30_000L
}
