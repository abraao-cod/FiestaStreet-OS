package com.fiestastreetos.fiesta

/**
 * Constantes da v1 do FiestaStreet-OS.
 *
 * Lógica própria do projeto, escrita do zero. Os valores de temperatura foram
 * definidos com o usuário (Fiesta Rocam 2014 1.6): acima de 110 °C já preocupa.
 * Os limites de "atenção" e "crítico" são pontos de partida e devem ser
 * ajustados depois do teste real com o ELM327 no carro.
 */
object FiestaConfig {

    /** PID OBD-II da temperatura do líquido de arrefecimento (SAE J1979). */
    const val PID_COOLANT_TEMP = 0x05

    /** PID OBD-II do nível de combustível no tanque. */
    const val PID_FUEL_LEVEL = 0x2F

    /** PID OBD-II da rotação do motor. */
    const val PID_RPM = 0x0C

    /** PID OBD-II da velocidade do veículo. */
    const val PID_SPEED = 0x0D

    /** PID OBD-II da temperatura do ar de admissão. */
    const val PID_INTAKE_AIR_TEMP = 0x0F

    /** PID OBD-II da tensão da bateria / módulo de controle. */
    const val PID_CONTROL_MODULE_VOLTAGE = 0x42

    /** Alarme do motor (padrão 110 °C, definido pelo usuário). Muda em Ajustes → Fiesta → Alertas. */
    @Volatile
    var COOLANT_ALERT_C = 110

    /** O amarelo vem 5 °C antes do alarme. */
    val COOLANT_WARN_C get() = COOLANT_ALERT_C - 5

    /** Entre estes valores dá para escolher o alarme. */
    const val COOLANT_ALERT_MIN_C = 100
    const val COOLANT_ALERT_MAX_C = 115

    /** Motor real nesta temperatura: a simulação para, seja qual for o alarme. */
    const val SIMULATION_STOP_C = 105

    /** Ponto de partida para "crítico" — confirmar no teste real. */
    const val COOLANT_CRITICAL_C = 112

    /** Abaixo disso o Jarvis avisa que está na hora de abastecer. */
    const val FUEL_LOW_PERCENT = 15

    /** Capacidade do tanque do Fiesta Rocam 2014 (litros) — confirmar no manual. */
    const val FUEL_TANK_LITERS = 54f

    /** Troca de óleo: intervalo por km (o que vencer primeiro vale). */
    const val OIL_CHANGE_KM = 10_000

    /** Troca de óleo: intervalo por dias (o que vencer primeiro vale). */
    const val OIL_CHANGE_DAYS = 365

    /** Aviso antecipado da troca de óleo (km restantes). */
    const val OIL_WARN_KM = 500

    /** Nome do adaptador OBD esperado (ELM327 Mini, Bluetooth clássico). */
    const val ELM327_NAME_HINT = "ELM327"

    /** PIN usual de pareamento do ELM327 Mini. */
    val ELM327_COMMON_PINS = listOf("1234", "0000")
}
