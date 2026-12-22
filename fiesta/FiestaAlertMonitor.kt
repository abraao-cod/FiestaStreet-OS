package com.fiestastreetos.fiesta

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.irvingguerra.litedash.Daylight
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.MainActivity
import com.irvingguerra.litedash.core.vehicle.Signal
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Vigia do carro: vive com o PROCESSO, não com a tela. Antes o alerta
 * de 110 °C morava na home e parava com Ajustes aberto ou com Waze /
 * Android Auto na frente. O OBD do LiteDash já continua conectado nesses
 * casos; aqui só se lê o barramento e se toca o som.
 *
 * Tudo na thread principal, a mesma em que o barramento é escrito.
 */
object FiestaAlertMonitor {
    /** O que a tela mostra (estado do Compose). */
    var coolantActive by mutableStateOf(false)
        private set
    var coolantMuted by mutableStateOf(false)
        private set
    var coolantC by mutableStateOf<Int?>(null)
        private set
    var headlightActive by mutableStateOf(false)
        private set
    /** O botão da simulação só aparece com o carro parado. */
    var canSimulate by mutableStateOf(true)
        private set
    var averageKmPerLiter by mutableStateOf<Float?>(null)
        private set

    /** Farol lido pela home (o detector do LiteDash só existe em tela). */
    var headlightsOn: Boolean? = null

    private val coolant = CoolantAlarm()
    private val headlight = HeadlightAlarm()
    private var realFuel = FuelSession()
    private var simFuel = FuelSession()
    private var wasSimulating = false
    private var simulatingSince = 0L
    private var fuelSignal: String? = null
    private var pendingLiters = 0f
    private var night = false
    private var nightCheckedAt = -NIGHT_EVERY_MS
    private var started = false

    fun muteCoolant() {
        coolant.mute()
        coolantMuted = coolant.muted
    }

    fun muteHeadlight() {
        headlight.mute()
        headlightActive = false
    }

    /** Liga uma vez por processo; chamar de novo não faz nada. */
    fun start(context: Context, d: Dependencies) {
        if (started) return
        started = true
        val app = context.applicationContext
        val prefs = FiestaPrefs(app)
        val voice = JarvisVoiceEngine(app)
        // Pede ao OBD o que precisa mesmo sem nenhuma peça na tela.
        d.bus.want(Signal.COOLANT)
        d.bus.want(Signal.SPEED)
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            while (true) {
                runCatching { tick(app, d, prefs, voice) }
                delay(TICK_MS)
            }
        }
    }

    private fun tick(context: Context, d: Dependencies, prefs: FiestaPrefs, voice: JarvisVoiceEngine) {
        val now = SystemClock.elapsedRealtime()
        val silent = d.obdIfCreated()?.carSilent == true
        val realCoolant = if (silent) null else d.bus.real(Signal.COOLANT)
        val realSpeed = d.bus.real(Signal.SPEED)

        // Simulação: nunca por cima do carro andando ou esquentando.
        if (FiestaSimulation.enabled && !wasSimulating) {
            simulatingSince = now
            simFuel = FuelSession()
        }
        if (FiestaSimulation.enabled &&
            (simulationMustStop(realSpeed, realCoolant) || now - simulatingSince >= SIMULATION_MAX_MS)
        ) {
            FiestaSimulation.stop(d)
        }
        val simulating = FiestaSimulation.enabled
        wasSimulating = simulating
        canSimulate = !simulationMustStop(realSpeed, realCoolant)

        // Arrefecimento.
        val temp = if (simulating) d.bus.value(Signal.COOLANT) else realCoolant
        val sound = coolant.step(temp, now)
        coolantActive = coolant.active
        coolantMuted = coolant.muted
        if (temp != null) coolantC = temp.toInt()
        if (sound.beep) voice.beep()
        if (sound.speak && prefs.voiceAlerts) {
            val said = voice.speak(
                "Atenção: temperatura do arrefecimento em ${temp?.toInt()} graus, acima de " +
                    "${FiestaConfig.COOLANT_ALERT_C}. Encosta e deixa esfriar!",
            )
            if (said) coolant.spoken(now)
        }

        // Farol: só com o app à vista, que é quando a leitura está em dia.
        if (MainActivity.anyVisible) {
            if (now - nightCheckedAt >= NIGHT_EVERY_MS) {
                nightCheckedAt = now
                night = isNight(context)
            }
            val ring = headlight.step(
                headlightsOn, d.bus.value(Signal.SPEED), night || simulating, prefs.headlightWarning, now,
            )
            headlightActive = headlight.active
            // O superaquecimento fala primeiro.
            if (ring && !coolant.active) {
                voice.beep()
                if (prefs.voiceAlerts) voice.speak("Ligue o farol!")
            }
        }

        fuel(d, prefs, now, simulating, silent)
    }

    private fun fuel(d: Dependencies, prefs: FiestaPrefs, now: Long, simulating: Boolean, silent: Boolean) {
        // Pede só um dos dois, como o LiteDash: 5E se o carro der, senão MAF.
        val obd = d.obdIfCreated()
        val wanted = if (obd == null || obd.canRead(Signal.FUEL_RATE)) Signal.FUEL_RATE else Signal.MAF
        if (wanted != fuelSignal) {
            fuelSignal?.let(d.bus::unwant)
            d.bus.want(wanted)
            fuelSignal = wanted
        }
        val used = realFuel.add(
            d.bus.real(Signal.SPEED),
            if (silent) null else FuelSession.litersPerHour(d.bus.real(Signal.FUEL_RATE), d.bus.real(Signal.MAF)),
            now,
        )
        // O nível manual vai baixando com o que já foi gasto.
        pendingLiters += used
        if (pendingLiters >= 0.05f) {
            prefs.manualFuelUsedLiters += pendingLiters
            pendingLiters = 0f
        }
        if (simulating) simFuel.add(d.bus.value(Signal.SPEED), d.bus.value(Signal.FUEL_RATE), now)
        averageKmPerLiter = (if (simulating) simFuel else realFuel).average
    }

    /** Pelo sol com a última localização; sem permissão, das 18h às 6h. */
    private fun isNight(context: Context): Boolean {
        val located = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (located) return Daylight.state(context).first
        return Calendar.getInstance().get(Calendar.HOUR_OF_DAY).let { it >= 18 || it < 6 }
    }

    private const val TICK_MS = 1_000L
    private const val NIGHT_EVERY_MS = 5 * 60_000L
    private const val SIMULATION_MAX_MS = 10 * 60_000L
}
