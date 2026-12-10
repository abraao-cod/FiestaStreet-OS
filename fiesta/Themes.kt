package com.fiestastreetos.fiesta

/**
 * Temas visuais do FiestaStreet-OS.
 *
 * Decisão registrada em 10/12/2026: o FiestaStreet-OS NÃO vira um tema de
 * fábrica da multimídia. Os temas pré-instalados pertencem ao launcher de
 * fábrica, que é fechado/proprietário e não tem SDK oficial — injetar um
 * tema lá exigiria engenharia reversa, assinatura de sistema e flash de
 * firmware, com risco de brick. Em vez disso, os temas vivem DENTRO do
 * FiestaStreet-OS (que é um APK launcher normal, instalável via pen drive,
 * sem root e reversível), e a troca de tema acontece dentro do app.
 */
enum class FiestaTheme(
    val label: String,
    val description: String,
) {
    NFS(
        "NFS",
        "Estilo Need for Speed: escuro, esportivo, minimapa giratório em " +
            "destaque. Tema principal, escolhido pelo usuário.",
    ),
    TESLA(
        "Tesla limpo",
        "Limpo e escuro, estilo Tesla: minimalista, tipografia grande, " +
            "poucos elementos na tela. Alternativa ao NFS.",
    ),
}

object FiestaThemes {
    /** Tema padrão da v1. */
    val DEFAULT = FiestaTheme.NFS

    /** Todos os temas disponíveis para troca dentro do app. */
    val ALL = FiestaTheme.entries
}
