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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Histórico de viagens, salvo só na multimídia.
 *
 * Cada viagem guarda temperatura máxima, consumo médio, km e duração.
 * A gravação é feita pelo [FiestaTripRecorder] enquanto o carro anda.
 */
@Composable
fun FiestaTripsScreen(prefs: FiestaPrefs) {
    val p = LocalFiestaPalette.current
    var trips by remember { mutableStateOf(prefs.loadTrips()) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FiestaText("Viagens", size = 20.sp, bold = true)
            FiestaButton(
                "Apagar tudo",
                {
                    prefs.clearTrips()
                    trips = emptyList()
                },
                Modifier,
                danger = true,
                enabled = trips.isNotEmpty(),
            )
        }
        VGap(10.dp)
        if (trips.isEmpty()) {
            FiestaText(
                "Nenhuma viagem registrada ainda. Ande com o carro e o " +
                    "FiestaStreet-OS grava temperatura máxima, consumo, km e duração. " +
                    "Tudo fica só nesta multimídia.",
                size = 14.sp,
                color = p.textMuted,
            )
        } else {
            val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))
            for (trip in trips) {
                FiestaCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FiestaText(dateFmt.format(Date(trip.startedAtEpochMs)), size = 14.sp, bold = true)
                        FiestaText(
                            String.format(Locale("pt", "BR"), "%.1f km · %d min", trip.distanceKm, trip.durationMinutes),
                            size = 14.sp,
                            color = p.textMuted,
                        )
                    }
                    VGap(2.dp)
                    FiestaDataRow(
                        "Temperatura máxima",
                        (trip.maxCoolantTempC?.toString() ?: "—") + " °C",
                    )
                    FiestaDataRow(
                        "Consumo médio",
                        trip.avgConsumptionKmPerLiter?.let { String.format(Locale("pt", "BR"), "%.1f km/l", it) } ?: "—",
                    )
                    FiestaDataRow(
                        "Combustível usado",
                        trip.fuelUsedLiters?.let { String.format(Locale("pt", "BR"), "%.1f L", it) } ?: "—",
                    )
                }
                VGap(8.dp)
            }
        }
        VGap(16.dp)
    }
}
