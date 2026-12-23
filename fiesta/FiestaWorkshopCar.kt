package com.fiestastreetos.fiesta

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.feature.car.CarPackage
import com.irvingguerra.litedash.feature.car.CarTurntable
import com.irvingguerra.litedash.feature.obd.Zone
import java.io.File
import kotlinx.coroutines.delay

/**
 * O carro da Oficina: o modelo escolhido, girando com o dedo, sempre com
 * faróis e lanternas acesos. Com [hazard] os quatro piscas piscam juntos.
 * [marks] são as peças em destaque, com a cor de cada uma.
 *
 * O Rocam tem imagens próprias vistas do alto, em 24 posições (pasta alto/ do
 * pacote; posições das luzes em [TOP_POINTS]). Os outros giram com as
 * imagens que já trazem, e as luzes saem de onde as rodas pisam; sem esse
 * dado, o carro aparece sem luzes, para não acender no lugar errado.
 */
@Composable
internal fun FiestaWorkshopCar(
    d: Dependencies,
    p: CarPackage,
    hazard: Boolean,
    marks: List<Pair<Zone, Color>>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val top = remember(p) { p.id == FiestaCarPackage.CAR_ID && hasTopFrames(context) }
    // As posições das rodas são um arquivo pequeno, que o LiteDash baixa uma vez.
    if (!top) LaunchedEffect(p) { d.cars.fetchWheels(p) }
    var angle by remember(p) { mutableStateOf<Float?>(null) }
    // Meio segundo aceso, meio apagado; sem falha nada roda.
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(hazard) {
        lit = hazard
        while (hazard) {
            delay(BLINK_MS)
            lit = !lit
        }
    }
    val blink = animateFloatAsState(if (hazard && lit) 1f else 0f, tween(120), label = "piscaAlerta")
    CarTurntable(
        d.cars, p, d.prefs.carPaint, modifier, angle, { angle = it },
        lights = { frame ->
            val wheels = p.wheels
            val plate = if (top) FiestaCarLook.plate else ""
            Canvas(Modifier.fillMaxSize()) {
                val area: Size
                val origin: Offset
                val points: CarPoints?
                if (top) {
                    val w = minOf(size.width, size.height / TOP_RATIO)
                    area = Size(w, w * TOP_RATIO)
                    origin = Offset((size.width - area.width) / 2, (size.height - area.height) / 2)
                    points = TOP_POINTS[frame.mod(TOP_POINTS.size)]
                    val corners = TOP_PLATES[frame.mod(TOP_PLATES.size)]
                    if (plate.isNotEmpty() && corners.size == 8) drawPlate(
                        plate,
                        List(4) { Offset(origin.x + corners[it * 2] * area.width, origin.y + corners[it * 2 + 1] * area.height) },
                        0.8f,
                    )
                } else {
                    // Já vem na medida da peça.
                    area = Size(1f, 1f)
                    origin = Offset.Zero
                    points = wheels?.spots(if (p.high) frame else frame * 2, size)?.let { s -> pointsFromWheels(s.points.map { it.x to it.y }) }
                }
                if (points != null) drawCarLights(points, origin, area, blink.value, marks)
            }
        },
        view = if (top) TOP_NAMES else null,
    )
}

private fun DrawScope.drawCarLights(points: CarPoints, origin: Offset, area: Size, blink: Float, marks: List<Pair<Zone, Color>>) {
    fun at(q: CarPoint) = Offset(origin.x + q.x * area.width, origin.y + q.y * area.height)
    val unit = minOf(size.width, size.height * 1.5f)
    for ((zone, color) in marks) {
        val q = points.zones.getOrNull(zone.ordinal) ?: continue
        val alpha = if (q.visible) 1f else 0.5f
        val radius = unit * 0.07f
        val center = at(q)
        val box = Size(radius * 2, radius * 1.24f)
        val corner = Offset(center.x - box.width / 2, center.y - box.height / 2)
        drawOval(color.copy(alpha = 0.22f * alpha), corner, box)
        drawOval(color.copy(alpha = alpha), corner, box, style = Stroke(2.5.dp.toPx()))
    }
    for (q in points.headlights) if (q.visible) glow(at(q), unit * 0.075f, Color(0xFFFFF1D0), 0.75f)
    for (q in points.taillights) if (q.visible) glow(at(q), unit * 0.06f, Color(0xFFFF2A20), 0.7f)
    if (blink > 0.01f) for (q in points.blinkers) if (q.visible) glow(at(q), unit * 0.085f, Color(0xFFFFA01E), blink)
}

/** Um brilho: miolo forte e halo que some na borda. */
private fun DrawScope.glow(center: Offset, radius: Float, color: Color, alpha: Float) = drawCircle(
    Brush.radialGradient(
        0f to color.copy(alpha = alpha),
        0.22f to color.copy(alpha = alpha * 0.72f),
        0.5f to color.copy(alpha = alpha * 0.2f),
        1f to Color.Transparent,
        center = center,
        radius = radius,
    ),
    radius,
    center,
)

private const val BLINK_MS = 480L

/** Nomes dentro do pacote, sem extensão, na ordem do giro. */
private val TOP_NAMES = List(24) { "alto/%02d".format(it) }

/** A última imagem é copiada por último: se está lá, estão todas. */
private fun hasTopFrames(context: Context) =
    File(context.filesDir, "cars/${FiestaCarPackage.CAR_ID}/${TOP_NAMES.last()}.webp").isFile
