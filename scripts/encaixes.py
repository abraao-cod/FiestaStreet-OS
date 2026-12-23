"""Segunda passada do apply-fiesta.py (1.12.11): encaixes sobre o texto que a
primeira já mudou. Cada um é (arquivo, âncora, substituição); a âncora tem que
existir exatamente uma vez, senão o build para."""

APP = "app/src/main/java/com/irvingguerra/litedash"
MAP = "feature/map/src/main/java/com/irvingguerra/litedash/feature/map"
DASH = "feature/dashboard/src/main/java/com/irvingguerra/litedash/feature/dashboard"
THEME = "core/ui/src/main/java/com/irvingguerra/litedash/core/ui/Theme.kt"
HOME, TILES, ROAD, MAP_TILE, GUIDE = (f"{APP}/{n}.kt" for n in ("Home", "Tiles", "Road", "MapTile", "Guide"))
PREFERENCES, TRANSLATIONS, LANGUAGES = (f"{APP}/{n}.kt" for n in ("Preferences", "Translations", "LanguageSettings"))
CANVAS, FRAME = f"{MAP}/MapCanvas.kt", f"{MAP}/MapFrame.kt"
BOARD, STATE, STORE = (f"{DASH}/{n}.kt" for n in ("Dashboard", "DashboardState", "DashboardStore"))
FIESTA = "com.fiestastreetos.fiesta"

# Cartões de um dado só: tipo, nome no acomodo, nome e ajuda em português e inglês.
DATA_TILES = [
    ("SPEED", "speed", "Velocidade", "Speed", "A velocidade num cartão do tamanho que quiser.", "Speed on a card of any size."),
    ("DISTANCE", "distance", "Distância", "Distance", "Quanto você andou nesta viagem.", "How far you have driven on this trip."),
    ("TIME", "time", "Tempo de viagem", "Trip time", "O tempo em movimento nesta viagem.", "Moving time on this trip."),
    ("AVERAGE", "average", "Média km/h", "Average speed", "A velocidade média da viagem, sem contar o parado.", "Average speed of the trip, not counting stops."),
    ("COOLANT", "coolant", "Arrefecimento", "Coolant temperature", "A temperatura do motor; muda de cor perto do alarme.", "Engine temperature; changes color near the alarm."),
    ("CONSUMPTION", "consumption", "Consumo médio", "Average consumption", "Quilômetros por litro desta viagem.", "Kilometers per liter on this trip."),
    ("INSTANT", "instant", "Consumo agora", "Instant consumption", "Quilômetros por litro neste momento.", "Kilometers per liter right now."),
    ("RANGE", "range", "Autonomia", "Range", "Quantos quilômetros o tanque ainda dá.", "How many kilometers are left in the tank."),
    ("RPM", "rpm", "RPM", "RPM", "A rotação do motor em número.", "Engine speed as a number."),
    ("FUEL", "fuel", "Combustível", "Fuel", "O nível do tanque em porcentagem.", "Tank level as a percentage."),
    ("VOLTAGE", "voltage", "Bateria", "Battery", "A voltagem da bateria.", "Battery voltage."),
]


def after(rel, anchor, extra):
    """Põe [extra] logo depois da âncora."""
    return (rel, anchor, anchor + extra)


def before(rel, anchor, extra):
    return (rel, anchor, extra + anchor)


def lines(template):
    return "".join(template.format(k=k, v=v, pt=pt, en=en, pt_help=pt_help, en_help=en_help) + "\n"
                   for k, v, pt, en, pt_help, en_help in DATA_TILES)


