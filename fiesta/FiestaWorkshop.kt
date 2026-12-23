package com.fiestastreetos.fiesta

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.MyCarTop
import com.irvingguerra.litedash.SettingsCard
import com.irvingguerra.litedash.Sparkline
import com.irvingguerra.litedash.SystemTiles
import com.irvingguerra.litedash.core.ui.Button
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.vehicle.Signal
import com.irvingguerra.litedash.core.vehicle.watch
import com.irvingguerra.litedash.currentLocale
import com.irvingguerra.litedash.feature.obd.EngineAlert
import com.irvingguerra.litedash.feature.obd.EngineReport
import com.irvingguerra.litedash.feature.obd.HealthLevel
import com.irvingguerra.litedash.feature.obd.SystemHealth
import com.irvingguerra.litedash.feature.obd.describe
import com.irvingguerra.litedash.readableSignals
import com.irvingguerra.litedash.rememberHealth
import com.irvingguerra.litedash.rememberSeries
import com.irvingguerra.litedash.sensorName
import com.irvingguerra.litedash.sensorText
import com.irvingguerra.litedash.zoneName

/**
 * Oficina → Saúde, refeita em 23/12/2026: o carro escolhido visto do alto e, ao
 * lado, os sensores que a pessoa quis. Os piscas só ligam com código de
 * falha confirmado; código pendente e motor quente marcam a peça, sem pisca.
 * Os sistemas do LiteDash continuam embaixo, inteiros.
 */
@Composable
internal fun FiestaHealth(
    d: Dependencies,
    report: EngineReport?,
    connected: Boolean,
    reading: Boolean = false,
    onRead: (() -> Unit)? = null,
    onCodes: () -> Unit = {},
    onTires: () -> Unit = {},
) {
    val health = rememberHealth(d, report, connected)
    val context = LocalContext.current
    val prefs = remember { FiestaPrefs(context) }
    var saved by remember { mutableStateOf(prefs.workshopSensors) }
    fun save(list: List<String>?) {
        saved = list
        prefs.workshopSensors = list
    }
    val readable = if (connected) readableSignals(d) else emptyList()
    val shown = SensorChoice.shown(saved, readable)
    var editing by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth > 600.dp
        when {
            editing && wide -> Row(Modifier.height(PANE_HEIGHT), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1.25f).verticalScroll(rememberScrollState())) {
                    EditHeader({ save(null) }) { editing = false }
                    SensorGrid(d, shown, connected, editing = true, onRemove = { save(SensorChoice.remove(saved, it)) }) { a, b -> save(SensorChoice.move(saved, a, b)) }
                }
                AddList(readable, saved, Modifier.weight(1f).fillMaxHeight()) { save(SensorChoice.add(saved, it)) }
            }
            editing -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditHeader({ save(null) }) { editing = false }
                SensorGrid(d, shown, connected, editing = true, onRemove = { save(SensorChoice.remove(saved, it)) }) { a, b -> save(SensorChoice.move(saved, a, b)) }
                AddList(readable, saved, Modifier.fillMaxWidth().height(320.dp)) { save(SensorChoice.add(saved, it)) }
            }
            wide -> Row(Modifier.height(PANE_HEIGHT), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CarPane(d, health, report, connected, reading, onCodes, Modifier.weight(1.25f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    SensorsHeader { editing = true }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { SensorGrid(d, shown, connected) }
                }
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CarPane(d, health, report, connected, reading, onCodes, Modifier.fillMaxWidth().height(340.dp))
                SensorsHeader { editing = true }
                SensorGrid(d, shown, connected)
            }
        }
    }
    if (!editing) SettingsCard("Sistemas") {
        SystemTiles(d, health, report, connected, onCodes, onTires)
        val line = listOfNotNull(d.obd.target?.name, d.obd.adapter, report?.vin?.let { "Chassi $it" }).joinToString(" · ")
        if (connected && line.isNotEmpty()) FiestaText(line, size = 13.sp, color = LocalColors.current.textMuted, maxLines = 2)
        if (onRead != null) Button("Ler de novo", onRead)
    }
}

/** A altura do bloco do alto: com as abas em cima, cabe inteiro nos 600 da tela. */
private val PANE_HEIGHT = 420.dp
private val SENSOR_HEIGHT = 112.dp
private val GAP = 10.dp

