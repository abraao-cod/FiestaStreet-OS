# FiestaStreet-OS — Plano da v1

Data: 10/12/2026. Todas as decisões do plano foram fechadas com o usuário.

## Hardware alvo (confirmado por fotos)

| Item | Valor |
| --- | --- |
| Carro | Ford Fiesta Rocam 2014, sedan, 1.6 |
| Multimídia | Essgoo Essgoop3_bsp (alps), sem root |
| Android | 9 real (Build ID `PPR1.180610.011`); a tela informa Android 14 / API 34 |
| CPU / RAM | 4× ARM Cortex-A53 @ 1500 MHz / 4 GB |
| Tela | 1024×600, 160 dpi, paisagem, Mali-T720 |
| Bluetooth | 4+ (clássico + BLE) |
| ELM327 | Mini azul, Bluetooth clássico, "Supports all OBDII protocols" |
| Android Auto | Via Bluetooth, com Zlink instalado |
| Apps atuais | Só Android Auto; antes Spotify/músicas baixadas, Maps, às vezes Waze, rádio FM; sem ligações |
| Câmera de ré | Instalada |

## Decisões fechadas

1. Base: LiteDash (GPL-3.0). Dashwheel fora como base (código atual fechado).
2. Android Auto: Zlink (principal); Open Headunit (AGPL-3.0) só como alternativa.
3. Temperatura: alerta a partir de **110 °C** (acima disso já preocupa o usuário);
   crítico acima de 112 °C como ponto de partida, a ajustar no teste real.
4. Alerta: visual + som + voz do Jarvis, tudo junto.
5. OBD além da temperatura: consumo, nível de combustível no tanque,
   autonomia estimada.
6. Jarvis: rosto grande na tela dedicada, pequeno na tela inicial; reações
   ligadas aos dados do carro, como se fosse o carro falando.
7. Visual: **NFS (Need for Speed)** — o usuário rejeitou a primeira versão,
   pediu algo mais tecnológico, bonito e profissional, viu a versão limpa e
   escura estilo Tesla e escolheu o NFS. Manter o seletor Tesla/NFS na prévia
   para comparar, com o NFS como padrão.
8. Minimapa giratório estilo NFS, nos dois modos: offline (LiteDash/OpenStreetMap)
   e online (Maps/Waze). Clicar abre o mapa em tela cheia, com rota de Casa
   (favorita fixa) e rotas recentes.
9. Player de música com capa do álbum (Spotify + músicas baixadas).
10. Apps fixos da tela inicial: Android Auto (Zlink), Spotify, Maps, Waze,
    rádio FM, Jarvis + Diagnóstico.
11. Diagnóstico: todos os dados que o OBD fornecer (PIDs, DTC, freeze frame).
12. Câmera de ré em tela cheia ao engatar a ré.
13. Histórico de viagens: sim, salvo só na multimídia.
14. Troca de óleo: por km E por data, o que vencer primeiro. Última troca
    desconhecida; a próxima (em breve) é o ponto de partida a cadastrar.
15. Repositório público, GPL-3.0, com créditos ao LiteDash.
16. **Instalação como APK launcher, não como tema de fábrica.** O usuário
    perguntou se daria para colocar o FiestaStreet-OS como tema padrão de
    fábrica da multimídia. Decisão: **não seguir esse caminho**. Os temas
    pré-instalados são do launcher de fábrica, fechado/proprietário, sem SDK
    oficial — injetar um tema lá exigiria engenharia reversa, assinatura de
    sistema e flash de firmware, com risco de brick. O FiestaStreet-OS continua
    sendo um APK launcher normal, instalável via pen drive e definível como
    tela inicial padrão, sem root e reversível. Os temas ficam **dentro** do
    app (NFS como principal, Tesla limpo como alternativa), com troca de tema
    dentro do FiestaStreet-OS. Não modificar firmware nem o launcher de fábrica.

## Mapeamento v1 → código LiteDash existente

O LiteDash 1.11.3 já tem quase tudo; a v1 é configuração + o módulo `fiesta/`.

