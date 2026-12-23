package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.LocalColors

/** Ajustes → Fiesta → Alertas: velocidade, temperatura, farol e voz, cada um com teste. */
@Composable
internal fun AlertsSettings(prefs: FiestaPrefs) {
    val c = LocalColors.current
    FiestaText("Alertas", size = 20.sp, bold = true)
    SpeedAlertCard(prefs, c.warning)
    HeatAlertCard(prefs, c.danger, c.warning)
    HeadlightAlertCard(prefs, c.warning)
    VoiceAlertCard(prefs)
}

@Composable
private fun SpeedAlertCard(prefs: FiestaPrefs, color: Color) {
    var on by remember { mutableStateOf(prefs.speedAlert) }
    var city by remember { mutableStateOf(prefs.speedLimitCity) }
    var road by remember { mutableStateOf(prefs.speedLimitRoad) }
    FiestaCard(Modifier.fillMaxWidth()) {
        AlertHeader(Icons.speed, color, "Limite de velocidade", on, { FiestaAlertMonitor.test(AlertKind.SPEED, prefs) }) {
            on = it
            prefs.speedAlert = it
        }
        if (on) {
            SettingLine("Cidade", "Vale ao ligar o carro") {
                Stepper(city, "km/h", 30..120, 5) { city = it; prefs.speedLimitCity = it }
            }
            SettingLine("Estrada", "Vale ao tocar em \"Estou na estrada\"; parado 5 minutos, volta para cidade") {
                Stepper(road, "km/h", 60..140, 5) { road = it; prefs.speedLimitRoad = it }
            }
            SettingLine("Valendo agora", "Só bipe, depois de 3 segundos acima, a cada 30") {
                Row(Modifier.width(230.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (z in SpeedZone.entries) {
                        FiestaButton(z.label, { FiestaAlertMonitor.chooseZone(z) }, Modifier.weight(1f), primary = FiestaAlertMonitor.speedZone == z)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatAlertCard(prefs: FiestaPrefs, color: Color, warning: Color) {
    var on by remember { mutableStateOf(prefs.coolantAlert) }
    var limit by remember { mutableStateOf(prefs.coolantAlertC) }
    FiestaCard(Modifier.fillMaxWidth()) {
        AlertHeader(Icons.thermometer, color, "Temperatura do motor", on, { FiestaAlertMonitor.test(AlertKind.HEAT, prefs) }) {
            on = it
            prefs.coolantAlert = it
            FiestaAlertMonitor.coversHeat = it
        }
        if (on) {
            SettingLine("Alarme", if (limit < 110) "Abaixo de 110 °C pode avisar com o motor normal" else "Bipe e voz acima deste valor") {
                Stepper(limit, "°C", FiestaConfig.COOLANT_ALERT_MIN_C..FiestaConfig.COOLANT_ALERT_MAX_C, 1) {
                    limit = it
                    prefs.coolantAlertC = it
                    FiestaConfig.COOLANT_ALERT_C = it
                }
            }
            SettingLine("Atenção em amarelo", "Sempre 5 °C antes, sem som") {
                FiestaText("${limit - 5} °C", size = 18.sp, color = warning, bold = true)
            }
        } else {
            FiestaText(
                "Desligado, vale só o aviso original do sistema (Oficina → Adaptador e viagens), a partir de 110 °C.",
                size = 13.sp,
                color = LocalFiestaPalette.current.textMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun HeadlightAlertCard(prefs: FiestaPrefs, color: Color) {
    var mode by remember { mutableStateOf(prefs.headlightWarning) }
    FiestaCard(Modifier.fillMaxWidth()) {
        AlertHeader(Icons.headlight, color, "Farol apagado", mode != HeadlightWarning.OFF, { FiestaAlertMonitor.test(AlertKind.HEADLIGHT, prefs) }) {
            mode = if (it) HeadlightWarning.ALWAYS else HeadlightWarning.OFF
            prefs.headlightWarning = mode
        }
        if (mode != HeadlightWarning.OFF) SettingLine(
            "Quando avisar",
            "Andando, até três vezes por saída. Com o Android Auto na frente, precisa do ELM327 conectado",
        ) {
            Row(Modifier.width(260.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in listOf(HeadlightWarning.ALWAYS, HeadlightWarning.NIGHT)) {
                    FiestaButton(m.label, { mode = m; prefs.headlightWarning = m }, Modifier.weight(1f), primary = mode == m)
                }
            }
        }
    }
}

@Composable
private fun VoiceAlertCard(prefs: FiestaPrefs) {
    var on by remember { mutableStateOf(prefs.voiceAlerts) }
    FiestaCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                FiestaText("Voz", size = 17.sp, bold = true)
                FiestaText("Temperatura e farol. A velocidade usa só bipe", size = 13.sp, color = LocalFiestaPalette.current.textMuted)
            }
            FiestaSwitch(on) { on = it; prefs.voiceAlerts = it }
        }
    }
}

@Composable
private fun AlertHeader(icon: ImageVector, color: Color, title: String, on: Boolean, onTest: () -> Unit, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, color, 26.dp)
        FiestaText(title, size = 17.sp, bold = true, maxLines = 2, modifier = Modifier.weight(1f))
        if (on) FiestaButton("Testar", onTest)
        FiestaSwitch(on, onChange)
    }
}

@Composable
internal fun SettingLine(title: String, help: String, control: @Composable () -> Unit) {
    val p = LocalFiestaPalette.current
    VGap(12.dp)
    Box(Modifier.fillMaxWidth().height(1.dp).background(p.border))
    VGap(12.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            FiestaText(title, size = 16.sp)
            FiestaText(help, size = 13.sp, color = p.textMuted)
        }
        control()
    }
}

@Composable
internal fun Stepper(value: Int, unit: String, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundButton("−", value > range.first) { onChange((value - step).coerceIn(range)) }
        FiestaText("$value $unit", size = 18.sp, bold = true, align = TextAlign.Center, maxLines = 1, modifier = Modifier.width(112.dp))
        RoundButton("+", value < range.last) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
private fun RoundButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalFiestaPalette.current
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(p.surfaceHigh).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { FiestaText(label, size = 24.sp, color = if (enabled) p.text else p.textMuted.copy(alpha = 0.4f)) }
}

/** Interruptor com as cores do tema. */
@Composable
internal fun FiestaSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalFiestaPalette.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .size(width = 58.dp, height = 34.dp)
            .clip(shape)
            .background(if (on) p.accent else p.surfaceHigh)
            .border(1.dp, p.border, shape)
            .clickable { onChange(!on) }
            .padding(4.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(26.dp).clip(CircleShape).background(if (on) p.accentText else p.textMuted)) }
}
