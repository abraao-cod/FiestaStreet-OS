package com.fiestastreetos.fiesta

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ajustes do FiestaStreet-OS.
 *
 * Tema, troca de óleo (km + data), nível manual de combustível (quando o
 * PID 0x2F não responde), posição da Casa, voz do Jarvis, histórico de
 * viagens e volta ao LiteDash. Tudo guardado só na multimídia.
 */
@Composable
fun FiestaSettingsScreen(
    prefs: FiestaPrefs,
    onThemeChanged: (FiestaTheme) -> Unit,
    onExitToLiteDash: () -> Unit,
) {
    val p = LocalFiestaPalette.current
    var theme by remember { mutableStateOf(prefs.theme) }
    var odometerText by remember { mutableStateOf(prefs.odometerKm.takeIf { it >= 0 }?.toString() ?: "") }
    var fuelLevel by remember { mutableStateOf(prefs.manualFuelLevel) }
    var homeLat by remember { mutableStateOf(prefs.homeLatLng?.first?.toString() ?: "") }
    var homeLng by remember { mutableStateOf(prefs.homeLatLng?.second?.toString() ?: "") }
    var voiceOn by remember { mutableStateOf(prefs.voiceAlerts) }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    val oilBaseline = prefs.oilBaseline
    val oilStatus = oilBaseline?.let { base ->
        val odo = prefs.odometerKm.takeIf { it >= 0 } ?: base.odometerKmAtChange
        OilReminder.status(base, odo, System.currentTimeMillis())
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        FiestaText("Ajustes", size = 20.sp, bold = true)
        VGap(10.dp)

        // Tema.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Tema")
            VGap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (t in FiestaThemes.ALL) {
                    FiestaButton(
                        t.label,
                        {
                            theme = t
                            prefs.theme = t
                            onThemeChanged(t)
                        },
                        Modifier.weight(1f),
                        primary = theme == t,
                    )
                }
            }
            VGap(4.dp)
            FiestaText(
                theme.description,
                size = 13.sp,
                color = p.textMuted,
            )
        }
        VGap(10.dp)

        // Óleo.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Troca de óleo")
            VGap(4.dp)
            if (oilStatus != null) {
                FiestaText(OilReminder.message(oilStatus), size = 14.sp, color = if (oilStatus.due) p.danger else p.text)
                VGap(4.dp)
            } else {
                FiestaText(
                    "Nenhuma troca registrada. Registre a próxima troca (que vai fazer " +
                        "em breve) como ponto de partida.",
                    size = 14.sp,
                    color = p.textMuted,
                )
                VGap(4.dp)
            }
            FiestaLabel("Hodômetro atual (km)")
            FiestaTextField(odometerText, { odometerText = it.filter { c -> c.isDigit() } }, KeyboardType.Number)
            VGap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FiestaButton(
                    "Salvar hodômetro",
                    {
                        odometerText.toIntOrNull()?.let {
                            prefs.odometerKm = it
                            savedMsg = "Hodômetro salvo: $it km."
                        } ?: run { savedMsg = "Digite o hodômetro em km." }
                    },
                    Modifier.weight(1f),
                )
                FiestaButton(
                    "Registrar troca de óleo",
                    {
                        val odo = odometerText.toIntOrNull()
                        if (odo == null) {
                            savedMsg = "Digite o hodômetro primeiro."
                        } else {
                            prefs.odometerKm = odo
                            prefs.oilBaseline = OilChangeBaseline(odo, System.currentTimeMillis())
                            savedMsg = "Troca registrada em $odo km, hoje. Próxima em ${FiestaConfig.OIL_CHANGE_KM} km ou ${FiestaConfig.OIL_CHANGE_DAYS} dias."
                        }
                    },
                    Modifier.weight(1f),
                    primary = true,
                )
            }
        }
        VGap(10.dp)

        // Combustível manual.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Nível de combustível manual")
            VGap(4.dp)
            FiestaText(
                "Vale só quando o carro não responde o nível pelo OBD (PID 0x2F). " +
                    "Com o nível manual, a autonomia é estimada pelo consumo médio.",
                size = 13.sp,
                color = p.textMuted,
            )
            VGap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (level in FuelMath.ManualFuelLevel.entries) {
                    FiestaButton(
                        level.label,
                        {
                            fuelLevel = level
                            prefs.manualFuelLevel = level
                        },
                        Modifier.weight(1f),
                        primary = fuelLevel == level,
                    )
                }
            }
        }
        VGap(10.dp)

        // Casa.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Casa (para o minimapa)")
            VGap(4.dp)
            FiestaText(
                "Latitude e longitude da sua casa. Ex.: Catalão é por volta de -18.17, -47.94. " +
                    "O mapa em tela cheia usa os favoritos do LiteDash; aqui é só para o minimapa.",
                size = 13.sp,
                color = p.textMuted,
            )
            VGap(6.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    FiestaLabel("Latitude")
                    FiestaTextField(homeLat, { homeLat = it }, KeyboardType.Decimal)
                }
                Column(Modifier.weight(1f)) {
                    FiestaLabel("Longitude")
                    FiestaTextField(homeLng, { homeLng = it }, KeyboardType.Decimal)
                }
            }
            VGap(6.dp)
            FiestaButton(
                "Salvar posição da Casa",
                {
                    val lat = homeLat.toDoubleOrNull()
                    val lng = homeLng.toDoubleOrNull()
                    if (lat == null || lng == null) {
                        savedMsg = "Latitude e longitude precisam ser números."
                    } else {
                        prefs.homeLatLng = lat to lng
                        savedMsg = "Casa salva."
                    }
                },
                Modifier,
                primary = true,
            )
        }
        VGap(10.dp)

        // Voz e histórico.
        FiestaCard(Modifier.fillMaxWidth()) {
            FiestaLabel("Voz e histórico")
            VGap(6.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                FiestaText("Voz do Jarvis nos alertas", size = 14.sp)
                FiestaButton(
                    if (voiceOn) "Ligada" else "Desligada",
                    {
                        voiceOn = !voiceOn
                        prefs.voiceAlerts = voiceOn
                    },
                    Modifier,
                    primary = voiceOn,
                )
            }
            VGap(8.dp)
            FiestaButton(
                "Apagar histórico de viagens",
                {
                    prefs.clearTrips()
                    savedMsg = "Histórico de viagens apagado."
                },
                Modifier,
                danger = true,
            )
        }
        VGap(10.dp)

        savedMsg?.let {
            FiestaText(it, size = 13.sp, color = p.ok)
            VGap(6.dp)
        }

        // Volta ao LiteDash + créditos.
        FiestaButton("Voltar ao LiteDash (só agora)", onExitToLiteDash, Modifier.fillMaxWidth())
        VGap(10.dp)
        FiestaText(
            "FiestaStreet-OS v1 — base LiteDash 1.11.3 (GPL-3.0, Irving Guerra). " +
                "Android Auto via Zlink; Open Headunit (AGPL-3.0) como alternativa, sem código copiado. " +
                "Sem código do Dashwheel. APK launcher normal, reversível, sem mexer no firmware.",
            size = 12.sp,
            color = p.textMuted,
        )
        VGap(16.dp)
    }
}

/** Campo de texto simples do Fiesta. */
@Composable
fun FiestaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    val p = LocalFiestaPalette.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, p.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        textStyle = TextStyle(color = p.text, fontSize = 15.sp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
    )
}