@Composable
private fun CarPane(
    d: Dependencies,
    health: List<SystemHealth>,
    report: EngineReport?,
    connected: Boolean,
    reading: Boolean,
    onCodes: () -> Unit,
    modifier: Modifier,
) {
    val c = LocalColors.current
    val broken = health.filter { it.codes.isNotEmpty() }
    val codes = broken.flatMap { it.codes }
    val warned = health.filter { it.level == HealthLevel.WARN || it.level == HealthLevel.FAULT }
    val hot = health.any { it.alert == EngineAlert.HOT }
    val pending = health.flatMap { it.pendingCodes }
    val (title, detail, color) = when {
        !connected -> Triple("Conecte o adaptador", "Sem ele não dá para ler falhas nem sensores", c.textMuted)
        codes.isNotEmpty() -> Triple(
            if (codes.size == 1) "1 falha: ${stringResource(zoneName(broken.first().zone))}" else "${codes.size} falhas",
            "Pisca-alerta só no desenho",
            c.danger,
        )
        hot -> Triple("Motor quente demais", "Encoste com segurança e deixe esfriar", c.danger)
        reading && report == null -> Triple("Lendo o carro…", "Leva alguns segundos", c.textMuted)
        pending.isNotEmpty() -> Triple("Código pendente: ${pending.first()}", "Ainda não confirmado pelo carro", c.warning)
        warned.isNotEmpty() -> Triple("Atenção: ${stringResource(zoneName(warned.first().zone))}", "Veja em Sistemas, abaixo", c.warning)
        report != null -> Triple("Tudo certo", "Nenhum código de falha", c.good)
        else -> Triple("Não consegui ler os códigos", "Toque em Ler de novo, abaixo", c.textMuted)
    }
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.clip(shape).background(c.surface).border(1.dp, c.line, shape)) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Column(Modifier.padding(start = 8.dp, top = 4.dp)) {
                FiestaText(title, size = 24.sp, color = color, bold = true, maxLines = 1)
                FiestaText(detail, size = 14.sp, color = c.textMuted, maxLines = 1)
            }
            val model = d.cars.pkg(d.prefs.carModel)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (model != null) FiestaWorkshopCar(
                    d, model, hazard = connected && codes.isNotEmpty(),
                    marks = if (connected) warned.map { it.zone to if (it.level == HealthLevel.FAULT) c.danger else c.warning } else emptyList(),
                    modifier = Modifier.fillMaxSize(),
                ) else MyCarTop(d, Modifier.fillMaxHeight())
            }
            if (connected && codes.isNotEmpty()) CodeStrip(codes, broken.first(), onCodes)
            else if (model != null) FiestaText(
                "Arraste para girar", size = 12.sp, color = c.textMuted, modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

/** O código com a explicação; tocar leva à aba de códigos. */
@Composable
private fun CodeStrip(codes: List<String>, part: SystemHealth, onCodes: () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surfaceHigh).clickable(onClick = onCodes)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FiestaText(part.codes.first(), size = 20.sp, color = c.danger, bold = true, maxLines = 1)
        Column(Modifier.weight(1f)) {
            FiestaText(describe(part.codes.first(), LocalResources.current), size = 14.sp, color = c.text, maxLines = 2)
            if (codes.size > 1) FiestaText(if (codes.size == 2) "e mais 1 código" else "e mais ${codes.size - 1} códigos", size = 12.sp, color = c.textMuted, maxLines = 1)
        }
        FiestaText("Ver", size = 14.sp, color = c.text, bold = true, maxLines = 1)
    }
}

@Composable
private fun SensorsHeader(onEdit: () -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
        FiestaText("Sensores", size = 18.sp, color = c.text, bold = true, modifier = Modifier.weight(1f))
        Pill("Editar", c.surfaceHigh, c.text, onEdit)
    }
    VGap(6.dp)
}

@Composable
private fun EditHeader(onReset: () -> Unit, onDone: () -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FiestaText("Editar sensores", size = 18.sp, color = c.text, bold = true, maxLines = 1, modifier = Modifier.weight(1f))
        Pill("Padrão", c.surfaceHigh, c.text, onReset)
        Pill("Pronto", c.primary, c.onPrimary, onDone)
    }
    VGap(6.dp)
}

@Composable
private fun Pill(label: String, background: Color, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(background).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
    ) { FiestaText(label, size = 14.sp, color = color, bold = true, maxLines = 1) }
}

