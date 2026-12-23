package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.irvingguerra.litedash.BarPosition
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.feature.dashboard.CardOverlap
import com.irvingguerra.litedash.rememberLightsNight
import com.irvingguerra.litedash.rememberObd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Camada do FiestaStreet-OS sobre a home do LiteDash: só as faixas de
 * alerta e a simulação. Quem decide e toca o som é o
 * [FiestaAlertMonitor], que vive com o processo; aqui só se desenha.
 *
 * Fica composta também com um painel aberto ([panelOpen]) e por cima
 * dele: com Ajustes na tela, o superaquecimento continua visível. O
 * aviso de farol e o botão da simulação somem nos painéis.
 */
@Composable
fun FiestaOverlay(d: Dependencies, panelOpen: Boolean) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        FiestaCarLook.load(context)
        CardOverlap.enabled = FiestaPrefs(context).cardOverlap
        FiestaAlertMonitor.start(context, d)
        withContext(Dispatchers.IO) { FiestaCarPackage.installIfNeeded(context) }
        if (d.prefs.carModel == null) d.prefs.carModel = FiestaCarPackage.CAR_ID
    }

    rememberObd(d)
    rememberFiestaSimulation(d)
    val lights = rememberLightsNight(d.prefs)
    SideEffect { FiestaAlertMonitor.headlightsOn = lights }

    val endGap = if (d.prefs.barPosition == BarPosition.RIGHT) 92.dp else 12.dp
    // Dentro da área segura: a faixa nunca fica sob a barra de status.
    Box(Modifier.fillMaxSize().zIndex(10f).windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))) {
        // Uma coluna: as faixas se empilham, nunca uma sobre a outra.
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = endGap, top = if (panelOpen) 12.dp else 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!panelOpen) FiestaSimulationBanner()
            if (FiestaAlertMonitor.coolantActive) CoolantBanner()
            if (FiestaAlertMonitor.headlightActive && !panelOpen) HeadlightBanner()
        }
        // Nos painéis o alto é do título: a simulação avisa embaixo.
        if (panelOpen) FiestaSimulationBanner(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        if (!panelOpen && (FiestaAlertMonitor.canSimulate || FiestaSimulation.enabled)) {
            Box(Modifier.align(Alignment.BottomEnd).padding(end = endGap, bottom = 12.dp)) {
                FiestaSimulationButton(d)
            }
        }
    }
}

@Composable
private fun CoolantBanner() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFD32F2F))
            .padding(12.dp),
    ) {
        FiestaText(
            "ALERTA: arrefecimento em ${FiestaAlertMonitor.coolantC ?: "—"} °C — encoste e deixe o motor esfriar!",
            size = 16.sp,
            color = Color.White,
            bold = true,
        )
        // A faixa fica até esfriar; o botão cala o som.
        if (!FiestaAlertMonitor.coolantMuted) {
            FiestaButton("Entendido (silenciar)", { FiestaAlertMonitor.muteCoolant() }, Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun HeadlightBanner() {
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE65A3700))
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FiestaHeadlightIcon(on = false, alert = true)
        FiestaText("Ligue o farol", size = 22.sp, color = Color(0xFFFFD978), bold = true)
        FiestaButton("Entendido", { FiestaAlertMonitor.muteHeadlight() })
    }
}
