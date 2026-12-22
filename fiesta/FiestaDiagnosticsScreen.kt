package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.feature.obd.EngineReport
import com.irvingguerra.litedash.feature.obd.ObdRepository
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Tela de Diagnóstico: todos os PIDs ao vivo e códigos de falha (DTC).
 *
 * Os PIDs vêm do barramento do carro (o OBD só pergunta o que está sendo
 * mostrado). Os DTCs vêm do último relatório do motor ([ObdRepository.report]).
 * Freeze frame (modo 02 do OBD) ainda não é lido pelo app: a seção diz isso
 * claramente em vez de inventar valores.
 */
@Composable
fun FiestaDiagnosticsScreen(
    car: FiestaCarState,
    obd: ObdRepository?,
) {
    val p = LocalFiestaPalette.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<EngineReport?>(obd?.lastReport) }
    var reading by remember { mutableStateOf(false) }
    var clearMsg by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    // Lê o relatório do motor ao abrir a tela (DTCs, prontidão, VIN, tensão).
    LaunchedEffect(obd) {
        if (obd != null && report == null) {
            reading = true
            report = runCatching { obd.report() }.getOrNull()
            reading = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FiestaText("Diagnóstico", size = 20.sp, bold = true)
            FiestaButton(
                if (reading) "Lendo..." else "Ler novamente",
                {
                    if (obd != null && !reading) {
                        scope.launch {
                            reading = true
                            report = runCatching { obd.report() }.getOrNull()
                            reading = false
                        }
                    }
                },
                Modifier,
                enabled = obd != null && !reading,
            )
        }
        VGap(10.dp)

        // PIDs ao vivo.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Dados ao vivo (OBD)")
            VGap(4.dp)
            PidRow("Temperatura do arrefecimento", car.coolantTempC?.toString(), "°C")
            PidRow("Rotação do motor", car.rpm?.toInt()?.toString(), "rpm")
            PidRow("Velocidade", car.speedKmh?.toInt()?.toString(), "km/h")
            PidRow("Temperatura do ar de admissão", car.intakeTempC?.toString(), "°C")
            PidRow("Posição do acelerador", car.throttlePercent?.toString(), "%")
            PidRow("Carga do motor", car.loadPercent?.toString(), "%")
            PidRow("Tensão do módulo", car.voltage?.let { String.format(Locale("pt", "BR"), "%.1f", it) }, "V")
            PidRow("Nível de combustível", car.fuelPercent?.toString(), "%")
            PidRow("Taxa de consumo", car.fuelRateLh?.let { String.format(Locale("pt", "BR"), "%.1f", it) }, "L/h")
            PidRow("Consumo médio", car.consumptionKmPerLiter?.let { String.format(Locale("pt", "BR"), "%.1f", it) }, "km/l")
            // Medidor de prova do farol pelo brilho (22/12/2026): o
            // número que o app enxerga; ligar o farol tem que
            // derrubar ele (177 -> 20 na Essgoo do Abraão).
            PidRow("Brilho da tela", rememberFiestaScreenBrightness()?.toString(), "/255")
        }
        VGap(10.dp)

        // Códigos de falha.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Códigos de falha (DTC)")
            VGap(4.dp)
            if (obd == null) {
                FiestaText("OBD desconectado. Conecte o ELM327 para ler as falhas.", size = 14.sp, color = p.textMuted)
            } else if (report == null) {
                FiestaText(if (reading) "Lendo falhas..." else "Sem relatório ainda. Toque em \"Ler novamente\".", size = 14.sp, color = p.textMuted)
            } else {
                val stored = report?.stored.orEmpty()
                val pending = report?.pending.orEmpty()
                val permanent = report?.permanent.orEmpty()
                if (stored.isEmpty() && pending.isEmpty() && permanent.isEmpty()) {
                    FiestaText("Nenhum código de falha registrado. Motor sem falhas no momento.", size = 14.sp, color = p.ok)
                } else {
                    if (stored.isNotEmpty()) FiestaText("Guardados: " + stored.joinToString(", "), size = 14.sp)
                    if (pending.isNotEmpty()) FiestaText("Pendentes: " + pending.joinToString(", "), size = 14.sp)
                    if (permanent.isNotEmpty()) FiestaText("Permanentes: " + permanent.joinToString(", "), size = 14.sp)
                }
                VGap(4.dp)
                FiestaDataRow("VIN", report?.vin ?: "—")
                FiestaDataRow(
                    "Tensão da bateria",
                    report?.voltage?.let { String.format(Locale("pt", "BR"), "%.1f V", it) } ?: "—",
                )
                VGap(8.dp)
                if (confirmClear) {
                    FiestaText("Apagar os códigos? Só faça isso depois de anotar as falhas.", size = 13.sp, color = p.warn)
                    VGap(6.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FiestaButton(
                            "Sim, apagar",
                            {
                                confirmClear = false
                                scope.launch {
                                    val ok = runCatching { obd.clearCodes() }.getOrDefault(false)
                                    clearMsg = if (ok) "Códigos apagados." else "Não foi possível apagar agora."
                                    report = runCatching { obd.report() }.getOrNull()
                                }
                            },
                            Modifier,
                            danger = true,
                        )
                        FiestaButton("Cancelar", { confirmClear = false }, Modifier)
                    }
                } else {
                    FiestaButton(
                        "Apagar códigos de falha",
                        { confirmClear = true },
                        Modifier,
                        enabled = stored.isNotEmpty() || pending.isNotEmpty() || permanent.isNotEmpty(),
                    )
                }
                clearMsg?.let {
                    VGap(4.dp)
                    FiestaText(it, size = 13.sp, color = p.textMuted)
                }
            }
        }
        VGap(10.dp)

        // Freeze frame: honesto sobre a limitação da v1.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Freeze frame (quadro congelado)")
            VGap(4.dp)
            FiestaText(
                "Ainda não disponível nesta versão: o app não lê o modo 02 do OBD. " +
                    "Entra numa próxima versão — os DTCs acima já mostram as falhas.",
                size = 14.sp,
                color = p.textMuted,
            )
        }
        VGap(16.dp)
    }
}

@Composable
private fun PidRow(label: String, value: String?, unit: String) {
    val p = LocalFiestaPalette.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        FiestaText(label, size = 14.sp, color = p.textMuted)
        FiestaText(
            if (value == null) "sem resposta" else "$value $unit",
            size = 14.sp,
            bold = value != null,
            color = if (value == null) p.textMuted else p.text,
        )
    }
}
