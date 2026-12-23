# FiestaStreet-OS

Launcher Android para a multimídia do Ford Fiesta Rocam 2014 1.6, com telemetria OBD2
e o Jarvis como assistente do carro.

**Alvo:** multimídia Essgoo Essgoop3_bsp — Android 9 real (a tela informa Android 14),
4 GB de RAM, tela 1024×600 paisagem, Bluetooth 4+, sem root.
**Adaptador OBD:** ELM327 Mini, Bluetooth clássico.
**Licença:** GPL-3.0 (ver `LICENSE`).

## Base

O projeto é um fork do **LiteDash** (https://github.com/IrvingGuerra/litedash,
GPL-3.0, Kotlin/Jetpack Compose, Android 6+, ~2,4 MB), que já traz:

- launcher leve para head unit, navegação offline (OpenStreetMap, 43 países),
- escâner OBD2 por ELM327 Bluetooth/BLE/Wi-Fi/USB, com códigos de falha,
  gráficos ao vivo e registro de viagens,
- rádio FM de fábrica, música USB/Bluetooth/Spotify, velocímetros e medidores,
- atalho de um toque para Android Auto/CarPlay (Zlink, AutoKit, CarLink,
  Open Headunit).

O que o FiestaStreet-OS acrescenta por cima é **só ajuste pequeno**
(decisão do Abraão em 19/12/2026: retomar em cima do código original,
"ajustes pequenos na interface", trazendo todas as funções do LiteDash):

1. **Alerta de arrefecimento acima de 110 °C** (PID OBD `0x05`): faixa
   vermelha, bipe e voz em pt-BR, repetindo até esfriar ou até tocar em
   "Entendido". Funciona com Ajustes aberto e, só com som e voz, com outro
   app na frente (`fiesta/FiestaAlertMonitor.kt`). A temperatura em si
   aparece nas peças Indicadores, Medidores e Alertas.
2. **Favoritos padrão da barra** (só enquanto o usuário não personalizar
   a barra): Android Auto/Zlink, Google Maps, Waze e Spotify. Rádio FM
   continua no painel de mídia original.
3. **Tema limpo como padrão** nas telas próprias do módulo `fiesta/`
   (o tema NFS pesado da v2 foi rejeitado em 10/12/2026 e virou legado).

Nada do LiteDash é removido, escondido ou substituído: launcher, widgets
e Designs, navegação offline OpenStreetMap, escâner OBD2 (ELM327
Bluetooth/BLE/Wi-Fi/USB, códigos de falha, gráficos, viagens), TPMS,
rádio FM de fábrica e por internet, música USB/Bluetooth/Spotify,
velocímetros/medidores, carro 3D, Android Auto/CarPlay (Zlink etc.) e
LiteDash Connect continuam presentes e funcionando como no original.
O módulo `fiesta/` inteiro (diagnóstico, Jarvis, câmera de ré, viagens,
óleo, combustível/autonomia) continua compilando junto; as telas próprias
dele não são mais a tela inicial — ligá-las de volta seria mudança grande
e só entra com aprovação nova.

## Por que não é um tema de fábrica da multimídia

O usuário perguntou se o FiestaStreet-OS poderia virar um tema padrão de
fábrica da multimídia, em vez de um APK/launcher. **Não — e não vamos seguir
esse caminho.** Os temas pré-instalados são do launcher de fábrica, que é
fechado/proprietário, sem SDK oficial. Injetar um tema lá exigiria engenharia
reversa, assinatura de sistema e flash de firmware, com risco de brick da
multimídia.

O caminho certo é o APK launcher normal: instala via pen drive, define como
tela inicial padrão, sem root e reversível (dá para voltar ao launcher de
fábrica a qualquer momento). O efeito que o usuário quer — trocar o visual —
existe **dentro** do FiestaStreet-OS: os temas Tesla limpo (padrão) e NFS
(legado) trocam dentro do app. Ver `fiesta/Themes.kt`.

## O que NÃO foi usado

