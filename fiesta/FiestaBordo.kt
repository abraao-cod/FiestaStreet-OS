package com.fiestastreetos.fiesta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.FiestaLiveMapCircle
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.LocalInnerFade
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Computador de bordo do FiestaStreet-OS (decisão do Abraão em 19/12/2026).
 *
 * Peças do HUD da vista do carro em movimento (ver FiestaRoadHud.kt):
 * indicadores por ícone (arrefecimento azul normal / âmbar aos 105 °C /
 * vermelho acima de 110 °C, check engine, farol pelo sinal ILL), bomba de
 * gasolina alternando autonomia, consumo médio e instantâneo a cada 3 s,
 * velocímetro de animais com ponteiro e valor digital reais, minimapa neon
 * circular e widget de música com anterior/pausar/próxima.
 *
 * Sem dado, mostra "—": nenhum número é inventado.
 */

private val BordoBlue = Color(0xFF35A7FF)
private val BordoAmber = Color(0xFFFFB020)
private val BordoRed = Color(0xFFFF3B30)
// Painéis seguem o tema do LiteDash (claro/escuro): superfície e borda do
// tema, nunca um bloco escuro fixo destoando em tema claro.
@Composable private fun bordoPanel() = LocalColors.current.surface.copy(alpha = 0.94f * LocalInnerFade.current)
@Composable private fun bordoBorder() = LocalColors.current.line
@Composable private fun bordoMuted() = LocalColors.current.textMuted
@Composable private fun bordoText() = LocalColors.current.text

@Composable
fun FiestaCoolantIcon(tempC: Int?, modifier: Modifier = Modifier) {
    // Vermelho piscando acima de 110 °C (0,5 s aceso / 0,5 s apagado).
    var blinkOn by remember { mutableStateOf(true) }
    LaunchedEffect(tempC) {
        if (tempC != null && tempC > FiestaConfig.COOLANT_ALERT_C) {
            while (true) {
                delay(500L)
                blinkOn = !blinkOn
            }
        } else {
            blinkOn = true
        }
    }
    val color = when {
        tempC == null -> bordoMuted()
        tempC > FiestaConfig.COOLANT_ALERT_C -> if (blinkOn) BordoRed else BordoRed.copy(alpha = 0.25f)
        tempC >= FiestaConfig.COOLANT_WARN_C -> BordoAmber
        else -> BordoBlue
    }
    Canvas(modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        // Termômetro.
        drawLine(color, Offset(w * 0.52f, h * 0.04f), Offset(w * 0.52f, h * 0.58f), w * 0.13f)
        for (i in 0..2) {
            val y = h * (0.14f + i * 0.16f)
            drawLine(color, Offset(w * 0.52f, y), Offset(w * 0.78f, y), w * 0.11f)
        }
        drawCircle(color, w * 0.17f, Offset(w * 0.52f, h * 0.64f))
        // Ondas da água.
        fun wave(y: Float, x0: Float, x1: Float) {
            val path = Path()
            var x = x0
            path.moveTo(x, y)
            while (x < x1) {
                path.quadraticTo(x + w * 0.06f, y - h * 0.07f, x + w * 0.12f, y)
                path.quadraticTo(x + w * 0.18f, y + h * 0.07f, x + w * 0.24f, y)
                x += w * 0.24f
            }
            drawPath(path, color, style = Stroke(width = w * 0.09f))
        }
        wave(h * 0.78f, w * 0.02f, w * 0.34f)
        wave(h * 0.78f, w * 0.70f, w * 0.98f)
        wave(h * 0.94f, w * 0.16f, w * 0.88f)
    }
}

@Composable
fun FiestaFuelIcon(modifier: Modifier = Modifier) {
    val color = BordoAmber
    Canvas(modifier.size(34.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(color, Offset(w * 0.08f, h * 0.06f), androidx.compose.ui.geometry.Size(w * 0.52f, h * 0.82f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f, w * 0.08f))
        drawRect(Color(0xFF14100A), Offset(w * 0.20f, h * 0.16f), androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.24f))
        drawLine(color, Offset(w * 0.02f, h * 0.92f), Offset(w * 0.66f, h * 0.92f), w * 0.10f)
        val hose = Path().apply {
            moveTo(w * 0.60f, h * 0.42f)
            quadraticTo(w * 0.92f, h * 0.48f, w * 0.88f, h * 0.78f)
            quadraticTo(w * 0.86f, h * 0.94f, w * 0.72f, h * 0.88f)
        }
        drawPath(hose, color, style = Stroke(width = w * 0.11f))
        drawLine(color, Offset(w * 0.78f, h * 0.08f), Offset(w * 0.92f, h * 0.30f), w * 0.13f)
    }
}

/**
 * Ícone do farol no padrão nativo do LiteDash (correção 22/12/2026:
 * o desenho à mão em Canvas, traço grosso, destoava do sistema).
 * Usa [Icons.headlight], na mesma grade de 24 e traço de 2 com
 * pontas redondas dos outros ícones — o mesmo do seletor de peças.
 * Só a cor muda com o estado: âmbar no alerta, azul aceso, apagado
 * discreto no tom muted do tema.
 */
