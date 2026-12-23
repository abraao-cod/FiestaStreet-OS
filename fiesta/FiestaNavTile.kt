package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.ArrowBox
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.DriveSession
import com.irvingguerra.litedash.Driving
import com.irvingguerra.litedash.ManeuverArrow
import com.irvingguerra.litedash.R
import com.irvingguerra.litedash.arrivedText
import com.irvingguerra.litedash.core.ui.Card
import com.irvingguerra.litedash.core.ui.Icon
import com.irvingguerra.litedash.core.ui.Icons
import com.irvingguerra.litedash.core.ui.Label
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.Typography
import com.irvingguerra.litedash.distanceLabel
import com.irvingguerra.litedash.feature.map.ManeuverType
import com.irvingguerra.litedash.guideStatus
import com.irvingguerra.litedash.maneuverText
import com.irvingguerra.litedash.nextManeuver

/**
 * Peça Navegação: a próxima manobra da guia do LiteDash (a mesma do cartão
 * sobre o mapa: seta, distância e textos dele), em qualquer tamanho. Sem
 * rota interna fica discreta: Maps e Waze pelo Zlink não informam nada ao
 * launcher, e aqui não se inventa.
 */
@Composable
fun FiestaNavTile(d: Dependencies) {
    val session = Driving.session
    Card(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            val layout = NavLayout(maxWidth.value, maxHeight.value)
            if (session == null) NoRoute(layout) else Turn(d, session, layout)
        }
    }
}

@Composable
private fun NoRoute(layout: NavLayout) {
    val c = LocalColors.current
    val side = (layout.arrow * 0.45f).coerceIn(20f, 40f).dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.navigate, c.textMuted, side)
        Label(stringResource(R.string.tile_fiesta_nav_none), Typography.body, c.textMuted, maxLines = 1)
    }
}

@Composable
private fun Turn(d: Dependencies, session: DriveSession, layout: NavLayout) {
    val state = session.state
    val status = guideStatus(session)
    if (status != null || state == null) {
        // Recalculando, sem posição ou fora da rota: diz isso, sem seta velha.
        Label(stringResource(status ?: R.string.route_waiting), Typography.subtitle, maxLines = 2)
        return
    }
    val maneuver = nextManeuver(session, state)
    Arranged(layout, { ArrowBox(maneuver, layout.arrow.dp) }) {
        if (state.arrived) {
            Label(arrivedText(session), Typography.subtitle.copy(fontSize = layout.road.fixed()), maxLines = 2)
            return@Arranged
        }
        Label(distanceLabel(state.toNextM / 1000, d.prefs.units.miles), Typography.clock.copy(fontSize = layout.distance.fixed()), maxLines = 1)
        if (layout.roadLines > 0) {
            Label(
                maneuver.road.ifEmpty { maneuverText(maneuver, session) },
                Typography.body.copy(fontSize = layout.road.fixed()), maxLines = layout.roadLines,
            )
        }
        val after = state.then?.let { session.route.maneuvers.getOrNull(it) }
        if (layout.showThen && after != null && after.type != ManeuverType.ARRIVE) {
            val muted = LocalColors.current.textMuted
            val style = Typography.small.copy(fontSize = layout.then.fixed())
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(stringResource(R.string.guide_then), style, muted, maxLines = 1)
                ManeuverArrow(after, layout.then.dp, muted, Modifier.padding(horizontal = 6.dp))
                Label(after.road.ifEmpty { maneuverText(after, session) }, style, muted, maxLines = 1)
            }
        }
    }
}

/** Seta e textos lado a lado ou, com a peça em pé, um sobre o outro. */
@Composable
private fun Arranged(layout: NavLayout, arrow: @Composable () -> Unit, texts: @Composable () -> Unit) {
    if (layout.stacked) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(NavLayout.GAP.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            arrow()
            Column(horizontalAlignment = Alignment.CenterHorizontally) { texts() }
        }
    } else {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NavLayout.GAP.dp),
        ) {
            arrow()
            Column(Modifier.width(layout.textWidth.dp)) { texts() }
        }
    }
}

/** Letra em dp: a conta do que cabe vale também com a fonte do sistema aumentada. */
@Composable
private fun Float.fixed(): TextUnit = with(LocalDensity.current) { this@fixed.dp.toSp() }
