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
import com.irvingguerra.litedash.core.vehicle.Source
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Os três alertas com cartão no topo. */
enum class AlertKind { HEAT, SPEED, HEADLIGHT }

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
    /** Subindo, antes do alarme: cartão amarelo, sem som. */
    var coolantWarming by mutableStateOf(false)
        private set
    var speedActive by mutableStateOf(false)
        private set
    var speedZone by mutableStateOf(SpeedZone.CITY)
        private set
    /** A velocidade do cartão e o limite que ela passou. */
    var speedKmh by mutableStateOf(0)
        private set
    var speedLimit by mutableStateOf(0)
        private set
    /** Cartão de exemplo do botão Testar. */
    var testing by mutableStateOf<AlertKind?>(null)
        private set
    val anyCard: Boolean
        get() = coolantActive || coolantWarming || speedActive || headlightActive || testing != null
    /** Nosso alarme de temperatura está ligado: o do LiteDash não repete o aviso. */
    var coversHeat by mutableStateOf(true)
    var headlightActive by mutableStateOf(false)
        private set
    /** O botão da simulação só aparece com o carro parado. */
    var canSimulate by mutableStateOf(true)
        private set
    var averageKmPerLiter by mutableStateOf<Float?>(null)
        private set

    /** Farol lido pela home; com outro app na frente, por [fiestaLightsNow]. */
    var headlightsOn: Boolean? = null

    private val coolant = CoolantAlarm()
    private val headlight = HeadlightAlarm()
    private val speedAlarm = SpeedAlarm()
    private var voice: JarvisVoiceEngine? = null
    private var testUntil = 0L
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
        coolantWarming = coolant.warming
    }

    fun muteSpeed() {
        speedAlarm.mute()
        speedActive = false
    }

    fun chooseZone(zone: SpeedZone) {
        speedAlarm.choose(zone)
        speedZone = zone
        speedActive = false
    }

    /** Botão Testar: o cartão, o bipe e a voz como num alerta de verdade. */
    fun test(kind: AlertKind, prefs: FiestaPrefs) {
        testing = kind
        testUntil = SystemClock.elapsedRealtime() + TEST_MS
        voice?.beep()
        if (prefs.voiceAlerts) when (kind) {
            AlertKind.HEAT -> voice?.speak("Teste. Motor quente demais. Encoste e deixe esfriar!")
            AlertKind.HEADLIGHT -> voice?.speak("Teste. Ligue o farol!")
            AlertKind.SPEED -> Unit
        }
    }

    fun endTest() {
        testing = null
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
        this.voice = voice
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
        if (simulating != wasSimulating) {
            // Senão o "Motor quente demais" da simulação seguia na tela depois dela.
            coolant.clear()
            headlight.clear()
            speedAlarm.choose(SpeedZone.CITY)
        }
        wasSimulating = simulating
        canSimulate = !simulationMustStop(realSpeed, realCoolant)

        if (testing != null && now >= testUntil) testing = null

        // Arrefecimento.
        FiestaConfig.COOLANT_ALERT_C = prefs.coolantAlertC
        coversHeat = prefs.coolantAlert
        if (!coversHeat) coolant.clear()
        val temp = if (simulating) d.bus.value(Signal.COOLANT) else realCoolant
        val sound = if (coversHeat) coolant.step(temp, now) else CoolantAlarm.Sound(beep = false, speak = false)
        coolantActive = coolant.active
        coolantMuted = coolant.muted
        coolantWarming = coolant.warming
        if (temp != null) coolantC = temp.toInt()
        if (sound.beep) voice.beep()
        if (sound.speak && prefs.voiceAlerts) {
            val said = voice.speak(
                "Atenção: temperatura do arrefecimento em ${temp?.toInt()} graus, acima de " +
                    "${FiestaConfig.COOLANT_ALERT_C}. Encosta e deixa esfriar!",
            )
            if (said) coolant.spoken(now)
        }

        // Farol: com outro app na frente (Android Auto) a tela não atualiza
        // a leitura; aí ela é lida direto. O GPS para junto com a tela:
        // nesse caso a velocidade vem do OBD, e sem ela não há aviso.
        if (!MainActivity.anyVisible) headlightsOn = fiestaLightsNow(context, d.prefs, headlightsOn)
        if (now - nightCheckedAt >= NIGHT_EVERY_MS) {
            nightCheckedAt = now
            night = isNight(context)
        }
        // Adaptador ligado com o carro mudo guarda a última velocidade: não vale.
        val speed = d.bus.value(Signal.SPEED).takeUnless { silent && d.bus.source(Signal.SPEED) == Source.OBD }
        val ring = headlight.step(headlightsOn, speed, night || simulating, prefs.headlightWarning, now)
        headlightActive = headlight.active
        // O superaquecimento fala primeiro.
        if (ring && !coolant.active) {
            voice.beep()
            if (prefs.voiceAlerts) voice.speak("Ligue o farol!")
        }

        // Limite de velocidade: só bipe. Com o motor fervendo, ele espera.
        val fast = speedAlarm.step(speed, prefs.speedLimitCity, prefs.speedLimitRoad, prefs.speedAlert, now)
        speedActive = speedAlarm.active
        speedZone = speedAlarm.zone
        speedLimit = if (speedZone == SpeedZone.ROAD) prefs.speedLimitRoad else prefs.speedLimitCity
        if (speedActive && speed != null) speedKmh = speed.roundToInt()
        if (fast && !coolant.active) voice.beep()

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

    private const val TEST_MS = 6_000L
    private const val TICK_MS = 1_000L
    private const val NIGHT_EVERY_MS = 5 * 60_000L
    private const val SIMULATION_MAX_MS = 10 * 60_000L
}
