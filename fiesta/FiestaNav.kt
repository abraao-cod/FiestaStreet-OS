package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.MediaScreen
import com.irvingguerra.litedash.MediaTab
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.feature.apps.App
import com.irvingguerra.litedash.rememberObd

/** Telas do FiestaStreet-OS. */
enum class FiestaScreen(val label: String) {
    HOME("Início"),
    JARVIS("Jarvis"),
    DIAGNOSTICS("Diagnóstico"),
    TRIPS("Viagens"),
    MAP("Mapa"),
    SETTINGS("Ajustes"),
}

/** Todos os dados do carro que as telas do Fiesta mostram, lidos do barramento. */
data class FiestaCarState(
    val coolantTempC: Int?,
    val fuelPercent: Int?,
    val speedKmh: Float?,
    val rpm: Float?,
    val consumptionKmPerLiter: Float?,
    val fuelRateLh: Float?,
    val voltage: Float?,
    val intakeTempC: Int?,
    val throttlePercent: Int?,
    val loadPercent: Int?,
    val obdConnected: Boolean,
    val obdStateName: String,
    val snapshot: CarSnapshot,
    val mood: JarvisMood,
    val moodPhrase: String,
)

/**
 * Raiz do FiestaStreet-OS, ligada ao LiteDash pelo `Home`.
 *
 * Lê os sinais do carro do [VehicleBus][com.irvingguerra.litedash.core.vehicle.VehicleBus]
 * (o OBD só pergunta o que está sendo mostrado), resolve o humor do Jarvis,
 * dispara o alerta de temperatura (visual + som + voz), grava as viagens e
 * troca entre as telas. Os atalhos para o LiteDash (mapa em tela cheia,
 * música, Android Auto, ajustes do OBD) chegam por lambdas do `Home`.
 */