- **Dashwheel:** o código atual não é open source ("The app is free. The code
  is not open source."). Nada dele foi copiado; só ideias de função.
- **Open Headunit** (AGPL-3.0): fica só como alternativa de Android Auto. O
  caminho principal é o **Zlink**, já instalado na multimídia, via Bluetooth.

## Gerar o APK pelo GitHub Actions (jeito recomendado)

Não precisa instalar Java nem Android SDK no computador. O build roda
no GitHub:

1. **Primeiro, com a aprovação do Abraão, suba as mudanças e atualize o
   workflow (uma única vez, 2 minutos):** o GitHub bloqueia a edição de
   arquivos `.github/workflows/` pela API para esta integração
   (erro 403), então a atualização precisa ser feita pela interface web —
   o YAML completo está em `docs/workflow-v2-build-apk.yml` (idêntico ao
   `.github/workflows/build-apk.yml` local), é só copiar e colar no
   editor do arquivo no GitHub e commitar. O passo de integração roda
   `python3 scripts/apply-fiesta.py litedash`, que copia o módulo
   `fiesta/` e aplica os ajustes pequenos no `Home.kt`.
2. Abra https://github.com/abraao-cod/FiestaStreet-OS/actions/workflows/build-apk.yml
3. Clique em **Actions** > **Build APK** > **Run workflow** (branch `main`).
4. Aguarde o ✅ verde, abra a execução e baixe o artefato
   **fiestastreet-os-apk** em **Artifacts**.
5. Descompacte, copie o `.apk` para um pendrive e instale na multimídia.

Passo a passo completo e o que pode falhar no primeiro build:
ver `docs/BUILD-APK-GITHUB-ACTIONS.md`.

O workflow (`.github/workflows/build-apk.yml`) baixa o LiteDash 1.11.3
na hora do build, roda `scripts/apply-fiesta.py` (copia o módulo `fiesta/`
para dentro dele e aplica os ajustes de integração), compila com JDK 17 +
Android SDK plataforma 37 (`./gradlew :app:assembleGithubRelease`, com
fallback para debug) e publica o APK como artefato. O código-fonte do
LiteDash **não** vive neste repositório: ele é grande demais para o push
via conector (limite de 2.000 arquivos / 16 MiB) e o clone local falhou
numa checagem de risco de execução, por isso ele é clonado no runner do
GitHub a cada build.

## Status (23/12/2026 — 1.12.11)

- **App em português**, dentro do APK e sem internet: o pacote do LiteDash mais as
  frases deste projeto (`fiesta/idioma/pt.json`). É o idioma inicial; muda em Ajustes →
  Idioma. O build para se faltar alguma frase (`fiesta/FiestaLanguage.kt`).
- **Ajustes de cada widget** ao organizar: toque nele e a barra traz Trazer para
  frente, Enviar para trás, transparência, largura e altura
  (`fiesta/dashboard/TileBar.kt`, contas em `TileRules.kt`, testes em
  `tests/TileRulesTest.kt`). No cartão some só o fundo; em mapa e painel, a peça toda.
- **Widgets menores**: quase todos até 2 × 1 células. Abaixo do tamanho antigo a peça
  mostra só o número principal ou encolhe inteira (`fiesta/FiestaSizes.kt`).
- **Cartões de um dado**: velocidade, distância, tempo, média, arrefecimento, consumo,
  autonomia, RPM, combustível e bateria (`fiesta/FiestaDataTile.kt`).
- **Estrada em tela cheia editável** (`fiesta/FiestaRoadBoard.kt`): organização própria,
  com qualquer widget. Vem com velocidade, arrefecimento, distância, tempo, média,
  mapinha e música (`fiesta/dashboard/RoadLayout.kt`).
- **Mapinha**: degradê das bordas ajustável, favoritos em bolinhas e, segurando o dedo,
  o mapa grande nas mesmas cores, com busca, favoritos e rota (`fiesta/FiestaBigMap.kt`,
  `fiesta/map/MapDots.kt`, testes em `tests/MapDotsTest.kt`).
- Correções: luz de freio que ficava presa acesa e brilho de curva que não acendia
  (`fiesta/BrakeSense.kt`, testes em `tests/SenseTest.kt`); voz que não tentava de novo;
  alerta que seguia na tela depois da simulação; combustível e RPM com uma leitura só;
  medidores no limite de temperatura escolhido.
- O build para se o commit do LiteDash não existir ou se o APK de release falhar.
- Peça **Painel Street** (Adicionar widget → Seu carro): RPM e combustível em
  barras, marcha provável, velocidade digital e em arco, em neon sobre um fundo
  translúcido, para pôr por cima de outros cartões (`fiesta/FiestaStreetGauge.kt`,
  desenho em `fiesta/StreetGaugePainter.kt`). Fundo, efeitos, cores e velocidades
  de troca em Ajustes → Fiesta. A marcha sai das trocas escolhidas; com giro e
  velocidade do adaptador, a peça aprende a relação de cada marcha e passa a usá-la
  (`fiesta/GearGuess.kt`, testes em `tests/GearGuessTest.kt`).
- Rocam refeito em 3D nas medidas reais do sedan 2013/14
  (`carro-rocam/scripts/cena/`): 8 ângulos do giro e a vista da estrada.
- Estrada do Rocam (`fiesta/FiestaRoadScene.kt`) com três câmeras (Alta,
  Perseguição e Lateral, esta com as rodas girando), farol, lanternas e freio em camadas ligadas aos sinais reais
  e reflexo dos postes correndo pela pintura. Riscos de vento do LiteDash,
  mato, balizadores e postes passam na velocidade real.
- Quatro paisagens em Ajustes → Fiesta: Noite, Neutra, Pôr do sol e Cidade
  neon (`fiesta/FiestaRoadScenery.kt`), todas feitas em código próprio.
- Balanço da carroceria pela velocidade real (`fiesta/CarSway.kt`,
  testes em `tests/CarSwayTest.kt`).
- Na tela inicial, a estrada se desfaz no papel de parede (sem céu nem margem,
  asfalto translúcido); com um toque, abre a cena inteira (`LocalRoadFill`).
  Segue Interface → Cartões: Vidro e Foscos misturam, Sólidos mostra a cena com
  fundo, e "Quanto aparecem" fecha ou abre o asfalto. Outros carros usam a via
  original, com as luzes por cima.
- Peça **Navegação** (Adicionar widget → Seu carro): seta, distância, rua e a
  seguinte, da guia interna do LiteDash (`fiesta/FiestaNavTile.kt`). Sem rota,
  só "Sem rota": Maps e Waze pelo Zlink não informam nada ao launcher.
- Com rota interna, a pista do Rocam curva para a próxima manobra: começa a
  150 m, ângulo real a partir de 60 m, até 55° (`fiesta/RoadBend.kt`, testes em
  `tests/RoadBendTest.kt`). Sem rota, o desenho é o de sempre.
- Linha da rota pintada no asfalto, com setas que correm e se acendem perto da
  manobra. Liga e desliga em Ajustes → Fiesta; só com rota do mapa interno.
- A faixa da simulação respeita a barra de status e, em Ajustes, fica embaixo.
- Peça **Minimapa neon** (Adicionar widget → Seu carro): mapa inclinado que gira
  com o carro, rota interna em neon (linha ou setas, cinco cores), bússola e
  distância que falta (`fiesta/FiestaNeonMinimap.kt`, `fiesta/map/`, testes em
  `tests/NeonStripTest.kt`). As ruas são reais (OpenStreetMap), no tom da rota:
  avenidas com brilho, água e parques com cor e só os nomes principais
  (`fiesta/map/NeonMapPalette.kt`, testes em `tests/NeonMapPaletteTest.kt`). A cor vale também para a linha do asfalto.
  Um toque troca para o modelo **Transparente**: só as ruas em linhas finas, a rota
  e a seta do carro, sem fundo nem anel, para pôr por cima da Estrada
  (`fiesta/map/GlassMap.kt`).
- **Cartões sobrepostos**: um cartão pode ficar em cima do outro, com botão para
  trocar a camada. Liga e desliga em Ajustes → Fiesta; desligado, vale o empurrar
  do LiteDash (`fiesta/dashboard/CardOverlap.kt`, testes em `tests/CardOverlapTest.kt`).
- Nome e logo próprios em todo o app, também nos idiomas baixados e na abertura
  (`fiesta/FiestaName.kt`, `fiesta/FiestaMark.kt`). O crédito ao LiteDash fica em
  Ajustes → Sobre, na licença e aqui.
- Música pelo LiteDash Connect não some mais quando o Zlink avisa "tocando" sem
  informar o nome (`fiesta/music/PhoneSongRule.kt`).
- **Diagnóstico da música** em Ajustes → Fiesta: mostra o que o Zlink entrega ao
  Android. Só lê, nada sai do aparelho (`fiesta/FiestaMusicDiag.kt`, testes em
  `tests/MusicDiagTest.kt`).
- Placa padrão Mercosul editável em Ajustes → Fiesta. Fica só no aparelho:
  não colocar placa real no código nem nas imagens (repositório público).
- Farol e freio acendem em qualquer modelo escolhido, mantendo o Rocam
  como nosso carro; posições medidas no Rocam, aproximadas nos demais.
- Os alertas vivem com o processo do app, não com a tela inicial.
- **Alertas** em Ajustes → Fiesta, cada um com botão Testar: limite de velocidade
  próprio (um para cidade, outro para estrada, só bipe), temperatura do motor de
  100 a 115 °C e farol apagado de dia e de noite (`fiesta/FiestaAlertSettings.kt`).
  Aparecem num cartão no topo, nas cores do tema (`fiesta/FiestaAlertCards.kt`).
  Leitura solta do adaptador ou pulo do GPS não dispara.
- **Oficina → Saúde** refeita (`fiesta/FiestaWorkshop.kt`): o carro escolhido gira
  com o dedo, com faróis e lanternas acesos, e os quatro piscas ligam só com
  código de falha confirmado. O Rocam aparece do alto, em 24 posições
  (`carro-rocam/alto.b64`); nos outros, as luzes saem da posição das rodas e são
  aproximadas. Sensores: tirar, adicionar e arrastar (`fiesta/WorkshopRules.kt`,
  testes em `tests/WorkshopRulesTest.kt`).
- **Ajustes → Fiesta** reúne também nível manual de combustível e troca de óleo.
- A simulação só liga com o carro parado, desliga sozinha se ele andar ou
  esquentar, e não entra no registro de viagens.
- Consumo médio e autonomia usam o PID 5E ou, sem ele, o MAF. Se o carro
  não der nenhum dos dois, continuam em "—".
- O build usa um commit fixo do LiteDash e para se ele não existir.
- Regras dos alertas testadas em `tests/AlertLogicTest.kt`.
- **Falta validar no carro:** ver Testes 17 e 23 a 30 em `docs/TESTES-NO-CARRO.md`.

## Instalar na multimídia (quando o APK existir)

1. Copiar o APK para um pendrive e instalar na multimídia (permitir
   "fontes desconhecidas").
2. Abrir e tocar em **tornar tela inicial**.
3. Parear o ELM327 Mini por Bluetooth (PIN usual `1234` ou `0000`).
4. No app, ligar o OBD2 e escolher o adaptador pareado.
5. Baixar o mapa offline de Goiás (ou da região) para o minimapa funcionar
   sem internet.
6. Em Ajustes → Fiesta, registrar a troca de óleo como ponto de partida.

## Testes no carro

Ver `docs/TESTES-NO-CARRO.md` — primeiro com o carro parado, depois andando,
sempre com atenção ao trânsito. Não mexer na tela dirigindo.

## Créditos

- FiestaStreet-OS é uma versão modificada do LiteDash desde 12/2026. As partes
  próprias (`fiesta/`, `carro-rocam/`, `identidade/`, `scripts/`) são © 2026 Abraão
  e saem na mesma licença GPL-3.0.
- LiteDash, © Irving Guerra — GPL-3.0. Nome e logo do LiteDash não estão
  incluídos na licença do código e não são usados como marca deste app.
- Mapas offline, idiomas, papéis de parede prontos e modelos de carro do catálogo
  são baixados dos servidores do LiteDash.
- Receitas de pressão de pneus de fábrica por OBD derivadas de OBDb (CC BY-SA 4.0).
- Rádio FM NWD/Hengchen com base em OpenRadioFM (Apache-2.0) e Radio+ (MIT).
