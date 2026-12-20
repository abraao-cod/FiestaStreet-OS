package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
 * pequeno, decisão do Abraão em 19/12/2026): só a pastilha de temperatura
 * do arrefecimento no canto superior direito e o alerta acima de 110 °C.
 * Os elementos do computador de bordo são peças nativas da grade
 * (ver FiestaTiles.kt); aqui só pastilha, alerta de arrefecimento e
 * alerta Ligue o farol.
 *
 * Sem dado do OBD, a pastilha mostra "— °C" e nunca inventa valor. O OBD é
 * o do próprio LiteDash ([rememberObd]): mesma conexão ELM327.
 */
@Composable
fun FiestaOverlay(
    d: Dependencies,
    onOpenObd: () -> Unit,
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
        val pillColor = when {
            temp == null -> Color(0xE62A3442)
            temp > FiestaConfig.COOLANT_ALERT_C -> Color(0xE6D32F2F)
            temp >= FiestaConfig.COOLANT_WARN_C -> Color(0xE6B26A00)
            else -> Color(0xE61E5E3A)
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                // Abaixo da barra superior (64 dp) e fora da barra lateral
                // direita, em qualquer tema: nunca cortada nem escondida.
                .padding(top = 72.dp, end = if (d.prefs.barPosition == BarPosition.RIGHT) 92.dp else 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(pillColor)
                .clickable(onClick = onOpenObd)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            FiestaText(
                "Arrefecimento " + (temp?.toString() ?: "—") + " °C",
                size = 16.sp,
                color = Color.White,
                bold = true,
            )
        }

        if (alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = if (d.prefs.barPosition == BarPosition.RIGHT) 92.dp else 12.dp, top = 116.dp)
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
