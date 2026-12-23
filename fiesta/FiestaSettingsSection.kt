package com.fiestastreetos.fiesta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.feature.dashboard.CardOverlap
import com.irvingguerra.litedash.feature.music.MusicRepository

/**
 * Ajustes → Fiesta, dentro dos Ajustes nativos: alertas, aparência,
 * nível manual de combustível, troca de óleo e diagnóstico da música. Essas opções existiam
 * só em telas que nada mais abria. A rolagem é a do painel nativo.
 */
@Composable
fun FiestaSettingsSection(music: MusicRepository) {
    val c = LocalColors.current
    // Cores do tema do LiteDash, claro ou escuro.
    val palette = paletteFor(FiestaThemes.DEFAULT).copy(
        surface = c.surface,
        surfaceHigh = c.surfaceHigh,
        text = c.text,
        textMuted = c.textMuted,
        accent = c.accent,
        accentText = if (luminance(c.accent) > 0.5f) Color.Black else Color.White,
        border = c.line,
    )
    CompositionLocalProvider(LocalFiestaPalette provides palette) {
        val context = LocalContext.current
        val prefs = remember { FiestaPrefs(context) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AlertsSettings(prefs)
            FiestaText("Aparência e carro", size = 20.sp, bold = true)
            PlateCard(prefs)
            CameraCard(prefs)
            LandscapeCard(prefs)
            NeonCard(prefs)
            StreetGaugeCard(prefs)
            RouteLineCard(prefs)
            OverlapCard(prefs)
            FuelLevelCard(prefs)
            OilCard(prefs)
            MusicDiagCard(music)
        }
    }
}

private fun luminance(c: Color) = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

@Composable
private fun Hint(text: String) {
    FiestaText(text, size = 13.sp, color = LocalFiestaPalette.current.textMuted)
    VGap(8.dp)
}

@Composable
private fun PlateCard(prefs: FiestaPrefs) {
    val p = LocalFiestaPalette.current
    var text by remember { mutableStateOf(prefs.carPlate) }
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Placa do carro")
        VGap(4.dp)
        Hint("Aparece no Fiesta Rocam, no padrão Mercosul. Fica salva só neste aparelho.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                FiestaTextField(text, {
                    text = MercosulPlate.clean(it)
                    // Vazia ou completa: placa pela metade não vai para o carro.
                    if (text.isEmpty() || MercosulPlate.isValid(text)) FiestaCarLook.setPlate(prefs, text)
                }, KeyboardType.Text)
            }
            Canvas(Modifier.size(width = 160.dp, height = 52.dp)) {
                drawPlate(
                    text,
                    listOf(Offset(0f, 0f), Offset(size.width, 0f), Offset(size.width, size.height), Offset(0f, size.height)),
                    1f,
                )
            }
        }
        if (text.isNotEmpty() && !MercosulPlate.isValid(text)) {
            VGap(6.dp)
            FiestaText("Use o formato ABC1D23.", size = 13.sp, color = p.textMuted)
        }
    }
}

@Composable
private fun CameraCard(prefs: FiestaPrefs) {
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Câmera da estrada")
        VGap(4.dp)
        Hint("Alta mostra mais pista; Perseguição, a traseira e a placa; Lateral, o carro de lado com as rodas girando.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in RoadCamera.entries) {
                FiestaButton(c.label, { FiestaCarLook.setCamera(prefs, c) }, Modifier.weight(1f), primary = FiestaCarLook.camera == c)
            }
        }
    }
}

@Composable
private fun LandscapeCard(prefs: FiestaPrefs) {
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Paisagem da estrada")
        VGap(4.dp)
        Hint("Vale nas três câmeras. Se a tela engasgar andando, use a Neutra, que é a mais leve. O fundo na tela inicial segue Interface → Cartões: Vidro e Foscos misturam ao papel de parede; Sólidos mostra a cena inteira.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (l in RoadLandscape.entries) {
                FiestaButton(l.label, { FiestaCarLook.setLandscape(prefs, l) }, Modifier.weight(1f), primary = FiestaCarLook.landscape == l)
            }
        }
    }
}

