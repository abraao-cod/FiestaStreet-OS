#!/usr/bin/env python3
"""Aplica os ajustes pequenos do FiestaStreet-OS no LiteDash original.

Uso (na raiz do repositório FiestaStreet-OS):
    python3 scripts/apply-fiesta.py litedash

Decisão do Abraão em 19/12/2026: retomar em cima do código original do
LiteDash, com "ajustes pequenos na interface" e trazendo TODAS as funções
originais. Portanto este script NÃO substitui a tela inicial nem esconde
painel nenhum do LiteDash (a v2 fazia isso com o FiestaNav em tela cheia).

O que faz:
  1. Copia fiesta/*.kt para
     litedash/app/src/main/java/com/fiestastreetos/fiesta/
     (o módulo inteiro continua compilando: OBD, diagnóstico, Jarvis,
     câmera de ré, viagens, óleo — nada é removido).
  2. Liga no Home.kt do LiteDash (commit a03f3d7), em 3 pontos pequenos:
     - importa o FiestaOverlay;
     - desenha o FiestaOverlay por cima da home original (pastilha de
       temperatura do arrefecimento + alerta acima de 110 °C), só quando
       nenhum painel está aberto;
     - favoritos padrão da barra (só quando o usuário ainda não
       personalizou a barra): Android Auto/Zlink, Maps, Waze e Spotify,
       no lugar das sugestões genéricas (YouTube/WhatsApp/Chrome).
       Rádio FM continua no botão de música/painel de mídia original.

É idempotente: rodar duas vezes não duplica nada. Se alguma âncora não
for encontrada (LiteDash mudou), falha com mensagem clara e não altera
nada — o build não deve seguir com a integração pela metade.
"""
import base64
import hashlib
import io
import json
import pathlib
import re
import shutil
import subprocess
import sys
import zipfile

from encaixes import DATA_TILES, LATE_PATCHES

EXPECTED_COMMIT = "a03f3d7"
HOME_REL = "app/src/main/java/com/irvingguerra/litedash/Home.kt"
APP_REL = "app/src/main/java/com/irvingguerra/litedash/LiteDashApp.kt"
ROAD_REL = "app/src/main/java/com/irvingguerra/litedash/Road.kt"
MAP_REL = "app/src/main/java/com/irvingguerra/litedash/MapTile.kt"
MAP_PALETTE_REL = "feature/map/src/main/java/com/irvingguerra/litedash/feature/map/MapPalette.kt"
MAP_CANVAS_REL = "feature/map/src/main/java/com/irvingguerra/litedash/feature/map/MapCanvas.kt"
MAP_FRAME_REL = "feature/map/src/main/java/com/irvingguerra/litedash/feature/map/MapFrame.kt"
GAUGE_STYLES_REL = "app/src/main/java/com/irvingguerra/litedash/GaugeStyles.kt"
CAR_LIGHTS_REL = "app/src/main/java/com/irvingguerra/litedash/CarLights.kt"
VEHICLE_BUS_REL = "core/vehicle/src/main/java/com/irvingguerra/litedash/core/vehicle/VehicleBus.kt"
GAUGE_PANEL_REL = "app/src/main/java/com/irvingguerra/litedash/GaugePanel.kt"
CAR_IMAGE_REL = "feature/car/src/main/java/com/irvingguerra/litedash/feature/car/CarImage.kt"
GUIDE_REL = "app/src/main/java/com/irvingguerra/litedash/Guide.kt"
HOME_CAR_REL = "app/src/main/java/com/irvingguerra/litedash/HomeCar.kt"
CAR_SETTINGS_REL = "app/src/main/java/com/irvingguerra/litedash/CarSettings.kt"
MODEL_REL = "feature/dashboard/src/main/java/com/irvingguerra/litedash/feature/dashboard/Model.kt"
TILES_REL = "app/src/main/java/com/irvingguerra/litedash/Tiles.kt"
PANELS_REL = "app/src/main/java/com/irvingguerra/litedash/Panels.kt"
STRINGS_REL = "app/src/main/res/values/strings.xml"
STRINGS_EN_REL = "app/src/main/res/values-en/strings.xml"
STRINGS_HOME_REL = "app/src/main/res/values/strings_home.xml"
STRINGS_HOME_EN_REL = "app/src/main/res/values-en/strings_home.xml"
SYSTEM_SETTINGS_REL = "app/src/main/java/com/irvingguerra/litedash/SystemSettings.kt"
ICONS_REL = "core/ui/src/main/java/com/irvingguerra/litedash/core/ui/Icons.kt"
DESIGNS_REL = "app/src/main/java/com/irvingguerra/litedash/Designs.kt"
TEMPLATES_REL = "app/src/main/java/com/irvingguerra/litedash/Templates.kt"
FIESTA_PKG = "app/src/main/java/com/fiestastreetos/fiesta"
WORKSHOP_REL = "app/src/main/java/com/irvingguerra/litedash/Workshop.kt"
HEALTH_REL = "app/src/main/java/com/irvingguerra/litedash/Health.kt"
WORKSHOP_ADVANCED_REL = "app/src/main/java/com/irvingguerra/litedash/WorkshopAdvanced.kt"
SETTINGS_PANEL_REL = "app/src/main/java/com/irvingguerra/litedash/SettingsPanel.kt"
LOGO_REL = "app/src/main/java/com/irvingguerra/litedash/Logo.kt"
TRANSLATIONS_REL = "app/src/main/java/com/irvingguerra/litedash/Translations.kt"
REPORTS_REL = "app/src/main/java/com/irvingguerra/litedash/Reports.kt"
TIRES_SETTINGS_REL = "app/src/main/java/com/irvingguerra/litedash/TiresSettings.kt"
MUSIC_PKG = "feature/music/src/main/java/com/irvingguerra/litedash/feature/music"
MAP_PKG = "feature/map/src/main/java/com/irvingguerra/litedash/feature/map"
TILE_SOURCES_REL = f"{MAP_PKG}/TileSources.kt"
MAP_PROJECTION_REL = f"{MAP_PKG}/MapProjection.kt"
DASHBOARD_PKG = "feature/dashboard/src/main/java/com/irvingguerra/litedash/feature/dashboard"
DASHBOARD_REL = f"{DASHBOARD_PKG}/Dashboard.kt"
DASHBOARD_STATE_REL = f"{DASHBOARD_PKG}/DashboardState.kt"
DASHBOARD_STRINGS_REL = "feature/dashboard/src/main/res/values/strings.xml"
DASHBOARD_STRINGS_EN_REL = "feature/dashboard/src/main/res/values-en/strings.xml"
# Arquivos nossos que moram dentro de modulos do LiteDash.
MODULE_FILES = [
    ("music", MUSIC_PKG, ["PhoneSongRule.kt"]),
    ("map", MAP_PKG, ["NeonStrip.kt", "NeonRoute.kt", "NeonMapPalette.kt", "GlassMap.kt", "MapDots.kt"]),
    ("dashboard", DASHBOARD_PKG, ["CardOverlap.kt", "TileRules.kt", "TileBar.kt", "RoadLayout.kt"]),
]
MUSIC_MODE_REL = f"{MUSIC_PKG}/MusicModeControl.kt"

# Nome nos textos em espanhol e ingles que ja vem no APK. A mesma regra
# para os idiomas baixados fica em fiesta/FiestaName.kt.
NAME_KEEP = {"stats_help", "wallpaper_help", "wallpaper_included", "phone_help"}
NAME_PHRASES = {
    "wallpaper_included": [("Fondos de LiteDash", "Fondos listos"),
                           ("LiteDash wallpapers", "Ready-made wallpapers")],
    "wallpaper_help": [("Uno de los fondos de LiteDash", "Uno de los fondos listos"),
                       ("A LiteDash wallpaper", "A ready-made wallpaper")],
    "phone_help": [("Tu cuenta de LiteDash", "Tu cuenta"),
                   ("Your LiteDash account", "Your account")],
}
STRING_RE = re.compile(r'(<string name="([a-z0-9_]+)"[^>]*>)(.*?)(</string>)', re.S)


def rename_text(key: str, text: str) -> str:
    """O texto do recurso com o nome FiestaStreet-OS (ver FiestaName.kt)."""
    if key in NAME_KEEP:
        for old, new in NAME_PHRASES.get(key, []):
            text = text.replace(old, new)
        return text
    return re.sub(r"LiteDash(?! Connect)", "FiestaStreet-OS", text)
STAMP = ".fiesta-aplicado"
STRING_NAME_RE = re.compile(r'<(string|plurals|string-array) name="([a-z0-9_]+)"')
MARKER = "FiestaStreet-OS: ajuste pequeno sobre a home original"

# (âncora exata no Home.kt, substituição) — cada âncora deve ocorrer 1 vez.
PATCHES = [
    (
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository",
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository\n"
        "import com.fiestastreetos.fiesta.FiestaAnimalsTile\n"
        "import com.fiestastreetos.fiesta.FiestaFuelTile\n"
        "import com.fiestastreetos.fiesta.FiestaIndicatorsTile\n"
        "import com.fiestastreetos.fiesta.FiestaMinimapTile\n"
        "import com.fiestastreetos.fiesta.FiestaOverlay",
    ),
    (
        "        panel?.let { p ->",
        "        // FiestaStreet-OS: ajuste pequeno sobre a home original do LiteDash.\n"
        "        // Alerta acima de 110 °C (também com painel aberto), farol e simulação,\n"
        "        // por cima da home, sem esconder nem substituir nada do LiteDash.\n"
        "        FiestaOverlay(d = d, panelOpen = panel != null)\n"
        "\n"
        "        panel?.let { p ->",
    ),
    (
        "        d.apps.firstOf(apps, *NAVIGATION_PACKAGES),\n"
        "        // La app de música elegida en Ajustes, o la primera conocida que haya.\n"
        "        d.music.preferred?.let { d.apps.firstOf(apps, it) } ?: d.apps.firstOf(apps, *MUSIC_PACKAGES),\n"
        "        d.apps.firstOf(apps, \"com.google.android.youtube\"),\n"
        "        d.apps.firstOf(apps, \"com.whatsapp\", \"org.telegram.messenger\"),\n"
        "        d.apps.firstOf(apps, \"com.android.chrome\"),",
        "        // FiestaStreet-OS: favoritos padrão do Fiesta (só valem enquanto o\n"
        "        // usuário não personalizar a barra; a escolha dele sempre vence).\n"
        "        d.apps.firstOf(apps, \"com.google.android.apps.maps\"),\n"
        "        d.apps.firstOf(apps, \"com.waze\"),\n"
        "        // La app de música elegida en Ajustes, o Spotify primero.\n"
        "        d.music.preferred?.let { d.apps.firstOf(apps, it) }\n"
        "            ?: d.apps.firstOf(apps, \"com.spotify.music\", *MUSIC_PACKAGES),",
    ),
]

