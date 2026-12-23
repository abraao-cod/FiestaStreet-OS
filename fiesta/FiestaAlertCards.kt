package com.fiestastreetos.fiesta

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.LocalColors

/**
 * Os alertas do Fiesta: um cartão no topo, com as cores do tema. A cor do
 * alerta fica só no filete e no ícone. Quem decide é o [FiestaAlertMonitor].
 * Com um painel aberto ([panelOpen]) só a temperatura e o teste aparecem.
 */
@Composable
internal fun FiestaAlertCards(panelOpen: Boolean) {
    val m = FiestaAlertMonitor
    val c = LocalColors.current
    val test = m.testing
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Entering(test != null) {
            when (test) {
                AlertKind.HEAT -> AlertCard(
                    Icons.thermometer, c.danger, "Teste: motor quente demais", "Encoste com segurança e deixe esfriar",
                    "${FiestaConfig.COOLANT_ALERT_C + 2}", "°C", listOf("Entendido" to m::endTest),
                )
                AlertKind.SPEED -> AlertCard(
                    Icons.speed, c.warning, "Teste: acima do limite", "Só bipe, sem voz",
                    "${m.speedLimit + 12}", "km/h", listOf("Entendido" to m::endTest),
                )
                AlertKind.HEADLIGHT -> AlertCard(
                    Icons.headlight, c.warning, "Teste: farol apagado", "Ligue o farol baixo",
                    buttons = listOf("Entendido" to m::endTest),
                )
                null -> Unit
            }
        }
        // O cartão fica até esfriar; "Entendido" cala o som.
        Entering(m.coolantActive) {
            AlertCard(
                Icons.thermometer, c.danger, "Motor quente demais", "Encoste com segurança e deixe esfriar",
                m.coolantC?.toString() ?: "—", "°C",
                if (m.coolantMuted) emptyList() else listOf("Entendido" to m::muteCoolant),
            )
        }
        Entering(m.coolantWarming && !panelOpen) {
            AlertCard(
                Icons.thermometer, c.warning, "Motor esquentando", "Alarme acima de ${FiestaConfig.COOLANT_ALERT_C} °C",
                m.coolantC?.toString() ?: "—", "°C", listOf("Entendido" to m::muteCoolant),
            )
        }
        Entering(m.speedActive && !panelOpen) {
            val city = m.speedZone == SpeedZone.CITY
            AlertCard(
                Icons.speed, c.warning, if (city) "Acima do limite da cidade" else "Acima do limite da estrada",
                "Limite: ${m.speedLimit} km/h", m.speedKmh.toString(), "km/h",
                buildList {
                    if (city) add("Estou na estrada" to { m.chooseZone(SpeedZone.ROAD) })
                    add("Entendido" to m::muteSpeed)
                },
            )
        }
        Entering(m.headlightActive && !panelOpen) {
            AlertCard(
                Icons.headlight, c.warning, "Farol apagado", "Ligue o farol baixo",
                buttons = listOf("Entendido" to m::muteHeadlight),
            )
        }
    }
}

/** Entra descendo e some subindo, sem pular. */
@Composable
private fun Entering(visible: Boolean, content: @Composable () -> Unit) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(240), label = "alerta")
    if (!visible && shown == 0f) return
    Box(
        Modifier.graphicsLayer {
            alpha = shown
            translationY = (shown - 1f) * 40.dp.toPx()
        },
    ) { content() }
}

@Composable
private fun AlertCard(
    icon: ImageVector,
    color: Color,
    title: String,
    detail: String,
    value: String? = null,
    unit: String = "",
    buttons: List<Pair<String, () -> Unit>>,
) {
    val c = LocalColors.current
    val shape = RoundedCornerShape(20.dp)
    val narrow = LocalConfiguration.current.screenWidthDp < 640
    Row(
        Modifier
            .widthIn(max = 800.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            // Opaco: sobre o mapa ou a estrada, o texto se lê igual.
            .background(c.background)
            .background(c.surface)
            .border(1.dp, c.line, shape),
    ) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(color))
        Column(Modifier.weight(1f).padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(icon, color, 28.dp)
                }
                Column(Modifier.weight(1f)) {
                    FiestaText(title, size = 20.sp, color = c.text, bold = true, maxLines = 2)
                    FiestaText(detail, size = 15.sp, color = c.textMuted, maxLines = 2)
                }
                if (value != null) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FiestaText(value, size = 38.sp, color = c.text, bold = true, maxLines = 1)
                    FiestaText(unit, size = 16.sp, color = c.textMuted, maxLines = 1, modifier = Modifier.padding(bottom = 7.dp))
                }
                if (!narrow) AlertButtons(buttons)
            }
            if (narrow && buttons.isNotEmpty()) {
                VGap(10.dp)
                AlertButtons(buttons)
            }
        }
    }
}

@Composable
private fun AlertButtons(buttons: List<Pair<String, () -> Unit>>) {
    val c = LocalColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, action) in buttons) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceHigh)
                    .clickable(onClick = action)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) { FiestaText(label, size = 15.sp, color = c.text, bold = true, maxLines = 1) }
        }
    }
}
