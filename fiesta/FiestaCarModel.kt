package com.fiestastreetos.fiesta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberLightsNight
import kotlinx.coroutines.delay

/**
 * Modelo do Fiesta Rocam 2014 sedan do Abraão, desenhado em Canvas (arte
 * própria, sem copiar o CarWebGuru nem o catálogo do LiteDash).
 *
 * Por que perfil lateral: é o único ângulo que mostra farol (frente, à
 * direita) E lanterna de freio (traseira, à esquerda) ao mesmo tempo.
 * O catálogo 3D do LiteDash é feito de renders WebP em pacotes baixados
 * (giro 360°); gerar um pacote Rocam equivalente exigiria renderizar o
 * carro em dezenas de ângulos, então este modelo entra como camada
 * pequena sobre a home original, sem substituir o carro do catálogo.
 *
 * Farol: usa o detector do próprio LiteDash ([rememberLightsNight]):
 * ele aprende qual ajuste do sistema muda quando o farol liga (sinal
 * ILL que também acende os LEDs dos botões da central) em
 * Ajustes → Aparência → "Quando é noite?" → Luces del auto, e já
 * conhece de fábrica o ILL das centrais NWD. Toque no carro alterna
 * manual: automático → ligado → desligado (fallback se a central não
 * expuser o sinal).
 *
 * Freio: não há PID OBD padrão de pedal. Como o CarWebGuru, usa a
 * derivada da velocidade (Signal.SPEED, OBD PID 0x0D ou GPS, o que o
 * LiteDash já lê): acende quando a velocidade cai rápido e apaga com
 * histerese pra não piscar. Limiares em [BrakeLight]; calibrar no
 * teste do carro (docs/TESTES-NO-CARRO.md).
 */
object BrakeLight {
    /** Queda mínima (km/h) dentro da janela pra considerar freada. */
    const val DROP_KMH = 3f
    /** Janela de observação da queda (ms). */
    const val WINDOW_MS = 1500L
    /** Abaixo disso não acende (manobra/parado). */
    const val MIN_SPEED_KMH = 8f
    /** Tempo mínimo aceso depois de acender (ms), anti-piscada. */
    const val HOLD_MS = 900L
}

private enum class HeadlightMode { AUTO, ON, OFF }

@Composable
fun FiestaCarModel(d: Dependencies, modifier: Modifier = Modifier) {
    val detected = rememberLightsNight(d.prefs)
    var mode by remember { mutableStateOf(HeadlightMode.AUTO) }
    val headlights = when (mode) {
        HeadlightMode.ON -> true
        HeadlightMode.OFF -> false
        HeadlightMode.AUTO -> detected == true
    }

    // Luz de freio pela derivada da velocidade.
    val speed = d.bus.watch(Signal.SPEED)
    var braking by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<Pair<Long, Float>>>(emptyList()) }
    var litAt by remember { mutableStateOf(0L) }
    LaunchedEffect(speed) {
        val now = System.currentTimeMillis()
        val v = speed ?: return@LaunchedEffect
        samples = (samples + (now to v)).filter { now - it.first <= BrakeLight.WINDOW_MS }
        val peak = samples.maxOfOrNull { it.second } ?: v
        if (!braking && v >= BrakeLight.MIN_SPEED_KMH && peak - v >= BrakeLight.DROP_KMH) {
            braking = true
            litAt = now
        }
    }
    LaunchedEffect(braking) {
        if (braking) {
            delay(BrakeLight.HOLD_MS)
            // Só apaga se a velocidade parou de cair rápido.
            val now = System.currentTimeMillis()
            val recent = samples.filter { now - it.first <= BrakeLight.WINDOW_MS }
            val peak = recent.maxOfOrNull { it.second } ?: 0f
            val v = speed ?: 0f
            if (peak - v < BrakeLight.DROP_KMH / 2) braking = false
        }
    }

    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x9914181C))
            .clickable {
                mode = when (mode) {
                    HeadlightMode.AUTO -> HeadlightMode.ON
                    HeadlightMode.ON -> HeadlightMode.OFF
                    HeadlightMode.OFF -> HeadlightMode.AUTO
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(width = 230.dp, height = 92.dp)) {
            drawRocam(headlights, braking)
        }
        FiestaText(
            text = when (mode) {
                HeadlightMode.AUTO ->
                    if (detected == null) "Fiesta Rocam · farol: toque p/ testar (aprender em Ajustes)"
                    else "Fiesta Rocam · farol " + if (headlights) "ligado" else "desligado"
                HeadlightMode.ON -> "Fiesta Rocam · farol manual ligado"
                HeadlightMode.OFF -> "Fiesta Rocam · farol manual desligado"
            },
            size = 11.sp,
            color = Color(0xFFB9C2CC),
        )
    }
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