| Recurso da v1 | Onde já existe no LiteDash | O que a v1 acrescenta |
| --- | --- | --- |
| Launcher leve, Android 6+ | `app/`, `feature/dashboard/` | Tema Tesla/NFS, layout 1024×600 com temperatura em destaque |
| OBD2 ELM327 Bluetooth | `feature/obd/` (`Elm327.kt`, `Links.kt`, `Pids.kt`, `ObdRepository.kt`) | Alerta 110 °C (visual+som+voz), `FiestaConfig` |
| Códigos de falha / freeze frame | `feature/obd/` (`Codes.kt`, `Health.kt`) | Tela de Diagnóstico com todos os PIDs e DTCs; freeze frame (modo 02) ainda não é lido pelo app |
| Consumo / combustível / autonomia | `feature/obd/` (`Derived.kt`, `Pids.kt`) | `FuelMath` (PID 0x2F + fallback manual) |
| Registro de viagens | `feature/obd/` (`TripLog.kt`) | `TripHistory` (temp. máxima, consumo médio, km) |
| Mapa offline giratório | `feature/map/` (`OfflineMaps.kt`, `MapCanvas.kt`, `OnlineRoute.kt`) | Minimapa NFS clicável → tela cheia, Casa + recentes |
| Música / capa do álbum | `feature/music/` (`CoverArt.kt`, `BluetoothAvrcp.kt`, `MusicSessions.kt`) | Player com capa na tela inicial |
| Rádio FM | `feature/music/` (`FactoryRadio.kt`, `TopWayRadio.kt`, etc.) | Atalho fixo no dock |
| Android Auto (Zlink) | `feature/link/` + atalho de um toque | Zlink como caminho principal |
| Câmera de ré | — (não existe no LiteDash) | `ReverseCamera` (gatilho por marcha ré; a confirmar o sinal na Essgoo) |

## Módulo `fiesta/` (código próprio, escrito do zero)

Lógica da v1:

- `FiestaConfig.kt` — constantes da v1 (limites de temperatura, intervalos de óleo, PIDs usados).
- `JarvisMood.kt` — máquina de estados do rosto do Jarvis a partir dos dados do OBD.
- `JarvisVoice.kt` — frases em pt-BR e disparo de voz (TTS) nos alertas.
- `FuelMath.kt` — consumo, nível de combustível com fallback manual, autonomia estimada.
- `TripHistory.kt` — modelo de viagem e resumo por viagem.
- `OilReminder.kt` — alerta de troca de óleo por km e por data.
- `Diagnostics.kt` — catálogo de PIDs a exibir na tela de Diagnóstico.
- `ReverseCamera.kt` — interface do gatilho da câmera de ré.

Interface (telas, ligadas ao LiteDash):

- `FiestaNav.kt` — raiz: lê o barramento do carro, resolve o humor do
  Jarvis, dispara o alerta de temperatura, grava viagens e troca de tela.
- `FiestaHome.kt` — tela inicial 1024×600: temperatura em destaque,
  Jarvis pequeno, minimapa, player com capa, combustível/autonomia.
- `FiestaJarvisFace.kt` — rosto do Jarvis em Canvas, com expressões por humor.
- `FiestaJarvisScreen.kt` — tela do Jarvis com rosto grande.
- `FiestaMinimap.kt` — minimapa estilizado com rota até a Casa e bússola.
- `FiestaMapScreen.kt` — mapa em tela cheia (reusa o `MapExpanded` do LiteDash).
- `FiestaDiagnosticsScreen.kt` — PIDs ao vivo + DTCs (ler/apagar).
- `FiestaTripsScreen.kt` — histórico de viagens salvo na multimídia.
- `FiestaReverseScreen.kt` — câmera de ré em tela cheia (botão manual provisório).
- `FiestaSettingsScreen.kt` — tema, óleo, combustível manual, Casa, voz.
- `FiestaPrefs.kt` — preferências e histórico, só na multimídia.
- `FiestaUi.kt` — paleta NFS/Tesla e componentes da UI do Fiesta.
- `FiestaTripRecorder.kt` — gravação de viagens a partir do barramento.
- `JarvisVoiceEngine.kt` — TTS pt-BR + som de alerta.

Esses arquivos **não copiam código do LiteDash**; são lógica própria que se
liga às classes do LiteDash (`ObdRepository`, `VehicleBus`, `MusicRepository`,
`MapExpanded`, `MediaScreen`) na hora de integrar.

## Integração com o LiteDash (ligada em 10/12/2026)

`scripts/apply-fiesta.py` (rodado pelo workflow v2 no GitHub Actions):

1. Copia `fiesta/*.kt` para `app/src/main/java/com/fiestastreetos/fiesta/`
   dentro do LiteDash clonado (commit `a03f3d7`).
