package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.irvingguerra.litedash.BarPosition
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.feature.dashboard.CardOverlap
import com.irvingguerra.litedash.rememberLightsNight
import com.irvingguerra.litedash.rememberObd
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Camada do FiestaStreet-OS sobre a home do LiteDash: só os cartões
 * de alerta e a simulação. Quem decide e toca o som é o
 * [FiestaAlertMonitor], que vive com o processo; aqui só se desenha.
 *
 * Fica composta também com um painel aberto ([panelOpen]) e por cima
 * dele: com Ajustes na tela, o superaquecimento continua visível. Os
 * outros avisos e o botão da simulação somem nos painéis.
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
    // Dentro da área segura: o cartão nunca fica sob a barra de status.
    Box(Modifier.fillMaxSize().zIndex(10f).windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))) {
        // Uma coluna: os cartões se empilham, nunca um sobre o outro.
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = endGap, top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FiestaAlertCards(panelOpen)
            // Sozinha, a faixa da simulação deixa o relógio à vista.
            if (!panelOpen) FiestaSimulationBanner(if (FiestaAlertMonitor.anyCard) Modifier else Modifier.padding(top = 60.dp))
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
