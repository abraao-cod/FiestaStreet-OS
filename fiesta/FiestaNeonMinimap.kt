package com.fiestastreetos.fiesta

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.Driving
import com.irvingguerra.litedash.FiestaNeonMap
import com.irvingguerra.litedash.KeepTripRunning
import com.irvingguerra.litedash.MapWaiting
import com.irvingguerra.litedash.core.ui.Card
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.distanceLabel
import com.irvingguerra.litedash.feature.map.NeonRoute
import com.irvingguerra.litedash.youBearing
import kotlin.math.cos
import kotlin.math.sin

/** Cores da rota (Ajustes → Fiesta): a linha do minimapa e a do asfalto. */
enum class NeonColor(val label: String, val argb: Long) {
    GREEN("Verde", 0xFF22E06C),
    BLUE("Azul", 0xFF299EFF),
    ORANGE("Laranja", 0xFFFF851A),
    PINK("Rosa", 0xFFFF389E),
    WHITE("Branca", 0xFFFFFFFF),
    ;

    val color: Color get() = Color(argb)
}

private val RING = Color(0xFF030406)

/**
 * Peça Minimapa neon: o mapa vivo do LiteDash inclinado, a rota interna em
 * neon, anel com bússola e a distância que falta. Sem rota, só as ruas; sem
 * GPS, o aviso do próprio LiteDash. Maps e Waze pelo Zlink não informam a
 * rota ao launcher, e aqui não se inventa. Um toque troca entre o modelo com
 * anel e o transparente ([GlassMinimap]).
 */
@Composable
fun FiestaNeonMinimapTile(d: Dependencies, tileId: String) {
    // Pede o GPS mesmo antes da primeira posição.
    KeepTripRunning(d.trip)
    val neon = FiestaCarLook.neonColor
    val arrows = FiestaCarLook.neonArrows
    val session = Driving.session
    val state = session?.state?.takeIf { !it.offRoute && !it.arrived }
    val context = LocalContext.current
    val swap = { FiestaCarLook.setNeonGlass(FiestaPrefs(context), !FiestaCarLook.neonGlass) }
    if (FiestaCarLook.neonGlass) return GlassMinimap(d, tileId, neon, state?.let { distanceLabel(it.leftM / 1000, d.prefs.units.miles) }, swap)
    Card(Modifier.fillMaxSize(), onClick = swap) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val ring = (side.value * 0.075f).coerceIn(9f, 26f).dp
            Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                Box(Modifier.size(side - ring).clip(CircleShape).background(Color(0xFF05070A)), contentAlignment = Alignment.Center) {
                    if (d.trip.position == null) MapWaiting(d.trip, Modifier.fillMaxSize().padding(ring))
                    else FiestaNeonMap(d, tileId, NeonRoute(neon.argb.toInt(), arrows), Modifier.fillMaxSize())
                }
                val heading = if (session != null) youBearing(d, session, session.state) else d.trip.bearing
                Compass(heading, neon.color, ring.value, Modifier.fillMaxSize())
                // Exigência da licença dos dados do mapa.
                FiestaText(
                    "© OpenMapTiles\n© OpenStreetMap", size = 7.sp, color = Color(0x99FFFFFF), align = TextAlign.Center, maxLines = 2,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = ring + 4.dp),
                )
                if (state != null) Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(10.dp))
                        .background(RING)
                        .border(1.dp, Color(0x73FFFFFF), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.location, Color.White, 13.dp)
                    FiestaText(distanceLabel(state.leftM / 1000, d.prefs.units.miles), size = 14.sp, color = Color.White, bold = true, maxLines = 1)
                }
            }
        }
    }
}

/**
 * O modelo transparente: só as ruas, a rota fina e a seta do carro, sem
 * cartão nem fundo, para ficar por cima da peça Estrada. As bordas somem
 * na largura escolhida em Ajustes → Fiesta.
 */