2. Liga o `Home.kt` em 7 pontos: importa `FiestaNav`/`FiestaPrefs`, cria o
   estado do modo Fiesta, faz o voltar/início retornar ao Fiesta, esconde
   o painel do LiteDash enquanto o Fiesta está ativo e renderiza o
   `FiestaNav`. O painel do LiteDash continua acessível pelo botão
   "Voltar ao LiteDash" dentro do Fiesta (só nesta sessão).
3. O script é idempotente e falha alto se alguma âncora não bater.

A compilação é verificada pelo GitHub Actions (workflow v2 em
`docs/workflow-v2-build-apk.yml`, a aplicar via navegador). A compilação
local não funciona nesta VM (o daemon do Gradle não se comunica aqui).

## Riscos conhecidos

- A Essgoo informa Android 14, mas é Android 9 de base: testar o APK
  `assembleGithubRelease` nela, não só no emulador.
- ELM327 Mini azul costuma ser clone v1.5/v2.1; alguns clones falham em PIDs
  específicos — validar PID 0x05 e 0x2F no carro parado antes de confiar.
- Sem root, não há acesso a funções de fábrica da multimídia além do que o
  LiteDash já suporta (rádio FM TopWay/NWD/Hengchen etc.).
- O rosto do Jarvis precisa ser leve (nada de 3D pesado) para não travar um
  aparelho com 4 GB de RAM e CPU A53.
- Freeze frame (modo 02 do OBD) não é lido pelo `ObdRepository` do LiteDash:
  a tela de Diagnóstico diz isso e mostra só PIDs ao vivo + DTCs.
- A câmera de ré não tem gatilho automático confirmado: a v1 traz o botão
  manual provisório e explica que, na Essgoo, a imagem aparece sozinha ao
  engatar a ré. Confirmar no teste no carro.
- O workflow v2 ainda precisa ser aplicado via navegador; sem ele, o build
  gera o LiteDash sem as telas do Fiesta.

## Retomada em 19/12/2026 — ajustes pequenos, todas as funções originais

Decisão do Abraão em 19/12/2026, que substitui o visual NFS como padrão e
a tela inicial própria da v2: retomar em cima do código original do
LiteDash, com "ajustes pequenos na interface" e trazendo todas as funções
dele. Nada pode ser removido ou quebrado pelos ajustes.

### Ajustes pequenos feitos

| # | Ajuste | Arquivo | Motivo |
| --- | --- | --- | --- |
| 1 | Pastilha "Motor NN °C" no canto da home original; toque abre a Oficina/OBD original; sem dado mostra "— °C" | `fiesta/FiestaOverlay.kt` (novo) + 1 ponto no `Home.kt` via `scripts/apply-fiesta.py` | Temperatura do arrefecimento (PID 0x05) é a prioridade máxima e precisa estar sempre visível, sem trocar a home original |
| 2 | Acima de 110 °C: faixa vermelha + som + voz do Jarvis pt-BR (repete no máx. a cada 30 s, com botão de silenciar a voz) | `fiesta/FiestaOverlay.kt` | Alerta definido pelo usuário: acima de 110 °C já preocupa |
| 3 | Favoritos padrão da barra: Android Auto/Zlink, Maps, Waze, Spotify (só enquanto a barra não for personalizada; a escolha do usuário sempre vence) | `Home.kt` (`dockFavorites`) via `scripts/apply-fiesta.py` | São os apps que ele usa; saem as sugestões genéricas YouTube/WhatsApp/Chrome. Rádio FM continua no painel de mídia original |
| 4 | Tema limpo (Tesla) como padrão; NFS vira legado | `fiesta/Themes.kt`, `fiesta/FiestaUi.kt`, `fiesta/FiestaPrefs.kt` | A v2 pesada estilo NFS foi rejeitada em 10/12/2026 |
| 5 | `apply-fiesta.py` reduzido de 7 para 3 pontos no `Home.kt`; não esconde mais a home nem renderiza o `FiestaNav` em tela cheia | `scripts/apply-fiesta.py` | Preservar visual e comportamento originais ao máximo |
| 6 | Workflow de build local atualizado para rodar o `apply-fiesta.py` (idêntico a `docs/workflow-v2-build-apk.yml`) | `.github/workflows/build-apk.yml` | Sem isso o build remoto gera a versão antiga; subir exige aprovação do Abraão |

Propostas que exigiriam mudança grande (NÃO feitas): voltar a ligar as
telas próprias do módulo `fiesta/` (home Fiesta, Jarvis em tela cheia,
diagnóstico próprio, câmera de ré própria) como navegação principal;
cluster digital estilo Tesla em tela cheia; minimapa/player próprios na
home. O código dessas telas continua no módulo e compilando, sem ser a
tela inicial.