@Composable
private fun NeonCard(prefs: FiestaPrefs) {
    val p = LocalFiestaPalette.current
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Rota neon")
        VGap(4.dp)
        Hint("Peça Minimapa neon (Adicionar widget → Seu carro). Transparente mostra só as ruas, para pôr por cima da Estrada; tocar no mapa também troca. Segurar o dedo nele abre o mapa grande, com rota e favoritos. A cor vale também para a linha do asfalto. A rota é a do mapa do app.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in listOf(false to "Com anel", true to "Transparente")) {
                FiestaButton(label, { FiestaCarLook.setNeonGlass(prefs, value) }, Modifier.weight(1f), primary = FiestaCarLook.neonGlass == value)
            }
        }
        if (FiestaCarLook.neonGlass) SettingLine("Degradê nas bordas", "Quanto de cada lado some aos poucos. 0 corta reto") {
            Stepper(FiestaCarLook.neonFade, "%", 0..45, 5) { FiestaCarLook.setNeonFade(prefs, it) }
        }
        // As setas são do modelo com anel.
        if (!FiestaCarLook.neonGlass) VGap(8.dp)
        if (!FiestaCarLook.neonGlass) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in listOf(false to "Linha", true to "Setas")) {
                FiestaButton(label, { FiestaCarLook.setNeonArrows(prefs, value) }, Modifier.weight(1f), primary = FiestaCarLook.neonArrows == value)
            }
        }
        VGap(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in NeonColor.entries) {
                val on = FiestaCarLook.neonColor == n
                Column(
                    Modifier.weight(1f).clickable { FiestaCarLook.setNeonColor(prefs, n) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(if (on) p.text else p.surfaceHigh), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(n.color))
                    }
                    VGap(4.dp)
                    FiestaText(n.label, size = 13.sp, color = if (on) p.text else p.textMuted, bold = on, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun OverlapCard(prefs: FiestaPrefs) {
    var on by remember { mutableStateOf(prefs.cardOverlap) }
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Cartões sobrepostos")
        VGap(4.dp)
        Hint("Ligado, solte um cartão em cima do outro: ele fica na frente e ninguém sai do lugar. Ao organizar, toque no cartão: na barra que aparece estão Trazer para frente, Enviar para trás, transparência e tamanho; tocar de novo passa para o de trás. Desligado, os outros se afastam.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in listOf(true to "Ligado", false to "Desligado")) {
                FiestaButton(label, {
                    on = value
                    prefs.cardOverlap = value
                    CardOverlap.enabled = value
                }, Modifier.weight(1f), primary = on == value)
            }
        }
    }
}

@Composable
private fun RouteLineCard(prefs: FiestaPrefs) {
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Linha da rota na estrada")
        VGap(4.dp)
        Hint("Com uma rota do mapa do app. Maps e Waze não informam a rota ao launcher.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((value, label) in listOf(true to "Ligada", false to "Desligada")) {
                FiestaButton(label, { FiestaCarLook.setRouteLine(prefs, value) }, Modifier.weight(1f), primary = FiestaCarLook.routeLine == value)
            }
        }
    }
}

@Composable
private fun FuelLevelCard(prefs: FiestaPrefs) {
    var level by remember { mutableStateOf(prefs.manualFuelLevelOrNull) }
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Nível de combustível manual")
        VGap(4.dp)
        Hint("Só vale se o carro não informar o nível pelo OBD. Marque de novo ao abastecer; o gasto lido é descontado.")
        for (row in FuelMath.ManualFuelLevel.entries.chunked(3)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (l in row) {
                    FiestaButton(l.label, { level = l; prefs.manualFuelLevel = l }, Modifier.weight(1f), primary = level == l)
                }
            }
            VGap(8.dp)
        }
        FiestaButton("Não usar", { level = null; prefs.clearManualFuel() }, Modifier.fillMaxWidth(), primary = level == null)
    }
}

@Composable
private fun OilCard(prefs: FiestaPrefs) {
    val p = LocalFiestaPalette.current
    var revision by remember { mutableIntStateOf(0) }
    var odometer by remember { mutableStateOf(prefs.odometerKm.takeIf { it >= 0 }?.toString() ?: "") }
    var message by remember { mutableStateOf<String?>(null) }
    val status = remember(revision) {
        prefs.oilBaseline?.let { base ->
            val now = prefs.odometerKm.takeIf { it >= 0 } ?: base.odometerKmAtChange
            OilReminder.status(base, now, System.currentTimeMillis())
        }
    }
    FiestaCard(Modifier.fillMaxWidth()) {
        FiestaLabel("Troca de óleo")
        VGap(4.dp)
        FiestaText(
            status?.let(OilReminder::message) ?: "Nenhuma troca registrada.",
            size = 14.sp,
            color = if (status?.due == true) p.danger else p.text,
        )
        VGap(8.dp)
        FiestaLabel("Hodômetro atual (km)")
        FiestaTextField(odometer, { odometer = it.filter(Char::isDigit).take(7) }, KeyboardType.Number)
        VGap(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FiestaButton("Salvar hodômetro", {
                val km = odometer.toIntOrNull()
                if (km == null) message = "Digite o hodômetro em km."
                else {
                    prefs.odometerKm = km
                    message = "Hodômetro salvo: $km km."
                    revision++
                }
            }, Modifier.weight(1f))
            FiestaButton("Troquei o óleo hoje", {
                val km = odometer.toIntOrNull()
                if (km == null) message = "Digite o hodômetro primeiro."
                else {
                    prefs.odometerKm = km
                    prefs.oilBaseline = OilChangeBaseline(km, System.currentTimeMillis())
                    message = "Troca registrada em $km km."
                    revision++
                }
            }, Modifier.weight(1f), primary = true)
        }
        message?.let {
            VGap(6.dp)
            FiestaText(it, size = 13.sp, color = p.textMuted)
        }
    }
}
