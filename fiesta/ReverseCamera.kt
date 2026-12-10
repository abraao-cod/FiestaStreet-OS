package com.fiestastreetos.fiesta

/**
 * Câmera de ré em tela cheia ao engatar a ré.
 *
 * A câmera de ré já está instalada no Fiesta. O gatilho exato depende de
 * como a multimídia Essgoo sinaliza a marcha ré (sinal no chicote,
 * broadcast do sistema ou detecção via OBD/CAN) — isso só se confirma no
 * teste no carro. Esta interface isola essa decisão: a UI só precisa saber
 * se a ré está engatada ou não.
 *
 * Enquanto o gatilho real não for confirmado, a v1 prevê também um botão
 * manual "Câmera de ré" na tela inicial para abrir a imagem.
 */
interface ReverseCameraTrigger {
    /** True enquanto a marcha ré estiver engatada. */
    val isReverseEngaged: Boolean

    /** Observa mudanças de estado da marcha ré. */
    fun observe(onChange: (Boolean) -> Unit)
}

/** Estados da tela da câmera de ré. */
enum class ReverseCameraState {
    HIDDEN,   // ré não engatada
    SHOWING,  // ré engatada — imagem em tela cheia
    NO_SIGNAL, // ré engatada, mas sem sinal de vídeo da câmera
}
