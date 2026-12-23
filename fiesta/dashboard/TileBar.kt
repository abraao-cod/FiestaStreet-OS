package com.irvingguerra.litedash.feature.dashboard

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.core.ui.Label
import com.irvingguerra.litedash.core.ui.LocalCardFade
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.LocalPlainCard
import com.irvingguerra.litedash.core.ui.Typography

/** FiestaStreet-OS: a transparência de cada widget, pelo id dele. Guardada à parte: não mexe no formato dos acomodos. */
object TileFades {
    private const val KEY = "tile_fades"
    /** Os cartões que já vêm na Estrada nascem translúcidos. */
    private const val ROAD_ID = "road-"
    private const val ROAD_FADE = 40
    private var fades by mutableStateOf<Map<String, Int>>(emptyMap())
    private var loaded = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("fiesta", Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        fades = TileRules.decodeFades(prefs(context).getString(KEY, null))
    }

    fun of(id: String): Int = fades[id] ?: if (id.startsWith(ROAD_ID)) ROAD_FADE else 0

    fun set(context: Context, id: String, value: Int) {
        fades = fades + (id to value.coerceIn(0, 100))
        prefs(context).edit().putString(KEY, TileRules.encodeFades(fades)).apply()
    }
}

/** As peças que são só desenho, sem cartão atrás do conteúdo: a transparência vale para a peça inteira. */
private val DRAWN = setOf(
    TileTypes.CAR, TileTypes.ROAD, TileTypes.IMAGE, TileTypes.MAP, TileTypes.PHONE_SCREEN,
    TileTypes.FIESTA_NEON_MAP, TileTypes.FIESTA_MINIMAP, TileTypes.FIESTA_STREET,
)

/** O widget [p] com a sua transparência: some o fundo do cartão e o texto fica; no que é só desenho, some tudo junto. */
@Composable
internal fun TileFaded(p: Tile, content: @Composable () -> Unit) {
    TileFades.load(LocalContext.current)
    val fade = TileFades.of(p.id)
    if (p.type in DRAWN || p.plain) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = TileRules.wholeAlpha(TileFades.of(p.id)) }) {
            CompositionLocalProvider(LocalPlainCard provides p.plain) { content() }
        }
    } else {
        CompositionLocalProvider(LocalPlainCard provides false, LocalCardFade provides TileRules.cardAlpha(fade)) { content() }
    }
}

/** Os ajustes do widget tocado: camada, transparência e tamanho, com nome em cada botão. */
@Composable
internal fun TileBar(
    p: Tile,
    tiles: List<Tile>,
    grid: Grid,
    limits: SizeLimits,
    onSettings: (() -> Unit)?,
    onRemove: () -> Unit,
    onChange: (List<Tile>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val fade = TileFades.of(p.id)
    fun resize(dw: Int, dh: Int) {
        val next = TileRules.resized(p, dw, dh, limits, grid)
        if (next == p) return
        (if (CardOverlap.enabled) CardOverlap.place(tiles, next, grid, true) else tiles.arrange(next, grid))?.let(onChange)
    }
    Column(
        modifier
            .clip(shape)
            // Opaca: por cima de outro widget, os botões têm que se ler.
            .background(c.background)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            // O toque entre os botões não solta o widget escolhido.
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarButton("Trazer para frente") { onChange(TileRules.toFront(tiles, p.id)) }
            BarButton("Enviar para trás") { onChange(TileRules.toBack(tiles, p.id)) }
            if (!p.cardless) BarButton(if (p.plain) "Com cartão" else "Sem cartão") {
                onChange(tiles.replace(p.copy(plain = !p.plain)))
            }
            if (onSettings != null) BarButton("Ajustes", onSettings)
            BarButton("Remover", onRemove)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarStepper("Transparência", "$fade%", { TileFades.set(context, p.id, fade - TileRules.FADE_STEP) }) {
                TileFades.set(context, p.id, fade + TileRules.FADE_STEP)
            }
            BarStepper("Largura", p.width.toString(), { resize(-1, 0) }) { resize(1, 0) }
            BarStepper("Altura", p.height.toString(), { resize(0, -1) }) { resize(0, 1) }
        }
    }
}

@Composable
private fun BarButton(text: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceHigh).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, Typography.body, c.text, maxLines = 1) }
}

@Composable
private fun BarStepper(title: String, value: String, onLess: () -> Unit, onMore: () -> Unit) {
    val c = LocalColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(title, Typography.small, c.textMuted, maxLines = 1)
        StepButton("−", onLess)
        Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) { Label(value, Typography.body, c.text, maxLines = 1) }
        StepButton("+", onMore)
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceHigh).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Label(text, Typography.title, c.text, maxLines = 1) }
}
