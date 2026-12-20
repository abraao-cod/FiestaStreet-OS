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
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.rememberObd

/**
 * Ajuste pequeno sobre o LiteDash original (decisão do Abraão em 19/12/2026:
 * "ajustes pequenos na interface", trazendo todas as funções do LiteDash).
 *
 * NÃO substitui a tela inicial: a home, os widgets, a barra de apps e todos
 * os painéis continuam sendo os do LiteDash. Esta camada só acrescenta, por
 * cima da home original:
 *
 * 1. Uma pastilha pequena no canto superior direito com a temperatura do
 *    arrefecimento (PID 0x05), legível na tela 1024x600. Toque abre a
 *    Oficina/OBD original do LiteDash. Sem dado do OBD, mostra "— °C" e
 *    nunca inventa valor.
 * 2. Acima de 110 °C ([FiestaConfig.COOLANT_ALERT_C]): faixa vermelha no
 *    topo + som + voz do Jarvis em pt-BR, repetindo no máximo a cada
 *    [JarvisVoice.ALERT_REPEAT_INTERVAL_MS]. A faixa tem botão para
 *    silenciar a voz (o aviso visual continua enquanto estiver quente).
 *
 * O OBD é o do próprio LiteDash ([rememberObd]): mesma conexão ELM327,
 * mesmos ajustes, nada duplicado.
 */
@Composable
fun FiestaOverlay(
    d: Dependencies,
    onOpenObd: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }

    // Instala o pacote do Rocam na pasta de carros do LiteDash (uma vez).
    // O normal é já vir instalado pelo patch em LiteDashApp.kt, antes do
    // escaneamento do catálogo; aqui é só rede de segurança. Se nenhum
    // modelo estiver escolhido, pré-seleciona o Rocam (a escolha do
    // usuário em Ajustes → Seu carro sempre vence depois).
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            FiestaCarPackage.installIfNeeded(context)
        }
        if (d.prefs.carModel == null) d.prefs.carModel = FiestaCarPackage.CAR_ID
    }

    // Liga o OBD do LiteDash (se o usuário deixou o automático ligado) e
    // pede só o sinal de temperatura: o barramento só pergunta o que é
    // mostrado, então o custo é um PID a mais na fila do ELM327.
    rememberObd(d)
    val coolant = d.bus.watch(Signal.COOLANT)
    val temp = coolant?.toInt()

    val voiceEngine = remember { JarvisVoiceEngine(context) }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.shutdown() }
    }

    val alertActive = temp != null && temp >= FiestaConfig.COOLANT_ALERT_C
    var alertMuted by remember { mutableStateOf(false) }
    var lastSpokenAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alertActive) {
        if (!alertActive) alertMuted = false
    }
    LaunchedEffect(temp) {
        if (temp != null && temp >= FiestaConfig.COOLANT_ALERT_C && !alertMuted) {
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

    val chipColor = when {
        temp == null -> Color(0xCC1A1D20)
        temp >= FiestaConfig.COOLANT_ALERT_C -> Color(0xFFD32F2F)
        temp >= FiestaConfig.COOLANT_WARN_C -> Color(0xFFEF8A00)
        else -> Color(0xCC1A1D20)
    }

    Box(Modifier.fillMaxSize()) {
        // Sem bloco de carro nosso na home (decisão do Abraão no vídeo de
        // 19/12/2026): o Rocam vive no modelo nativo do LiteDash,
        // selecionável em Ajustes → Seu carro e de costas na vista da
        // via, com farol/freio de FiestaRoadLights. Aqui fica só a
        // pastilha de arrefecimento e o alerta.

        // Pastilha de temperatura (canto superior direito, sobre a home).
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 12.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(chipColor)
                .clickable(onClick = onOpenObd)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            FiestaText(
                text = "Arrefecimento " + (temp?.toString() ?: "—") + " °C",
                size = 16.sp,
                color = Color.White,
                bold = true,
            )
        }

        // Faixa de alerta, só acima do limite.
        if (alertActive) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 52.dp)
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
