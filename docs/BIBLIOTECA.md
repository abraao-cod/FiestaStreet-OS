# Biblioteca de peças reaproveitáveis — FiestaStreet-OS

Decisão do Abraão em 20/12/2026: usar os projetos open source permitidos
e organizar uma biblioteca de funções/widgets/mapas/velocímetros/
medidores/OBD para colocar no nosso código, como **peças nativas
ajustáveis** da grade do LiteDash (Adicionar widget → Seu carro), em
todos os temas, 1024×600 horizontal, dados reais sem inventar.

Licenças conferidas em [LAUNCHERS-OPEN-SOURCE.md](LAUNCHERS-OPEN-SOURCE.md);
créditos do que já entrou em [THIRD-PARTY.md](THIRD-PARTY.md).
**Proibido copiar** qualquer coisa de Dashwheel, CarWebGuru, AGAMA, FCC
e Dudu Auto (fechados, só referência visual).

Prioridade: **P1** próxima leva · **P2** depois · **P3** só se precisar.
Esforço: portar para Compose/Android 9/1024×600 sobre o barramento de
sinais do LiteDash (`Signal`/`VehicleBus`), sem segunda conexão OBD.

## Já no código (1.11.10 + P1 na 1.11.13 + velocímetro na 1.11.14)

| Peça | Origem | Licença | Componente original | O que faz |
|---|---|---|---|---|
| **Cluster** (`fiesta_cluster`) | RoadOS | MIT | `roados-obd/.../ArcGaugeView.java` + `SegmentedBarView.java` | Arco de RPM 270° com zona vermelha e valor animado, velocidade digital no centro, combustível segmentado |
| **Medidores do motor** (`fiesta_gauges`) | OBD Dashboard / Redline (referência) | Apache-2.0 / GPL-3.0 | tiles de cluster / `ui/components/Gauges.kt` | Arcos de arrefecimento, voltagem, acelerador e carga do motor |
| **Brilho de movimento** (`fiesta_glow`) | Open Car Project | Apache-2.0 | `presentation/common/MotionGlowOverlay.kt` + `core/pure/MotionMath.kt` | Borda acende verde acelerando, vermelha freando, azul constante; lateral por curva desde a 1.11.13 |
| **Gráfico ao vivo** (`fiesta_chart`, 1.11.13) | RoadOS | MIT | `LiveTelemetryChartView.java` | Linhas de RPM/arrefecimento/velocidade, últimos 60 s |
| **Medidor configurável** (`fiesta_gauge_config`, 1.11.13) | Redline | GPL-3.0 | `ui/components/Gauges.kt` | Arco de um sinal; toque troca, escolha salva |
| **Alertas** (`fiesta_alerts`, 1.11.13) | Redline / OBD Dashboard | GPL-3.0 / Apache-2.0 | `ui/components/AlertBanner.kt` | Limiares: arrefecimento, voltagem, combustível, RPM |
| **Velocímetro** (`fiesta_speedometer`, 1.11.14) | RoadOS | MIT | `ArcGaugeView.java` | Arco 0–200 km/h, agulha, marcas a cada 20, zona âmbar ≥100/vermelha ≥140, digital grande; substituiu o de animais na tela pronta (a peça de animais continua na biblioteca) |
| **Painel Street** (`fiesta_street`, 1.12.10) | Próprio | GPL-3.0 | — | RPM e combustível em barras, marcha provável, velocidade digital e arco 0–180, neon com fundo translúcido |
| Minimapa neon circular (1.11.9) | PopkaStudio (conceito) sobre mapa LiteDash | MIT / GPL-3.0 | PopkaMaps | Fundo escuro, ruas azuis, rota verde, seta branca heading-up |