@Composable
fun FiestaHeadlightIcon(
    on: Boolean,
    alert: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val color = when {
        alert -> BordoAmber
        on -> BordoBlue
        else -> bordoMuted().copy(alpha = 0.55f)
    }
    Icon(Icons.headlight, color, size, modifier)
}

@Composable
fun FiestaCheckIcon(count: Int, modifier: Modifier = Modifier) {
    val color = BordoAmber
    Box(modifier.size(width = 58.dp, height = 34.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color,
                Offset(w * 0.04f, h * 0.24f),
                androidx.compose.ui.geometry.Size(w * 0.92f, h * 0.62f),
                androidx.compose.ui.geometry.CornerRadius(w * 0.08f, w * 0.08f),
                style = Stroke(width = h * 0.09f),
            )
            drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.24f, h * 0.06f), h * 0.09f)
            drawLine(color, Offset(w * 0.24f, h * 0.06f), Offset(w * 0.72f, h * 0.06f), h * 0.09f)
            drawLine(color, Offset(w * 0.72f, h * 0.06f), Offset(w * 0.72f, h * 0.24f), h * 0.09f)
        }
        FiestaText(
            if (count > 1) "CHECK $count" else "CHECK",
            size = 9.sp,
            color = color,
            bold = true,
            modifier = Modifier.offset(y = 3.dp),
        )
    }
}

/** Linha de indicadores no topo: arrefecimento, check engine e farol. */
@Composable
fun FiestaIndicators(
    tempC: Int?,
    checkCount: Int,
    headlightsOn: Boolean?,
    headlightAlert: Boolean,
    onOpenObd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bordoPanel())
            .border(1.dp, bordoBorder(), RoundedCornerShape(999.dp))
            .clickable(onClick = onOpenObd)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FiestaCoolantIcon(tempC)
        FiestaText(
            (tempC?.toString() ?: "—") + "°",
            size = 18.sp,
            color = when {
                tempC == null -> bordoMuted()
                tempC > FiestaConfig.COOLANT_ALERT_C -> BordoRed
                tempC >= FiestaConfig.COOLANT_WARN_C -> BordoAmber
                else -> Color(0xFF8FD0FF)
            },
            bold = true,
        )
        if (checkCount > 0) FiestaCheckIcon(checkCount)
        if (headlightsOn == true || headlightAlert) {
            FiestaHeadlightIcon(on = headlightsOn == true, alert = headlightAlert)
        }
    }
}

/**
 * Bomba de gasolina alternando a cada 3 s: autonomia, consumo médio e
 * consumo instantâneo, um por vez, com pontinhos de página.
 */
@Composable
fun FiestaFuelRotator(
    rangeKm: Float?,
    avgKmPerLiter: Float?,
    instantKmPerLiter: Float?,
    modifier: Modifier = Modifier,
) {
    var page by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_000L)
            page = (page + 1) % 3
        }
    }
    val fmt = { v: Float? -> v?.let { String.format(Locale("pt", "BR"), "%.1f km/l", it) } ?: "sem leitura" }
    val (label, value) = when (page) {
        0 -> "Autonomia" to (rangeKm?.let { "${it.roundToInt()} km" } ?: "sem leitura")
        1 -> "Consumo médio" to fmt(avgKmPerLiter)
        else -> "Instantâneo" to fmt(instantKmPerLiter)
    }
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bordoPanel())
            .border(1.dp, bordoBorder(), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FiestaFuelIcon()
        Column {
            FiestaText(label, size = 12.sp, color = Color(0xFFFFD978), bold = true)
            FiestaText(value, size = 22.sp, color = bordoText(), bold = true)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in 0..2) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (i == page) BordoAmber else Color(0xFF5A5142)),
                    )
                }
            }
        }
    }
}

private data class AnimalMark(val kmh: Int, val name: String)

// Escala da foto de referência do Abraão, em km/h. Sem asset de animais
// decentes em Compose, os nomes vão escritos na escala (como na prévia
// aprovada), sem emoji.
private val AnimalMarks = listOf(
    AnimalMark(0, "árvore"),
    AnimalMark(2, "caracol"),
    AnimalMark(8, "tartaruga"),
    AnimalMark(25, "coelho"),
    AnimalMark(40, "peru"),
    AnimalMark(60, "humano"),
    AnimalMark(80, "urso"),
    AnimalMark(100, "cabra"),
    AnimalMark(120, "cachorro"),
    AnimalMark(140, "canguru"),
    AnimalMark(160, "cavalo"),
    AnimalMark(180, "guepardo"),
)

/**
 * Velocímetro de animais funcionando de verdade: o ponteiro varre a escala
 * conforme a velocidade real e o valor digital vai no centro.
 */
