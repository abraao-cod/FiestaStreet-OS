package com.fiestastreetos.fiesta

/**
 * O que foi lido sobre a música do Android Auto, sem Android: a conclusão
 * em uma frase sai daqui e tem teste em tests/MusicDiagTest.kt.
 */
data class MusicDiag(
    /** Acesso às notificações concedido: sem ele o Android não mostra as sessões. */
    val access: Boolean,
    /** O app de Android Auto está instalado na central. */
    val installed: Boolean,
    /** As sessões de mídia dele. */
    val sessions: List<Session>,
    /** Um aviso (broadcast) trouxe o nome da música enquanto a tela estava aberta. */
    val heardTitle: Boolean = false,
    /** A central tem a fonte própria da Hengchen (HCN), que pode saber a música. */
    val factorySource: Boolean = false,
) {
    data class Session(val title: String, val artist: String, val state: String)

    fun verdict(): String {
        val titled = sessions.firstOrNull { it.title.isNotBlank() }
        return when {
            !access -> "Falta o acesso às notificações. Sem ele, o Android não mostra a música dos outros apps."
            titled != null -> "O Zlink informa o nome da música. O cartão deve mostrar."
            heardTitle -> "O Zlink não informa pela sessão, mas chegou um aviso com o nome da música."
            factorySource -> "O Zlink não informa o nome, mas a central tem uma fonte própria que pode saber."
            sessions.isNotEmpty() -> "O Zlink avisa que existe, mas não informa o nome da música."
            !installed -> "O Zlink não foi encontrado nesta central."
            else -> "O Zlink não abriu nenhuma sessão de mídia. Confira se a música está tocando por ele."
        }
    }
}