LATE_PATCHES = [
    # 25. Os cartões de um dado só (FiestaDataTile.kt), registrados como as outras peças.
    after(f"{DASH}/Model.kt", '    const val FIESTA_STREET = "fiesta_street"\n', lines('    const val FIESTA_DATA_{k} = "fiesta_data_{v}"')),
    after(TILES, "R.string.tile_fiesta_street_help),\n", lines(
        "    TileSpec(TileTypes.FIESTA_DATA_{k}, R.string.tile_fiesta_data_{v}, SizeLimits(2, 1), 4 to 2, R.string.tile_fiesta_data_{v}_help),")),
    (f"{APP}/Panels.kt", "        TileTypes.FIESTA_STREET)),",
     "        TileTypes.FIESTA_STREET,\n" + lines("        TileTypes.FIESTA_DATA_{k},") + "    )),"),
    after(f"{APP}/Panels.kt", "    TileTypes.FIESTA_STREET -> Icons.speed\n",
          "    TileTypes.FIESTA_DATA_COOLANT -> Icons.thermometer\n"
          "    TileTypes.FIESTA_DATA_DISTANCE, TileTypes.FIESTA_DATA_RANGE -> Icons.location\n"
          "    TileTypes.FIESTA_DATA_TIME -> Icons.clock\n"
          f"    in {FIESTA}.FiestaDatum.TYPES -> Icons.tachometer\n"),
    after(HOME, "        TileTypes.FIESTA_STREET -> FiestaStreetGaugeTile(d)\n",
          "        in FiestaDatum.TYPES -> FiestaDataTile(d, FiestaDatum.of(p.type))\n"),
    before("app/src/main/res/values/strings.xml", "</resources>", lines(
        '    <string name="tile_fiesta_data_{v}">{pt}</string>\n    <string name="tile_fiesta_data_{v}_help">{pt_help}</string>')),
    before("app/src/main/res/values-en/strings.xml", "</resources>", lines(
        '    <string name="tile_fiesta_data_{v}">{en}</string>\n    <string name="tile_fiesta_data_{v}_help">{en_help}</string>')),
    after(HOME, f"import {FIESTA}.FiestaStreetGaugeTile\n", "".join(
        f"import {FIESTA}.{n}\n" for n in ("FiestaBigMap", "FiestaDataTile", "FiestaDatum", "FiestaFit", "FiestaRoad", "FiestaRoadBoard", "LocalBigNeon"))),

    # 26. Transparência por widget: o cartão separa o fundo do conteúdo.
    after(THEME, "import androidx.compose.ui.draw.clip\n", "import androidx.compose.ui.graphics.graphicsLayer\n"),
    after(THEME, "val LocalPlainCard = compositionLocalOf { false }\n", """
/** FiestaStreet-OS: quanto se vê do fundo deste cartão (0–1); só o fundo, o conteúdo fica inteiro. */
val LocalCardFade = compositionLocalOf { 1f }

/** O mesmo valor para quem desenha um painel próprio dentro do cartão. */
val LocalInnerFade = compositionLocalOf { 1f }
"""),
    before(THEME, "    val plain = LocalPlainCard.current\n    val shape = RoundedCornerShape(Radius.card)\n", """    val fade = LocalCardFade.current
    if (fade < 1f && !LocalPlainCard.current) {
        FadedCard(fade, modifier, onClick, content)
        return
    }
"""),
    before(THEME, "/**\n * Botón redondo con ícono, objetivo táctil de 56 dp", """/** FiestaStreet-OS: a [Card] com o fundo a [fade]; o texto ganha sombra para se ler sobre qualquer coisa. */
@Composable
private fun FadedCard(fade: Float, modifier: Modifier, onClick: (() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    val c = LocalColors.current
    val look = LocalCardLook.current
    val shape = RoundedCornerShape(Radius.card)
    val inner = remember(c, look.style, fade) { contentColors(c, look, plain = fade < 0.6f) }
    val density = LocalDensity.current
    val shadow = remember(c.dark, density) { if (c.dark) glassTextShadow(density) else null }
    Box(modifier.clip(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        if (fade > 0f) {
            var back = Modifier.matchParentSize().graphicsLayer { alpha = fade }.clip(shape).skinSurface(look, c, shape)
            if (look.border != CardBorder.NONE) back = back.border(look.border.width.dp, look.borderColor ?: c.accent, shape)
            Box(back)
        }
        CompositionLocalProvider(
            LocalColors provides inner, LocalTextShadow provides shadow, LocalCardFade provides 1f, LocalInnerFade provides fade,
        ) { content() }
    }
}

"""),

    # 27. Organizar: barra com camada, transparência e tamanho; botões de canto só em widget grande.
    before(BOARD, "    content: @Composable (Tile) -> Unit,\n) {\n    val c = LocalColors.current\n", """    /** FiestaStreet-OS: segurar o dedo num widget que tem ação própria; true = já atendeu. */
    onHold: (Tile) -> Boolean = { false },
"""),
    after(BOARD, "    val currentOnEdit by rememberUpdatedState(onEdit)\n", "    val currentOnHold by rememberUpdatedState(onHold)\n"),
    (BOARD, "Modifier.longPress { currentOnEdit() }),\n                ) { CompositionLocalProvider(LocalPlainCard provides p.plain) { content(p) } }",
     "Modifier.longPress { if (!currentOnHold(p)) currentOnEdit() }),\n                ) { TileFaded(p) { content(p) } }"),
    after(BOARD, "            val chosen = editing && selected == p.id\n", "            val roomy = TileRules.roomy(p)\n"),
    (BOARD, "                    if (chosen) IconButton(\n                        Icons.close,", "                    if (chosen && roomy) IconButton(\n                        Icons.close,"),
    (BOARD, "if (chosen && !p.cardless) IconButton(", "if (chosen && roomy && !p.cardless) IconButton("),
    (BOARD, "if (chosen && onSettings != null && hasSettings(p)) IconButton(", "if (chosen && roomy && onSettings != null && hasSettings(p)) IconButton("),
    (BOARD, """                    // FiestaStreet-OS: troca quem fica na frente; solta o cartao para se ver o resultado.
                    if (chosen && CardOverlap.touchesAny(tiles, p)) IconButton(
                        Icons.swap,
                        onClick = { selected = null; onChange(CardOverlap.flip(tiles, p.id)) },
                        modifier = Modifier.align(Alignment.TopStart).padding(
                            start = editButtonStart(1 + (if (p.cardless) 0 else 1) + (if (onSettings != null && hasSettings(p)) 1 else 0)),
                            top = EDIT_MARGIN,
                        ),
                        size = EDIT_BUTTON,
                        background = c.surfaceHigh,
                        label = stringResource(R.string.dashboard_layer),
                    )
""", ""),
    (BOARD, "                            .padding(6.dp)\n                            .tileDrag(resizing = true)",
     "                            .padding(if (roomy) 6.dp else 0.dp)\n                            .tileDrag(resizing = true)"),
    (BOARD, "Box(Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(c.accent)", "Box(Modifier.size(if (roomy) 44.dp else 24.dp).clip(RoundedCornerShape(50)).background(c.accent)"),
    (BOARD, "Icon(Icons.corner, c.onPrimary, 22.dp)", "Icon(Icons.corner, c.onPrimary, if (roomy) 22.dp else 14.dp)"),
    before(BOARD, "        // Vista previa de dónde caerá la pieza que se está arrastrando: cambia solo al pasar a otra celda.\n",
           """        // FiestaStreet-OS: os ajustes do widget tocado, do lado oposto ao dele; arrastando, saem da frente.
        val barFor = if (editing && drag == null) tiles.firstOrNull { it.id == selected } else null
        if (barFor != null) TileBar(
            barFor, tiles, grid, limits(barFor.type),
            onSettings = if (onSettings != null && hasSettings(barFor)) { { onSettings(barFor) } } else null,
            onRemove = { onChange(tiles.filterNot { it.id == barFor.id }) },
            onChange = onChange,
            modifier = Modifier.align(if (TileRules.barAtTop(barFor, grid)) Alignment.TopCenter else Alignment.BottomCenter).zIndex(5f),
        )

"""),

    # 28. Tamanhos menores: o mínimo é o nosso; abaixo do antigo, a peça encolhe inteira (FiestaSizes.kt).
    (TILES, "fun limitsOf(type: String) = TileSpecs.firstOrNull { it.type == type }?.limits ?: SizeLimits(FINE, FINE)",
     f"fun limitsOf(type: String): SizeLimits = {FIESTA}.FiestaSizes.min(type)"),
    (TILES, "    return add(spec.type, spec.initialSize, spec.limits, data)\n", "    return add(spec.type, spec.initialSize, limitsOf(spec.type), data)\n"),
    (HOME, "                                    ) { p -> TileContent(d, p, loaded, car, revision, actions) }",
     "                                        onHold = holdMinimap,\n"
     "                                    ) { p -> FiestaFit(d, p) { TileContent(d, p, loaded, car, revision, actions) } }"),

    # 29. Estrada em tela cheia com organização própria (FiestaRoadBoard.kt).
    (STORE, "class DashboardStore(context: Context) {", "class DashboardStore(context: Context, file: String = PREFS_FILE) {"),
    (STORE, "context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)", "context.getSharedPreferences(file, Context.MODE_PRIVATE)"),
    before(STATE, "    var grid by mutableStateOf<Grid?>(null)\n        private set\n",
           """    /** FiestaStreet-OS: a organização da Estrada em tela cheia; com [sideActive], adicionar vai para ela. */
    var side: DashboardState? = null
    var sideActive by mutableStateOf(false)

    /** Como a tela vem montada na primeira vez (null = o modelo de sempre). */
    var factory: ((Grid) -> List<Tile>)? = null

"""),
    (STATE, "    fun tile(id: String): Tile? = tiles.firstOrNull { it.id == id }\n", "    fun tile(id: String): Tile? = tiles.firstOrNull { it.id == id } ?: side?.tile(id)\n"),
    before(STATE, "            ?: if (p == 0) suggested(c) else emptyList()\n", "            ?: factory?.invoke(c)\n"),
    after(STATE, 'limits: SizeLimits, data: String = ""): Boolean {\n', "        if (sideActive) side?.let { return it.add(type, size, limits, data) }\n"),
    after(STATE, "        if (after != tiles) change(after)\n", "        side?.changeData(updates)\n"),
    before(HOME, "    type == TileTypes.MAP && d.dashboard.background == PageBackground.MAP -> false\n",
           "    // FiestaStreet-OS: na Estrada aberta não cabe outra Estrada nem o carro 3D.\n"
           "    d.dashboard.sideActive && (type == TileTypes.ROAD || type == TileTypes.CAR) -> false\n"),
    (HOME, "            editing = { editing },\n", "            editing = { editing || FiestaRoad.editing },\n"),
    after(HOME, "                onTap = { carLayer.open = false }, onReady = { carLayer.ready = true },\n            )\n",
          """            if (big.type == TileTypes.ROAD) FiestaRoadBoard(
                FiestaRoad.board(context, d), homeLook, { carLayer.progress.value },
                onClose = { carLayer.open = false },
                onAdd = { panel = Panel.AddTile },
                onSettings = { optionsPanelOf(it.type, it.id)?.let { p -> panel = p } },
                hasSettings = { optionsPanelOf(it.type, it.id) != null },
                onHold = holdMinimap,
            ) { p -> FiestaFit(d, p) { TileContent(d, p, loaded, car, revision, actions) } }
"""),
    before(HOME, "    // Se crea una vez (como [actions]): sus funciones leen el estado al llamarse y la barra no se vuelve a armar\n",
           """    // FiestaStreet-OS: segurar no mapinha abre o mapa grande dele; nos outros widgets, organizar.
    val holdMinimap: (Tile) -> Boolean = remember {
        { p -> FiestaBigMap.isMinimap(p.type).also { if (it) actions.onExpand(Expanded.MAP, p) } }
    }
    // Com a Estrada aberta, adicionar e ajustar widget valem para ela.
    val roadOpen = carLayer.open && bigTile?.type == TileTypes.ROAD
    LaunchedEffect(roadOpen) {
        if (roadOpen) FiestaRoad.board(context, d)
        d.dashboard.sideActive = roadOpen
        if (!roadOpen) FiestaRoad.editing = false
    }
"""),
    before(ROAD, "        val miles = d.prefs.units.miles\n        val big = (height.value * 0.16f)",
           "        // FiestaStreet-OS: em tela cheia os dados são cartões soltos (FiestaRoadBoard).\n"
           f"        val look = if ({FIESTA}.LocalRoadFill.current != null) look.copy(speed = RoadSpeed.HIDDEN, trip = emptySet()) else look\n"),

    # Música ou mapa abertos a partir da Estrada: ao fechar, volta para ela.
    after(HOME, "    val carLayer = rememberOverlay(CAR_WAIT_MS, CAR_GROW_MS, CAR_SHRINK_MS)\n",
          "    var backToRoad by remember { mutableStateOf(false) }\n"
          "    LaunchedEffect(expanded) {\n"
          "        if (expanded == null && backToRoad) {\n"
          "            backToRoad = false\n"
          "            carLayer.open = true\n"
          "        }\n"
          "    }\n"),
    (HOME, "        panel = null\n        tiresLayer.open = false\n        carLayer.open = false\n        editing = false\n        if (expandedShown == null) expandedFrom = from\n",
     "        panel = null\n        tiresLayer.open = false\n        if (carLayer.open && bigTile?.type == TileTypes.ROAD) backToRoad = true\n        carLayer.open = false\n        editing = false\n"
     "        if (expandedShown == null) expandedFrom = from\n"),
    after(HOME, "    fun backToDashboard() {\n", "        backToRoad = false\n"),
    # «Ir» e «Organizar» levam a outro lugar: aí não volta.
    after(HOME, "    fun showGuide() {\n", "        backToRoad = false\n"),
    (HOME, "onEdit = { expanded = null; editing = true }", "onEdit = { backToRoad = false; expanded = null; editing = true }"),
    (HOME, "onEdit = { panel = null; expanded = null; editing = true }", "onEdit = { backToRoad = false; panel = null; expanded = null; editing = true }"),

    # 30. Mapa grande no estilo do mapinha, com favoritos em bolinhas.
    after(HOME, "        if (expandedShown == null) expandedFrom = from\n", "        if (what == Expanded.MAP) FiestaBigMap.opened(from?.type)\n"),
    (HOME, "                                            MapExpanded(\n                                                d, from?.id, app,",
     "                                            // FiestaStreet-OS: vindo do mapinha, as cores dele e câmera própria.\n"
     "                                            CompositionLocalProvider(LocalBigNeon provides FiestaBigMap.route()) { MapExpanded(\n"
     "                                                d, from?.id.takeIf { !FiestaBigMap.neon }, app,"),
    (HOME, "                                                onGo = { showGuide() },\n                                                close = close, modifier = Modifier.padding(6.dp),\n                                            )\n",
     "                                                onGo = { if (!FiestaBigMap.neon) showGuide() },\n                                                close = close, modifier = Modifier.padding(6.dp),\n                                            ) }\n"),
    (MAP_TILE, "    routeDone: Float = 0f,\n) {\n    val c = LocalColors.current\n    KeepTripRunning(d.trip)\n",
     f"""    routeDone: Float = 0f,
    dots: List<com.irvingguerra.litedash.feature.map.MapDot> = emptyList(),
    onDot: ((Int) -> Unit)? = null,
) {{
    val c = LocalColors.current
    // FiestaStreet-OS: aberto pelo mapinha, as cores dele.
    val neon = {FIESTA}.LocalBigNeon.current
    val look = if (neon != null) neonBigLook(look) else look
    KeepTripRunning(d.trip)
"""),
    (MAP_TILE, "    val store = rememberTileStore(d, look, c.dark, tileId)\n    // Tapado (por el mapa",
     "    val store = rememberTileStore(d, look, c.dark, tileId, neonColor = neon?.color)\n    // Tapado (por el mapa"),
    (MAP_TILE, "            marker = marker,\n            underArrow = if (streetUnder)",
     "            marker = marker, neonRoute = neon, fullMap = true, dots = dots, onDot = onDot,\n            underArrow = if (streetUnder)"),
    after(MAP_TILE, "                    route = route?.points, fixedZoom = fit?.zoom, focus = clear,\n",
          f"                    dots = remember(favorites) {{ {FIESTA}.dotsOf(favorites, named = true) }},\n"
          "                    onDot = { i -> favorites.getOrNull(i)?.let(pick) },\n"),
    before(MAP_TILE, "    // Con la guía: el buscador a la vista ([browsing], con la lupa o un lugar de otra app) o la navegación.\n",
           f"    val favorites = {FIESTA}.rememberMapFavorites(d)\n"),
    before(MAP_TILE, "/** O carro um pouco abaixo do meio do círculo. */\n",
           """/** FiestaStreet-OS: o mapa grande com as cores do mapinha; orientação e zoom continuam os de Ajustes. */
internal fun neonBigLook(look: MapLook) = look.copy(style = MapStyle.DARK, palette = MapPalettes.CUSTOM, custom = 0x0B1E3A, car = false)

"""),
    after(MAP_TILE, "        route = session?.route?.points, routeDone = s?.let { it.point + it.fraction } ?: 0f, neonRoute = neon,\n",
          f"        dots = {FIESTA}.rememberMapFavorites(d).let {{ f -> remember(f) {{ {FIESTA}.dotsOf(f, named = false) }} }},\n"),
    (GUIDE, "MapLook.parse(d.prefs.mapLook.orEmpty()).copy(orientation = if (heading) MapOrientation.HEADING else MapOrientation.NORTH_UP)\n    }\n    // Las mismas",
     "MapLook.parse(d.prefs.mapLook.orEmpty()).copy(orientation = if (heading) MapOrientation.HEADING else MapOrientation.NORTH_UP)\n"
     f"    }}.let {{ if ({FIESTA}.LocalBigNeon.current != null) neonBigLook(it) else it }}\n    // Las mismas"),
    (GUIDE, "    // Las mismas teselas que el widget plano (los colores no dependen de hacia dónde mira).\n    val store = rememberTileStore(d, look, c.dark, tileId)\n",
     f"""    // FiestaStreet-OS: guiando no mapa aberto pelo mapinha, as cores dele.
    val neon = {FIESTA}.LocalBigNeon.current
    // Las mismas teselas que el widget plano (los colores no dependen de hacia dónde mira).
    val store = rememberTileStore(d, look, c.dark, tileId, neonColor = neon?.color)
"""),
    (GUIDE, "            focus = view, marker = marker,\n        )\n    }\n}\n\n/**\n * Dónde vas tú en un mapa",
     "            focus = view, marker = marker, neonRoute = neon, fullMap = true,\n        )\n    }\n}\n\n/**\n * Dónde vas tú en un mapa"),
    after(CANVAS, "    neonRoute: NeonRoute? = null,\n", """    /** O mapa inteiro, não o mapinha: leva os créditos mesmo em neon. */
    fullMap: Boolean = false,
    /** Os favoritos, em bolinhas, e o que fazer ao tocar numa (o índice dela). */
    dots: List<MapDot> = emptyList(),
    onDot: ((Int) -> Unit)? = null,
"""),
    (CANVAS, "        detectTapGestures(onLongPress = { at -> frame.toLatLon(at.x, at.y)?.let { (la, lo) -> longPress?.invoke(la, lo) } })\n",
     """        detectTapGestures(
            onTap = { at -> frame.dots.nearest(at.x, at.y, DOT_REACH.toPx()).takeIf { it >= 0 }?.let { currentOnDot?.invoke(it) } },
            onLongPress = { at -> frame.toLatLon(at.x, at.y)?.let { (la, lo) -> longPress?.invoke(la, lo) } },
        )
"""),
    after(CANVAS, "    val longPress by rememberUpdatedState(onLongPress)\n", "    val currentOnDot by rememberUpdatedState(onDot)\n"),
    (CANVAS, "neonRoute = neonRoute) }\n", "neonRoute = neonRoute, marks = dots) }\n"),
    (CANVAS, "        if (neonRoute != null) Unit\n", "        if (neonRoute != null && !fullMap) Unit\n"),
    before(CANVAS, "/**\n * Lo que ocupa tu auto (o la flecha) alrededor de tu posición, en px:",
           "/** Até onde do centro da bolinha o toque ainda vale. */\nprivate val DOT_REACH = 30.dp\n\n"),
    (FRAME, "neon: Boolean = false, neonRoute: NeonRoute? = null,\n", "neon: Boolean = false, neonRoute: NeonRoute? = null,\n        marks: List<MapDot> = emptyList(),\n"),
    (FRAME, "                minOf(size.width, size.height), neonRoute, flow.coerceIn(0f, 1f),\n",
     "                // No mapa grande a linha não engorda junto com a tela.\n"
     "                minOf(size.width, size.height, 260f * unit), neonRoute, flow.coerceIn(0f, 1f),\n"),
    before(FRAME, "        if (pinShown) drawPin(accent)\n",
           "        drawIntoCanvas { dots.draw(it.nativeCanvas, marks, zoom, unit, size.width, size.height, this@MapFrame) }\n"),
    after(FRAME, "    val projection = MapProjection()\n", "\n    /** FiestaStreet-OS: os favoritos em bolinhas. */\n    val dots = DotLayer()\n\n"),

    # 31. Português dentro do app (assets/lang/pt.json) e como idioma inicial.
    (TRANSLATIONS, "        return read(file(context, tag), tag).also { loaded = tag to it }\n",
     f"        return {FIESTA}.FiestaLanguage.complete(context, tag, read(file(context, tag), tag)).also {{ loaded = tag to it }}\n"),
    (PREFERENCES, 'getString(PrefKeys.LANGUAGE, "") ?: "").also { current = it }\n',
     'getString(PrefKeys.LANGUAGE, "") ?: "")\n'
     f"            .let {{ {FIESTA}.FiestaLanguage.first(context, PrefKeys.FILE, PrefKeys.LANGUAGE, it) }}.also {{ current = it }}\n"),
    (PREFERENCES, "{ LanguagePacks.file(base, it).exists() }\n", f"{{ {FIESTA}.FiestaLanguage.isPortuguese(it) || LanguagePacks.file(base, it).exists() }}\n"),
    (LANGUAGES, '        listOf("" to R.string.language_system,', '        listOf("pt" to "Português") + listOf("" to R.string.language_system,'),
]
