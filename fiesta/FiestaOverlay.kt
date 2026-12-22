package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.BarPosition
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Camada do FiestaStreet-OS sobre a home original do LiteDash (ajuste
 * pequeno, decisão do Abraão em 19/12/2026): só os alertas — arrefecimento
 * acima de 110 °C (banner + som/voz) e Ligue o farol. A pastilha fixa de
 * temperatura que ficava no canto superior direito foi removida a pedido
 * do Abraão em 20/12/2026 (aparecia cortada e fora do padrão do sistema);
 * a temperatura continua nas peças ajustáveis (Indicadores, Medidores,
 * Alertas — ver FiestaTiles.kt e FiestaBiblioteca2Tiles.kt).
 *
 * Sem dado do OBD, nenhum valor é inventado e nenhum alerta dispara. O OBD
 * é o do próprio LiteDash ([rememberObd]): mesma conexão ELM327.
 */
@Composable
fun FiestaOverlay(
    d: Dependencies,
    // Mantido na assinatura porque o apply-fiesta.py chama com este
    // parâmetro; era o toque da pastilha removida.
    @Suppress("UNUSED_PARAMETER") onOpenObd: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            FiestaCarPackage.installIfNeeded(context)
        }
        if (d.prefs.carModel == null) d.prefs.carModel = FiestaCarPackage.CAR_ID
    }

    rememberObd(d)
    rememberFiestaSimulation(d)
    val coolant = d.bus.watch(Signal.COOLANT)
    val temp = coolant?.toInt()

    val voiceEngine = remember { JarvisVoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.shutdown() }
    }

    val alertActive = temp != null && temp > FiestaConfig.COOLANT_ALERT_C
    var alertMuted by remember { mutableStateOf(false) }
    var lastSpokenAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alertActive) {
        if (!alertActive) alertMuted = false
    }
    LaunchedEffect(temp) {
        if (temp != null && temp > FiestaConfig.COOLANT_ALERT_C && !alertMuted) {
            voiceEngine.beep()
            if (prefs.voiceAlerts) {
                val now = System.currentTimeMillis()
                if (now - lastSpokenAt >= JarvisVoice.ALERT_REPEAT_INTERVAL_MS) {
                    lastSpokenAt = now
                    voiceEngine.speak(
                        "Atenção: temperatura do arrefecimento em $temp graus, acima de " +
                            "${FiestaConfig.COOLANT_ALERT_C}. Encosta e deixa esfriar!",
                    )
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.TopCenter)) { FiestaHeadlightAlert(d) }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 40.dp),
        ) { FiestaSimulationBanner() }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = if (d.prefs.barPosition == BarPosition.RIGHT) 92.dp else 12.dp, bottom = 12.dp),
        ) { FiestaSimulationButton() }

        // Sem chip fixo permanente: o banner só aparece com o alerta
        // ativo (acima de 110 °C), junto do som/voz.
        if (alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    // Abaixo da barra superior (64 dp); sem a pastilha,
                    // não precisa mais desviar dela.
                    .padding(start = 12.dp, end = if (d.prefs.barPosition == BarPosition.RIGHT) 92.dp else 12.dp, top = 72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFD32F2F))
                    .padding(12.dp),
            ) {
                Column {
                    FiestaText(
                        "ALERTA: arrefecimento em $temp °C — encoste e deixe o motor esfriar!",
                        size = 16.sp,
                        color = Color.White,
                        bold = true,
                    )
                    Row(Modifier.padding(top = 6.dp)) {
                        FiestaButton(
                            "Entendido (silenciar voz)",
                            { alertMuted = true },
                            Modifier,
                        )
                    }
                }
            }
        }
    }
}
