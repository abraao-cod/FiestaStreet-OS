package com.fiestastreetos.fiesta

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferências do FiestaStreet-OS, guardadas só na multimídia.
 *
 * Arquivo próprio ("fiesta"), separado das preferências do LiteDash, para a
 * integração não mexer em nada do LiteDash. O histórico de viagens também
 * vive aqui, num formato de texto simples (uma viagem por linha).
 */
class FiestaPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fiesta", Context.MODE_PRIVATE)

    /** Modo Fiesta como tela inicial (padrão: ligado). */
    var fiestaMode: Boolean
        get() = prefs.getBoolean("fiesta_mode", true)
        set(value) = prefs.edit().putBoolean("fiesta_mode", value).apply()

    /** Tema visual: Tesla limpo (padrão) ou NFS (legado). */
    var theme: FiestaTheme
        get() = runCatching { FiestaTheme.valueOf(prefs.getString("theme", null) ?: "") }
            .getOrDefault(FiestaThemes.DEFAULT)
        set(value) = prefs.edit().putString("theme", value.name).apply()

    /** Última troca de óleo registrada (ponto de partida da contagem). */
    var oilBaseline: OilChangeBaseline?
        get() {
            val km = prefs.getInt("oil_km", -1)
            val date = prefs.getLong("oil_date", -1L)
            if (km < 0 || date < 0) return null
            return OilChangeBaseline(km, date)
        }
        set(value) {
            val e = prefs.edit()
            if (value == null) {
                e.remove("oil_km").remove("oil_date")
            } else {
                e.putInt("oil_km", value.odometerKmAtChange)
                e.putLong("oil_date", value.changeDateEpochMs)
            }
            e.apply()
        }

    /** Hodômetro atual (km), digitado pelo usuário nas Ajustes. */
    var odometerKm: Int
        get() = prefs.getInt("odometer_km", -1)
        set(value) = prefs.edit().putInt("odometer_km", value).apply()

    /** Nível de combustível manual (só vale quando o PID 0x2F não responde). */
    var manualFuelLevel: FuelMath.ManualFuelLevel
        get() = runCatching {
            FuelMath.ManualFuelLevel.valueOf(prefs.getString("fuel_manual", null) ?: "")
        }.getOrDefault(FuelMath.ManualFuelLevel.HALF)
        set(value) = prefs.edit().putString("fuel_manual", value.name).putFloat("fuel_manual_used", 0f).apply()

    /** O nível manual só se a pessoa marcou um: sem isso não se inventa meio tanque. */
    val manualFuelLevelOrNull: FuelMath.ManualFuelLevel?
        get() = if (prefs.contains("fuel_manual")) manualFuelLevel else null

    /** Litros gastos desde que o nível manual foi marcado. */
    var manualFuelUsedLiters: Float
        get() = prefs.getFloat("fuel_manual_used", 0f)
        set(value) = prefs.edit().putFloat("fuel_manual_used", value).apply()

    val manualFuelLitersLeft: Float?
        get() = manualFuelLevelOrNull?.let { (FuelMath.litersFromManual(it) - manualFuelUsedLiters).coerceAtLeast(0f) }

    fun clearManualFuel() = prefs.edit().remove("fuel_manual").remove("fuel_manual_used").apply()

    /** Placa do carro, só neste aparelho. */
    var carPlate: String
        get() = prefs.getString("car_plate", null) ?: ""
        set(value) = prefs.edit().putString("car_plate", value).apply()

    var roadCamera: RoadCamera
        get() = RoadCamera.entries.firstOrNull { it.name == prefs.getString("road_camera", null) } ?: RoadCamera.HIGH
        set(value) = prefs.edit().putString("road_camera", value.name).apply()

    /** Linha da rota pintada na pista da peça Estrada. */
    var routeLine: Boolean
        get() = prefs.getBoolean("route_line", true)
        set(value) = prefs.edit().putBoolean("route_line", value).apply()

    /** Cor da rota no minimapa neon e no asfalto. */
    var neonColor: NeonColor
        get() = NeonColor.entries.firstOrNull { it.name == prefs.getString("neon_color", null) } ?: NeonColor.GREEN
        set(value) = prefs.edit().putString("neon_color", value.name).apply()

    /** Minimapa neon só com setas, no lugar da linha. */
    var neonArrows: Boolean
        get() = prefs.getBoolean("neon_arrows", false)
        set(value) = prefs.edit().putBoolean("neon_arrows", value).apply()

    /** Minimapa neon sem anel nem fundo: só as ruas, a rota e a seta. */
    var neonGlass: Boolean
        get() = prefs.getBoolean("neon_glass", false)
        set(value) = prefs.edit().putBoolean("neon_glass", value).apply()

    /** Largura do degradê do mapinha transparente, em % de cada lado. */
    var neonFade: Int
        get() = prefs.getInt("neon_fade", 20).coerceIn(0, 45)
        set(value) = prefs.edit().putInt("neon_fade", value).apply()

    /** Um cartão pode ficar em cima do outro na tela inicial. */
    var cardOverlap: Boolean
        get() = prefs.getBoolean("card_overlap", true)
        set(value) = prefs.edit().putBoolean("card_overlap", value).apply()

    var roadLandscape: RoadLandscape
        get() = RoadLandscape.entries.firstOrNull { it.name == prefs.getString("road_landscape", null) } ?: RoadLandscape.NIGHT
        set(value) = prefs.edit().putString("road_landscape", value.name).apply()

    /** Quando avisar do farol apagado (padrão: dia e noite). */
    var headlightWarning: HeadlightWarning
        get() = HeadlightWarning.entries.firstOrNull { it.name == prefs.getString("headlight_warning", null) }
            ?: HeadlightWarning.ALWAYS
        set(value) = prefs.edit().putString("headlight_warning", value.name).apply()

    /** Alarme de temperatura do motor ligado, e em quantos graus. */
    var coolantAlert: Boolean
        get() = prefs.getBoolean("coolant_alert", true)
        set(value) = prefs.edit().putBoolean("coolant_alert", value).apply()

    var coolantAlertC: Int
        get() = prefs.getInt("coolant_alert_c", 110).coerceIn(FiestaConfig.COOLANT_ALERT_MIN_C, FiestaConfig.COOLANT_ALERT_MAX_C)
        set(value) = prefs.edit().putInt("coolant_alert_c", value).apply()

    /** Limite de velocidade próprio (só bipe), um para cidade e outro para estrada. */
    var speedAlert: Boolean
        get() = prefs.getBoolean("speed_alert", true)
        set(value) = prefs.edit().putBoolean("speed_alert", value).apply()

    var speedLimitCity: Int
        get() = prefs.getInt("speed_limit_city", 60)
        set(value) = prefs.edit().putInt("speed_limit_city", value).apply()

    var speedLimitRoad: Int
        get() = prefs.getInt("speed_limit_road", 110)
        set(value) = prefs.edit().putInt("speed_limit_road", value).apply()

    /** Sensores escolhidos na Oficina, na ordem; null = os de fábrica. */
    var workshopSensors: List<String>?
        get() = prefs.getString("workshop_sensors", null)?.split(',')?.filter { it.isNotEmpty() }
        set(value) = prefs.edit().apply { if (value == null) remove("workshop_sensors") else putString("workshop_sensors", value.joinToString(",")) }.apply()

    /** Posição da Casa para o minimapa (latitude, longitude). Null = não definida. */
    var homeLatLng: Pair<Double, Double>?
        get() {
            val lat = prefs.getString("home_lat", null)?.toDoubleOrNull() ?: return null
            val lng = prefs.getString("home_lng", null)?.toDoubleOrNull() ?: return null
            return lat to lng
        }
        set(value) {
            val e = prefs.edit()
            if (value == null) {
                e.remove("home_lat").remove("home_lng")
            } else {
                e.putString("home_lat", value.first.toString())
                e.putString("home_lng", value.second.toString())
            }
            e.apply()
        }

    /** O alerta de voz do Jarvis está ligado (padrão: ligado). */
    var voiceAlerts: Boolean
        get() = prefs.getBoolean("voice_alerts", true)
        set(value) = prefs.edit().putBoolean("voice_alerts", value).apply()

    /** Sinal escolhido na peça Medidor configurável (índice). */
    var gaugeSignalIndex: Int
        get() = prefs.getInt("gauge_signal_index", 0)
        set(value) = prefs.edit().putInt("gauge_signal_index", value).apply()

    /** Painel Street: fundo, efeitos, cores e trocas de marcha. */
    var streetBackdrop: StreetBackdrop
        get() = StreetBackdrop.entries.firstOrNull { it.name == prefs.getString("street_backdrop", null) } ?: StreetBackdrop.HALF
        set(value) = prefs.edit().putString("street_backdrop", value.name).apply()

    var streetEffects: StreetEffects
        get() = StreetEffects.entries.firstOrNull { it.name == prefs.getString("street_effects", null) } ?: StreetEffects.FULL
        set(value) = prefs.edit().putString("street_effects", value.name).apply()

    var streetThemeColors: Boolean
        get() = prefs.getBoolean("street_theme_colors", false)
        set(value) = prefs.edit().putBoolean("street_theme_colors", value).apply()

    var streetShifts: List<Int>
        get() = ShiftPoints.decode(prefs.getString("street_shifts", null))
        set(value) = prefs.edit().putString("street_shifts", ShiftPoints.encode(value)).apply()

    /** O que [RatioLearner] já contou do câmbio; null = nada. */
    var streetRatios: String?
        get() = prefs.getString("street_ratios", null)
        set(value) = prefs.edit().putString("street_ratios", value).apply()

    // ---- Histórico de viagens (uma viagem por linha) ----

    private fun encode(t: TripSummary): String = listOf(
        t.id.toString(),
        t.startedAtEpochMs.toString(),
        t.endedAtEpochMs.toString(),
        t.distanceKm.toString(),
        t.maxCoolantTempC?.toString() ?: "null",
        t.avgConsumptionKmPerLiter?.toString() ?: "null",
        t.fuelUsedLiters?.toString() ?: "null",
    ).joinToString("|")

    private fun decode(line: String): TripSummary? {
        val p = line.split("|")
        if (p.size != 7) return null
        return runCatching {
            TripSummary(
                id = p[0].toLong(),
                startedAtEpochMs = p[1].toLong(),
                endedAtEpochMs = p[2].toLong(),
                distanceKm = p[3].toFloat(),
                maxCoolantTempC = p[4].takeIf { it != "null" }?.toInt(),
                avgConsumptionKmPerLiter = p[5].takeIf { it != "null" }?.toFloat(),
                fuelUsedLiters = p[6].takeIf { it != "null" }?.toFloat(),
            )
        }.getOrNull()
    }

    /** Todas as viagens guardadas, da mais recente para a mais antiga. */
    fun loadTrips(): List<TripSummary> {
        val raw = prefs.getString("trips", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { decode(it) }
            .let { TripHistory.mostRecentFirst(it) }
    }

    /** Guarda uma viagem nova (mantém no máximo 30). */
    fun saveTrip(trip: TripSummary) {
        val trips = (listOf(trip) + loadTrips()).take(30)
        prefs.edit().putString("trips", trips.joinToString("\n") { encode(it) }).apply()
    }

    /** Apaga todo o histórico de viagens. */
    fun clearTrips() {
        prefs.edit().remove("trips").apply()
    }
}
