package com.fiestastreetos.fiesta

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberLightsNight
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Modelo do Fiesta Rocam 2014 sedan do Abraão sobre a home: o render
 * real do pacote (carro-rocam/pacote, quadro de repouso giro/03.webp,
 * 3/4 frente esquerda), o mesmo carro que gira no catálogo do LiteDash.
 * Nada de desenho em Canvas: se o render ainda não estiver instalado
 * (primeira abertura, pacote copiando), nenhum carro é desenhado.
 *
 * Farol: usa o detector do próprio LiteDash ([rememberLightsNight]):
 * ele aprende qual ajuste do sistema muda quando o farol liga (sinal
 * ILL que também acende os LEDs dos botões da central) em
 * Ajustes → Aparência → "Quando é noite?" → Luces del auto, e já
 * conhece de fábrica o ILL das centrais NWD. Toque no carro alterna
 * manual: automático → ligado → desligado (fallback se a central não
 * expuser o sinal). O brilho entra sobre o render nas posições do
 * quadro 03 em carro-rocam/pacote/luzes.json (normalizadas 0..1).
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

// Posições normalizadas (0..1) no quadro de repouso giro/03.webp,
// de carro-rocam/pacote/luzes.json. Frente aponta pra esquerda:
// faróis à esquerda, lanterna à direita.
private val HEADLIGHT_SPOTS = listOf(0.18f to 0.53f, 0.09f to 0.55f)
private val TAILLIGHT_SPOTS = listOf(0.91f to 0.52f)

@Composable
fun FiestaCarModel(d: Dependencies, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val detected = rememberLightsNight(d.prefs)
    var mode by remember { mutableStateOf(HeadlightMode.AUTO) }
    val headlights = when (mode) {
        HeadlightMode.ON -> true
        HeadlightMode.OFF -> false
        HeadlightMode.AUTO -> detected == true
    }

    // Render real do pacote instalado (mesma pasta que o LiteDash lê).
    // Na primeira abertura o pacote pode ainda estar copiando, então
    // tenta por alguns segundos; sem arquivo, não desenha carro nenhum.
    val render by produceState<ImageBitmap?>(initialValue = null, context) {
        val file = File(
            context.filesDir,
            "cars/ford-fiesta-rocam-sedan-2014/giro/03.webp",
        )
        repeat(20) {
            val bitmap = withContext(Dispatchers.IO) {
                if (file.isFile) BitmapFactory.decodeFile(file.absolutePath) else null
            }
            if (bitmap != null) {
                value = bitmap.asImageBitmap()
                return@produceState
            }
            delay(500)
        }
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
        // Render 1140x600 (proporção 1.9): 230dp de largura, ~121dp de altura.
        Box(Modifier.size(width = 230.dp, height = 121.dp)) {
            val image = render
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "Fiesta Rocam",
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds,
                )
                if (headlights || braking) {
                    Canvas(Modifier.matchParentSize()) {
                        if (headlights) {
                            for ((x, y) in HEADLIGHT_SPOTS) {
                                val center = Offset(size.width * x, size.height * y)
                                val radius = size.width * 0.09f
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(
                                            Color(0xFFFFE9A8).copy(alpha = 0.85f),
                                            Color(0xFFFFE9A8).copy(alpha = 0.25f),
                                            Color.Transparent,
                                        ),
                                        center = center,
                                        radius = radius,
                                    ),
                                    radius = radius,
                                    center = center,
                                )
                            }
                        }
                        if (braking) {
                            for ((x, y) in TAILLIGHT_SPOTS) {
                                val center = Offset(size.width * x, size.height * y)
                                val radius = size.width * 0.08f
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(
                                            Color(0xFFFF2A1A).copy(alpha = 0.85f),
                                            Color(0xFFFF2A1A).copy(alpha = 0.30f),
                                            Color.Transparent,
                                        ),
                                        center = center,
                                        radius = radius,
                                    ),
                                    radius = radius,
                                    center = center,
                                )
                            }
                        }
                    }
                }
            }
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
