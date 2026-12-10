package com.fiestastreetos.fiesta

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.irvingguerra.litedash.Dependencies
import com.irvingguerra.litedash.MapExpanded
import com.irvingguerra.litedash.PlaceRequests
import com.irvingguerra.litedash.externalMapApp
import com.irvingguerra.litedash.feature.apps.App
import com.irvingguerra.litedash.navigateTo
import com.irvingguerra.litedash.openNavigation

/**
 * Mapa em tela cheia do FiestaStreet-OS.
 *
 * Reusa o mapa do LiteDash ([MapExpanded]): mapa offline OpenStreetMap,
 * buscador, Casa e Trabalho, lugares recentes e botão para abrir o app de
 * mapas (Maps/Waze) quando configurado. O minimapa da tela inicial abre
 * esta tela.
 */
@Composable
fun FiestaMapScreen(
    d: Dependencies,
    apps: List<App>,
    onOffline: () -> Unit,
    onGo: () -> Unit,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val app = externalMapApp(d, apps)
    Box(Modifier.fillMaxSize().padding(6.dp)) {
        MapExpanded(
            d = d,
            tileId = null,
            app = app,
            onPlace = { address ->
                if (app != null) navigateTo(context, app, address)
                else PlaceRequests.fromAddress(address)
            },
            onNavigate = {
                if (app != null) openNavigation(context, d.apps, app)
            },
            onOffline = onOffline,
            onGo = onGo,
            close = close,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
