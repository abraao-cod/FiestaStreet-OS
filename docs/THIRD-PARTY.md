# Créditos e licenças de terceiros (NOTICE)

O FiestaStreet-OS é GPL-3.0 (base LiteDash). Peças adaptadas de projetos
open source permitidos mantêm aqui o crédito e a licença de origem.
Catálogo completo em [BIBLIOTECA.md](BIBLIOTECA.md). Levantamento de
licenças em [LAUNCHERS-OPEN-SOURCE.md](LAUNCHERS-OPEN-SOURCE.md).

**Proibido copiar** código, imagens ou assets de Dashwheel, CarWebGuru,
AGAMA, FCC Launcher e Dudu Auto (fechados; só referência visual).

## Já no código

- **LiteDash** — base do app. GPL-3.0.
  https://github.com/IrvingGuerra/litedash
- **RoadOS** — conceito do arco de medidor de 270° com zona de alerta e
  valor animado (`ArcGaugeView`) e da barra segmentada
  (`SegmentedBarView`), reescritos em Compose em
  `fiesta/FiestaBibliotecaTiles.kt` (peças Cluster e Velocímetro
  0–200 km/h com agulha e zona de atenção).
  MIT License, Copyright (c) 2026 RoadOS Contributors.
  https://github.com/Hxrshrathore/RoadOS
- **Open Car Project** — conceito "motion glow" (borda que reage a
  aceleração/freio, `MotionGlowOverlay`/`MotionMath`), reescrito em
  Compose em `fiesta/FiestaBibliotecaTiles.kt` (peça Brilho de
  movimento). Apache License 2.0.
  https://github.com/maldos23/open-car-project
- **OBD Dashboard (KTM)** e **Redline** — referência de tiles de cluster
  para a peça Medidores do motor (desenho nosso).
  Apache-2.0 / GPL-3.0.
  https://github.com/tomjanke/adv990de_obd2_dashboard ·
  https://github.com/lionblaze55/redline/
- **RoadOS** — também o conceito do gráfico ao vivo de telemetria
  (`LiveTelemetryChartView`), reescrito em Compose em
  `fiesta/FiestaBiblioteca2Tiles.kt` (peça Gráfico ao vivo). MIT.
- **Redline** — referência dos gauges configuráveis (`Gauges.kt`) e
  do banner de alertas (`AlertBanner.kt`) para as peças Medidor
  configurável e Alertas (desenho nosso). GPL-3.0.
  https://github.com/lionblaze55/redline/
- **Open Car Project** — também o conceito de detecção de curva
  (`core/pure/turn/`) no brilho lateral da peça Brilho de movimento.
  Apache License 2.0.
- **PopkaStudio / PopkaMaps** — conceito do minimapa neon circular
  (fundo escuro, rota verde, seta branca), implementado sobre o mapa
  vivo do LiteDash. MIT.
  https://reporank.net/en/repo/popaspinka-popkastudio.html

## Fontes permitidas ainda não incorporadas

RoadOS (MIT), Open Car Project (Apache-2.0), Astra H Launcher (GPL-3.0),
Kabina (GPL-3.0), RevScope (Apache-2.0), MapLibre Native (BSD-2-Clause),
Ferrostar (BSD-3-Clause), OBD Dashboard (Apache-2.0), Redline (GPL-3.0),
OBD2 Reader (MIT), PopkaStudio (MIT). Ao incorporar qualquer item da
biblioteca, adicionar aqui projeto, componente, licença e link, e o
cabeçalho correspondente no arquivo-fonte.
