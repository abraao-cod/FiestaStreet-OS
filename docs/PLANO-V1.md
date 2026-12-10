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
| Códigos de falha / freeze frame | `feature/obd/` (`Codes.kt`, `Health.kt`) | Tela de Diagnóstico com todos os PIDs |
| Consumo / combustível / autonomia | `feature/obd/` (`Derived.kt`, `Pids.kt`) | `FuelMath` (PID 0x2F + fallback manual) |
| Registro de viagens | `feature/obd/` (`TripLog.kt`) | `TripHistory` (temp. máxima, consumo médio, km) |
| Mapa offline giratório | `feature/map/` (`OfflineMaps.kt`, `MapCanvas.kt`, `OnlineRoute.kt`) | Minimapa NFS clicável → tela cheia, Casa + recentes |
| Música / capa do álbum | `feature/music/` (`CoverArt.kt`, `BluetoothAvrcp.kt`, `MusicSessions.kt`) | Player com capa na tela inicial |
| Rádio FM | `feature/music/` (`FactoryRadio.kt`, `TopWayRadio.kt`, etc.) | Atalho fixo no dock |
| Android Auto (Zlink) | `feature/link/` + atalho de um toque | Zlink como caminho principal |
| Câmera de ré | — (não existe no LiteDash) | `ReverseCamera` (gatilho por marcha ré; a confirmar o sinal na Essgoo) |

## Módulo `fiesta/` (código próprio, escrito do zero)

- `FiestaConfig.kt` — constantes da v1 (limites de temperatura, intervalos de óleo, PIDs usados).
- `JarvisMood.kt` — máquina de estados do rosto do Jarvis a partir dos dados do OBD.
- `JarvisVoice.kt` — frases em pt-BR e disparo de voz (TTS) nos alertas.
- `FuelMath.kt` — consumo, nível de combustível com fallback manual, autonomia estimada.
- `TripHistory.kt` — modelo de viagem e resumo por viagem.
- `OilReminder.kt` — alerta de troca de óleo por km e por data.
- `Diagnostics.kt` — catálogo de PIDs a exibir na tela de Diagnóstico.
- `ReverseCamera.kt` — interface do gatilho da câmera de ré.

Esses arquivos **não copiam código do LiteDash**; são lógica própria que se
liga às classes do LiteDash (`ObdRepository`, `Dashboard`, etc.) na hora de
integrar o fork. A integração (renomear pacote, ligar os módulos, compilar o
APK) está pendente do desbloqueio descrito no README.

## Riscos conhecidos

- A Essgoo informa Android 14, mas é Android 9 de base: testar o APK
  `assembleGithubRelease` nela, não só no emulador.
- ELM327 Mini azul costuma ser clone v1.5/v2.1; alguns clones falham em PIDs
  específicos — validar PID 0x05 e 0x2F no carro parado antes de confiar.
- Sem root, não há acesso a funções de fábrica da multimídia além do que o
  LiteDash já suporta (rádio FM TopWay/NWD/Hengchen etc.).
- O rosto do Jarvis precisa ser leve (nada de 3D pesado) para não travar um
  aparelho com 4 GB de RAM e CPU A53.