### Inventário das funções do LiteDash original (1.11.3, commit a03f3d7)

Conferido no upstream local: fora o `Home.kt` (3 pontos acima) e a cópia
do módulo `fiesta/`, nenhum arquivo do LiteDash foi alterado ou removido.

| Função original | Presente? | Observação para a central do Fiesta (Android 9, 4 GB) |
| --- | --- | --- |
| Launcher/home com widgets, até 5 páginas, fundos, cartões de vidro | Sim | É a home que continua aparecendo; 1024×600 é suportado |
| Designs de um toque (6 estilos) + design próprio | Sim | Sem alteração |
| Navegação offline OpenStreetMap (43 países), rota volta a volta, carro 3D no mapa | Sim | Precisa baixar o mapa da região; sem internet na central, baixar antes |
| Mapa ao vivo, bússola, nome da rua, fundo de mapa na home | Sim | Depende de GPS da central |
| Escâner OBD2 ELM327 Bluetooth/BLE/Wi-Fi/USB (Oficina) | Sim | O ELM327 Mini dele é Bluetooth clássico; validar no carro |
| Códigos de falha (DTC) explicados e apagar, monitores, gráficos ao vivo, 0–100, viagens | Sim | Freeze frame (modo 02) o próprio LiteDash não lê |
| TPMS (USB, Bluetooth ou de fábrica por OBD) | Sim | Só funciona com kit/sensores; o Fiesta não tem, fica desligado |
| Rádio FM de fábrica (TopWay, NWD, Hengchen) + rádio por internet | Sim | Depende do chip de rádio da Essgoo ser um dos suportados; confirmar no carro |
| Música USB própria, Bluetooth com capa, Spotify/YouTube Music | Sim | Spotify precisa do app instalado/logado na central |
| Velocímetros e medidores (OBD/GPS): velocidade, RPM, temperatura, combustível, bateria, turbo | Sim | Turbo não se aplica ao Fiesta Rocam aspirado |
| Carro 3D (catálogo de 26 modelos, cores, giro 360°) | Sim | Modelo exato do Fiesta pode não estar no catálogo; é cosmético |
| Android Auto/CarPlay a um toque (Zlink, AutoKit, CarLink, Open Headunit) | Sim | Caminho dele é o Zlink já instalado; testar no carro |
| Barra de apps personalizável, mandos de volante, dia/noite, tela dividida | Sim | Mandos de volante dependem da fiação/CAN da central |
| 23 idiomas (es/en incluídos, resto baixa do app) | Sim | Português baixa de dentro do app; precisa de internet uma vez |
| LiteDash Connect (app do celular, QR/código) | Sim | Opcional; depende de conta/rede |
| Atualizador próprio (variante GitHub, SHA-256) | Sim | Só na variante `github`; a da Play atualiza pela loja |

Requisito do LiteDash: Android 6.0+ (`minSdk 23`), então o Android 9 real
da Essgoo atende; ele é feito para rodar até em central de 1 GB, então os
4 GB dela estão folgados. Funções que dependem de hardware que a central
pode não ter (TPMS, rádio FM de fábrica, mandos de volante, GPS) continuam
presentes e desligadas por padrão — não foram removidas.

### Correção 19/12/2026 (vídeo narrado) — Rocam no modelo nativo, v1.11.6

O bloco estático do Rocam na home foi rejeitado ("não combina com o tema",
"não é um papel de parede") e removido; a pastilha de arrefecimento fica.
Diagnóstico de por que o Rocam não aparecia em Ajustes → Seu carro →
Modelos: a lista lê os pacotes instalados em `filesDir/cars/` num
escaneamento feito na abertura do app (`CarRepository.prefetch` em
`LiteDashApp.onCreate`), mas nosso pacote só era copiado depois, pela
home — o repositório já tinha lido o disco. Correção com 2 patches
mínimos novos no `scripts/apply-fiesta.py` (além dos 3 do `Home.kt`):
instalar o pacote em `LiteDashApp.kt` antes do prefetch, e desenhar
`FiestaRoadLights` sobre o quadro traseiro do Rocam em `Road.kt` (vista
da via, que já movimenta a estrada com a velocidade; traseira é o quadro
`giro/06.webp`, REAR_TURN 0.75 × 8). Freio pela derivada de velocidade
(BrakeLight, limiares intactos), farol clareando a via pelo
`rememberLightsNight` (sinal ILL). Sem modelo escolhido, o Rocam é
pré-selecionado; a escolha do usuário sempre vence. Como o carro é o
modelo nativo, acompanha tema claro/escuro automaticamente.