## Minimapa / mapa

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Minimapa escuro com tiles OSM no cartão | RoadOS | MIT | `roados-launcher/.../LiveMapTileView.java` (356 linhas) | Médio: já temos neon sobre LiteDash; só vale se o dele for mais leve | P3 |
| Mapa course-up dia/noite, ícone de manobra | Kabina | GPL-3.0 | `nav/MapView.java`, `nav/ManeuverIcon.java`, `nav/Geo.java` | Médio: Java/Views, depende de tiles; nosso mapa já gira heading-up | P2 |
| Mapa vetorial estilo 100% nosso, offline PMTiles | MapLibre Native | BSD-2 | motor + estilo JSON | Alto: lib nativa, testar Mali-T720 (variante OpenGL ES) | P2 |
| Próxima curva turn-by-turn em Compose | Ferrostar | BSD-3 | SDK sobre MapLibre | Alto: precisa fonte de rota (Valhalla/OSRM) | P3 |
| Mapa embutido no cartão / ilha flutuante | Open Car Project | Apache-2.0 | `widget/EmbeddedMapCard.kt`, `widget/FloatingIsland.kt` | Médio: Compose, minSdk 26 confirmado | P2 |
| Rota no mapa de sessão | Redline | GPL-3.0 | `ui/components/RouteMap.kt` | Médio | P3 |

## Velocímetros / cluster

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Cena de velocidade animada (carro/estrada) | Open Car Project | Apache-2.0 | `presentation/common/SpeedScene.kt`, `SceneVehicles.kt`, `SceneBackdrops.kt` | Médio-alto: desenhar Rocam no lugar | P2 |
| Cockpit com gauges e anel de cor | Kabina | GPL-3.0 | `car/CockpitView.java`, `car/Gauge.java`, `car/ColorRing.java` | Médio | P2 |
| Dashboard paisagem / estilos de painel | OBD2 Reader | MIT | `MainLandscape.kt`, `MainStyles.kt`, `car/DashboardScreen.kt`, `car/CarTiles.kt` | Médio: Java/Kotlin antigo, referência de layout | P2 |
| Marcha estimada (velocidade × RPM) | OBD Dashboard | Apache-2.0 | tiles de cluster | Baixo, mas exige calibrar relações do Rocam manual; sem calibração, não mostrar | P2 |
| Gráficos ao vivo de telemetria | RoadOS | MIT | `LiveTelemetryChartView.java` | Baixo-médio: peça de gráfico RPM/temperatura | P1 |
| Equalizador/espectro de música | RoadOS | MIT | `EqualizerBarsView.java`, `WaveSpectrumView.java`, `SegmentedTrackBarView.java` | Baixo: enfeite da peça de música nativa | P2 |

## Medidores / gauges

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Gauges configuráveis (escolher sinal) | Redline | GPL-3.0 | `ui/components/Gauges.kt`, `ui/screens/Dashboard.kt` | Médio: nosso GAUGE nativo já faz 1 sinal; falta estilo arco | P1 |
| Alertas de limiar com banner | Redline / OBD Dashboard | GPL-3.0 / Apache-2.0 | `ui/components/AlertBanner.kt`, alarmes | Baixo: generalizar alerta de arrefecimento p/ voltagem etc. | P1 |
| Performance 0–100, terreno/pressão | Redline / OBD Dashboard | GPL-3.0 / Apache-2.0 | `core/perf/Performance.kt`, `Terrain.kt` | Médio; LiteDash já tem 0–100 na Oficina | P3 |
| Bússola | OBD2 Reader | MIT | `MainCompass.kt` | Baixo: peça bússola com rumo GPS | P2 |