// Silhueta do Fiesta Rocam sedan (perfil, frente à direita), caixa 460x184.
// Traços próprios: teto alto e curto, porta-malas marcado, farol grande
// varrido pra trás e lanterna alta na coluna — assinatura do Rocam.
private object Rocam {
    val body = path(
        "M18 138 C15 118 22 100 40 94 L96 88 C116 58 148 38 196 34 " +
            "C244 30 292 40 320 60 L384 80 C422 88 446 100 448 116 " +
            "C449 130 442 140 428 143 L404 145 A40 40 0 1 0 324 145 " +
            "L146 145 A40 40 0 1 0 66 145 L34 144 C24 143 19 142 18 138 Z",
    )
    val glass = path(
        "M124 86 C142 60 168 46 202 43 C240 40 280 48 304 64 L316 76 " +
            "C262 82 182 86 124 86 Z",
    )
    val wheels = listOf(106f, 364f)
    const val WHEEL_Y = 145f
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRocam(
    headlights: Boolean,
    braking: Boolean,
) {
    val s = size.width / 460f
    withTransformScale(s) {
        // Feixe do farol (atrás do carro, saindo pra direita).
        if (headlights) {
            val beam = Path().apply {
                moveTo(438f, 104f)
                lineTo(460f, 92f)
                lineTo(460f, 132f)
                lineTo(438f, 118f)
                close()
            }
            drawPath(
                beam,
                Brush.horizontalGradient(
                    listOf(Color(0xFFFFE9A8).copy(alpha = 0.55f), Color.Transparent),
                    startX = 438f, endX = 460f,
                ),
            )
            drawCircle(Color(0xFFFFE9A8).copy(alpha = 0.35f), 26f, Offset(436f, 108f))
        }
        // Brilho do freio (atrás, saindo pra esquerda).
        if (braking) {
            drawCircle(Color(0xFFFF2A1A).copy(alpha = 0.40f), 30f, Offset(24f, 104f))
        }

        // Sombra no chão.
        drawOval(
            Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(20f, 168f),
            size = androidx.compose.ui.geometry.Size(420f, 14f),
        )
        // Carroceria prata.
        drawPath(Rocam.body, Color(0xFFC9CED4))
        drawPath(
            Rocam.body,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.35f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.28f),
                ),
                startY = 32f, endY = 150f,
            ),
        )
        drawPath(Rocam.body, Color.White.copy(alpha = 0.18f), style = Stroke(1.2f))
        // Vidros.
        drawPath(Rocam.glass, Color(0xFF14181D))
        drawPath(Rocam.glass, Color.White.copy(alpha = 0.10f), style = Stroke(1f))
        // Linha da porta e maçanetas (detalhe mínimo, legível de longe).
        drawLine(Color.Black.copy(alpha = 0.25f), Offset(214f, 86f), Offset(214f, 140f), 1.4f)
        drawLine(Color.Black.copy(alpha = 0.25f), Offset(300f, 84f), Offset(300f, 140f), 1.4f)

        // Farol grande varrido (assinatura do Rocam).
        val headlamp = path("M398 92 C420 96 438 104 442 112 C430 118 408 116 396 108 Z")
        drawPath(
            headlamp,
            if (headlights) Color(0xFFFFF3C4) else Color(0xFFD8DEE6),
        )
        drawPath(headlamp, Color.Black.copy(alpha = 0.30f), style = Stroke(1.2f))

        // Lanterna traseira alta.
        val taillight = path("M22 96 C34 94 44 98 46 106 C40 114 28 116 21 112 Z")
        drawPath(
            taillight,
            if (braking) Color(0xFFFF2A1A) else Color(0xFF8E1420),
        )
        drawPath(taillight, Color.Black.copy(alpha = 0.30f), style = Stroke(1.2f))

        // Rodas.
        for (cx in Rocam.wheels) {
            val c = Offset(cx, Rocam.WHEEL_Y)
            drawCircle(Color(0xFF14181D), 38f, c)
            drawCircle(Color(0xFF2A2E34), 34f, c)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFEEF0F2), Color(0xFF9AA2AB)),
                    Offset(cx - 6f, Rocam.WHEEL_Y - 8f), 44f,
                ),
                22f, c,
            )
            drawCircle(Color(0xFF5A626C), 6f, c)
        }
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.withTransformScale(
    s: Float,
    block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit,
) {
    withTransform({ scale(s, s, pivot = Offset.Zero) }) { block() }
}