### HUD da vista do carro em movimento (v1.11.7, 19/12/2026)

Aprovado pelo Abraão no WhatsApp ("Perfeito bora fazer"), com dois
requisitos seguintes: tudo ajustável como os ícones do sistema, e servir
pra todos os temas e todos os ângulos do carro.

- **Onde**: só na vista da via (Road.kt) em tela grande e ao vivo
  (≥700×400 dp, sem demoKmh): peça pequena da home, prévia de personalizar
  e tela dividida não mostram o HUD. Home inalterada além da 1.11.6.
- **Minimapa**: mapa vivo real do LiteDash (LiveMap exposto por patch
  mínimo em MapTile.kt como FiestaLiveMapCircle), look neon escuro
  (heading-up, zoom perto, paleta custom azul), recortado em círculo.
  Próxima curva só com instrução de navegação ativa; senão modo Livre.
  Pausa fora da tela é a do próprio LiveMap (LocalHomeCovered).
- **Estrada/farol/freio**: os nativos + FiestaRoadLights (ILL +
  derivada de velocidade), inalterados.
- **Bomba**: alterna a cada 3 s Autonomia → Consumo médio → Instantâneo,
  com pontinhos. Autonomia só com nível real PID 0x2F e consumo médio da
  sessão (integra velocidade × vazão); sem dado, "sem leitura".
- **Animais**: ponteiro + digital reais, escala árvore→guepardo com nomes
  escritos (sem emoji e sem asset de animais; desenhos vetoriais decentes
  não cabem sem asset — limite reportado).
- **Música**: sessão que o LiteDash já lê (d.music): capa, título/artista,
  progresso, anterior/pausar/próxima funcionais pela mesma API do widget
  nativo, sem permissão nova.
- **Indicadores/alertas**: arrefecimento azul/âmbar ≥105/vermelho
  piscando >110 °C, farol azul pelo ILL, "Ligue o farol" acima de 5 km/h
  com farol desligado (só com ILL aprendido), check engine pelos DTCs do
  relatório. Sem ABS, sem Jarvis.
- **Personalização no mecanismo nativo**: configuração no dado da peça
  Estrada (campo `fiesta=` do RoadLook, junto de speed/trip/tires),
  editada no painel nativo de personalizar a Estrada (GaugePanel):
  mostrar/ocultar, tamanho P/M/G e posição em 6 âncoras por elemento,
  padrão aprovado não se escreve. Limite: não são peças soltas da grade
  (sem arrastar célula a célula nem redimensionar livre); âncora+tamanho.
- **Temas**: painéis, bordas e textos usam LocalColors do tema
  (claro/escuro); minimapa neon escuro nos dois, de propósito; ícones de
  alerta mantêm cor semântica (azul/âmbar/vermelho) nos dois temas.
- **Ângulos**: FiestaCarLights desenha farol/lanterna nos 8 quadros do
  giro (home e Ajustes → Seu carro, via camada `lights` nova no
  CarTurntable), posições de luzes.json por quadro. Cobertura: farol nos
  quadros 00,01,02,03,04,05,07 (06 trás: nenhum); lanterna em
  00,01,03,04,05,06,07 (02 frente: nenhuma). Posições estimadas
  visualmente, calibrar no carro.

### v1.11.8 — Horizontal sempre completa (auditoria por tema)

Pedido do Abraão (19/12/2026 23:59): temas têm visão horizontal e
vertical diferentes e a multimídia fica presa na horizontal; as duas
visões adaptadas pra horizontal, sem perder dado importante.

**Como o LiteDash decide:** cada Design é um Template calculado pra
grade real (`Template.layout`, feature/dashboard/Model.kt): ramo
`vertical` (linhas ≥ colunas), `ultra` (≥2,6:1) ou horizontal comum.
Em 1024×600 a 160 dpi, com barra lateral (76 dp) e barra superior
(64 dp), o tabuleiro é ~928×526 dp, grade de template 9×5: ramo
horizontal comum em todos os Designs. Nenhum tema usa o layout
vertical deitado, e nenhum dado importante só existe no vertical:
Ruta vertical tem clima/velocidade em peças e a horizontal não (a
velocidade vai na peça Estrada/HUD); Columna vertical tem
velocímetro e a horizontal não (idem); Grafito horizontal troca o
carro por música (carro volta ao tocar/hero Estrada). Os demais
(Grafito, Nube, Pista, Neón, Esmeralda, Bosque) mostram o mesmo
conjunto de dados nos dois ramos, só rearranjado.

