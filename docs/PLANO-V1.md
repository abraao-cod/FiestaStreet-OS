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
