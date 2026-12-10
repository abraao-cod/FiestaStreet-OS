package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tela do Jarvis: rosto grande com reações ligadas aos dados do carro.
 *
 * Mostra o humor atual, a frase em pt-BR e os dados que motivaram a reação.
 * O botão "Falar" faz o Jarvis falar a frase (TTS pt-BR).
 */
@Composable
fun FiestaJarvisScreen(
    car: FiestaCarState,
    speaking: Boolean,
    onSpeak: (String) -> Unit,
) {
    val p = LocalFiestaPalette.current
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FiestaText("Jarvis", size = 20.sp, bold = true)
            FiestaText(
                "Humor: " + moodLabel(car.mood),
                size = 14.sp,
                color = p.textMuted,
            )
        }
        VGap(8.dp)
        JarvisFace(car.mood, 260.dp, speaking = speaking)
        VGap(12.dp)
        FiestaText(
            car.moodPhrase,
            size = 20.sp,
            bold = true,
            align = TextAlign.Center,
            maxLines = 3,
        )
        VGap(16.dp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            FiestaButton("Falar", { onSpeak(car.moodPhrase) }, Modifier, primary = true)
            FiestaButton("Parar de falar", { onSpeak("") }, Modifier)
        }
        VGap(16.dp)
        // Por que o Jarvis está assim: os dados por trás da reação.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Por que ele está assim")
            VGap(4.dp)
            FiestaDataRow("Temperatura", (car.coolantTempC?.toString() ?: "—") + " °C")
            FiestaDataRow("Combustível", (car.fuelPercent?.toString() ?: "—") + "%")
            FiestaDataRow("Motor", if (car.snapshot.engineRunning) "Ligado" else "Desligado")
            FiestaDataRow("OBD", if (car.obdConnected) "Conectado" else "Desconectado")
            FiestaDataRow("Falha nova", if (car.snapshot.hasNewFault) "Sim — ver Diagnóstico" else "Não")
        }
    }
}

fun moodLabel(mood: JarvisMood): String = when (mood) {
    JarvisMood.HAPPY -> "Feliz"
    JarvisMood.SLEEPY -> "Sonolento"
    JarvisMood.WORRIED -> "Preocupado"
    JarvisMood.ANGRY -> "Bravo"
    JarvisMood.SURPRISED -> "Surpreso"
    JarvisMood.THINKING -> "Pensando"
    JarvisMood.SPEAKING -> "Falando"
}