# Patches fora do Home.kt, tambem minimos (decisao do Abraao no video de
# 19/12/2026: o Rocam tem que aparecer em Ajustes -> Seu carro -> Modelos
# como os outros carros e viver na vista da via, sem bloco estatico).
# 1. LiteDashApp.kt: instalar o pacote do Rocam ANTES do prefetch que
#    escaneia filesDir/cars/ -- era por isso que ele nao aparecia na
#    lista: a copia so acontecia depois, na home, e o repositorio ja
#    tinha lido o disco. A lista de modelos baixados le os instalados
#    do disco, entao com o pacote la antes do escaneamento ele entra e
#    e selecionavel igual aos do catalogo remoto.
# 2. Road.kt: com o Rocam escolhido, a via usa a cena propria em
#    camera alta (FiestaRoadScene), com farol e freio reais.
EXTRA_PATCHES = [
    (
        APP_REL,
        "import com.irvingguerra.litedash.feature.car.CarRepository",
        "import com.irvingguerra.litedash.feature.car.CarRepository\n"
        "import com.fiestastreetos.fiesta.FiestaCarPackage",
    ),
    (
        APP_REL,
        "        CarRepository.prefetch(this)",
        "        // FiestaStreet-OS: pacote do Rocam no disco antes do escaneamento,\n"
        "        // pra ele aparecer em Ajustes -> Seu carro -> Modelos como os outros.\n"
        "        FiestaCarPackage.installIfNeeded(this)\n"
        "        CarRepository.prefetch(this)",
    ),
    (
        ROAD_REL,
        "import com.irvingguerra.litedash.feature.obd.ObdState",
        "import com.irvingguerra.litedash.feature.obd.ObdState\n"
        "import com.fiestastreetos.fiesta.FiestaCarPackage\n"
        "import com.fiestastreetos.fiesta.FiestaCarLook\n"
        "import com.fiestastreetos.fiesta.FiestaRoadGroundLights\n"
        "import com.fiestastreetos.fiesta.FiestaRoadLightIcon\n"
        "import com.fiestastreetos.fiesta.FiestaRoadLights\n"
        "import com.fiestastreetos.fiesta.FiestaRoadScene\n"
        "import com.fiestastreetos.fiesta.fiestaRoadWhole\n"
        "import com.irvingguerra.litedash.core.ui.DarkColors",
    ),
    # 2b. Road.kt: com o Rocam, a via vira a cena em camera alta
    #     (FiestaRoadScene): pista, mato, carro e luzes. Os outros carros
    #     ficam como no original. A cena e sempre noturna, entao os textos
    #     por cima usam as cores escuras mesmo no tema claro.
    (
        ROAD_REL,
        "@Composable\nfun RoadView(\n",
        """@Composable
fun RoadView(
    d: Dependencies,
    pkg: CarPackage?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onReady: (() -> Unit)? = null,
    look: RoadLook = RoadLook(),
    onTires: (() -> Unit)? = null,
    demoKmh: Float? = null,
) {
    // FiestaStreet-OS: textos claros sobre a cena do Rocam em tela cheia;
    // na peca, o fundo e o papel de parede e valem as cores do tema.
    val full = fiestaRoadWhole()
    val colors = if (full && pkg?.id == FiestaCarPackage.CAR_ID) DarkColors else LocalColors.current
    CompositionLocalProvider(LocalColors provides colors) {
        BaseRoadView(d, pkg, onClick, modifier, onReady, look, onTires, demoKmh)
    }
}

@Composable
private fun BaseRoadView(
""",
    ),
    (
        ROAD_REL,
        "        Spacer(\n            Modifier\n                .fillMaxSize()\n                .graphicsLayer { compositingStrategy",
        "        // FiestaStreet-OS: cena propria do Rocam em camera alta.\n"
        "        val rocam = pkg?.id == FiestaCarPackage.CAR_ID\n"
        "        if (rocam) FiestaRoadScene(d, { phase }, { effect }, { rush }, { speed }, onReady) else Spacer(\n"
        "            Modifier\n                .fillMaxSize()\n                .graphicsLayer { compositingStrategy",
    ),
    (
        ROAD_REL,
        "        val box = height * 0.55f",
        "        // FiestaStreet-OS: na cena, a caixa so posiciona as pastilhas dos pneus.\n"
        "        val box = height * if (rocam) FiestaCarLook.camera.pillBox else 0.50f",
    ),
    (
        ROAD_REL,
        "            .offset(y = -height * 0.03f)",
        "            .offset(y = -height * if (rocam) FiestaCarLook.camera.pillLift else 0.03f)",
    ),
    (
        ROAD_REL,
        "                CarStill(d.cars, pkg, d.prefs.carPaint,",
        "                // FiestaStreet-OS: nos outros carros, luz no asfalto por baixo e lanternas por cima.\n"
        "                if (!rocam) FiestaRoadGroundLights(d)\n"
        "                if (!rocam) CarStill(d.cars, pkg, d.prefs.carPaint,",
    ),
    (
        ROAD_REL,
        "turn = REAR_TURN, onReady = onReady, reflection = false)\n",
        "turn = REAR_TURN, onReady = onReady, reflection = false)\n"
        "                if (!rocam) FiestaRoadLights(d)\n",
    ),
    (
        ROAD_REL,
        "                Label(speedUnit(miles), Typography.small, c.textMuted, maxLines = 1)",
        "                Label(speedUnit(miles), Typography.small, c.textMuted, maxLines = 1)\n"
        "                if (rocam) FiestaRoadLightIcon(d)",
    ),
    # 3b. Icons.kt: ícone do farol baixo na mesma grade de 24 e traço
    #     de 2 dos ícones nativos (correção 22/12/2026: o desenho à
    #     mão em Canvas destoava do sistema). Usado no banner "Ligue
    #     o farol", na peça Farol, nos Indicadores e no seletor.
    (
        ICONS_REL,
        '    val sun = icon("M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0 -8 M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4 -1.4 M17.7 6.3l1.4 -1.4")',
        '    val sun = icon("M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0 -8 M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4 -1.4 M17.7 6.3l1.4 -1.4")\n'
        "    // FiestaStreet-OS: farol baixo, raios inclinados pra baixo.\n"
        '    val headlight = icon("M11 4.5c4.5 .6 7.5 3.4 7.5 7.5s-3 6.9-7.5 7.5c-1-2.3-1.5-4.8-1.5-7.5s.5-5.2 1.5-7.5z M2 6.5l5 1.5 M1.8 11l5.2 1.5 M2 15.5l5 1.5")',
    ),

    # 4. MapTile.kt: expõe o mapa vivo real pra peça Minimapa circular
    #    (mesmo LiveMap, look neon escuro, sem overlay de cartões).
    (
        MAP_REL,
        """@Composable
private fun rememberMapLook(d: Dependencies): MapLook {
    val raw = d.prefs.mapLook
    return remember(raw) { MapLook.parse(raw.orEmpty()) }
}""",
        """@Composable
private fun rememberMapLook(d: Dependencies): MapLook {
    val raw = d.prefs.mapLook
    return remember(raw) { MapLook.parse(raw.orEmpty()) }
}

/** FiestaStreet-OS: mapa vivo real pro minimapa circular da vista do carro.
 * Estilo neon pedido pelo Abraão (20/12/2026, referência PopkaMaps): fundo
 * bem escuro, ruas finas azuis, rota verde brilhante e seta branca grande.
 * O custom 0x0B1E3A é o marcador do neon (paleta MapPalette.NEON_FIESTA,
 * rota/seta em MapFrame com neon=true); os outros mapas não mudam. A rota
 * é a real da guia interna do LiteDash (Driving.session); sem guia, sem
 * rota desenhada — nada fingido. */
@Composable
fun FiestaLiveMapCircle(d: Dependencies, tileId: String?, modifier: Modifier = Modifier) {
    val session = Driving.session
    LiveMap(
        d,
        MapLook(
            orientation = MapOrientation.HEADING,
            zoom = MapZoom.NEAR,
            style = MapStyle.DARK,
            palette = MapPalettes.CUSTOM,
            custom = 0x0B1E3A,
        ),
        modifier,
        tileId = tileId,
        ownCamera = true,
        overlay = false,
        route = session?.route?.points,
        routeDone = session?.state?.let { it.point + it.fraction } ?: 0f,
    )
}

/** FiestaStreet-OS: o mapa do minimapa neon (1.12.7). O mesmo mapa vivo, com
 * a câmera inclinada da guia; [neon] diz a cor e se são setas. Sem guia, só
 * as ruas. */
@Composable
internal fun FiestaNeonMap(d: Dependencies, tileId: String, neon: NeonRoute, modifier: Modifier = Modifier) {
    val look = remember {
        MapLook(
            orientation = MapOrientation.HEADING,
            style = MapStyle.DARK,
            palette = MapPalettes.CUSTOM,
            custom = 0x0B1E3A,
        )
    }
    KeepTripRunning(d.trip)
    val store = rememberTileStore(d, look, LocalColors.current.dark, tileId, neonColor = if (neon.glass) 0 else neon.color)
    val position = d.trip.position ?: return
    val session = Driving.session
    val s = session?.state
    val onRoute = s != null && !s.offRoute
    MapCanvas(
        store, if (onRoute) s!!.lat else position.latitude, if (onRoute) s!!.lon else position.longitude,
        if (session != null) youBearing(d, session, s) else d.trip.bearing,
        d.bus.watch(Signal.SPEED), look, modifier, sharedMapCamera(tileId),
        active = !LocalHomeCovered.current, focus = NEON_FOCUS, interactive = false, navigation = true,
        route = session?.route?.points, routeDone = s?.let { it.point + it.fraction } ?: 0f, neonRoute = neon,
    )
}

/** O carro um pouco abaixo do meio do círculo. */
private val NEON_FOCUS = Rect(0f, 0f, 1f, 0.86f)""",
    ),
    # 7. CarImage.kt: camada de luzes sobre o giro (qualquer ângulo), sem
    #    o módulo do carro conhecer o Fiesta: quem chama passa o desenho.
    (
        CAR_IMAGE_REL,
        """    wheels: (@Composable (spots: () -> WheelSpots) -> Unit)? = null,
    spin: Boolean = false,
) {""",
        """    wheels: (@Composable (spots: () -> WheelSpots) -> Unit)? = null,
    spin: Boolean = false,
    /** FiestaStreet-OS: luzes sobre o quadro mostrado (índice do giro). */
    lights: (@Composable (frame: Int) -> Unit)? = null,
    /** FiestaStreet-OS: outras imagens do pacote, na ordem do giro (a vista do alto da Oficina). */
    view: List<String>? = null,
) {""",
    ),
    (
        CAR_IMAGE_REL,
        "    val frames = remember(p) { spinFrames(p) }",
        "    val frames = remember(p, view) { view ?: spinFrames(p) }",
    ),
    (
        CAR_IMAGE_REL,
        """        CarLayersImage(repo, p, frames[frame], paint, widthPx, Modifier, onReady, onShown = { shown = frames.indexOf(it) })""",
        """        CarLayersImage(repo, p, frames[frame], paint, widthPx, Modifier, onReady, onShown = { shown = frames.indexOf(it) })
        lights?.invoke(shown)""",
    ),
    # 2c. HomeCar.kt: aberta com um toque, a estrada e a cena inteira; na
    #     peca do inicio ela se desfaz no papel de parede (LocalRoadFill).
    (
        HOME_CAR_REL,
        "            HeroTile(d, tile, pkg, onClick = onTap, onReady = onReady)",
        "            androidx.compose.runtime.CompositionLocalProvider(com.fiestastreetos.fiesta.LocalRoadFill provides progress) {\n"
        "                HeroTile(d, tile, pkg, onClick = onTap, onReady = onReady)\n"
        "            }",
    ),
    # 8. HomeCar.kt + CarSettings.kt: luzes em todos os ângulos e modelos
    #    (decisão do Abraão 22/12/2026; posições medidas no Rocam, aproximadas
    #    nos demais pacotes).
    (
        HOME_CAR_REL,
        "import com.irvingguerra.litedash.feature.dashboard.TileTypes",
        "import com.irvingguerra.litedash.feature.dashboard.TileTypes\n"
        "import com.fiestastreetos.fiesta.FiestaCarLights\n"
        "import com.fiestastreetos.fiesta.FiestaCarPackage",
    ),
    (
        HOME_CAR_REL,
        """            { m -> CarTurntable(d.cars, p, d.prefs.carPaint, m, d.prefs.carAngle, { d.prefs.carAngle = it }, onReady, wheels, spin) }""",
        """            { m ->
                CarTurntable(
                    d.cars, p, d.prefs.carPaint, m, d.prefs.carAngle, { d.prefs.carAngle = it }, onReady, wheels, spin,
                    lights = { frame -> FiestaCarLights(d, frame, p.id) },
                )
            }""",
    ),
    (
        CAR_SETTINGS_REL,
        "import com.irvingguerra.litedash.feature.car.PaintFinish",
        "import com.irvingguerra.litedash.feature.car.PaintFinish\n"
        "import com.fiestastreetos.fiesta.FiestaCarLights\n"
        "import com.fiestastreetos.fiesta.FiestaCarPackage",
    ),
    (
        CAR_SETTINGS_REL,
        """                CarTurntable(cars, pkg, prefs.carPaint, Modifier.fillMaxWidth().fillMaxHeight(0.72f), prefs.carAngle, { prefs.carAngle = it })""",
        """                CarTurntable(
                    cars, pkg, prefs.carPaint, Modifier.fillMaxWidth().fillMaxHeight(0.72f), prefs.carAngle, { prefs.carAngle = it },
                    lights = { frame -> FiestaCarLights(d, frame, pkg.id) },
                )""",
    ),
    # 9. Pecas nativas do Fiesta (correcao de rumo 19/12/2026: nada de
    #    HUD sobreposto; elementos como pecas da grade, no design do
    #    sistema, arrastaveis/redimensionaveis em Personalizar).
    (
        MODEL_REL,
        '    const val APP = "app"',
        '    const val APP = "app"\n'
        '    // FiestaStreet-OS: pecas do computador de bordo.\n'
        '    const val FIESTA_MINIMAP = "fiesta_minimap"\n'
        '    const val FIESTA_FUEL = "fiesta_fuel"\n'
        '    const val FIESTA_ANIMALS = "fiesta_animals"\n'
        '    const val FIESTA_INDICATORS = "fiesta_indicators"',
    ),
    (
        TILES_REL,
        "    TileSpec(TileTypes.APP, R.string.tile_app, SizeLimits(2, 2), 2 to 2, R.string.tile_app_help),",
        "    TileSpec(TileTypes.APP, R.string.tile_app, SizeLimits(2, 2), 2 to 2, R.string.tile_app_help),\n"
        "    // FiestaStreet-OS: tamanhos iniciais iguais as pecas vizinhas.\n"
        "    TileSpec(TileTypes.FIESTA_MINIMAP, R.string.tile_fiesta_minimap, SizeLimits(4, 4), 6 to 4, R.string.tile_fiesta_minimap_help),\n"
        "    TileSpec(TileTypes.FIESTA_FUEL, R.string.tile_fiesta_fuel, SizeLimits(4, 2), 6 to 2, R.string.tile_fiesta_fuel_help),\n"
        "    TileSpec(TileTypes.FIESTA_ANIMALS, R.string.tile_fiesta_animals, SizeLimits(4, 4), 6 to 4, R.string.tile_fiesta_animals_help),\n"
        "    TileSpec(TileTypes.FIESTA_INDICATORS, R.string.tile_fiesta_indicators, SizeLimits(4, 2), 6 to 2, R.string.tile_fiesta_indicators_help),",
    ),
    (
        HOME_REL,
        """        TileTypes.APP -> {""",
        """        TileTypes.FIESTA_MINIMAP -> FiestaMinimapTile(d, p.id)
        TileTypes.FIESTA_FUEL -> FiestaFuelTile(d)
        TileTypes.FIESTA_ANIMALS -> FiestaAnimalsTile(d)
        TileTypes.FIESTA_INDICATORS -> FiestaIndicatorsTile(d) { actions.onPanel(Panel.Workshop) }
        TileTypes.APP -> {""",
    ),
    (
        PANELS_REL,
        "TileTypes.SPEEDOMETER, TileTypes.GAUGE, TileTypes.TIRES, TileTypes.WORKSHOP, TileTypes.TRIP)),",
        "TileTypes.SPEEDOMETER, TileTypes.GAUGE, TileTypes.TIRES, TileTypes.WORKSHOP, TileTypes.TRIP,\n"
        "        TileTypes.FIESTA_MINIMAP, TileTypes.FIESTA_FUEL, TileTypes.FIESTA_ANIMALS, TileTypes.FIESTA_INDICATORS,\n"
        "        TileTypes.FIESTA_CLUSTER, TileTypes.FIESTA_GAUGES, TileTypes.FIESTA_GLOW,\n"
        "        TileTypes.FIESTA_CHART, TileTypes.FIESTA_GAUGE_CONFIG, TileTypes.FIESTA_ALERTS, TileTypes.FIESTA_SPEEDOMETER,\n"
        "        TileTypes.FIESTA_HEADLIGHT, TileTypes.FIESTA_NAV, TileTypes.FIESTA_NEON_MAP,\n"
        "        TileTypes.FIESTA_STREET)),",
    ),
    (
        PANELS_REL,
        "    TileTypes.TIRES -> Icons.tire",
        "    TileTypes.TIRES -> Icons.tire\n"
        "    TileTypes.FIESTA_MINIMAP -> Icons.map\n"
        "    TileTypes.FIESTA_FUEL -> Icons.tachometer\n"
        "    TileTypes.FIESTA_ANIMALS -> Icons.speed\n"
        "    TileTypes.FIESTA_INDICATORS -> Icons.engine",
    ),
    (
        STRINGS_REL,
        "</resources>",
        '    <string name="tile_fiesta_minimap">Minimapa circular</string>\n'
        '    <string name="tile_fiesta_minimap_help">Mapa vivo redondo, com sua posição e direção.</string>\n'
        '    <string name="tile_fiesta_fuel">Bomba de gasolina</string>\n'
        '    <string name="tile_fiesta_fuel_help">Autonomia, consumo médio e instantâneo, alternando.</string>\n'
        '    <string name="tile_fiesta_animals">Velocímetro de animais</string>\n'
        '    <string name="tile_fiesta_animals_help">Velocidade real na escala dos animais, com digital.</string>\n'
        '    <string name="tile_fiesta_indicators">Indicadores</string>\n'
        '    <string name="tile_fiesta_indicators_help">Arrefecimento, check engine e farol.</string>\n'
        "</resources>",
    ),
    (
        STRINGS_EN_REL,
        "</resources>",
        '    <string name="tile_fiesta_minimap">Circular minimap</string>\n'
        '    <string name="tile_fiesta_minimap_help">Round live map with your position and heading.</string>\n'
        '    <string name="tile_fiesta_fuel">Fuel pump</string>\n'
        '    <string name="tile_fiesta_fuel_help">Range, average and instant consumption, rotating.</string>\n'
        '    <string name="tile_fiesta_animals">Animal speedometer</string>\n'
        '    <string name="tile_fiesta_animals_help">Real speed on the animal scale, with digital readout.</string>\n'
        '    <string name="tile_fiesta_indicators">Indicators</string>\n'
        '    <string name="tile_fiesta_indicators_help">Coolant, check engine and headlights.</string>\n'
        "</resources>",
    ),

    # 10. Minimapa neon (Abraão, 20/12/2026): paleta bem escura de ruas
    #     finas azuis, rota verde brilhante e seta branca grande, só na
    #     peça do Fiesta (marcador custom 0x0B1E3A). Mapa nativo intacto.
    #     LiveMap ganha routeDone pra rota real da guia interna avançar.
    (
        MAP_REL,
        """    route: IntArray? = null,
    fixedZoom: Int? = null,
    focus: Rect? = null,
) {
    val c = LocalColors.current
    KeepTripRunning(d.trip)""",
        """    route: IntArray? = null,
    fixedZoom: Int? = null,
    focus: Rect? = null,
    routeDone: Float = 0f,
) {
    val c = LocalColors.current
    KeepTripRunning(d.trip)""",
    ),
    (
        MAP_REL,
        "            active = active, onTap = onTap, pin = pin, onLongPress = onLongPress, route = route, fixedZoom = fixedZoom, focus = focus,",
        "            active = active, onTap = onTap, pin = pin, onLongPress = onLongPress, route = route, routeDone = routeDone, fixedZoom = fixedZoom, focus = focus,",
    ),
    (
        MAP_REL,
        "    val palette = if (realRoadDp > 0f) (if (darkTiles) MapPalette.CAR_NIGHT else MapPalette.CAR_DAY) else look.colors(themeDark, ui)",
        "    // FiestaStreet-OS: o minimapa neon tem o mapa no tom da rota.\n"
        "    val neonPalette = remember(neonColor) { neonColor?.let(MapPalette::neon) }\n"
        "    val palette = if (neonPalette != null) neonPalette\n"
        "        else if (realRoadDp > 0f) (if (darkTiles) MapPalette.CAR_NIGHT else MapPalette.CAR_DAY)\n"
        "        // FiestaStreet-OS: marcador do minimapa neon (ver FiestaLiveMapCircle).\n"
        "        else if (look.custom == 0x0B1E3A) MapPalette.NEON_FIESTA\n"
        "        else look.colors(themeDark, ui)",
    ),
    (
        MAP_PALETTE_REL,
        "        /** La de fábrica de noche ([dark]) o de día. */",
        "        /** FiestaStreet-OS: minimapa neon — fundo quase preto, ruas finas azuis discretas. */\n"
        "        val NEON_FIESTA = MapPalette(\n"
        "            land = 0xFF05070A.toInt(), water = 0xFF06121F.toInt(), park = 0xFF07130C.toInt(),\n"
        "            casings = argb(0xFF0B1622, 0xFF0B1622, 0xFF0A121E, 0xFF0A121E, 0xFF0A121E),\n"
        "            roads = argb(0xFF2A5A8A, 0xFF22486E, 0xFF1D3A5F, 0xFF16293F, 0xFF122233),\n"
        "            label = 0xFF9FB6CC.toInt(), halo = 0xFF05070A.toInt(),\n"
        "        )\n\n"
        "        /** O minimapa neon no tom de [color] (ver NeonMapPalette.kt). */\n"
        "        fun neon(color: Int) = NeonMapPalette.of(color)\n\n"
        "        /** La de fábrica de noche ([dark]) o de día. */",
    ),
    (
        MAP_CANVAS_REL,
        "                onDrawBehind { frame.draw(this, store, accent, youMarker, focus, dark, flow.floatValue) }",
        "                onDrawBehind { frame.draw(this, store, accent, youMarker, focus, dark, flow.floatValue, neon = look.custom == 0x0B1E3A, neonRoute = neonRoute) }",
    ),
    (
        MAP_FRAME_REL,
        """    fun draw(
        scope: DrawScope, store: TileStore, accent: Color, marker: ImageBitmap? = null, focus: Rect? = null,
        dark: Boolean = true, flow: Float = 0f,
    ) = with(scope) {""",
        """    fun draw(
        scope: DrawScope, store: TileStore, accent: Color, marker: ImageBitmap? = null, focus: Rect? = null,
        dark: Boolean = true, flow: Float = 0f, neon: Boolean = false, neonRoute: NeonRoute? = null,
    ) = with(scope) {""",
    ),
    (
        MAP_FRAME_REL,
        """            val line = if (dark) RIVER_NIGHT else RIVER_DAY
            val u = unit * river
            drawRoute(canvas, routeBehind, RIVER_DONE, 6 * u)
            drawRoute(canvas, routeAhead, line and 0x00FFFFFF or (0x40 shl 24), 15 * u)
            drawRoute(canvas, routeAhead, if (dark) RIVER_NIGHT_EDGE else RIVER_DAY_EDGE, 10 * u)
            drawRoute(canvas, routeAhead, line, 7 * u)""",
        """            // FiestaStreet-OS (neon): rota verde brilhante com orilla clara, como a referência.
            val line = if (neon) 0xFF22E06C.toInt() else if (dark) RIVER_NIGHT else RIVER_DAY
            val u = unit * river
            drawRoute(canvas, routeBehind, RIVER_DONE, 6 * u)
            drawRoute(canvas, routeAhead, line and 0x00FFFFFF or (0x40 shl 24), 15 * u)
            drawRoute(canvas, routeAhead, if (neon) 0xFFD9FFE4.toInt() else if (dark) RIVER_NIGHT_EDGE else RIVER_DAY_EDGE, 10 * u)
            drawRoute(canvas, routeAhead, line, 7 * u)""",
    ),
    (
        MAP_FRAME_REL,
        "        if (youShown) drawArrow(marker, focus)",
        "        if (youShown && neonRoute?.glass == true) drawGlassYou(Offset(you[0], you[1]), minOf(size.width, size.height), unit, arrowDegrees)\n"
        "        else if (youShown) drawArrow(marker, focus, neon)",
    ),
    (
        MAP_FRAME_REL,
        "    private fun DrawScope.drawArrow(marker: ImageBitmap?, focus: Rect?) {",
        "    private fun DrawScope.drawArrow(marker: ImageBitmap?, focus: Rect?, neon: Boolean = false) {",
    ),
    (
        MAP_FRAME_REL,
        """            scale(1f, squash, Offset.Zero) {
                glow?.let { drawCircle(it, ARROW_GLOW * unit, Offset.Zero) }
                drawCircle(ARROW_DISC.copy(alpha = 0.92f), ARROW_DISC_DP * unit, Offset.Zero)
                drawCircle(Color.White.copy(alpha = 0.55f), ARROW_DISC_DP * unit, Offset.Zero, style = arrowStroke)
                rotate(arrowDegrees, Offset.Zero) { drawPath(arrow, ARROW_BODY) }
            }""",
        """            scale(1f, squash, Offset.Zero) {
                if (neon) {
                    // FiestaStreet-OS: seta branca grande, sem disco azul (referência PopkaMaps).
                    rotate(arrowDegrees, Offset.Zero) {
                        scale(1.7f, 1.7f, Offset.Zero) { drawPath(arrow, Color.White) }
                    }
                } else {
                    glow?.let { drawCircle(it, ARROW_GLOW * unit, Offset.Zero) }
                    drawCircle(ARROW_DISC.copy(alpha = 0.92f), ARROW_DISC_DP * unit, Offset.Zero)
                    drawCircle(Color.White.copy(alpha = 0.55f), ARROW_DISC_DP * unit, Offset.Zero, style = arrowStroke)
                    rotate(arrowDegrees, Offset.Zero) { drawPath(arrow, ARROW_BODY) }
                }
            }""",
    ),

    # 11. Biblioteca (20/12/2026): pecas adaptadas de projetos open
    #     source permitidos (docs/BIBLIOTECA.md, docs/THIRD-PARTY.md):
    #     cluster (RoadOS MIT), medidores (OBD Dashboard Apache/Redline
    #     GPL) e brilho de movimento (Open Car Project Apache-2.0).
    #     Pecas nativas da grade, grupo Seu carro, como as da secao 9.
    (
        MODEL_REL,
        '    const val TIRES = "tires"',
        '    const val TIRES = "tires"\n'
        '    // FiestaStreet-OS: biblioteca de pecas reaproveitaveis.\n'
        '    const val FIESTA_CLUSTER = "fiesta_cluster"\n'
        '    const val FIESTA_GAUGES = "fiesta_gauges"\n'
        '    const val FIESTA_GLOW = "fiesta_glow"\n'
        '    const val FIESTA_CHART = "fiesta_chart"\n'
        '    const val FIESTA_GAUGE_CONFIG = "fiesta_gauge_config"\n'
        '    const val FIESTA_ALERTS = "fiesta_alerts"\n'
        '    const val FIESTA_SPEEDOMETER = "fiesta_speedometer"\n'
        '    const val FIESTA_HEADLIGHT = "fiesta_headlight"\n'
        '    const val FIESTA_NAV = "fiesta_nav"\n'
        '    const val FIESTA_NEON_MAP = "fiesta_neon_map"\n'
        '    const val FIESTA_STREET = "fiesta_street"',
    ),
    (
        TILES_REL,
        "    TileSpec(TileTypes.TIRES, R.string.tile_tires, SizeLimits(2, 2), 4 to 4, R.string.tile_tires_help),",
        "    TileSpec(TileTypes.TIRES, R.string.tile_tires, SizeLimits(2, 2), 4 to 4, R.string.tile_tires_help),\n"
        "    // FiestaStreet-OS: biblioteca, tamanhos iniciais como as vizinhas.\n"
        "    TileSpec(TileTypes.FIESTA_CLUSTER, R.string.tile_fiesta_cluster, SizeLimits(4, 4), 6 to 4, R.string.tile_fiesta_cluster_help),\n"
        "    TileSpec(TileTypes.FIESTA_GAUGES, R.string.tile_fiesta_gauges, SizeLimits(4, 2), 8 to 4, R.string.tile_fiesta_gauges_help),\n"
        "    TileSpec(TileTypes.FIESTA_GLOW, R.string.tile_fiesta_glow, SizeLimits(4, 2), 6 to 4, R.string.tile_fiesta_glow_help),\n"
        "    TileSpec(TileTypes.FIESTA_CHART, R.string.tile_fiesta_chart, SizeLimits(4, 2), 8 to 4, R.string.tile_fiesta_chart_help),\n"
        "    TileSpec(TileTypes.FIESTA_GAUGE_CONFIG, R.string.tile_fiesta_gauge_config, SizeLimits(4, 4), 6 to 4, R.string.tile_fiesta_gauge_config_help),\n"
        "    TileSpec(TileTypes.FIESTA_ALERTS, R.string.tile_fiesta_alerts, SizeLimits(4, 2), 6 to 2, R.string.tile_fiesta_alerts_help),\n"
        "    TileSpec(TileTypes.FIESTA_SPEEDOMETER, R.string.tile_fiesta_speedometer, SizeLimits(4, 4), 6 to 4, R.string.tile_fiesta_speedometer_help),\n"
        "    TileSpec(TileTypes.FIESTA_HEADLIGHT, R.string.tile_fiesta_headlight, SizeLimits(4, 2), 6 to 2, R.string.tile_fiesta_headlight_help),\n"
        "    TileSpec(TileTypes.FIESTA_NAV, R.string.tile_fiesta_nav, SizeLimits(4, 2), 6 to 2, R.string.tile_fiesta_nav_help),\n"
        "    TileSpec(TileTypes.FIESTA_NEON_MAP, R.string.tile_fiesta_neon_map, SizeLimits(4, 4), 6 to 6, R.string.tile_fiesta_neon_map_help),\n"
        "    TileSpec(TileTypes.FIESTA_STREET, R.string.tile_fiesta_street, SizeLimits(4, 3), 6 to 4, R.string.tile_fiesta_street_help),",
    ),
    (
        HOME_REL,
        "import com.irvingguerra.litedash.core.ui.Icons",
        "import com.irvingguerra.litedash.core.ui.Icons\n"
        "import com.fiestastreetos.fiesta.FiestaClusterTile\n"
        "import com.fiestastreetos.fiesta.FiestaGaugesTile\n"
        "import com.fiestastreetos.fiesta.FiestaMotionGlowTile\n"
        "import com.fiestastreetos.fiesta.FiestaAlertsTile\n"
        "import com.fiestastreetos.fiesta.FiestaChartTile\n"
        "import com.fiestastreetos.fiesta.FiestaConfigGaugeTile\n"
        "import com.fiestastreetos.fiesta.FiestaSpeedometerTile\n"
        "import com.fiestastreetos.fiesta.FiestaHeadlightTile\n"
        "import com.fiestastreetos.fiesta.FiestaNavTile\n"
        "import com.fiestastreetos.fiesta.FiestaNeonMinimapTile\n"
        "import com.fiestastreetos.fiesta.FiestaStreetGaugeTile",
    ),
    (
        HOME_REL,
        "        TileTypes.TIRES -> TiresTile(d, showCar = p.flag(WidgetFlags.CAR), onOpen = actions.onTires, onSettings = { actions.onPanel(Panel.TiresSettings) })",
        "        TileTypes.TIRES -> TiresTile(d, showCar = p.flag(WidgetFlags.CAR), onOpen = actions.onTires, onSettings = { actions.onPanel(Panel.TiresSettings) })\n"
        "        TileTypes.FIESTA_CLUSTER -> FiestaClusterTile(d)\n"
        "        TileTypes.FIESTA_GAUGES -> FiestaGaugesTile(d)\n"
        "        TileTypes.FIESTA_GLOW -> FiestaMotionGlowTile(d)\n"
        "        TileTypes.FIESTA_CHART -> FiestaChartTile(d)\n"
        "        TileTypes.FIESTA_GAUGE_CONFIG -> FiestaConfigGaugeTile(d)\n"
        "        TileTypes.FIESTA_ALERTS -> FiestaAlertsTile(d)\n"
        "        TileTypes.FIESTA_SPEEDOMETER -> FiestaSpeedometerTile(d)\n"
        "        TileTypes.FIESTA_HEADLIGHT -> FiestaHeadlightTile(d) { actions.onPanel(Panel.Appearance) }\n"
        "        TileTypes.FIESTA_NAV -> FiestaNavTile(d)\n"
        "        TileTypes.FIESTA_NEON_MAP -> FiestaNeonMinimapTile(d, p.id)\n"
        "        TileTypes.FIESTA_STREET -> FiestaStreetGaugeTile(d)",
    ),
    (
        PANELS_REL,
        "    TileTypes.WORKSHOP -> Icons.engine",
        "    TileTypes.WORKSHOP -> Icons.engine\n"
        "    TileTypes.FIESTA_CLUSTER -> Icons.tachometer\n"
        "    TileTypes.FIESTA_GAUGES -> Icons.speed\n"
        "    TileTypes.FIESTA_GLOW -> Icons.road\n"
        "    TileTypes.FIESTA_CHART -> Icons.speed\n"
        "    TileTypes.FIESTA_GAUGE_CONFIG -> Icons.tachometer\n"
        "    TileTypes.FIESTA_ALERTS -> Icons.engine\n"
        "    TileTypes.FIESTA_SPEEDOMETER -> Icons.speed\n"
        "    TileTypes.FIESTA_HEADLIGHT -> Icons.headlight\n"
        "    TileTypes.FIESTA_NAV -> Icons.navigate\n"
        "    TileTypes.FIESTA_NEON_MAP -> Icons.map\n"
        "    TileTypes.FIESTA_STREET -> Icons.speed",
    ),
    (
        STRINGS_REL,
        '    <string name="tile_tires">Llantas</string>',
        '    <string name="tile_tires">Llantas</string>\n'
        '    <string name="tile_fiesta_cluster">Cluster</string>\n'
        '    <string name="tile_fiesta_cluster_help">RPM no arco, velocidade digital e combustível segmentado.</string>\n'
        '    <string name="tile_fiesta_gauges">Medidores do motor</string>\n'
        '    <string name="tile_fiesta_gauges_help">Arrefecimento, voltagem, acelerador e carga do motor.</string>\n'
        '    <string name="tile_fiesta_glow">Brilho de movimento</string>\n'
        '    <string name="tile_fiesta_glow_help">Velocidade com borda que acende ao acelerar, frear e curvar.</string>\n'
        '    <string name="tile_fiesta_chart">Gráfico ao vivo</string>\n'
        '    <string name="tile_fiesta_chart_help">RPM, arrefecimento e velocidade dos últimos 60 segundos.</string>\n'
        '    <string name="tile_fiesta_gauge_config">Medidor configurável</string>\n'
        '    <string name="tile_fiesta_gauge_config_help">Um sinal em arco; toque na peça pra trocar o sinal.</string>\n'
        '    <string name="tile_fiesta_alerts">Alertas</string>\n'
        '    <string name="tile_fiesta_alerts_help">Arrefecimento, voltagem, combustível e RPM fora do normal.</string>\n'
        '    <string name="tile_fiesta_speedometer">Velocímetro</string>\n'
        '    <string name="tile_fiesta_speedometer_help">Arco de 0 a 200 km/h com agulha, zona de atenção e digital.</string>\n'
        '    <string name="tile_fiesta_headlight">Farol</string>\n'
        '    <string name="tile_fiesta_headlight_help">Farol aceso ou apagado pelo sinal ILL, com alerta andando sem farol.</string>\n'
        '    <string name="tile_fiesta_nav">Navegação</string>\n'
        '    <string name="tile_fiesta_nav_help">Seta, distância e rua da próxima manobra da rota do mapa.</string>\n'
        '    <string name="tile_fiesta_nav_none">Sem rota</string>\n'
        '    <string name="tile_fiesta_neon_map">Minimapa neon</string>\n'
        '    <string name="tile_fiesta_neon_map_help">Mapa inclinado com a rota em neon, bússola e distância que falta.</string>\n'
        '    <string name="tile_fiesta_street">Painel Street</string>\n'
        '    <string name="tile_fiesta_street_help">RPM, combustível, marcha provável e velocidade em neon, com fundo translúcido.</string>',
    ),
    (
        STRINGS_EN_REL,
        '    <string name="tile_tires">Tires</string>',
        '    <string name="tile_tires">Tires</string>\n'
        '    <string name="tile_fiesta_cluster">Cluster</string>\n'
        '    <string name="tile_fiesta_cluster_help">RPM arc, digital speed and segmented fuel.</string>\n'
        '    <string name="tile_fiesta_gauges">Engine gauges</string>\n'
        '    <string name="tile_fiesta_gauges_help">Coolant, voltage, throttle and engine load.</string>\n'
        '    <string name="tile_fiesta_glow">Motion glow</string>\n'
        '    <string name="tile_fiesta_glow_help">Speed with a border that lights up on acceleration, braking and turns.</string>\n'
        '    <string name="tile_fiesta_chart">Live chart</string>\n'
        '    <string name="tile_fiesta_chart_help">RPM, coolant and speed over the last 60 seconds.</string>\n'
        '    <string name="tile_fiesta_gauge_config">Configurable gauge</string>\n'
        '    <string name="tile_fiesta_gauge_config_help">One signal on an arc; tap the tile to switch signals.</string>\n'
        '    <string name="tile_fiesta_alerts">Alerts</string>\n'
        '    <string name="tile_fiesta_alerts_help">Coolant, voltage, fuel and RPM out of range.</string>\n'
        '    <string name="tile_fiesta_speedometer">Speedometer</string>\n'
        '    <string name="tile_fiesta_speedometer_help">0 to 200 km/h arc with needle, attention zone and digital readout.</string>\n'
        '    <string name="tile_fiesta_headlight">Headlights</string>\n'
        '    <string name="tile_fiesta_headlight_help">Headlights on or off from the ILL signal, with an alert when driving without them.</string>\n'
        '    <string name="tile_fiesta_nav">Navigation</string>\n'
        '    <string name="tile_fiesta_nav_help">Arrow, distance and street of the next turn on the map route.</string>\n'
        '    <string name="tile_fiesta_nav_none">No route</string>\n'
        '    <string name="tile_fiesta_neon_map">Neon minimap</string>\n'
        '    <string name="tile_fiesta_neon_map_help">Tilted map with a neon route, compass and remaining distance.</string>\n'
        '    <string name="tile_fiesta_street">Street panel</string>\n'
        '    <string name="tile_fiesta_street_help">RPM, fuel, likely gear and speed in neon on a translucent background.</string>',
    ),

    # 11b. Peca Navegacao (23/12/2026): usa a seta, os avisos e a manobra do
    #      cartao da guia, que eram privados de Guide.kt. So abre a visibilidade.
    (
        GUIDE_REL,
        "private fun guideStatus(session: DriveSession): Int? {",
        "internal fun guideStatus(session: DriveSession): Int? {",
    ),
    (
        GUIDE_REL,
        "private fun nextManeuver(session: DriveSession, s: GuidanceState): Maneuver =",
        "internal fun nextManeuver(session: DriveSession, s: GuidanceState): Maneuver =",
    ),
    (
        GUIDE_REL,
        "private fun ArrowBox(m: Maneuver, side: Dp, radius: Dp = Radius.inner) {",
        "internal fun ArrowBox(m: Maneuver, side: Dp, radius: Dp = Radius.inner) {",
    ),

    # 12. Identidade (20/12/2026): nome FiestaStreet-OS no Sobre, com
    #     crédito à base LiteDash (GPL-3.0). Ícone e label vão na
    #     seção 1d do main(); applicationId NÃO muda (atualização por
    #     cima e configurações do Abraão preservadas).
    (
        SYSTEM_SETTINGS_REL,
        '                Label("LiteDash ${BuildConfig.VERSION_NAME}", Typography.title.copy(fontSize = 30.sp), maxLines = 1)',
        '                Label("FiestaStreet-OS ${BuildConfig.VERSION_NAME}", Typography.title.copy(fontSize = 30.sp), maxLines = 1)\n'
        '                Label("Baseado no LiteDash, de Irving Guerra (GPL-3.0)", Typography.small, c.textMuted)\n'
        '                Label("Versão modificada. Partes próprias © 2026 Abraão", Typography.small, c.textMuted)',
    ),

    # 13. Tela inicial pronta "Fiesta" (20/12/2026): o Abraão não viu
    #     as mudanças porque as peças novas não aparecem sozinhas.
    #     Design novo na galeria (primeiro = padrão de instalação
    #     limpa, FACTORY_DESIGN), já montado em 1024x600 horizontal
    #     (grade de plantilla 10x5): minimapa neon, bomba e
    #     indicadores à esquerda; Rocam na estrada no centro com
    #     brilho de movimento embaixo; cluster, velocímetro da
    #     biblioteca (arco RoadOS, no lugar do de animais a pedido do
    #     Abraão) e medidores à direita; alertas na faixa de baixo. A
    #     peça de animais continua na biblioteca pra adicionar.
    #     Tudo peça nativa arrastável/redimensionável depois. Quem já
    #     tem layout NÃO perde nada: só muda se escolher o Design na
    #     galeria (com Deshacer, como os outros Designs).
    (
        MODEL_REL,
        "    DESIGN_FOREST(ScreenSize.entries.toSet()),",
        "    DESIGN_FOREST(ScreenSize.entries.toSet()),\n"
        "    /** Fiesta: a tela pronta do FiestaStreet-OS (estrada no centro, peças da biblioteca ao redor). */\n"
        "    DESIGN_FIESTA(ScreenSize.entries.toSet()),",
    ),
    (
        MODEL_REL,
        "    Template.DESIGN_COLUMN, Template.DESIGN_NEON, Template.DESIGN_SAND, Template.DESIGN_FOREST,",
        "    Template.DESIGN_COLUMN, Template.DESIGN_NEON, Template.DESIGN_SAND, Template.DESIGN_FOREST, Template.DESIGN_FIESTA,",
    ),
    (
        MODEL_REL,
        "        Template.MAP_CAR -> {",
        """        Template.DESIGN_FIESTA -> {
            if (!c.vertical && cols >= 9 && rows >= 4) {
                // 1024x600: grade de plantilla 10x5. Esquerda: minimapa
                // neon, bomba, indicadores e alertas. Centro: Rocam na
                // estrada, brilho de movimento e farol grande embaixo.
                // Direita: cluster,
                // velocímetro e medidores (faixa compacta).
                val left = maxOf(3, rnd(cols * 0.3))
                val right = maxOf(3, rnd(cols * 0.3))
                val mid = cols - left - right
                place(TileTypes.FIESTA_MINIMAP, 0, 0, left, 2)
                place(TileTypes.FIESTA_FUEL, 0, 2, left, 1)
                place(TileTypes.FIESTA_INDICATORS, 0, 3, left, 1)
                if (rows >= 5) place(TileTypes.FIESTA_ALERTS, 0, 4, left, rows - 4)
                place(TileTypes.ROAD, left, 0, mid, rows - 2)
                place(TileTypes.FIESTA_GLOW, left, rows - 2, mid, 1)
                place(TileTypes.FIESTA_HEADLIGHT, left, rows - 1, mid, 1)
                place(TileTypes.FIESTA_CLUSTER, left + mid, 0, right, 2)
                place(TileTypes.FIESTA_SPEEDOMETER, left + mid, 2, right, 2)
                if (rows >= 5) place(TileTypes.FIESTA_GAUGES, left + mid, 4, right, rows - 4)
            } else {
                // Tela parada ou pequena: estrada em cima, minimapa e
                // cluster embaixo (o que couber, sem encimar).
                val roadH = maxOf(3, rows / 2)
                place(TileTypes.ROAD, 0, 0, cols, roadH)
                val half = cols / 2
                place(TileTypes.FIESTA_MINIMAP, 0, roadH, half, rows - roadH)
                place(TileTypes.FIESTA_CLUSTER, half, roadH, cols - half, rows - roadH)
            }
        }
        Template.MAP_CAR -> {""",
    ),
    (
        MODEL_REL,
        "    Template.DESIGN_GRAPHITE, Template.DESIGN_ROUTE, Template.DESIGN_NEON, Template.DESIGN_TRACK,",
        "    Template.DESIGN_GRAPHITE, Template.DESIGN_ROUTE, Template.DESIGN_NEON, Template.DESIGN_TRACK, Template.DESIGN_FIESTA,",
    ),
    (
        DESIGNS_REL,
        "val DESIGNS = listOf(",
        """val DESIGNS = listOf(
    // FiestaStreet-OS: a tela pronta do Fiesta, primeira da galeria e
    // padrão de instalação limpa (FACTORY_DESIGN). Sem foto de fundo
    // (resplandor do tema escuro), destaque verde da rota neon e mapa
    // no marcador neon. Quem já tem layout só muda se escolher aqui.
    Design(
        "fiesta", R.string.design_fiesta, R.string.design_fiesta_tagline, Template.DESIGN_FIESTA, ThemeMode.DARK,
        wallpaper = null, carColor = Color(0xFFC9CED4), accent = Color(0xFF22E06C),
        mapPalette = MapPalettes.CUSTOM, mapColor = 0x0B1E3A, mapStyle = MapStyle.DARK,
    ),""",
    ),
    (
        TEMPLATES_REL,
        "    Template.DESIGN_NEON, Template.DESIGN_SAND, Template.DESIGN_FOREST -> error(\"$p es de un Diseño\")",
        "    Template.DESIGN_NEON, Template.DESIGN_SAND, Template.DESIGN_FOREST, Template.DESIGN_FIESTA -> error(\"$p es de un Diseño\")",
    ),
    (
        STRINGS_REL,
        '    <string name="design_graphite_tagline">Oscuro y elegante. El de fábrica.</string>',
        '    <string name="design_fiesta">Fiesta</string>\n'
        '    <string name="design_fiesta_tagline">Seu Rocam na estrada, com minimapa neon, cluster e medidores já montados. O de fábrica.</string>\n'
        '    <string name="design_graphite_tagline">Oscuro y elegante.</string>',
    ),
    (
        STRINGS_EN_REL,
        '    <string name="design_graphite_tagline">Dark and refined. The default.</string>',
        '    <string name="design_fiesta">Fiesta</string>\n'
        '    <string name="design_fiesta_tagline">Your Rocam on the road, with neon minimap, cluster and gauges ready. The default.</string>\n'
        '    <string name="design_graphite_tagline">Dark and refined.</string>',
    ),

    # 14. Consumo e autonomia nos dados da viagem da estrada (pedido
    #     do Abraão em 22/12/2026, foto do painel Viagem): tres toggles
    #     novos no mesmo painel (Distancia/Tempo/Media/Direcao), como
    #     itens do RoadTrip — o painel ja desenha um SwitchRow por item
    #     e a escolha persiste no Tile.data (trip=...), igual aos
    #     existentes. DEFAULT_TRIP nao muda (so distancia): os tres
    #     nascem desligados e nenhum layout atual muda sozinho.
    #     Valores da mesma fonte da bomba (fiesta/FiestaRoadFuel.kt):
    #     instantaneo do Signal.CONSUMPTION, medio km/litros da sessao
    #     e autonomia nivel do tanque x medio (FuelMath); sem leitura,
    #     "—", nunca numero inventado.
    (
        GAUGE_STYLES_REL,
        '    HEADING("heading", R.string.trip_heading),',
        '    HEADING("heading", R.string.trip_heading),\n'
        '    // FiestaStreet-OS: consumo e autonomia (22/12/2026).\n'
        '    FUEL_AVERAGE("fuelavg", R.string.road_trip_fuel_average),\n'
        '    FUEL_INSTANT("fuelinstant", R.string.road_trip_fuel_instant),\n'
        '    FUEL_RANGE("fuelrange", R.string.road_trip_fuel_range),',
    ),
    (
        STRINGS_HOME_REL,
        '    <string name="trip_heading">Rumbo</string>',
        '    <string name="trip_heading">Rumbo</string>\n'
        '    <string name="road_trip_fuel_average">Consumo médio</string>\n'
        '    <string name="road_trip_fuel_instant">Consumo instantâneo</string>\n'
        '    <string name="road_trip_fuel_range">Autonomia</string>',
    ),
    (
        STRINGS_HOME_EN_REL,
        '    <string name="trip_heading">Heading</string>',
        '    <string name="trip_heading">Heading</string>\n'
        '    <string name="road_trip_fuel_average">Average consumption</string>\n'
        '    <string name="road_trip_fuel_instant">Instant consumption</string>\n'
        '    <string name="road_trip_fuel_range">Range</string>',
    ),
    (
        ROAD_REL,
        "import com.irvingguerra.litedash.feature.car.REAR_TURN",
        "import com.irvingguerra.litedash.feature.car.REAR_TURN\n"
        "import com.fiestastreetos.fiesta.rememberFiestaFuelStats",
    ),
    (
        ROAD_REL,
        """                for ((item, value) in listOf(RoadTrip.TIME to stats.time, RoadTrip.AVERAGE to stats.average, RoadTrip.HEADING to stats.heading)) {
                    if (item !in look.trip) continue
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Label(stringResource(item.title), Typography.small, c.textMuted, maxLines = 1)
                        Label(value ?: "—", Typography.subtitle, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                    }
                }""",
        """                for ((item, value) in listOf(RoadTrip.TIME to stats.time, RoadTrip.AVERAGE to stats.average, RoadTrip.HEADING to stats.heading)) {
                    if (item !in look.trip) continue
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Label(stringResource(item.title), Typography.small, c.textMuted, maxLines = 1)
                        Label(value ?: "—", Typography.subtitle, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                // FiestaStreet-OS: consumo medio, instantaneo e autonomia
                // (toggles da viagem, 22/12/2026), no mesmo desenho das
                // linhas acima; sem leitura do OBD, "—".
                val fuelItems = listOf(RoadTrip.FUEL_AVERAGE, RoadTrip.FUEL_INSTANT, RoadTrip.FUEL_RANGE).filter { it in look.trip }
                if (fuelItems.isNotEmpty()) {
                    val fuel = rememberFiestaFuelStats(d, live)
                    for (item in fuelItems) {
                        val value = when (item) {
                            RoadTrip.FUEL_AVERAGE -> fuel.average
                            RoadTrip.FUEL_INSTANT -> fuel.instant
                            else -> fuel.range
                        }
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                            Label(stringResource(item.title), Typography.small, c.textMuted, maxLines = 1)
                            Label(value ?: "—", Typography.subtitle, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }""",
    ),

    # 15. Farol pelo brilho da tela (pedido do Abraão em 22/12/2026):
    #     na Essgoo dele, ligar o farol derruba o brilho de 177 para
    #     20 (MCU pelo fio ILL, mesmo no manual) e o Aprender nao
    #     ofereceu o brilho como candidato. O brilho entra como fonte
    #     automatica em rememberLightsNight — o ponto unico por onde
    #     o sinal ja flui (peca Farol, feixe no modelo/estrada, alerta
    #     "Ligue o farol", tema noite) — so quando nao ha sinal
    #     aprendido nem de fabrica (NWD), que continuam mandando.
    #     Histerese e protecao (app escrevendo o brilho) vivem em
    #     fiesta/FiestaBrightnessLights.kt.
    (
        CAR_LIGHTS_REL,
        "import com.irvingguerra.litedash.core.ui.Button",
        "import com.fiestastreetos.fiesta.rememberFiestaBrightnessLights\n"
        "import com.irvingguerra.litedash.core.ui.Button",
    ),
    (
        CAR_LIGHTS_REL,
        """    val key = learned ?: factory?.first ?: return null
    val on = (if (learned != null) prefs.lightsOnValue else factory?.second) ?: return null""",
        """    val key = learned ?: factory?.first
    val on = if (learned != null) prefs.lightsOnValue else factory?.second
    // FiestaStreet-OS: sem sinal aprendido nem de fabrica, o farol
    // pelo brilho da tela (177 -> 20 na Essgoo do Abraao, 22/12/2026).
    if (key == null || on == null) return rememberFiestaBrightnessLights(prefs)""",
    ),

    # 15b. O farol lido sem tela, para o aviso valer com outro app na
    #      frente (1.12.8). Usado por fiesta/FiestaBrightnessLights.kt.
    (
        CAR_LIGHTS_REL,
        "/** Si el ajuste [name] (sin la tabla) suena a los faros. */\n",
        "/** FiestaStreet-OS: o farol agora; null = sem sinal aprendido nem de fabrica. */\n"
        "internal fun lightsNow(context: Context, prefs: Preferences): Boolean? {\n"
        "    val learned = LightsKey.fromStored(prefs.lightsKey)\n"
        "    if (learned != null) return prefs.lightsOnValue?.let { lightsAreOn(it, learned.read(context)) }\n"
        "    return factoryLights(context)?.let { (key, on) -> lightsAreOn(on, key.read(context)) }\n"
        "}\n\n"
        "/** Si el ajuste [name] (sin la tabla) suena a los faros. */\n",
    ),

    # 16. Modo de simulacao (pedido do Abraao em 22/12/2026): ver
    #     tudo funcionando parado. Fonte SIM no barramento com
    #     prioridade maxima (injeta na fonte, todas as pecas leem
    #     igual ao dado real; desligar limpa e volta OBD/GPS) e
    #     farol simulado mandando em rememberLightsNight enquanto
    #     ativo. O motor e o botao/faixa vivem em
    #     fiesta/FiestaSimulation.kt + FiestaOverlay.
    (
        VEHICLE_BUS_REL,
        "enum class Source(val priority: Int) { GPS(1), OBD(2), CAN(3), TPMS(4) }",
        "// FiestaStreet-OS: SIM = modo de simulacao (22/12/2026), prioridade\n"
        "// maxima pra sobrepor o dado real enquanto ativo.\n"
        "enum class Source(val priority: Int) { GPS(1), OBD(2), CAN(3), TPMS(4), SIM(5) }",
    ),
    (
        CAR_LIGHTS_REL,
        "import com.irvingguerra.litedash.core.ui.Label",
        "import com.fiestastreetos.fiesta.FiestaSimulation\n"
        "import com.irvingguerra.litedash.core.ui.Label",
    ),
    (
        CAR_LIGHTS_REL,
        """    LifecycleStartEffect(key, on) {
        night = lightsAreOn(on, key.read(context))
        onStopOrDispose { }
    }
    return night
}""",
        """    LifecycleStartEffect(key, on) {
        night = lightsAreOn(on, key.read(context))
        onStopOrDispose { }
    }
    // FiestaStreet-OS: modo de simulacao manda no farol (22/12/2026).
    return if (FiestaSimulation.enabled) FiestaSimulation.headlights else night
}""",
    ),
    # 17. Leitura real do barramento, sem a simulacao: o alerta de
    #     temperatura e o registro de viagens nunca usam dado ficticio.
    (
        VEHICLE_BUS_REL,
        "    fun source(signal: String): Source? = values[signal]?.source",
        "    fun source(signal: String): Source? = values[signal]?.source\n\n"
        "    /** FiestaStreet-OS: o melhor dado REAL, ignorando a simulacao (thread principal). */\n"
        "    fun real(signal: String): Float? =\n"
        "        sources[signal]?.filterKeys { it != Source.SIM }?.maxByOrNull { it.key.priority }?.value",
    ),
    (
        WORKSHOP_ADVANCED_REL,
        """                d.bus.value(Signal.SPEED), d.bus.value(Signal.RPM), d.bus.value(Signal.COOLANT),
                d.bus.value(Signal.MAF), d.bus.value(Signal.FUEL_RATE),""",
        """                // FiestaStreet-OS: so dado real; a simulacao nao vira viagem.
                d.bus.real(Signal.SPEED), d.bus.real(Signal.RPM), d.bus.real(Signal.COOLANT),
                d.bus.real(Signal.MAF), d.bus.real(Signal.FUEL_RATE),""",
    ),
    # 18. Ajustes -> Fiesta: voz, aviso do farol, nivel manual e oleo.
    (
        SETTINGS_PANEL_REL,
        "import com.irvingguerra.litedash.core.ui.blockTouches",
        "import com.irvingguerra.litedash.core.ui.blockTouches\n"
        "import com.fiestastreetos.fiesta.FiestaSettingsSection",
    ),
    (
        SETTINGS_PANEL_REL,
        "    CAR(R.string.your_car), APPEARANCE(R.string.appearance),",
        "    CAR(R.string.your_car), FIESTA(R.string.fiesta_settings), APPEARANCE(R.string.appearance),",
    ),
    (
        SETTINGS_PANEL_REL,
        "    SettingsSection.CAR -> Icons.car\n",
        "    SettingsSection.CAR -> Icons.car\n    SettingsSection.FIESTA -> Icons.headlight\n",
    ),
    (
        SETTINGS_PANEL_REL,
        "                        SettingsSection.CAR -> CarSettings(d)\n",
        "                        SettingsSection.CAR -> CarSettings(d)\n"
        "                        SettingsSection.FIESTA -> FiestaSettingsSection(d.music)\n",
    ),
    (
        STRINGS_HOME_REL,
        "</resources>",
        '    <string name="fiesta_settings">Fiesta</string>\n</resources>',
    ),
    (
        STRINGS_HOME_EN_REL,
        "</resources>",
        '    <string name="fiesta_settings">Fiesta</string>\n</resources>',
    ),


    # 19. Nome e marca proprios (1.12.6): idiomas baixados, logo da
    #     abertura e do widget de imagem, e cabecalho dos relatorios.
    (
        TRANSLATIONS_REL,
        "            pack.text(getResourceEntryName(id), en.toString()) ?: en",
        "            val key = getResourceEntryName(id)\n"
        "            pack.text(key, en.toString())?.let { com.fiestastreetos.fiesta.FiestaName.text(key, it) } ?: en",
    ),
    (
        LOGO_REL,
        "            loaded.loaded && placeholder -> MorseMark(Modifier.fillMaxWidth(0.5f).aspectRatio(MORSE_ASPECT))",
        "            loaded.loaded && placeholder -> com.fiestastreetos.fiesta.FiestaMark(Modifier.fillMaxSize(0.8f))",
    ),
    (
        LOGO_REL,
        "            logo.loaded -> MorseMarkIntro({ time.value }, Modifier.fillMaxWidth(0.33f).aspectRatio(MORSE_ASPECT))",
        "            logo.loaded -> com.fiestastreetos.fiesta.FiestaMark(Modifier.fillMaxSize(0.6f)) { time.value / MORSE_INTRO_MS }",
    ),
    (
        REPORTS_REL,
        'appendLine("LiteDash ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.CHANNEL}")',
        'appendLine("FiestaStreet-OS ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.CHANNEL} · modificado, base LiteDash 1.11.3")',
    ),
    (
        TIRES_SETTINGS_REL,
        'val text = "LiteDash ${BuildConfig.VERSION_NAME}',
        'val text = "FiestaStreet-OS ${BuildConfig.VERSION_NAME}',
    ),

    # 20. Musica do celular (LiteDash Connect) com o Zlink tocando sem
    #     informar o nome (1.12.6). Regra em fiesta/music/PhoneSongRule.kt.
    (
        MUSIC_MODE_REL,
        "            if (app != null && app != bluetoothApp()) return null",
        "            if (!PhoneSongRule.chosenAllows(app, bluetoothApp(), app != null && isProjection?.invoke(app) == true)) return null",
    ),
    (
        MUSIC_MODE_REL,
        "            s.takeIf { local?.playbackState?.state != PlaybackState.STATE_PLAYING && (s.playing || local == null) }",
        "            s.takeIf {\n"
        "                PhoneSongRule.show(\n"
        "                    s.playing,\n"
        "                    local?.let { c ->\n"
        "                        PhoneSongRule.Local(\n"
        "                            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,\n"
        "                            titled = c.metadata.text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNotEmpty(),\n"
        "                            projection = isProjection?.invoke(c.packageName) == true,\n"
        "                        )\n"
        "                    },\n"
        "                )\n"
        "            }",
    ),
    (
        MUSIC_MODE_REL,
        "import android.media.session.PlaybackState\n",
        "import android.media.MediaMetadata\nimport android.media.session.PlaybackState\n",
    ),

    # 21. Minimapa neon (1.12.7): a rota em neon no mapa inclinado. Desenho
    #     em fiesta/map/. Os outros mapas nao mudam (neonRoute = null).
    (
        MAP_REL,
        "import com.irvingguerra.litedash.feature.map.NamedRegion\n",
        "import com.irvingguerra.litedash.feature.map.NamedRegion\n"
        "import com.irvingguerra.litedash.feature.map.NeonRoute\n",
    ),
    (
        MAP_CANVAS_REL,
        "    routeWidth: Dp? = null,\n",
        "    routeWidth: Dp? = null,\n"
        "    /** FiestaStreet-OS: a rota em neon do minimapa; null = a de sempre. */\n"
        "    neonRoute: NeonRoute? = null,\n",
    ),
    (
        MAP_CANVAS_REL,
        "    val flowing = route != null && routeWidth == null && active && look.flow && canFlow\n",
        "    // FiestaStreet-OS: o neon para com o carro parado.\n"
        "    val flowing = route != null && routeWidth == null && active && look.flow && canFlow &&\n"
        "        (neonRoute == null || (kmh ?: 0f) >= CREEP_KMH)\n",
    ),
    (
        MAP_CANVAS_REL,
        "        if (!navFollow) null\n",
        "        if (!navFollow) null\n"
        "        // FiestaStreet-OS: o minimapa neon ve mais longe que a guia.\n"
        "        else if (neonRoute != null) NeonCamera.zoom(kmh, neonRoute.glass) to 1f\n",
    ),
    (
        MAP_CANVAS_REL,
        "        if (focus == null) Attribution(credits, ",
        "        // FiestaStreet-OS: no circulo sairiam cortados; o minimapa neon escreve os seus.\n"
        "        if (neonRoute != null) Unit\n"
        "        else if (focus == null) Attribution(credits, ",
    ),
    (
        MAP_PROJECTION_REL,
        "    /** Arriba de esta línea no hay mapa que pedir: [edge] dentro de la vista (plano, la orilla de arriba). */\n",
        "    /** FiestaStreet-OS: quanto o chao diminui por px de distancia e quanto esta deitado (1 = plano). */\n"
        "    var shrink = 0f\n"
        "        private set\n"
        "    var lean = 1f\n"
        "        private set\n\n"
        "    /** Arriba de esta línea no hay mapa que pedir: [edge] dentro de la vista (plano, la orilla de arriba). */\n",
    ),
    (
        MAP_PROJECTION_REL,
        "            edge = atY - far * c / (1f + far * s / camera)\n",
        "            edge = atY - far * c / (1f + far * s / camera)\n"
        "            shrink = s / camera\n"
        "            lean = c\n",
    ),
    (
        MAP_PROJECTION_REL,
        "            rotate.copyInto(values)\n",
        "            rotate.copyInto(values)\n"
        "            shrink = 0f\n"
        "            lean = 1f\n",
    ),
    (
        MAP_FRAME_REL,
        "    private val routeAhead = Segments()\n",
        "    private val routeAhead = Segments()\n"
        "    private val neonPainter = NeonPainter()\n",
    ),
    (
        MAP_FRAME_REL,
        "        if (routeWide <= 0f && routeAhead.size + routeBehind.size > 0) drawIntoCanvas {\n",
        "        if (neonRoute != null) drawIntoCanvas {\n"
        "            neonPainter.draw(\n"
        "                it.nativeCanvas, routeAhead.points, routeAhead.size, atX, atY, projection.shrink, projection.lean,\n"
        "                minOf(size.width, size.height), neonRoute, flow.coerceIn(0f, 1f),\n"
        "            )\n"
        "        } else if (routeWide <= 0f && routeAhead.size + routeBehind.size > 0) drawIntoCanvas {\n",
    ),

    # 21b. As ruas reais no tom do neon: avenidas com brilho, agua e parques
    #      com cor e so os nomes principais. Outras paletas: glow = null.
    (
        MAP_PALETTE_REL,
        "    val label: Int,\n    val halo: Int,\n) {\n",
        "    val label: Int,\n    val halo: Int,\n"
        "    /** FiestaStreet-OS: brilho das avenidas, de fora para dentro; null = sem brilho. */\n"
        "    val glow: IntArray? = null,\n"
        "    /** FiestaStreet-OS: so as ruas, sem fundo (o minimapa transparente). */\n"
        "    val glass: Boolean = false,\n) {\n",
    ),
    (
        MAP_PALETTE_REL,
        "private fun hueSat(rgb: Int): Pair<Float, Float> {\n",
        "internal fun hueSat(rgb: Int): Pair<Float, Float> {\n",
    ),
    (
        MAP_PALETTE_REL,
        "private fun tone(h: Float, s: Float, lum: Double): Int {\n",
        "internal fun tone(h: Float, s: Float, lum: Double): Int {\n",
    ),
    (
        MAP_REL,
        "    d: Dependencies?, look: MapLook, themeDark: Boolean, shareKey: String? = null, realRoadDp: Float = 0f,\n): TileStore {\n",
        "    d: Dependencies?, look: MapLook, themeDark: Boolean, shareKey: String? = null, realRoadDp: Float = 0f,\n"
        "    neonColor: Int? = null,\n): TileStore {\n",
    ),
    (
        TILE_SOURCES_REL,
        "            if (near) names.put(origin, TileNames(it.extent, it.names))\n",
        "            if (near) names.put(origin, TileNames(it.extent, if (palette.glass) emptyList() else if (palette.glow == null) it.names else NeonMapPalette.mainNames(it.names)))\n",
    ),
    (
        TILE_SOURCES_REL,
        "        for (tier in tiers) lines(t.roads[tier.ordinal], ROAD_WIDTH[tier.ordinal] + CASING, palette.casings[tier.ordinal])\n",
        "        // FiestaStreet-OS: no mapa transparente, linhas finas com contorno.\n"
        "        if (palette.glass) {\n"
        "            val wide = NeonMapPalette.GLASS_WIDTH\n"
        "            for (tier in tiers) lines(t.roads[tier.ordinal], wide[tier.ordinal] + NeonMapPalette.GLASS_EDGE, palette.casings[tier.ordinal])\n"
        "            for (tier in tiers) lines(t.roads[tier.ordinal], wide[tier.ordinal], palette.roads[tier.ordinal])\n"
        "            return\n"
        "        }\n"
        "        // FiestaStreet-OS: o brilho das avenidas, por baixo de todas as ruas.\n"
        "        palette.glow?.forEachIndexed { i, color ->\n"
        "            for (tier in tiers) if (tier.ordinal <= RoadTier.SECONDARY.ordinal) {\n"
        "                lines(t.roads[tier.ordinal], ROAD_WIDTH[tier.ordinal] + NeonMapPalette.SPREAD[i], color)\n"
        "            }\n"
        "        }\n"
        "        for (tier in tiers) lines(t.roads[tier.ordinal], ROAD_WIDTH[tier.ordinal] + CASING, palette.casings[tier.ordinal])\n",
    ),

    # 21c. O minimapa transparente (1.12.9): blocos com transparencia, o alto
    #      some em vez de virar ceu e a seta do carro vai num circulo.
    (
        TILE_SOURCES_REL,
        "        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)\n",
        "        val bitmap = Bitmap.createBitmap(sizePx, sizePx, if (palette.glass) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565)\n",
    ),
    (
        MAP_FRAME_REL,
        "        val solid = sky.copy(alpha = tilt)\n",
        "        // FiestaStreet-OS: sem ceu (mapa transparente), o que esta longe some.\n"
        "        if (sky.alpha == 0f) {\n"
        "            fade = Brush.verticalGradient(0f to sky, end to sky, (end + 0.32f).coerceAtMost(1f) to Color.Black)\n"
        "            return\n"
        "        }\n"
        "        val solid = sky.copy(alpha = tilt)\n",
    ),
    (
        MAP_FRAME_REL,
        "        fade?.let { drawRect(it) }\n",
        "        fade?.let { drawRect(it, blendMode = if (neonRoute?.glass == true) androidx.compose.ui.graphics.BlendMode.DstIn else androidx.compose.ui.graphics.BlendMode.SrcOver) }\n",
    ),

    # 22. Cartoes sobrepostos (1.12.7). Regras em
    #     fiesta/dashboard/CardOverlap.kt; desligado, vale o empurrar original.
    (
        MODEL_REL,
        "    val placed = mutableListOf<Tile>()\n    for (t in this) {\n        val m = limits(t.type)\n",
        "    val placed = mutableListOf<Tile>()\n"
        "    // FiestaStreet-OS: quem ja estava sobreposto continua.\n"
        "    val overlaps = SavedOverlaps(this)\n"
        "    for (t in this) {\n        val m = limits(t.type)\n",
    ),
    (
        MODEL_REL,
        "        val spot = if (placed.fits(inside, c)) inside else\n",
        "        val spot = if (placed.fits(inside, c) || overlaps.allows(inside, placed)) inside else\n",
    ),
    (
        DASHBOARD_STATE_REL,
        "        val kept = tiles.filter { h -> hidden(h.type) && newShown.none { it.overlaps(h) } }\n",
        "        // FiestaStreet-OS: com cartoes sobrepostos, os escondidos ficam atras.\n"
        "        if (CardOverlap.enabled) return change(tiles.filter { hidden(it.type) } + newShown)\n"
        "        val kept = tiles.filter { h -> hidden(h.type) && newShown.none { it.overlaps(h) } }\n",
    ),
    (
        DASHBOARD_STATE_REL,
        "            changeShown(shown + Tile(id, type, spot.first, spot.second, width, height, data))\n"
        "            return true\n        }\n        return false\n",
        "            changeShown(shown + Tile(id, type, spot.first, spot.second, width, height, data))\n"
        "            return true\n        }\n"
        "        // FiestaStreet-OS: sem lugar livre, entra na frente dos outros.\n"
        "        if (CardOverlap.enabled && limits.minWidth <= c.columns && limits.minHeight <= c.rows) {\n"
        "            val (width, height) = limits.clamp(size.first, size.second, c.columns, c.rows)\n"
        "            val (col, row) = CardOverlap.center(width, height, c)\n"
        "            val id = \"$type-${System.currentTimeMillis().toString(36)}\"\n"
        "            changeShown(shown + Tile(id, type, col, row, width, height, data))\n"
        "            return true\n        }\n        return false\n",
    ),
    (
        DASHBOARD_REL,
        "import androidx.compose.ui.layout.layout\n",
        "import androidx.compose.ui.layout.layout\nimport androidx.compose.ui.zIndex\n",
    ),
    (
        DASHBOARD_REL,
        "derivedStateOf { preview?.let { tiles.arrange(it, grid) } } }",
        "derivedStateOf { preview?.let { if (CardOverlap.enabled) CardOverlap.place(tiles, it, grid, drag?.resizing == true) else tiles.arrange(it, grid) } } }",
    ),
    (
        DASHBOARD_REL,
        "        val ordered = remember(tiles) { tiles.sortedBy { if (it.type == TileTypes.CAR) 0 else 1 } }\n",
        "        val ordered = remember(tiles) { CardOverlap.drawOrder(tiles) }\n",
    ),
    (
        DASHBOARD_REL,
        "                Modifier\n                    .offset { if (drag != null) moving else target }\n",
        "                Modifier\n"
        "                    // FiestaStreet-OS: o que se arruma vem para a frente, com os botoes a mao.\n"
        "                    .zIndex(if (editing && (a != null || chosen)) 1f else 0f)\n"
        "                    .offset { if (drag != null) moving else target }\n",
    ),
    (
        DASHBOARD_REL,
        "                            .pointerInput(p.id) { detectTapGestures(onTap = { selected = if (selected == p.id) null else p.id }) }\n",
        "                            .pointerInput(p.id, tiles) { detectTapGestures(onTap = { selected = if (selected == p.id) CardOverlap.below(tiles, p.id) else p.id }) }\n",
    ),
    (
        DASHBOARD_REL,
        "                        label = stringResource(R.string.dashboard_settings),\n                    )\n",
        "                        label = stringResource(R.string.dashboard_settings),\n                    )\n"
        "                    // FiestaStreet-OS: troca quem fica na frente; solta o cartao para se ver o resultado.\n"
        "                    if (chosen && CardOverlap.touchesAny(tiles, p)) IconButton(\n"
        "                        Icons.swap,\n"
        "                        onClick = { selected = null; onChange(CardOverlap.flip(tiles, p.id)) },\n"
        "                        modifier = Modifier.align(Alignment.TopStart).padding(\n"
        "                            start = editButtonStart(1 + (if (p.cardless) 0 else 1) + (if (onSettings != null && hasSettings(p)) 1 else 0)),\n"
        "                            top = EDIT_MARGIN,\n"
        "                        ),\n"
        "                        size = EDIT_BUTTON,\n"
        "                        background = c.surfaceHigh,\n"
        "                        label = stringResource(R.string.dashboard_layer),\n"
        "                    )\n",
    ),
    (
        DASHBOARD_STRINGS_REL,
        '    <string name="dashboard_settings">Ajustes del widget</string>',
        '    <string name="dashboard_settings">Ajustes del widget</string>\n'
        '    <string name="dashboard_layer">Traer al frente o mandar atrás</string>',
    ),
    (
        DASHBOARD_STRINGS_EN_REL,
        '    <string name="dashboard_settings">Widget settings</string>',
        '    <string name="dashboard_settings">Widget settings</string>\n'
        '    <string name="dashboard_layer">Bring to front or send to back</string>',
    ),
    # 23. Oficina -> Saude refeita (1.12.8): o carro do alto com luzes e
    #     pisca-alerta, e os sensores que a pessoa escolhe. Tela em
    #     fiesta/FiestaWorkshop.kt; a conta da saude e os cartoes de
    #     sistema continuam os do LiteDash.
    (
        WORKSHOP_REL,
        "import com.irvingguerra.litedash.feature.obd.zoneOf\n",
        "import com.irvingguerra.litedash.feature.obd.zoneOf\n"
        "import com.fiestastreetos.fiesta.FiestaAlertMonitor\n"
        "import com.fiestastreetos.fiesta.FiestaHealth\n",
    ),
    (
        WORKSHOP_REL,
        "            HealthView(d, report, connected = true, reading,",
        "            FiestaHealth(d, report, connected = true, reading,",
    ),
    (
        WORKSHOP_REL,
        "            HealthView(d, report = null, connected = false, onTires = onTires)",
        "            FiestaHealth(d, report = null, connected = false, onTires = onTires)",
    ),
    (HEALTH_REL, "private fun rememberHealth(", "internal fun rememberHealth("),
    (HEALTH_REL, "private fun SystemTiles(", "internal fun SystemTiles("),
    # 24. Motor quente: com o alarme configuravel do Fiesta ligado, o aviso do
    #     LiteDash nao repete. Desligado, volta o original. Bateria e carga
    #     continuam sempre nele.
    (
        WORKSHOP_REL,
        "    val a = shown?.takeIf { it != dismissed } ?: return",
        "    val a = shown?.takeIf { it != dismissed } ?: return\n"
        "    if (a == EngineAlert.HOT && FiestaAlertMonitor.coversHeat) return",
    ),
]



