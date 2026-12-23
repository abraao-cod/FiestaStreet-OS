package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ajustes → Fiesta → Painel Street: fundo, efeitos, cores e as trocas de marcha. */
@Composable
internal fun StreetGaugeCard(prefs: FiestaPrefs) {
    val context = LocalContext.current
    StreetLook.load(context)
    val p = LocalFiestaPalette.current
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Painel Street")
        VGap(4.dp)
        FiestaText(
            "Peça de Adicionar widget → Seu carro. Pode ficar por cima de outro cartão, com Cartões sobrepostos ligado.",
            size = 13.sp, color = p.textMuted,
        )
        Choices("Fundo: quanto escurece o que está atrás", StreetBackdrop.entries, { it.label }, StreetLook.backdrop) { StreetLook.setBackdrop(prefs, it) }
        Choices("Efeitos: se a tela engasgar andando, use Leve", StreetEffects.entries, { it.label }, StreetLook.effects) { StreetLook.setEffects(prefs, it) }
        Choices("Cores: as neon da peça ou o destaque do tema", listOf(false, true), { if (it) "Tema" else "Neon" }, StreetLook.themeColors) { StreetLook.setThemeColors(prefs, it) }
        for (i in 0..3) SettingLine(
            "${i + 1}ª para ${i + 2}ª",
            if (i == 0) "Velocidade em que você costuma trocar" else "Ao mudar, as vizinhas se ajustam para ficar em ordem",
        ) {
            Stepper(StreetLook.shifts[i], "km/h", ShiftPoints.MIN..ShiftPoints.MAX, 1) {
                StreetLook.setShifts(prefs, ShiftPoints.change(StreetLook.shifts, i, it))
            }
        }
        SettingLine(
            "Marcha pelo giro",
            if (StreetLook.learned) "Aprendida: usa giro e velocidade do adaptador. Sem o giro, valem as trocas acima"
            else "Aprendendo sozinha enquanto você anda nas cinco marchas com o adaptador e a peça na tela. Até lá, valem as trocas acima",
        ) {
            FiestaButton("Esquecer", { StreetLook.forget(prefs) })
        }
    }
}

@Composable
private fun <T> Choices(title: String, all: List<T>, label: (T) -> String, chosen: T, onPick: (T) -> Unit) {
    VGap(12.dp)
    FiestaText(title, size = 14.sp)
    VGap(6.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (v in all) FiestaButton(label(v), { onPick(v) }, Modifier.weight(1f), primary = v == chosen)
    }
}