/** Duas colunas; editando, cada cartão tem o "−" e uma alça para arrastar. */
@Composable
private fun SensorGrid(
    d: Dependencies,
    shown: List<String>,
    connected: Boolean,
    editing: Boolean = false,
    onRemove: (String) -> Unit = {},
    onMove: (String, String) -> Unit = { _, _ -> },
) {
    val c = LocalColors.current
    if (shown.isEmpty()) return FiestaText(
        if (editing) "Nenhum sensor. Toque em + para adicionar." else "Nenhum sensor na tela. Toque em Editar para escolher.",
        size = 14.sp,
        color = c.textMuted,
        modifier = Modifier.padding(8.dp),
    )
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val list by rememberUpdatedState(shown)
    val move by rememberUpdatedState(onMove)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = (maxWidth - GAP) / COLUMNS
        fun target(density: Float): Int {
            val from = list.indexOf(dragged)
            return if (from < 0) -1 else SensorChoice.dropIndex(
                from, offset.x, offset.y, (cell + GAP).value * density, (SENSOR_HEIGHT + GAP).value * density, COLUMNS, list.size,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            for (row in shown.chunked(COLUMNS)) Row(
                Modifier.zIndex(if (dragged in row) 1f else 0f),
                horizontalArrangement = Arrangement.spacedBy(GAP),
            ) {
                for (signal in row) key(signal) {
                    val moving = dragged == signal
                    Box(
                        Modifier
                            .size(width = cell, height = SENSOR_HEIGHT)
                            .zIndex(if (moving) 1f else 0f)
                            .graphicsLayer {
                                if (moving) {
                                    translationX = offset.x
                                    translationY = offset.y
                                    alpha = 0.92f
                                }
                            },
                    ) {
                        SensorCard(d, signal, connected, editing)
                        if (editing) {
                            Box(
                                Modifier.align(Alignment.TopEnd).size(46.dp).clickable { onRemove(signal) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(30.dp).clip(CircleShape).background(c.danger.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.minus, c.danger, 18.dp)
                                }
                            }
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(48.dp).pointerInput(signal) {
                                    detectDragGestures(
                                        onDragStart = { dragged = signal; offset = Offset.Zero },
                                        onDragEnd = {
                                            list.getOrNull(target(density))?.takeIf { it != signal }?.let { move(signal, it) }
                                            dragged = null
                                        },
                                        onDragCancel = { dragged = null },
                                    ) { change, delta ->
                                        change.consume()
                                        offset += delta
                                    }
                                },
                                contentAlignment = Alignment.Center,
                            ) { Handle(c.textMuted) }
                        }
                    }
                }
            }
        }
    }
}

private const val COLUMNS = 2

/** Três riscos: a alça de arrastar. */
@Composable
private fun Handle(color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { Box(Modifier.size(width = 20.dp, height = 2.dp).background(color)) }
    }
}

/** Nome, valor grande e os últimos 90 s. A cor só entra quando sai do normal. */
@Composable
private fun SensorCard(d: Dependencies, signal: String, connected: Boolean, editing: Boolean) {
    val c = LocalColors.current
    val value = if (connected) d.bus.watch(signal) else null
    val rpm = if (connected && signal == Signal.VOLTAGE) d.bus.watch(Signal.RPM) else null
    val level = sensorLevel(signal, value, rpm)
    val color = when (level) {
        SensorLevel.BAD -> c.danger
        SensorLevel.WARN -> c.warning
        SensorLevel.GOOD -> c.good
        SensorLevel.NONE -> c.textMuted
    }
    val alert = level == SensorLevel.BAD || level == SensorLevel.WARN
    val text = value?.let { sensorText(signal, it, d.prefs.units, currentLocale()) } ?: "—"
    val cut = text.indexOfLast { it.isWhitespace() }
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxSize().clip(shape).background(c.surface)
            .border(1.dp, if (alert) color.copy(alpha = 0.6f) else c.line, shape),
    ) {
        Column(Modifier.weight(1f).padding(start = 14.dp, end = if (editing) 44.dp else 10.dp, top = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(7.dp))
                FiestaText(stringResource(sensorName(signal)), size = 13.sp, color = c.textMuted, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                FiestaText(if (cut > 0) text.substring(0, cut) else text, size = 28.sp, color = if (alert) color else c.text, bold = true, maxLines = 1)
                if (cut > 0) FiestaText(
                    text.substring(cut + 1), size = 14.sp, color = c.textMuted, maxLines = 1,
                    modifier = Modifier.padding(start = 5.dp, bottom = 4.dp),
                )
            }
        }
        if (connected && !editing) Sparkline(rememberSeries(d, signal), if (alert) color else c.textMuted, Modifier.fillMaxWidth().height(30.dp))
    }
}

/** O que o carro informa e ainda não está na tela. */
@Composable
private fun AddList(readable: List<String>, saved: List<String>?, modifier: Modifier, onAdd: (String) -> Unit) {
    val c = LocalColors.current
    val shape = RoundedCornerShape(20.dp)
    val rest = SensorChoice.available(saved, readable)
    Column(modifier.clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(16.dp)) {
        FiestaText("Adicionar", size = 18.sp, color = c.text, bold = true)
        FiestaText(
            when {
                readable.isEmpty() -> "Conecte o adaptador para ver o que o seu carro informa."
                rest.isEmpty() -> "Todos os sensores do seu carro já estão na tela."
                else -> "Só o que o seu carro informa."
            },
            size = 13.sp,
            color = c.textMuted,
        )
        VGap(8.dp)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            for (signal in rest) Row(
                Modifier.fillMaxWidth().clickable { onAdd(signal) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FiestaText(stringResource(sensorName(signal)), size = 16.sp, color = c.text, maxLines = 2, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.plus, c.onPrimary, 22.dp)
                }
            }
        }
    }
}