def fail(msg: str) -> "SystemExit":
    print(f"apply-fiesta: ERRO: {msg}", file=sys.stderr)
    return sys.exit(1)


def build_portuguese(repo_root: pathlib.Path, litedash: pathlib.Path) -> None:
    """assets/lang/pt.json: o pacote do LiteDash e as nossas frases. Para o build se faltar alguma."""
    pack = json.loads((litedash / "site" / "lang" / "pt.json").read_text(encoding="utf-8"))
    pack["strings"].update(json.loads((repo_root / "fiesta" / "idioma" / "pt.json").read_text(encoding="utf-8")))
    for _, key, name, _en, text, _ in DATA_TILES:
        pack["strings"][f"tile_fiesta_data_{key}"] = name
        pack["strings"][f"tile_fiesta_data_{key}_help"] = text
    have = {*pack["strings"], *pack["plurals"], *pack["arrays"]}
    missing = [
        key for base in ("app/src/main", "feature", "core")
        for path in sorted((litedash / base).glob("**/res/values-en/*.xml"))
        for _, key in STRING_NAME_RE.findall(path.read_text(encoding="utf-8")) if key not in have
    ]
    if missing:
        fail(f"frases sem português (fiesta/idioma/pt.json): {', '.join(missing[:20])}")
    out = litedash / "app" / "src" / "main" / "assets" / "lang" / "pt.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(pack, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"apply-fiesta: português dentro do app ({len(pack['strings'])} frases)")


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    repo_root = pathlib.Path(__file__).resolve().parent.parent
    litedash = pathlib.Path(sys.argv[1])
    if not litedash.is_dir():
        return fail(f"diretório do LiteDash não encontrado: {litedash}")

    # Confere o commit esperado (aviso, não erro fatal: segue se não der
    # para conferir, mas registra no log).
    try:
        head = subprocess.run(
            ["git", "-C", str(litedash), "rev-parse", "HEAD"],
            capture_output=True, text=True, check=True,
        ).stdout.strip()
        print(f"apply-fiesta: LiteDash em {head} (esperado {EXPECTED_COMMIT})")
        if not head.startswith(EXPECTED_COMMIT):
            print(
                "apply-fiesta: AVISO: commit diferente do esperado; "
                "as âncoras podem não bater.",
                file=sys.stderr,
            )
    except Exception as exc:  # noqa: BLE001 - git pode não existir
        print(f"apply-fiesta: AVISO: não conferi o commit ({exc})", file=sys.stderr)

    # As duas passadas mudam o mesmo texto: numa cópia já ligada por esta
    # versão não há o que fazer; por outra versão, só com um clone limpo.
    stamp = litedash / STAMP
    here = pathlib.Path(__file__).resolve().parent
    mine = hashlib.sha256(b"".join((here / n).read_bytes() for n in ("apply-fiesta.py", "encaixes.py"))).hexdigest()
    already = stamp.is_file()
    if already and stamp.read_text(encoding="utf-8").strip() != mine:
        return fail("esta cópia do LiteDash já foi ligada por outra versão; use um clone limpo")

    # 1. Copia o módulo fiesta/.
    fiesta_src = repo_root / "fiesta"
    fiesta_dst = litedash / FIESTA_PKG
    fiesta_dst.mkdir(parents=True, exist_ok=True)
    copied = sorted(p.name for p in fiesta_src.glob("*.kt"))
    if not copied:
        return fail(f"nenhum .kt em {fiesta_src}")
    for name in copied:
        shutil.copy2(fiesta_src / name, fiesta_dst / name)
    print(f"apply-fiesta: copiados {len(copied)} arquivos fiesta/: {', '.join(copied)}")
    # Regras e desenhos que moram dentro de modulos do LiteDash.
    for folder, package, names in MODULE_FILES:
        for name in names:
            src = fiesta_src / folder / name
            if not src.is_file() or not (litedash / package).is_dir():
                return fail(f"fiesta/{folder}/{name} ou {package} não encontrado")
            shutil.copy2(src, litedash / package / name)

    # 1b. Pacote do carro (Rocam): os .webp são binários e o push via
    # conector do GitHub só aceita texto, então o pacote viaja em
    # carro-rocam/pacote.b64 (zip em base64) e é decodificado aqui para
    # os assets do app. Na primeira abertura, FiestaCarPackage copia
    # para filesDir/cars/ford-fiesta-rocam-sedan-2014/, onde o LiteDash
    # lê os carros do catálogo.
    b64_path = repo_root / "carro-rocam" / "pacote.b64"
    if b64_path.is_file():
        assets_dst = litedash / "app" / "src" / "main" / "assets" / "carro-rocam"
        if assets_dst.exists():
            shutil.rmtree(assets_dst)
        assets_dst.mkdir(parents=True)
        raw = base64.b64decode(b64_path.read_text(encoding="utf-8"))
        with zipfile.ZipFile(io.BytesIO(raw)) as zf:
            for name in zf.namelist():
                target = (assets_dst / name).resolve()
                if not str(target).startswith(str(assets_dst.resolve())):
                    return fail(f"caminho inseguro no pacote.b64: {name}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(zf.read(name))
        # As 24 posicoes vistas do alto, para a Oficina (1.12.8).
        top_b64 = repo_root / "carro-rocam" / "alto.b64"
        if not top_b64.is_file():
            return fail("carro-rocam/alto.b64 não encontrado (vista do alto da Oficina)")
        top = base64.b64decode(top_b64.read_text(encoding="utf-8"))
        with zipfile.ZipFile(io.BytesIO(top)) as zf:
            names = sorted(zf.namelist())
            wanted = sorted(f"alto/{i:02d}{suffix}.webp" for i in range(24) for suffix in ("", "-pintura"))
            if names != wanted:
                return fail(f"carro-rocam/alto.b64 incompleto: {len(names)} de {len(wanted)} imagens")
            (assets_dst / "alto").mkdir()
            for name in names:
                (assets_dst / name).write_bytes(zf.read(name))
        # O app compara com o instalado e troca o pacote quando muda.
        (assets_dst / "versao.txt").write_text(hashlib.sha256(raw + top).hexdigest() + "\n", encoding="utf-8")
        print(f"apply-fiesta: pacote do Rocam decodificado para {assets_dst}")
    else:
        print("apply-fiesta: AVISO: carro-rocam/pacote.b64 não encontrado; "
              "APK sai sem o pacote do carro.", file=sys.stderr)

    # 1b2. Cena da via do Rocam (pista, luzes e carro em camera alta).
    scene_src = repo_root / "fiesta-cena"
    scene_dst = litedash / "app" / "src" / "main" / "assets" / "fiesta-cena"
    scene = sorted(scene_src.rglob("*.webp"))
    if scene_dst.exists():
        shutil.rmtree(scene_dst)
    scene_dst.mkdir(parents=True)
    if len(scene) == 92:
        for img in scene:
            target = scene_dst / img.relative_to(scene_src)
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(img, target)
    else:
        # Binario nao sobe pelo conector do GitHub: as imagens viajam
        # em fiesta-cena.b64 (zip em base64), como o pacote do Rocam.
        b64_path = repo_root / "fiesta-cena.b64"
        if not b64_path.is_file():
            return fail(f"fiesta-cena/ incompleta: {len(scene)} de 92 imagens e sem fiesta-cena.b64")
        raw = base64.b64decode(b64_path.read_text(encoding="utf-8"))
        count = 0
        with zipfile.ZipFile(io.BytesIO(raw)) as zf:
            for name in zf.namelist():
                if not name.endswith(".webp"):
                    continue
                rel = name[len("fiesta-cena/"):] if name.startswith("fiesta-cena/") else name
                target = (scene_dst / rel).resolve()
                if not str(target).startswith(str(scene_dst.resolve())):
                    return fail(f"caminho inseguro no fiesta-cena.b64: {name}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(zf.read(name))
                count += 1
        if count != 92:
            return fail(f"fiesta-cena.b64 incompleto: {count} de 92 imagens")
        scene = list(range(count))
    print(f"apply-fiesta: cena da via copiada ({len(scene)} imagens)")

    # 1c. Atualizador: apontar pro repo do Abraão (senão o app se
    # atualizaria pro LiteDash puro e perderia os ajustes) e versionar
    # a nossa build (fiesta-version.txt, sempre crescente a cada release;
    # o versionCode é calculado do nome pelo próprio LiteDash).
    gradle_path = litedash / "app" / "build.gradle.kts"
    gradle = gradle_path.read_text(encoding="utf-8")
    old_url = "https://api.github.com/repos/IrvingGuerra/litedash/releases?per_page=20"
    new_url = "https://api.github.com/repos/abraao-cod/FiestaStreet-OS/releases?per_page=20"
    if old_url in gradle:
        gradle_path.write_text(gradle.replace(old_url, new_url), encoding="utf-8")
        print("apply-fiesta: UPDATES_URL apontado para abraao-cod/FiestaStreet-OS.")
    elif new_url not in gradle:
        return fail("UPDATES_URL não encontrado em app/build.gradle.kts")
    version = (repo_root / "fiesta-version.txt").read_text(encoding="utf-8").strip()
    version_path = litedash / "version.properties"
    version_text = version_path.read_text(encoding="utf-8")
    import re as _re
    version_text, n = _re.subn(r"VERSION_NAME=.*", f"VERSION_NAME={version}", version_text)
    if n != 1:
        return fail("VERSION_NAME não encontrado em version.properties")
    version_path.write_text(version_text, encoding="utf-8")
    print(f"apply-fiesta: versão da build FiestaStreet-OS = {version}")

    # 1d. Identidade (20/12/2026, logo opção 5 do Abraão: mapa escuro,
    # rota verde, seta branca). Ícones gerados por scripts/gerar-icone.py
    # viajam em identidade/icones.b64 (binário não sobe pelo conector) e
    # são decodificados por cima de app/src/main/res/: mipmaps mdpi a
    # xxxhdpi + redondo, adaptive icon com margem segura (foreground a
    # 76%) e monocromático. Nome: app_name e as strings que mostram o
    # nome ao usuário viram FiestaStreet-OS, preservando "LiteDash
    # Connect" (serviço companheiro) e os créditos GPL. O
    # applicationId NÃO muda: atualização por cima e configurações
    # do Abraão ficam intactas.
    icones_b64 = repo_root / "identidade" / "icones.b64"
    if icones_b64.is_file():
        res_dst = litedash / "app" / "src" / "main" / "res"
        raw = base64.b64decode(icones_b64.read_text(encoding="utf-8"))
        with zipfile.ZipFile(io.BytesIO(raw)) as zf:
            for name in zf.namelist():
                target = (res_dst / name).resolve()
                if not str(target).startswith(str(res_dst.resolve())):
                    return fail(f"caminho inseguro no icones.b64: {name}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(zf.read(name))
        print(f"apply-fiesta: ícones do FiestaStreet-OS decodificados para {res_dst}")
    else:
        print("apply-fiesta: AVISO: identidade/icones.b64 não encontrado; "
              "APK sai com o ícone do LiteDash.", file=sys.stderr)
    cor_path = repo_root / "identidade" / "cor-fundo-icone.txt"
    colors_path = litedash / "app" / "src" / "main" / "res" / "values" / "colors.xml"
    if cor_path.is_file() and colors_path.is_file():
        cor = cor_path.read_text(encoding="utf-8").strip()
        colors = colors_path.read_text(encoding="utf-8")
        linha = f'    <color name="fiesta_icon_bg">{cor}</color>\n'
        if "fiesta_icon_bg" not in colors:
            if "</resources>" not in colors:
                return fail("colors.xml sem </resources>")
            colors_path.write_text(colors.replace("</resources>", linha + "</resources>"),
                                   encoding="utf-8")
        print(f"apply-fiesta: cor de fundo do ícone adaptativo = {cor}")
    # Todos os textos do APK, de todos os modulos.
    xmls = sorted(x for base in ("app/src/main", "app/src/github", "feature", "core")
                  for x in (litedash / base).glob("**/res/values*/*.xml") if "build" not in x.parts)
    if litedash / STRINGS_REL not in xmls or litedash / STRINGS_EN_REL not in xmls:
        return fail(f"textos do LiteDash não encontrados: {STRINGS_REL} e {STRINGS_EN_REL}")
    renamed_files = 0
    for path in xmls:
        text = path.read_text(encoding="utf-8")
        renamed = STRING_RE.sub(lambda m: m[1] + rename_text(m[2], m[3]) + m[4], text)
        if renamed != text:
            path.write_text(renamed, encoding="utf-8")
            renamed_files += 1
    print(f"apply-fiesta: nome FiestaStreet-OS em {renamed_files} arquivos de texto")

    if already:
        print("apply-fiesta: já ligado, nada a mudar.")
        return 0
    # 2. Liga os pontos pequenos (Home.kt + EXTRA_PATCHES).
    files = {}
    for rel in [HOME_REL] + [rel for rel, _, _ in EXTRA_PATCHES]:
        path = litedash / rel
        if not path.is_file():
            return fail(f"arquivo não encontrado: {path}")
        files[rel] = path.read_text(encoding="utf-8")
    # Cada ponto é idempotente sozinho: se a substituição já está lá
    # (rodar de novo, ou cópia já ligada por versão anterior do script),
    # pula; senão a âncora tem que existir exatamente 1x.
    all_patches = [(HOME_REL, a, r) for a, r in PATCHES] + EXTRA_PATCHES
    pending = []
    for rel, anchor, replacement in all_patches:
        if replacement in files[rel]:
            continue
        count = files[rel].count(anchor)
        if count != 1:
            return fail(
                f"âncora encontrada {count}x (esperado 1x) em {rel}:\n"
                f"    {anchor[:90]}..."
            )
        pending.append((rel, anchor, replacement))
    for rel, anchor, replacement in pending:
        files[rel] = files[rel].replace(anchor, replacement)
    for rel, anchor, replacement in LATE_PATCHES:
        if rel not in files:
            path = litedash / rel
            if not path.is_file():
                return fail(f"arquivo não encontrado: {path}")
            files[rel] = path.read_text(encoding="utf-8")
        count = files[rel].count(anchor)
        if count != 1:
            return fail(f"âncora da 2ª passada encontrada {count}x (esperado 1x) em {rel}:\n    {anchor[:120]}...")
        files[rel] = files[rel].replace(anchor, replacement)
    # Depois de tudo: agora os textos já têm todas as frases.
    for rel, text in files.items():
        (litedash / rel).write_text(text, encoding="utf-8")
    build_portuguese(repo_root, litedash)
    stamp.write_text(mine + "\n", encoding="utf-8")
    print(f"apply-fiesta: ligado ({len(pending) + len(LATE_PATCHES)} pontos pequenos).")
    print("apply-fiesta: OK.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
