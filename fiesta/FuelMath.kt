package com.fiestastreetos.fiesta

/**
 * Consumo, nível de combustível e autonomia estimada.
 *
 * Fonte dos dados: PIDs do OBD via ELM327. Quando o Fiesta não responder o
 * PID 0x2F (nível de combustível), o usuário informa o nível manualmente
 * (tanque cheio / meio / reserva) e o app estima a partir do consumo.
 */
object FuelMath {

    /**
     * Consumo médio em km/l a partir de distância e litros consumidos.
     * Retorna null quando não há dados suficientes.
     */
    fun averageConsumptionKmPerLiter(distanceKm: Float?, litersUsed: Float?): Float? {
        if (distanceKm == null || litersUsed == null) return null
        if (distanceKm <= 0f || litersUsed <= 0f) return null
        return distanceKm / litersUsed
    }

    /**
     * Autonomia restante estimada em km: litros no tanque × consumo médio.
     * Sem consumo médio conhecido, retorna null (não inventar número).
     */
    fun estimatedRangeKm(litersInTank: Float?, avgKmPerLiter: Float?): Float? {
        if (litersInTank == null || avgKmPerLiter == null) return null
        if (litersInTank <= 0f || avgKmPerLiter <= 0f) return null
        return litersInTank * avgKmPerLiter
    }

    /** Litros no tanque a partir do percentual do PID 0x2F. */
    fun litersFromPercent(fuelPercent: Int?): Float? {
        if (fuelPercent == null) return null
        return FiestaConfig.FUEL_TANK_LITERS * fuelPercent / 100f
    }

    /** Nível manual (fallback quando o PID 0x2F não responde): fração do tanque. */
    enum class ManualFuelLevel(val fraction: Float, val label: String) {
        FULL(1.0f, "Tanque cheio"),
        THREE_QUARTERS(0.75f, "3/4 do tanque"),
        HALF(0.5f, "Meio tanque"),
        QUARTER(0.25f, "1/4 do tanque"),
        RESERVE(0.1f, "Na reserva"),
    }

    fun litersFromManual(level: ManualFuelLevel): Float =
        FiestaConfig.FUEL_TANK_LITERS * level.fraction
}
