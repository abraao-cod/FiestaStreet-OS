package com.fiestastreetos.fiesta

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import com.irvingguerra.litedash.Preferences
import com.irvingguerra.litedash.lightsNow

/**
 * Farol detectado pelo brilho da tela (pedido do Abraão em 22/12/2026).
 *
 * Na Essgoo dele, ligar o farol derruba o brilho de 177 para 20 (escala
 * 0–255 do slider da barra de notificação), mesmo com brilho manual, e
 * desligar volta — é o MCU forçando o modo noite pelo fio ILL. O
 * "Aprender" do LiteDash não ofereceu o brilho como candidato na
 * central dele, então aqui o brilho entra como fonte automática, sem
 * precisar aprender nada: caiu pra perto de 20, farol aceso; voltou
 * pra cima, farol apagado.
 *
 * Prioridade: quem manda continua sendo o sinal aprendido ou o de
 * fábrica (NWD) do LiteDash — esta fonte só é consultada quando não
 * há nenhum dos dois (ver o ponto de ligação em rememberLightsNight,
 * seção 15 do apply-fiesta.py). E se o próprio app estiver escrevendo
 * o brilho do sistema (brilho pelo sol em todos os apps), o brilho
 * não serve de sinal — mesma proteção do brightnessCandidate do
 * LiteDash, senão o app leria a própria escrita como farol.
 *
 * Limiares com histerese, a partir do 177→20 medido no carro:
 * aceso até 50 (bem acima dos 20 do modo noite, folga pra variação
 * do MCU), apagado de 100 pra cima (bem abaixo dos 177 do dia, folga
 * pra ele baixar um pouco o brilho manual sem virar "farol aceso").
 * Entre 51 e 99 mantém o último estado; começando nessa faixa, fica
 * sem leitura (null) até sair dela. Ressalva conhecida: brilho
 * manual bem baixo (<= 50) à noite é lido como farol aceso.
 */
internal const val FIESTA_BRIGHTNESS_LIGHTS_ON_MAX = 50
internal const val FIESTA_BRIGHTNESS_LIGHTS_OFF_MIN = 100

/** Estado do farol pelo brilho [brightness], com histerese sobre [previous]. */
internal fun fiestaBrightnessLights(brightness: Int?, previous: Boolean?): Boolean? = when {
    brightness == null -> null
    brightness <= FIESTA_BRIGHTNESS_LIGHTS_ON_MAX -> true
    brightness >= FIESTA_BRIGHTNESS_LIGHTS_OFF_MIN -> false
    else -> previous
}

/** Brilho atual da tela (0–255) como o Android enxerga; null se não der pra ler. */
private fun readScreenBrightness(context: android.content.Context): Int? = try {
    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
} catch (_: Settings.SettingNotFoundException) {
    null
} catch (_: SecurityException) {
    null
}

/**
 * O farol agora, sem tela: com o Android Auto na frente a home não
 * recompõe, e o aviso precisa continuar. As mesmas fontes, na mesma ordem,
 * de rememberLightsNight. [previous] = o que se sabia (histerese do brilho).
 */
internal fun fiestaLightsNow(context: android.content.Context, prefs: Preferences, previous: Boolean?): Boolean? {
    if (FiestaSimulation.enabled) return FiestaSimulation.headlights
    lightsNow(context, prefs)?.let { return it }
    if (prefs.brightnessBySun && prefs.brightnessAllApps && Settings.System.canWrite(context)) return null
    return fiestaBrightnessLights(readScreenBrightness(context), previous)
}

/**
 * O brilho da tela ao vivo, escutando o ajuste (ContentObserver, sem
 * polling). Serve de medidor de prova no diagnóstico: ligar o farol
 * tem que derrubar o número na hora.
 */
@Composable
fun rememberFiestaScreenBrightness(): Int? {
    val context = LocalContext.current
    var brightness by remember { mutableStateOf(readScreenBrightness(context)) }
    DisposableEffect(Unit) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                brightness = readScreenBrightness(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, observer,
        )
        brightness = readScreenBrightness(context)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    // Algumas ROM escrevem o ajuste sem avisar o observador: relê ao
    // voltar pro primeiro plano, igual ao rememberLightsNight.
    LifecycleStartEffect(Unit) {
        brightness = readScreenBrightness(context)
        onStopOrDispose { }
    }
    return brightness
}

/**
 * Farol pelo brilho, com histerese. Null = sem leitura (brilho na
 * faixa do meio sem estado anterior, ajuste ilegível, ou o próprio
 * app escrevendo o brilho do sistema).
 */
@Composable
fun rememberFiestaBrightnessLights(prefs: Preferences): Boolean? {
    val context = LocalContext.current
    val brightness = rememberFiestaScreenBrightness()
    // Mesma proteção do brightnessCandidate: se o app escreve o brilho
    // do sistema (sol + todos os apps + permissão), ele não é sinal.
    val ownBrightness = prefs.brightnessBySun && prefs.brightnessAllApps &&
        Settings.System.canWrite(context)
    var lights by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(brightness, ownBrightness) {
        lights = if (ownBrightness) null else fiestaBrightnessLights(brightness, lights)
    }
    // Modo simulação manda no farol enquanto ativo (22/12/2026).
    return if (FiestaSimulation.enabled) FiestaSimulation.headlights else lights
}