**O problema real era nosso:** o HUD da 1.11.7 só aparecia com a peça
Estrada ≥700×400 dp. Nos tamanhos padrão dos temas em 1024×600 a peça
é bem menor (Pista ~309×316, Esmeralda ~309×316, Bosque ~412×316,
Ruta ~412×421, Columna ~515×526) e na tela dividida ~512 de largura:
o HUD inteiro sumia, com indicadores, bomba e alertas. E a pastilha
Arrefecimento ficava sobre a barra superior (topo 10 dp) e podia
ficar sob a barra lateral direita.

**Correção:**
- HUD adaptativo por tamanho real da vista: grande (≥700×400)
  completo; médio (≥480×320, tela dividida/peça larga) completo
  reduzido (0,66); pequeno (≥300×260, peça padrão dos temas)
  indicadores + bomba + alertas — minimapa/animais/música voltam na
  vista grande ao tocar no carro. Alertas com topo proporcional
  (196/120/56 dp), nunca fora da tela.
- Escala com origem na âncora: aumentar/reduzir nunca empurra o
  elemento pra fora da tela.
- Pastilha Arrefecimento abaixo da barra superior (72 dp) e fora da
  barra lateral direita (92 dp quando BarPosition.RIGHT); faixa de
  alerta idem (116 dp). Visível em qualquer tema, claro ou escuro.

### Correção de rumo na 1.11.8 — peças nativas, sem HUD sobreposto

Abraão testou a 1.11.7 no celular e rejeitou: HUD sobreposto gigante,
desproporcional, fora do design, minimapa estático. A auditoria
horizontal acima continua valendo, mas a entrega muda:

- **HUD removido**: FiestaRoadHud/FiestaHudConfig esvaziados, patches
  do HUD e do painel de personalizar a Estrada retirados do
  apply-fiesta. Nada flutua sobre o sistema.
- **Peças nativas da grade**, registradas como as do LiteDash
  (TileTypes em Model.kt, TileSpecs em Tiles.kt, TileContent em
  Home.kt, grupo/ícone em Panels.kt, strings es/en): Minimapa
  circular, Bomba de gasolina, Velocímetro de animais e Indicadores.
  Mesmo Card do core/ui (cantos/vidro do tema), tamanhos iniciais
  iguais às peças vizinhas (6×4 / 6×2 células), arrastáveis e
  redimensionáveis em Personalizar, oferecidas em Adicionar widget
  (grupo Seu carro). Música não duplica: a peça nativa já existe.
- **Minimapa funciona**: é o LiveMap nativo (posição/direção do GPS,
  tileId próprio), o mesmo da peça Mapa; estático só sem posição GPS,
  como o mapa nativo. Conteúdo escala pra caber na célula sem corte
  em 1024×600, em todos os temas.
- **Animais sem emoji**: nomes limpos na escala, ponteiro e digital
  reais, proporcionais à célula.
- **Mantidos**: pastilha Arrefecimento (abaixo da barra superior,
  fora da lateral direita), alerta Ligue o farol (faixa no overlay,
  som/voz 30 s), luzes do Rocam nos 8 ângulos, bomba alternando 3 s,
  dados reais sem inventar.
- **Persistência**: o bug da 1.11.7 (fechar configurações não salvava
  as escolhas do HUD) morre com o HUD: peças nativas salvam pelo
  DashboardStore do LiteDash a cada mudança de acomodo
  (DashboardState.change → store.save), sem botão salvar. Movimento
  da estrada e dados reais, elogiados pelo Abraão, preservados.

### Correção 1.11.9 — luz de freio no lugar certo e minimapa neon

Feedback do Abraão testando a 1.11.8 (fotos 20/12/2026): brilho
vermelho embaixo do para-choque/nas rodas na vista traseira e ponto
vermelho flutuando fora do carro no perfil; minimapa redondo bonito,
mas fora do estilo desejado (referência PopkaMaps).

- **Causa das luzes**: posições de luzes.json estimadas erradas (ex.:
  traseira y=0,58, abaixo das lanternas; 3/4 com x=0,91, além da
  carroceria) e mapeamento pra caixa inteira do componente, quando o
  LiteDash desenha o quadro centrado com aspecto 1.9 dentro dela
  (Ajustes usa altura 0.72 da caixa; home tem padding lateral).
