package com.fiestastreetos.fiesta

/**
 * O que cabe na peça Navegação, em dp: a seta e a distância sempre; a rua e
 * a seguinte só com espaço para a linha inteira. Sem Compose, para testar
 * (tests/NavLayoutTest.kt).
 */
class NavLayout(width: Float, height: Float) {
    /** Peça em pé: seta em cima, textos embaixo. */
    val stacked = height >= 140f && height > width * 0.85f

    val arrow = (if (stacked) minOf(width * 0.62f, height * 0.42f, 150f) else minOf(height, width * 0.36f, 132f)).coerceAtLeast(24f)

    /** Largura e altura que sobram para os textos. */
    val textWidth = if (stacked) width else width - arrow - GAP
    private val textHeight = if (stacked) height - arrow - GAP else height

    /** «12,5 km» em números largos ocupa perto de 4 vezes a letra. */
    val distance = minOf(textWidth / 4.2f, textHeight * (if (textHeight < 64f) 0.72f else 0.42f), 56f).coerceAtLeast(12f)
    val road = (distance * 0.5f).coerceIn(13f, 22f)
    val then = (road * 0.8f).coerceIn(12f, 17f)

    private val left = textHeight - distance * LINE
    val roadLines = when {
        left >= 2 * road * LINE + then * LINE + 4f -> 2
        left >= road * LINE -> 1
        else -> 0
    }
    val showThen = roadLines > 0 && left - roadLines * road * LINE >= then * LINE + 4f

    /** Altura de tudo que vai escrito; nunca passa da que há. */
    val used = distance * LINE + roadLines * road * LINE + if (showThen) then * LINE + 4f else 0f
    val room get() = textHeight

    companion object {
        const val GAP = 12f
        const val LINE = 1.25f
    }
}
