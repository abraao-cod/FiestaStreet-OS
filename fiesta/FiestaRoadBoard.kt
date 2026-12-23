package com.fiestastreetos.fiesta

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.core.ui.CardLook
import com.irvingguerra.litedash.core.ui.Label
import com.irvingguerra.litedash.core.ui.LocalCardLook
import com.irvingguerra.litedash.core.ui.LocalColors
import com.irvingguerra.litedash.core.ui.Typography
import com.irvingguerra.litedash.feature.dashboard.Dashboard
import com.irvingguerra.litedash.feature.dashboard.DashboardState
import com.irvingguerra.litedash.feature.dashboard.DashboardStore
import com.irvingguerra.litedash.feature.dashboard.Grid
import com.irvingguerra.litedash.feature.dashboard.RoadLayout
import com.irvingguerra.litedash.feature.dashboard.Tile
import com.irvingguerra.litedash.limitsOf
import com.irvingguerra.litedash.moduleOff

/**
 * A organização própria da Estrada em tela cheia: os mesmos widgets e o mesmo
 * jeito de arrumar da tela inicial, guardados à parte. Um toque num lugar
 * vazio fecha a Estrada; segurar entra em organizar.
 */
object FiestaRoad {
    var editing by mutableStateOf(false)

    /** A organização da Estrada; os painéis de widget passam a valer para ela enquanto [DashboardState.sideActive]. */
    fun board(context: Context, d: Dependencies): DashboardState =
        d.dashboard.side ?: DashboardState(DashboardStore(context.applicationContext, FILE)).also { s ->
            s.factory = RoadLayout::first
            s.hidden = { type -> moduleOff(d, type) != null }
            s.limits = ::limitsOf
            d.dashboard.side = s
        }

    private const val FILE = "fiesta_road"
}

@Composable
fun FiestaRoadBoard(
    board: DashboardState,
    look: CardLook,
    progress: () -> Float,
    onClose: () -> Unit,
    onAdd: () -> Unit,
    onSettings: (Tile) -> Unit,
    hasSettings: (Tile) -> Boolean,
    onHold: (Tile) -> Boolean,
    content: @Composable (Tile) -> Unit,
) {
    val editing = FiestaRoad.editing
    // Sobre a cena em movimento, o vidro vai fumê, sem o papel de parede da tela inicial atrás.
    val roadLook = remember(look) { CardLook(look.style, look.opacity, null, clear = false, depth = look.depth, border = look.border, borderColor = look.borderColor) }
    BackHandler(editing) { FiestaRoad.editing = false }
    CompositionLocalProvider(LocalCardLook provides roadLook) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress() }.safeDrawingPadding().padding(10.dp)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val grid = remember(maxWidth, maxHeight) { Grid.forSize(maxWidth.value, maxHeight.value) }
                board.use(grid)
                Dashboard(
                    grid = grid,
                    tiles = board.shown,
                    editing = editing,
                    limits = ::limitsOf,
                    onChange = board::changeShown,
                    onEdit = { FiestaRoad.editing = true },
                    onSettings = onSettings,
                    hasSettings = hasSettings,
                    onTapEmpty = onClose,
                    onHold = onHold,
                    content = content,
                )
            }
            if (editing) Row(
                Modifier.align(Alignment.TopCenter).zIndex(6f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoadButton("Adicionar", onClick = onAdd)
                RoadButton("Restaurar") { board.grid?.let { board.change(RoadLayout.first(it)) } }
                RoadButton("Pronto", main = true) { FiestaRoad.editing = false }
            } else Box(Modifier.align(Alignment.TopCenter)) { RoadButton("Organizar", soft = true) { FiestaRoad.editing = true } }
        }
    }
}

@Composable
private fun RoadButton(text: String, main: Boolean = false, soft: Boolean = false, onClick: () -> Unit) {
    val c = LocalColors.current
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (main) c.primary else if (soft) c.surface.copy(alpha = 0.45f) else c.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, Typography.body, if (main) c.onPrimary else c.text, maxLines = 1) }
}