- **Correção**: posições medidas nos renders (grade + centróides dos
  pixels vermelhos/laranja), ex. traseira (0,365/0,630; 0,469); código
  mapeia pra caixa real do quadro desenhado (frameRect em
  FiestaCarModel.kt). Prova visual:
  docs/preview-popkamaps/folha-luzes-marcadores-8-quadros.png —
  marcadores sobre faróis/lanternas nos 8 quadros. Dois níveis
  mantidos: parado fraco, frenagem forte.
- **Minimapa neon**: paleta MapPalette.NEON_FIESTA (fundo quase preto,
  ruas finas azuis), rota verde brilhante com orilla clara e seta
  branca grande sem disco azul (MapFrame com neon=true), só na peça do
  Fiesta (marcador custom 0x0B1E3A); mapas nativos intactos. Rota é a
  real da guia interna (Driving.session, com routeDone); sem guia,
  nenhuma rota desenhada. Próxima curva no topo da peça, velocidade
  embaixo. Continua peça nativa ajustável, sem HUD fixo.
- **Mantidos**: movimento, dados reais, peças salvando, pastilha.

### Biblioteca de peças reaproveitáveis (1.11.10)

Decisão do Abraão em 20/12/2026: usar os projetos open source
permitidos (RoadOS MIT, Open Car Project Apache-2.0, Astra H/Kabina/
Redline GPL-3.0, RevScope Apache-2.0, MapLibre BSD-2, Ferrostar BSD-3,
OBD Dashboard Apache-2.0, OBD2 Reader MIT, PopkaStudio MIT) e organizar
uma biblioteca pra colocar no código. Fechados (Dashwheel, CarWebGuru,
AGAMA, FCC, Dudu) só referência visual, nada copiado.

- Catálogo por categoria (minimapa, velocímetros, medidores, OBD2,
  grade/widgets, luzes, temas/glow, navegação) com origem, licença,
  componente, esforço e prioridade: docs/BIBLIOTECA.md. Créditos:
  docs/THIRD-PARTY.md.
- Primeira leva como peças nativas (Adicionar widget → Seu carro):
  Cluster (arco RPM estilo RoadOS ArcGaugeView + combustível segmentado
  SegmentedBarView), Medidores do motor (arcos de arrefecimento/
  voltagem/acelerador/carga, referência OBD Dashboard/Redline) e
  Brilho de movimento (conceito motion glow do Open Car Project:
  verde acelerando, vermelho freando, azul constante).
- Sem HUD fixo, todos os temas, 1024×600 horizontal, dados reais do
  barramento do LiteDash, sem leitura = "—". Fila P1/P2/P3 no catálogo.

### Pacote do Rocam refeito (1.11.11)

Feedback do Abraão com fotos do giro: peças faltando. Os renders
estavam bons; o defeito era do recorte antigo (flood-fill): comia a
traseira do perfil, vazava barras cinzas do piso nos 3/4 e deixava o
pneu oposto como meia-lua solta, com sombra/reflexo desalinhados.
Recorte novo (GrabCut semeado pela prata, montar-pacote.py v2):
carroceria inteira nos 8 quadros, pneus com aro, pneu oposto
encostado no para-choque, todos alinhados pelo chão (base em y=472),
sombra e reflexo encostados. Posições de farol/lanterna remedidas
quadro a quadro (luzes.json + FiestaCarModel.kt). Provas:
docs/preview-popkamaps/folha-contato-rocam-claro.png,
folha-contato-rocam-escuro.png e folha-luzes-marcadores-8-quadros.png.

### Identidade: logo e nome (1.11.12)

Decisão do Abraão em 20/12/2026: logo opção 5 (mapa escuro, rota
verde, seta branca) e nome FiestaStreet-OS.

- Ícones gerados por scripts/gerar-icone.py a partir de
  docs/logo/media-generation-fiestastreet-logo-5-*.webp: mipmaps
  mdpi–xxxhdpi + redondo, adaptive icon (foreground a 76%, margem
  segura pra máscara não cortar a seta; background #090713, cor da
  moldura do logo) e monocromático vetorial (seta+rota). Viajam em
  identidade/icones.b64 e o apply-fiesta.py decodifica por cima do
  res/ (binário não sobe pelo conector). Prova de legibilidade:
  docs/logo/folha-icone.png (48/72/96px, claro e escuro).
