package com.fiestastreetos.fiesta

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberLightsNight
import kotlinx.coroutines.delay

/**
 * Luzes do Fiesta Rocam sobre o modelo NATIVO do LiteDash.
 *
 * Decisão do Abraão (vídeo de 19/12/2026): nada de bloco estático nosso
 * na home ("não é um papel de parede"). O carro vive onde o LiteDash já
 * o mostra: selecionável em Ajustes → Seu carro → Modelos (pacote
 * instalado por [FiestaCarPackage] antes do escaneamento do catálogo,
 * ver patch em LiteDashApp.kt no scripts/apply-fiesta.py) e de costas
 * na vista da via (Road.kt), que já movimenta a estrada com a
 * velocidade usando o quadro traseiro do pacote (giro/06.webp,
 * REAR_TURN = 0.75 × 8 quadros).
 *
 * Esta camada só acrescenta, sobre esse quadro traseiro:
 * - luz de freio acendendo nas lanternas quando a velocidade cai
 *   rápido (derivada de Signal.SPEED, como o CarWebGuru; não há PID
 *   OBD padrão de pedal);
 * - farol clareando a estrada à frente enquanto o farol real estiver
 *   aceso, pelo detector do próprio LiteDash ([rememberLightsNight]:
 *   sinal ILL aprendido em Ajustes → Aparência → "Quando é noite?" →
 *   Luces del auto, ou o ILL de fábrica das centrais NWD). Farol real
 *   apagado (ou ainda não aprendido) = sem feixe.
 *
 * Posições das lanternas no quadro traseiro: carro-rocam/pacote/
 * luzes.json, quadro "06".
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

/** Lanternas no quadro traseiro giro/06.webp (normalizado 0..1). */
private val REAR_TAILLIGHTS = listOf(0.35f to 0.58f, 0.65f to 0.58f)

@Composable
fun FiestaRoadLights(d: Dependencies, modifier: Modifier = Modifier) {
    val headlights = rememberLightsNight(d.prefs) == true
    val braking = rememberBraking(d)
    if (!headlights && !braking) return

    Canvas(modifier.fillMaxSize()) {
        if (headlights) {
            // Feixe clareando a via à frente: sai das laterais dianteiras
            // do carro (atrás da traseira que vemos) e abre pro horizonte.
            val beam = Path().apply {
                moveTo(size.width * 0.30f, size.height * 0.52f)
                lineTo(size.width * 0.70f, size.height * 0.52f)
                lineTo(size.width * 0.92f, -size.height * 0.55f)
                lineTo(size.width * 0.08f, -size.height * 0.55f)
                close()
            }
            drawPath(
                beam,
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xFFFFE9A8).copy(alpha = 0.30f)),
                    startY = -size.height * 0.55f,
                    endY = size.height * 0.52f,
                ),
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFE9A8).copy(alpha = 0.35f), Color.Transparent),
                    Offset(size.width * 0.5f, size.height * 0.30f),
                    size.width * 0.42f,
                ),
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.30f),
            )
        }
        if (braking) {
            for ((x, y) in REAR_TAILLIGHTS) {
                val center = Offset(size.width * x, size.height * y)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF2A1A).copy(alpha = 0.85f), Color.Transparent),
                        center,
                        size.width * 0.09f,
                    ),
                    radius = size.width * 0.09f,
                    center = center,
                )
                drawCircle(Color(0xFFFF2A1A), size.width * 0.022f, center)
            }
        }
    }
}

/** Freando agora, pela derivada da velocidade (limiares em [BrakeLight]). */
@Composable
private fun rememberBraking(d: Dependencies): Boolean {
    val speed = d.bus.watch(Signal.SPEED)
    var braking by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<Pair<Long, Float>>>(emptyList()) }
    LaunchedEffect(speed) {
        val now = System.currentTimeMillis()
        val v = speed ?: return@LaunchedEffect
        samples = (samples + (now to v)).filter { now - it.first <= BrakeLight.WINDOW_MS }
        val peak = samples.maxOfOrNull { it.second } ?: v
        if (!braking && v >= BrakeLight.MIN_SPEED_KMH && peak - v >= BrakeLight.DROP_KMH) {
            braking = true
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
    return braking
}