@Composable
fun FiestaNav(
    d: Dependencies,
    apps: List<App>,
    onExitToLiteDash: () -> Unit,
    onOpenProjection: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenRadioSettings: () -> Unit,
    onOpenObdSettings: () -> Unit,
    onShowGuide: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    var theme by remember { mutableStateOf(prefs.theme) }
    var screen by remember { mutableStateOf(FiestaScreen.HOME) }
    var reverseOpen by remember { mutableStateOf(false) }
    var reverseOn by remember { mutableStateOf(false) }
    var mediaOpen by remember { mutableStateOf(false) }
    var mediaTab by remember { mutableStateOf(MediaTab.MUSIC) }

    // Voz do Jarvis (TTS pt-BR). Nasce aqui e morre ao sair do Fiesta.
    val voiceEngine = remember { JarvisVoiceEngine(context) }
    var speaking by remember { mutableStateOf(false) }
    DisposableEffect(voiceEngine) {
        voiceEngine.observeSpeaking { speaking = it }
        onDispose { voiceEngine.shutdown() }
    }

    // OBD: conecta sozinho no adaptador já guardado (mesma regra do LiteDash).
    val obdRepo = rememberObd(d)
    val obdConnected = obdRepo?.state?.name == "ON"

    // Sinais do carro (cada watch avisa o OBD do que mostrar).
    val coolant = d.bus.watch(Signal.COOLANT)
    val fuel = d.bus.watch(Signal.FUEL)
    val speed = d.bus.watch(Signal.SPEED)
    val rpm = d.bus.watch(Signal.RPM)
    val consumption = d.bus.watch(Signal.CONSUMPTION)
    val fuelRate = d.bus.watch(Signal.FUEL_RATE)
    val voltage = d.bus.watch(Signal.VOLTAGE)
    val intake = d.bus.watch(Signal.INTAKE)
    val throttle = d.bus.watch(Signal.THROTTLE)
    val load = d.bus.watch(Signal.LOAD)

    // Falha nova: conta DTCs e avisa quando aumenta.
    val report = obdRepo?.lastReport
    val dtcCount = (report?.stored?.size ?: 0) + (report?.pending?.size ?: 0)
    var prevDtcCount by remember { mutableIntStateOf(-1) }
    var faultAlert by remember { mutableStateOf(false) }
    LaunchedEffect(dtcCount) {
        if (prevDtcCount < 0) prevDtcCount = dtcCount
        else if (dtcCount > prevDtcCount) {
            faultAlert = true
            prevDtcCount = dtcCount
        }
    }
    // Ao abrir o Diagnóstico, o aviso de falha nova é considerado visto.
    LaunchedEffect(screen) {
        if (screen == FiestaScreen.DIAGNOSTICS) faultAlert = false
    }

    val snapshot = CarSnapshot(
        coolantTempC = coolant?.toInt(),
        fuelLevelPercent = fuel?.toInt(),
        rpm = rpm?.toInt(),
        speedKmh = speed?.toInt(),
        hasNewFault = faultAlert,
        obdConnected = obdConnected,
        engineRunning = (rpm ?: 0f) > 0f,
    )
    val mood = JarvisMoodResolver.resolve(snapshot)
    val phrase = JarvisMoodResolver.phrase(mood, snapshot)
    val car = FiestaCarState(
        coolantTempC = snapshot.coolantTempC,
        fuelPercent = snapshot.fuelLevelPercent,
        speedKmh = speed,
        rpm = rpm,
        consumptionKmPerLiter = consumption,
        fuelRateLh = fuelRate,
        voltage = voltage,
        intakeTempC = intake?.toInt(),
        throttlePercent = throttle?.toInt(),
        loadPercent = load?.toInt(),
        obdConnected = obdConnected,
        obdStateName = obdRepo?.state?.name ?: "OFF",
        snapshot = snapshot,
        mood = mood,
        moodPhrase = phrase,
    )

    // Gravador de viagens (amostra o barramento e salva ao fim da viagem).
    val recorder = remember(d.bus, prefs) { FiestaTripRecorder(d.bus, prefs) }
    LaunchedEffect(recorder) { recorder.run() }

    // Alerta de temperatura: visual + som + voz, tudo junto.
    val alertActive = (car.coolantTempC ?: 0) >= FiestaConfig.COOLANT_ALERT_C
    var alertMuted by remember { mutableStateOf(false) }
    var lastSpokenAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(alertActive) {
        if (!alertActive) alertMuted = false
    }
    LaunchedEffect(car.coolantTempC) {
        val temp = car.coolantTempC ?: return@LaunchedEffect
        if (temp >= FiestaConfig.COOLANT_ALERT_C && !alertMuted) {
            voiceEngine.beep()
            if (prefs.voiceAlerts) {
                val now = System.currentTimeMillis()
                if (now - lastSpokenAt >= JarvisVoice.ALERT_REPEAT_INTERVAL_MS) {
                    lastSpokenAt = now
                    voiceEngine.speak(phrase)
                }
            }
        }
    }

    FiestaTheme(theme) {
        val p = LocalFiestaPalette.current
        Box(
            Modifier
                .fillMaxSize()
                .background(p.background),
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (screen) {
                        FiestaScreen.HOME -> FiestaHomeScreen(
                            car = car,
                            music = d.music,
                            prefs = prefs,
                            onOpenJarvis = { screen = FiestaScreen.JARVIS },
                            onOpenDiagnostics = {
                                faultAlert = false
                                screen = FiestaScreen.DIAGNOSTICS
                            },
                            onOpenTrips = { screen = FiestaScreen.TRIPS },
                            onOpenMap = { screen = FiestaScreen.MAP },
                            onOpenMedia = { mediaTab = MediaTab.MUSIC; mediaOpen = true },
                            onOpenProjection = onOpenProjection,
                            onOpenReverse = { reverseOpen = true },
                            onOpenObdSettings = onOpenObdSettings,
                            onOpenSettings = { screen = FiestaScreen.SETTINGS },
                        )
                        FiestaScreen.JARVIS -> FiestaJarvisScreen(
                            car = car,
                            speaking = speaking,
                            onSpeak = { text ->
                                if (text.isBlank()) voiceEngine.stop()
                                else voiceEngine.speak(text)
                            },
                        )
                        FiestaScreen.DIAGNOSTICS -> FiestaDiagnosticsScreen(car = car, obd = obdRepo)
                        FiestaScreen.TRIPS -> FiestaTripsScreen(prefs = prefs)
                        FiestaScreen.MAP -> FiestaMapScreen(
                            d = d,
                            apps = apps,
                            onOffline = onOpenAppSettings,
                            onGo = onShowGuide,
                            close = { screen = FiestaScreen.HOME },
                        )
                        FiestaScreen.SETTINGS -> FiestaSettingsScreen(
                            prefs = prefs,
                            onThemeChanged = { theme = it },
                            onExitToLiteDash = onExitToLiteDash,
                        )
                    }
                }
                // Barra de navegação (o mapa em tela cheia tem o próprio fechar).
                if (screen != FiestaScreen.MAP) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(p.surface)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        for (item in FiestaScreen.entries) {
                            if (item == FiestaScreen.MAP) continue
                            FiestaButton(
                                item.label,
                                { screen = item },
                                Modifier.weight(1f),
                                primary = screen == item,
                            )
                        }
                    }
                }
            }

            // Música em tela cheia (LiteDash).
            if (mediaOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(p.background)
                        .padding(6.dp),
                ) {
                    MediaScreen(
                        d = d,
                        tab = mediaTab,
                        onTab = { mediaTab = it },
                        close = { mediaOpen = false },
                        onRadioSettings = onOpenRadioSettings,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Câmera de ré em tela cheia.
            if (reverseOpen) {
                FiestaReverseScreen(
                    showing = reverseOn,
                    onToggle = { reverseOn = it },
                    close = { reverseOpen = false; reverseOn = false },
                )
            }

            // Faixa de alerta de temperatura no topo.
            if (alertActive) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .background(p.danger, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Column {
                        FiestaText(
                            "ALERTA: temperatura em ${car.coolantTempC} °C — encoste e deixe o motor esfriar!",
                            size = 16.sp,
                            color = androidx.compose.ui.graphics.Color.White,
                            bold = true,
                        )
                        VGap(6.dp)
                        Row {
                            FiestaButton(
                                "Entendido (silenciar voz)",
                                { alertMuted = true },
                                Modifier,
                            )
                        }
                    }
                }
            }
        }
    }
}