- Nome: app_name e strings de usuário viram FiestaStreet-OS
  (preservado "LiteDash Connect"); Sobre mostra "FiestaStreet-OS
  <versão>" com crédito "Base LiteDash (GPL-3.0)".
- applicationId NÃO mudou (com.irvingguerra.litedash): atualização
  por cima e configurações preservadas.

### Tela inicial pronta "Fiesta" + biblioteca P1 (1.11.13)

O Abraão não viu as mudanças porque as peças novas não aparecem
sozinhas. Correção: Design novo **Fiesta**, primeiro da galeria e
padrão de instalação limpa (FACTORY_DESIGN), já montado em 1024×600
horizontal (grade de plantilla 10×5, sem buracos): minimapa neon,
bomba, indicadores e alertas à esquerda; Rocam na estrada no centro
com brilho de movimento embaixo; cluster, velocímetro de animais e
medidores (faixa compacta) à direita. Tudo peça nativa
arrastável/redimensionável. Quem já tem layout não perde nada: só
muda se escolher o Design na galeria (com Deshacer). Prévia:
docs/preview-popkamaps/previa-design-fiesta-1024x600.png.

Segunda leva P1 da biblioteca como peças nativas (Adicionar widget
→ Seu carro): Gráfico ao vivo de telemetria (RoadOS MIT), Medidor
configurável por toque com escolha salva (Redline GPL-3.0), Alertas
de limiar generalizados — arrefecimento 105/110 °C, voltagem fora de
11,8–15,0 V, combustível ≤15%, RPM ≥5.500 (Redline/OBD Dashboard) —
e brilho lateral por curva na peça de movimento (Open Car Project
Apache-2.0, taxa de giro do rumo). Gráfico e medidor configurável
ficam na biblioteca (não couberam na tela pronta sem espremer);
alertas entraram na tela. Dados reais; sem leitura, "—".

### Velocímetro da biblioteca na tela pronta (1.11.14)

O Abraão gostou da tela pronta, mas pediu pra tirar o velocímetro de
animais e pôr um dos projetos da biblioteca. Nova peça nativa
**Velocímetro** (`fiesta_speedometer`, Adicionar widget → Seu carro):
arco de 270° estilo ArcGaugeView do RoadOS (MIT), escala 0–200 km/h
com marcas a cada 20, agulha animada, zona de atenção âmbar a partir
de 100 e vermelha a partir de 140, digital grande no centro; sem
leitura, "—". No Design Fiesta ele ocupa a mesma célula do de
animais (grade 10×5 sem buraco). A peça de animais continua existindo
na biblioteca pra quem quiser adicionar, e layout já montado com ela
não é apagado. Prévia atualizada:
docs/preview-popkamaps/previa-design-fiesta-1024x600.png.

### Widget do farol (1.11.15)

O Abraão não achou o farol dentro da peça Indicadores e pediu um
widget só dele, grande e visível, já na tela pronta. Nova peça nativa
**Farol** (`fiesta_headlight`, Adicionar widget → Seu carro): ícone
grande, azul aceso / cinza apagado pelo sinal ILL que o LiteDash já
aprende (CarLights), "sem leitura" honesto sem sinal aprendido nem ILL
de fábrica, e andando acima de 5 km/h com o farol apagado o alerta
"Ligue o farol" aparece na própria peça (borda âmbar). Toque abre
Ajustes → Aparência, onde fica o Aprender do sinal. No Design Fiesta
ele entra na faixa de baixo do centro (4×1 na grade 10×5, sem buraco
nem sobreposição; o brilho de movimento encolheu de 2 pra 1 linha).
Prévia atualizada:
docs/preview-popkamaps/previa-design-fiesta-1024x600.png.

### Chip fixo de arrefecimento removido (1.11.16)

Primeiro item da lista de ajustes da bancada no Android Studio: vendo a
tela inicial no emulador Essgoo 1024×600, o Abraão pediu pra tirar o
chip fixo "Arrefecimento — °C" que ficava sobreposto no canto (na foto
dele aparecia cortado e fora do padrão do sistema). A pastilha saiu do
`FiestaOverlay`; a temperatura continua nas peças ajustáveis
(Indicadores, Medidores do motor, Alertas) e o alerta acima de 110 °C
continua igual: banner vermelho no topo (agora logo abaixo da barra
superior, sem desviar da pastilha) + som/voz, com botão de silenciar.
Nada mais muda: layout, peças, Design Fiesta e temas intactos.