## OBD2 / diagnóstico

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Pipeline ELM327 (batching, polling, circuit breaker) | RevScope | Apache-2.0 | pipeline OBD (clone falhou em 20/12, reler na fonte) | Médio: só padrão, LiteDash já lê bem | P3 |
| Ponte TCP do ELM327 p/ compartilhar entre apps | RoadOS | MIT | `RoadObdService.java`, `GocSppTransport.java`, `TelemetryProvider.java` | Médio-alto: serviço próprio, risco de conflito com LiteDash | P3 |
| Simulador de ECU p/ testar sem carro | OBD Dashboard / Redline | Apache-2.0 / GPL-3.0 | `simulator/`, `core/transport/DemoTransport.kt` | Médio: ótimo p/ validar peças no emulador | P1 |
| DTC explicado, monitores, freeze frame | Redline / Kabina | GPL-3.0 | `core/obd/Dtc.kt`, `Monitors.kt`, `car/DtcText.java` | Médio: Oficina do LiteDash já cobre parte | P2 |
| Sessões/viagens, logbook, manutenção | OBD Dashboard / RoadOS | Apache-2.0 / MIT | `data/` logbook, `TripStorage.java`, `ObdSnapshot.java` | Médio: já temos viagens/óleo próprios | P3 |
| Transportes BLE/Wi-Fi/USB ELM327 | Redline | GPL-3.0 | `core/transport/*` | Alto e desnecessário: LiteDash já tem | P3 |

## Grade / widgets / navegação

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Grade arrastar/redimensionar empurrando vizinhos | Open Car Project | Apache-2.0 | `presentation/grid/WidgetGrid.kt`, `core/pure/GridMath.kt` | Alto: nossa grade é a do LiteDash, não trocar | P3 |
| Widgets do sistema (AppWidgetHost) | Open Car Project | Apache-2.0 | `widget/GlassWidgetHostView.kt`, `data/widget/LauncherAppWidgetHost.kt` | Médio-alto: peça "widget do Android" na grade | P2 |
| Próxima curva do Maps/Waze via notificação | Open Car Project | Apache-2.0 | `widget/NavigationCard.kt`, `data/source/LauncherNotificationListener.kt` | Médio: já lemos `d.navigation.instruction`; comparar cobertura | P2 |
| Ilha de notificações / cartão de mídia | Open Car Project | Apache-2.0 | `widget/NotificationIsland.kt`, `MediaPlayerCard.kt` | Médio; música nativa já existe | P3 |
| Clima, portas, ré (sinais do carro) | Open Car Project | Apache-2.0 | `widget/ClimateCard.kt`, `DoorOverlay.kt`, `data/source/*` | Alto: depende de CAN específico | P3 |
| Detecção de curva (giroscópio/rumo GPS) | Open Car Project | Apache-2.0 | `core/pure/turn/*`, `MotionMath.yawRate` | Baixo-médio: glow lateral na peça de movimento | P1 |

## Luzes do carro / temas

| Função | Origem | Licença | Componente | Esforço | Prioridade |
|---|---|---|---|---|---|
| Farol projetado na estrada, luzes em tempo real | Astra H Launcher | GPL-3.0 | carro 3D (Android 10+, CAN Astra/TS10) | Alto p/ portar; referência p/ posição/brilho já usada na 1.11.9 | P2 |
| Carro 3D girando / tela de luzes | Kabina | GPL-3.0 | `car/Car3DView.java`, `car/CarGLView.java`, `car/LightsActivity.java` | Alto; nosso pacote de renders já resolve | P3 |
| Paleta de destaque / temas | Open Car Project | Apache-2.0 | `core/pure/AccentPalette.kt`, `VibrantColor.kt` | Baixo: cores do glow/cluster por tema | P2 |
| Dia/noite pelo sol | Kabina | GPL-3.0 | `Theme.java` | Baixo; LiteDash já tem dia/noite + ILL | P3 |

## Fila priorizada (próximas levas)

1. **P1** ~~Gráfico ao vivo, gauge configurável, alertas e glow por
   curva~~ — feitos na 1.11.13. Resta: simulador de ECU p/ testar
   peças sem carro.
2. **P2** MapLibre neon vetorial offline; widget do sistema na grade;
   marcha estimada calibrada no Rocam; bússola; equalizador na música;
   cena de velocidade com Rocam; paleta de destaque.
3. **P3** Ferrostar, ponte TCP ELM327, grade própria, clima/portas CAN.

Regra de entrada: um item por vez, peça nativa ajustável, crédito em
[THIRD-PARTY.md](THIRD-PARTY.md) e cabeçalho no arquivo, apply
idempotente, build verde, teste do Abraão antes de empilhar o próximo.