@Composable
private fun GlassMinimap(d: Dependencies, tileId: String, neon: NeonColor, left: String?, onTap: () -> Unit) {
    // Sem o brilho do toque, que pintaria o retângulo inteiro.
    val touch = remember { MutableInteractionSource() }
    val fade = FiestaCarLook.neonFade / 100f
    val sides = remember(fade) { Brush.horizontalGradient(*edges(fade.coerceAtLeast(0.01f))) }
    val foot = remember(fade) { Brush.verticalGradient(*edges(fade.coerceAtLeast(0.01f))) }
    Box(Modifier.fillMaxSize().clickable(interactionSource = touch, indication = null, onClick = onTap)) {
        if (d.trip.position == null) MapWaiting(
            d.trip,
            Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(Color(0xB305070A)).padding(12.dp),
        ) else FiestaNeonMap(
            d, tileId, NeonRoute(neon.argb.toInt(), arrows = false, glass = true),
            Modifier.fillMaxSize()
                // Camada própria: a máscara apaga só o mapa, nunca o que está atrás.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (fade > 0f) {
                        drawRect(sides, blendMode = BlendMode.DstIn)
                        drawRect(foot, blendMode = BlendMode.DstIn)
                    }
                },
        )
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (left != null) ShadowText(left, 17.sp, Color.White, FontWeight.Bold)
            // Exigência da licença dos dados do mapa.
            ShadowText("© OpenMapTiles © OpenStreetMap", 7.sp, Color(0xCCFFFFFF), FontWeight.Normal)
        }
    }
}

@Composable
private fun ShadowText(text: String, size: TextUnit, color: Color, weight: FontWeight) = BasicText(
    text,
    style = TextStyle(color = color, fontSize = size, fontWeight = weight, shadow = Shadow(Color.Black, Offset(0f, 1f), 5f)),
    maxLines = 1,
)

/** O degradê das bordas: [wide] = quanto de cada lado ele ocupa. */
private fun edges(wide: Float) = arrayOf(0f to Color.Transparent, wide to Color.Black, 1f - wide to Color.Black, 1f to Color.Transparent)

/** Guarda o rumo acumulado: de 350° para 10° o anel gira 20°, não volta 340°. */
private class Swing {
    private var last = Float.NaN
    fun to(heading: Float?): Float {
        val h = heading ?: return if (last.isNaN()) 0f else last
        last = if (last.isNaN()) h else last + ((h - last) % 360f + 540f) % 360f - 180f
        return last
    }
}

@Composable
private fun Compass(heading: Float?, accent: Color, ringDp: Float, modifier: Modifier) {
    val turn = remember { Swing() }
    val shown by animateFloatAsState(turn.to(heading), tween(600))
    val letters = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
    }
    val alive = heading != null
    Canvas(modifier) { drawCompass(shown, accent, ringDp * density, letters, alive) }
}

/** O anel com a bússola; sem rumo ([alive] falso) fica apagado. */
internal fun DrawScope.drawCompass(heading: Float, accent: Color, ring: Float, letters: Paint, alive: Boolean) {
    val r = size.width / 2
    val mid = Offset(r, r)
    val u = ring / 34f
    drawCircle(RING, r - ring / 2, mid, style = Stroke(ring))
    drawCircle(Color.White.copy(alpha = 0.22f), r - u, mid, style = Stroke(1.5f * u))
    // O contorno de dentro acende na cor da rota.
    for ((wide, a) in EDGE) drawCircle(accent.copy(alpha = a), r - ring, mid, style = Stroke(wide * u))
    val mark = Color.White.copy(alpha = if (alive) 0.75f else 0.25f)
    letters.textSize = 21f * u
    letters.alpha = if (alive) 255 else 90
    for (deg in 0 until 360 step 10) {
        val a = Math.toRadians((deg - heading).toDouble())
        val x = sin(a).toFloat()
        val y = -cos(a).toFloat()
        if (deg % 90 == 0) {
            val at = r - ring / 2
            drawIntoCanvas { it.nativeCanvas.drawText(NAMES[deg / 90], r + x * at, r + y * at + 7.5f * u, letters) }
            continue
        }
        val out = r - 6 * u
        val into = out - (if (deg % 30 == 0) 15 else 8) * u
        drawLine(mark, Offset(r + x * out, r + y * out), Offset(r + x * into, r + y * into), 2.4f * u)
    }
    // O bico fixo no alto: para onde o carro aponta.
    val top = ring + 5 * u
    drawPath(
        Path().apply {
            moveTo(r - 9 * u, top)
            lineTo(r + 9 * u, top)
            lineTo(r, top + 15 * u)
            close()
        },
        Color.White,
    )
}

private val EDGE = listOf(12f to 0.05f, 9f to 0.07f, 6f to 0.10f, 4f to 0.14f, 2f to 0.9f)
private val NAMES = listOf("N", "L", "S", "O")