@Composable
fun AnimalSpeedometer(speedKmh: Float?, modifier: Modifier = Modifier) {
    val speed = (speedKmh ?: 0f).coerceIn(0f, 180f)
    val tickColor = bordoText()
    Box(
        modifier
            .width(252.dp)
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bordoPanel())
            .border(1.dp, bordoBorder(), RoundedCornerShape(16.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.92f
            val r = size.width * 0.42f
            for (mark in AnimalMarks) {
                val ang = PI - PI * mark.kmh / 180.0
                val inner = Offset(
                    cx + (r * 0.82f * cos(ang)).toFloat(),
                    cy - (r * 0.82f * sin(ang)).toFloat(),
                )
                val outer = Offset(
                    cx + (r * cos(ang)).toFloat(),
                    cy - (r * sin(ang)).toFloat(),
                )
                drawLine(tickColor, inner, outer, 3f)
            }
            val ang = PI - PI * speed / 180.0
            drawLine(
                Color(0xFFFFAA28),
                Offset(cx, cy),
                Offset(
                    cx + (r * 0.72f * cos(ang)).toFloat(),
                    cy - (r * 0.72f * sin(ang)).toFloat(),
                ),
                7f,
            )
            drawCircle(Color(0xFFFFAA28), 9f, Offset(cx, cy))
        }
        // Animais ao redor da escala.
        for (mark in AnimalMarks) {
            val ang = PI - PI * mark.kmh / 180.0
            val x = 126 + (112 * cos(ang)).toFloat()
            val y = 138 - (112 * sin(ang)).toFloat()
            FiestaText(
                mark.name,
                size = 10.sp,
                color = Color(0xFFFFD978),
                bold = true,
                modifier = Modifier.offset(x = (x - 24).dp, y = (y - 8).dp),
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FiestaText(
                speedKmh?.roundToInt()?.toString() ?: "—",
                size = 34.sp,
                color = bordoText(),
                bold = true,
            )
            FiestaText("km/h", size = 13.sp, color = Color(0xFF8FD0FF), bold = true)
        }
    }
}

/**
 * Minimapa neon circular, só na vista do carro em movimento: mapa vivo
 * real do LiteDash (GPS + teselas) recortado em círculo, no estilo da
 * referência do Abraão (20/12/2026, PopkaMaps): fundo bem escuro, ruas
 * finas azuis, rota verde brilhante quando há guia interna ativa, seta
 * branca grande heading-up — via [FiestaLiveMapCircle]. Próxima curva no
 * topo só com navegação ativa (instrução do Maps/Waze ou da guia
 * interna); sem navegação, modo Livre, sem fingir rota. Velocidade embaixo.
 */
@Composable
fun FiestaCircularMinimap(d: Dependencies, speedKmh: Float?, modifier: Modifier = Modifier, tileId: String? = null) {
    Box(
        modifier
            .fillMaxSize()
            .clip(CircleShape)
            .border(2.dp, Color(0xFF1E4D33), CircleShape),
    ) {
        FiestaLiveMapCircle(d, tileId, Modifier.fillMaxSize())
        val instruction = d.navigation.instruction
        val turn = instruction?.let { listOf(it.title, it.text).filter { t -> t.isNotBlank() }.joinToString(" · ") }
            ?.takeIf { it.isNotBlank() }
        if (turn != null) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE605070A))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                FiestaText(turn, size = 11.sp, color = Color.White, bold = true, maxLines = 1)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xE605070A))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            FiestaText(
                (speedKmh?.roundToInt()?.toString() ?: "—") + " km/h",
                size = 11.sp,
                color = Color.White,
                bold = true,
                maxLines = 1,
            )
        }
    }
}

/** Widget de música: capa, título/artista, progresso e pular/pausar. */
@Composable
fun FiestaMusicWidget(d: Dependencies, modifier: Modifier = Modifier) {
    val song = d.music.song
    Column(
        modifier
            .width(254.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bordoPanel())
            .border(1.dp, bordoBorder(), RoundedCornerShape(16.dp))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(LocalColors.current.surfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                val art = song?.artwork
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = "Capa do álbum",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FiestaText("♪", size = 26.sp, color = Color(0xFF35D0FF), bold = true)
                }
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                FiestaText(
                    song?.title ?: "Nada tocando",
                    size = 15.sp,
                    color = bordoText(),
                    bold = true,
                    maxLines = 1,
                )
                FiestaText(
                    song?.artist?.takeIf { it.isNotBlank() } ?: (song?.app ?: "Toque para abrir a música"),
                    size = 12.sp,
                    color = bordoMuted(),
                    maxLines = 1,
                )
                val duration = song?.durationMs ?: 0L
                val pos = song?.currentPosition() ?: 0L
                val frac = if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(LocalColors.current.line),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .background(Color(0xFF35D0FF)),
                    )
                }
            }
        }
        Row(
            Modifier.padding(top = 8.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MusicButton("|◀", Modifier.weight(1f)) { d.music.previous() }
            MusicButton(if (song?.playing == true) "||" else "▶", Modifier.weight(1f)) { d.music.toggle() }
            MusicButton("▶|", Modifier.weight(1f)) { d.music.next() }
        }
    }
}

@Composable
private fun MusicButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LocalColors.current.surfaceHigh)
            .border(1.dp, Color(0xFF35D0FF), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FiestaText(label, size = 17.sp, color = bordoText(), bold = true)
    }
}
