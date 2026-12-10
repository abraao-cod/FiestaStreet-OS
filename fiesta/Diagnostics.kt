package com.fiestastreetos.fiesta

/**
 * Catálogo da tela de Diagnóstico OBD completo.
 *
 * Mostra todos os dados que o OBD fornecer: PIDs ao vivo, códigos de falha
 * (DTC) e freeze frame. O LiteDash já lê PIDs e DTCs
 * (`feature/obd/Pids.kt`, `Codes.kt`, `Health.kt`); esta lista é o que a
 * tela de Diagnóstico do FiestaStreet-OS exibe, agrupada por categoria.
 * PIDs que o Fiesta não responder aparecem como "sem resposta" — nunca
 * inventar valor.
 */
data class PidInfo(
    val pid: Int,
    val name: String,
    val unit: String,
)

object Diagnostics {

    val ENGINE = listOf(
        PidInfo(0x05, "Temperatura do arrefecimento", "°C"),
        PidInfo(0x0C, "Rotação do motor", "rpm"),
        PidInfo(0x0D, "Velocidade do veículo", "km/h"),
        PidInfo(0x0F, "Temperatura do ar de admissão", "°C"),
        PidInfo(0x11, "Posição do acelerador", "%"),
        PidInfo(0x42, "Tensão do módulo de controle", "V"),
    )

    val FUEL = listOf(
        PidInfo(0x2F, "Nível de combustível no tanque", "%"),
        PidInfo(0x5E, "Taxa de consumo de combustível", "L/h"),
    )

    val EMISSIONS = listOf(
        PidInfo(0x01, "Monitores e status (MIL)", ""),
        PidInfo(0x03, "Códigos de falha (DTC)", ""),
        PidInfo(0x04, "Apagar códigos de falha", ""),
    )

    val ALL: List<PidInfo> = ENGINE + FUEL + EMISSIONS

    /** Grupos exibidos na tela de Diagnóstico. */
    val GROUPS = mapOf(
        "Motor" to ENGINE,
        "Combustível" to FUEL,
        "Emissões / Falhas" to EMISSIONS,
    )
}
