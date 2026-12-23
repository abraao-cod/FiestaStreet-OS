package com.fiestastreetos.fiesta

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.feature.music.MusicRepository
import java.util.Locale

/**
 * Tela inicial do FiestaStreet-OS (1024x600, paisagem).
 *
 * Temperatura do arrefecimento em destaque, Jarvis pequeno, minimapa
 * clicável, player de música com capa, combustível e autonomia. Tudo lido
 * do barramento do carro ([FiestaCarState]); sem dado, mostra "—" e nunca
 * inventa valor.
 */
@Composable
fun FiestaHomeScreen(
    car: FiestaCarState,
    music: MusicRepository,
    prefs: FiestaPrefs,
    onOpenJarvis: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenTrips: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenProjection: () -> Unit,
    onOpenReverse: () -> Unit,
    onOpenObdSettings: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val p = LocalFiestaPalette.current
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        // Barra do topo: título, relógio, status do OBD.
        Row(
            Modifier.fillMaxWidth().height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FiestaText("FiestaStreet-OS", size = 17.sp, bold = true)
            FiestaText(
                "  ·  Fiesta Rocam 2014",
                size = 13.sp,
                color = p.textMuted,
            )
            FSpacer()
            ObdStatusChip(car, onOpenObdSettings)
        }
        VGap(8.dp)
        Row(
            Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Coluna A: temperatura + combustível.
            Column(
                Modifier.width(288.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TemperatureCard(car, Modifier.weight(1f))
                FuelCard(car, prefs, Modifier.weight(1f))
            }
            // Coluna B: minimapa + música.
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FiestaCard(Modifier.weight(1f)) {
                    FiestaMinimap(
                        homeSet = prefs.homeLatLng != null,
                        onClick = onOpenMap,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                MusicCard(music, onOpenMedia, Modifier.height(132.dp))
            }
            // Coluna C: Jarvis + ações rápidas.
            Column(
                Modifier.width(224.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FiestaCard(Modifier.weight(1f), onClick = onOpenJarvis) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        JarvisFace(car.mood, 108.dp)
                        VGap(4.dp)
                        FiestaText(
                            car.moodPhrase,
                            size = 13.sp,
                            align = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
                FiestaButton("Android Auto", onOpenProjection, Modifier.fillMaxWidth(), primary = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiestaButton("Câmera de ré", onOpenReverse, Modifier.weight(1f))
                    FiestaButton("Ajustes", onOpenSettings, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiestaButton("Diagnóstico", onOpenDiagnostics, Modifier.weight(1f))
                    FiestaButton("Viagens", onOpenTrips, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Pastilha de status do OBD no topo. */
@Composable
fun ObdStatusChip(car: FiestaCarState, onClick: () -> Unit) {
    val label = when {
        car.obdConnected -> "OBD conectado"
        car.obdStateName == "CONNECTING" -> "Conectando OBD..."
        else -> "OBD desconectado"
    }
    FiestaButton(label, onClick)
}

/** Cartão da temperatura do arrefecimento em destaque. */
@Composable
fun TemperatureCard(car: FiestaCarState, modifier: Modifier = Modifier) {
    val p = LocalFiestaPalette.current
    val temp = car.coolantTempC
    val (status, color) = when {
        temp == null -> "Sem dados do OBD" to p.textMuted
        temp >= FiestaConfig.COOLANT_ALERT_C -> "ALERTA: acima de ${FiestaConfig.COOLANT_ALERT_C} °C" to p.danger
        temp >= FiestaConfig.COOLANT_WARN_C -> "Atenção: subindo" to p.warn
        temp < 70 -> "Motor ainda frio" to p.jarvis
        else -> "Temperatura normal" to p.ok
    }
    FiestaCard(modifier) {
        FiestaLabel("Temperatura do arrefecimento")
        VGap(2.dp)
        Row(verticalAlignment = Alignment.Bottom) {
            FiestaText(
                temp?.toString() ?: "—",
                size = 56.sp,
                color = color,
                bold = true,
            )
            FiestaText(" °C", size = 22.sp, color = color, bold = true)
        }
        FiestaText(status, size = 14.sp, color = color, bold = temp != null && temp >= FiestaConfig.COOLANT_WARN_C)
        VGap(6.dp)
        // Barra 40–130 °C com marcadores de atenção (105) e alerta (110).
        val frac = if (temp == null) 0f else ((temp - 40).coerceIn(0, 90)) / 90f
        FiestaBar(frac, color, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FiestaText("40°", size = 11.sp, color = p.textMuted)
            FiestaText("105° atenção", size = 11.sp, color = p.warn)
            FiestaText("110° alerta", size = 11.sp, color = p.danger)
            FiestaText("130°", size = 11.sp, color = p.textMuted)
        }
        VGap(4.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FiestaText(
                "RPM: " + (car.rpm?.toInt()?.toString() ?: "—"),
                size = 12.sp,
                color = p.textMuted,
            )
            FiestaText(
                "Vel.: " + (car.speedKmh?.toInt()?.toString() ?: "—") + " km/h",
                size = 12.sp,
                color = p.textMuted,
            )
        }
    }
}

/** Cartão de combustível, consumo e autonomia. */
@Composable
fun FuelCard(car: FiestaCarState, prefs: FiestaPrefs, modifier: Modifier = Modifier) {
    val p = LocalFiestaPalette.current
    val percent = car.fuelPercent
    val liters = when {
        percent != null -> FuelMath.litersFromPercent(percent)
        else -> FuelMath.litersFromManual(prefs.manualFuelLevel)
    }
    val consumption = car.consumptionKmPerLiter
    val range = FuelMath.estimatedRangeKm(liters, consumption)
    val fmt = { v: Float? -> v?.let { String.format(Locale("pt", "BR"), "%.1f", it) } ?: "—" }
    FiestaCard(modifier) {
        FiestaLabel("Combustível")
        VGap(4.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FiestaText(
                (percent?.toString() ?: "—") + "%",
                size = 30.sp,
                bold = true,
            )
            HGap(8.dp)
            Column(Modifier.weight(1f)) {
                FiestaBar(
                    (percent ?: 0) / 100f,
                    if ((percent ?: 100) <= FiestaConfig.FUEL_LOW_PERCENT) p.warn else p.ok,
                    Modifier.fillMaxWidth(),
                )
                VGap(2.dp)
                FiestaText(
                    if (percent == null) "Nível manual: ${prefs.manualFuelLevel.label}" else "Nível lido do OBD (PID 0x2F)",
                    size = 11.sp,
                    color = p.textMuted,
                )
            }
        }
        VGap(6.dp)
        FiestaDataRow("No tanque", fmt(liters) + " L")
        FiestaDataRow("Consumo médio", fmt(consumption) + " km/l")
        FiestaDataRow(
            "Autonomia estimada",
            if (range != null) fmt(range) + " km" else "—",
        )
    }
}

/** Player de música com capa do álbum. */
@Composable
fun MusicCard(music: MusicRepository, onOpenMedia: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalFiestaPalette.current
    val song = music.song
    FiestaCard(modifier, onClick = onOpenMedia) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // Capa do álbum.
            Box(
                Modifier
                    .width(92.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val art = song?.artwork
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = "Capa do álbum",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FiestaText("Música", size = 16.sp, color = p.textMuted, align = TextAlign.Center)
                }
            }
            HGap(10.dp)
            Column(Modifier.weight(1f)) {
                FiestaLabel("Tocando agora")
                FiestaText(
                    song?.title ?: "Nada tocando",
                    size = 16.sp,
                    bold = true,
                    maxLines = 1,
                )
                FiestaText(
                    song?.artist?.takeIf { it.isNotBlank() } ?: (song?.app ?: "Toque para abrir a música"),
                    size = 13.sp,
                    color = p.textMuted,
                    maxLines = 1,
                )
                VGap(4.dp)
                // Progresso.
                val duration = song?.durationMs ?: 0L
                val pos = song?.currentPosition() ?: 0L
                val frac = if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f
                FiestaBar(frac, p.accent, Modifier.fillMaxWidth(), height = 6.dp)
            }
            HGap(8.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FiestaButton("Anterior", { music.previous() }, Modifier)
                VGap(6.dp)
                FiestaButton(
                    if (song?.playing == true) "Pausar" else "Tocar",
                    { music.toggle() },
                    Modifier,
                    primary = true,
                )
                VGap(6.dp)
                FiestaButton("Próxima", { music.next() }, Modifier)
            }
        }
    }
}
