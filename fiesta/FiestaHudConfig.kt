package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.irvingguerra.litedash.core.ui.Label
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.Segmented
import com.irvingguerra.litedash.core.ui.SwitchRow
import com.irvingguerra.litedash.core.ui.Typography

/**
 * Personalização dos elementos novos da vista do carro, no mecanismo nativo
 * do LiteDash: a configuração mora no `Tile.data` da peça Estrada (campo
 * `fiesta=` do RoadLook, junto de speed/trip/tires) e é editada no painel
 * nativo de personalizar a Estrada (GaugePanel), igual aos outros widgets.
 * Nada de editor paralelo.
 *
 * Cada elemento: mostrar/ocultar, tamanho (P/M/G) e posição (6 âncoras).
 * Padrão = layout aprovado pelo Abraão em 19/12/2026; o padrão não se
 * escreve no dado guardado.
 */
enum class FiestaHudElement(val key: String, val label: String, val defaultAnchor: String) {
    MINIMAP("minimap", "Minimapa circular", "tc"),
    INDICATORS("indicators", "Indicadores (temperatura, check, farol)", "tr"),
    ANIMALS("animals", "Velocímetro de animais", "bl"),
    FUEL("fuel", "Bomba de gasolina", "bc"),
    MUSIC("music", "Widget de música", "br"),
}

data class FiestaHudItem(
    val show: Boolean = true,
    /** 0 = P, 1 = M (padrão), 2 = G. */
    val size: Int = 1,
    /** tl tc tr bl bc br. */
    val anchor: String,
) {
    val scale: Float get() = when (size) {
        0 -> 0.78f
        2 -> 1.22f
        else -> 1f
    }

    val alignment: Alignment get() = when (anchor) {
        "tl" -> Alignment.TopStart
        "tc" -> Alignment.TopCenter
        "tr" -> Alignment.TopEnd
        "bl" -> Alignment.BottomStart
        "bc" -> Alignment.BottomCenter
        else -> Alignment.BottomEnd
    }
}

object FiestaHudConfig {
    fun parse(data: String): Map<FiestaHudElement, FiestaHudItem> {
        val parts = data.split(',').mapNotNull {
            val f = it.split(':')
            if (f.size == 4) f else null
        }.associateBy { it[0] }
        return FiestaHudElement.entries.associateWith { el ->
            val f = parts[el.key]
            if (f == null) FiestaHudItem(anchor = el.defaultAnchor)
            else FiestaHudItem(
                show = f[1] != "off",
                size = f[2].toIntOrNull()?.coerceIn(0, 2) ?: 1,
                anchor = f[3].takeIf { it in ANCHORS } ?: el.defaultAnchor,
            )
        }
    }

    fun encode(items: Map<FiestaHudElement, FiestaHudItem>): String =
        FiestaHudElement.entries.mapNotNull { el ->
            val item = items[el] ?: return@mapNotNull null
            if (item.show && item.size == 1 && item.anchor == el.defaultAnchor) null
            else "${el.key}:${if (item.show) "on" else "off"}:${item.size}:${item.anchor}"
        }.joinToString(",")

    private val ANCHORS = setOf("tl", "tc", "tr", "bl", "bc", "br")
}

/** Aplica tamanho (escala) do elemento configurado. */
fun Modifier.fiestaHudScale(item: FiestaHudItem, fit: Float = 1f): Modifier =
    graphicsLayer {
        // Origem na ancora: escalar nunca empurra o elemento pra fora da tela.
        transformOrigin = TransformOrigin(
            when (item.anchor) { "tl", "bl" -> 0f; "tr", "br" -> 1f; else -> 0.5f },
            if (item.anchor.startsWith("t")) 0f else 1f,
        )
        scaleX = item.scale * fit
        scaleY = item.scale * fit
    }

/**
 * Controles de personalização, chamados do painel nativo da Estrada
 * (patch em GaugePanel.kt): um interruptor, tamanho e posição por elemento,
 * salvando na hora no dado da peça, como os outros widgets.
 */
@Composable
fun FiestaRoadCustomize(data: String, onChange: (String) -> Unit) {
    val items = FiestaHudConfig.parse(data)
    fun update(el: FiestaHudElement, item: FiestaHudItem) {
        onChange(FiestaHudConfig.encode(items + (el to item)))
    }
    Column {
        Label("Elementos do Fiesta (vista do carro)", Typography.label, LocalColors.current.textMuted)
        for (el in FiestaHudElement.entries) {
            val item = items.getValue(el)
            SwitchRow(el.label, item.show, { update(el, item.copy(show = it)) })
            if (item.show) {
                Segmented(
                    listOf(0 to "P", 1 to "M", 2 to "G"),
                    item.size,
                    { update(el, item.copy(size = it)) },
                )
                Segmented(
                    listOf(
                        "tl" to "↖", "tc" to "↑", "tr" to "↗",
                        "bl" to "↙", "bc" to "↓", "br" to "↘",
                    ),
                    item.anchor,
                    { update(el, item.copy(anchor = it)) },
                )
            }
        }
    }
}
