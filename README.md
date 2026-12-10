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

O que o FiestaStreet-OS acrescenta por cima, no módulo `fiesta/`:

1. **Temperatura do arrefecimento em destaque** (PID OBD `0x05`), com alerta a
   partir de **110 °C**: aviso visual + som + voz do Jarvis em pt-BR, tudo junto.
2. **Consumo, nível de combustível** (PID `0x2F`, com fallback manual) e
   **autonomia estimada** (litros no tanque × consumo médio).
3. **Jarvis no carro:** rosto pequeno na tela inicial e grande na tela dedicada,
   com reações ligadas aos dados do carro (temperatura alta = preocupado,
   combustível baixo = preocupado, falha nova = surpreso, motor frio = sonolento).
4. **Minimapa giratório estilo NFS**, offline (OpenStreetMap/LiteDash) e atalho
   para Maps/Waze online. Clicar no minimapa abre o mapa em tela cheia, com a
   rota de Casa e as rotas recentes.
5. **Player de música** com capa do álbum, play/pause/anterior/próximo,
   Spotify e músicas baixadas.
6. **Diagnóstico OBD completo:** todos os PIDs, códigos de falha (DTC) e
   freeze frame.
7. **Câmera de ré** em tela cheia ao engatar a ré.
8. **Histórico de viagens** salvo só na multimídia (temperatura máxima,
   consumo médio, km, duração).
9. **Troca de óleo** por km e por data, o que vencer primeiro.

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
existe **dentro** do FiestaStreet-OS: os temas NFS (principal) e Tesla limpo
(alternativa) trocam dentro do app. Ver `fiesta/Themes.kt`.

## O que NÃO foi usado

- **Dashwheel:** o código atual não é open source ("The app is free. The code
  is not open source."). Nada dele foi copiado; só ideias de função.
- **Open Headunit** (AGPL-3.0): fica só como alternativa de Android Auto. O
  caminho principal é o **Zlink**, já instalado na multimídia, via Bluetooth.

## Gerar o APK pelo GitHub Actions (jeito recomendado)

Não precisa instalar Java nem Android SDK no computador. O build roda
no GitHub:

1. **Primeiro, crie o workflow (uma única vez, 2 minutos):** o GitHub
   bloqueia a criação de arquivos `.github/workflows/` pela API para
   esta integração (erro 403), então o arquivo precisa ser criado pela
   interface web — o YAML completo está em
   `docs/BUILD-APK-GITHUB-ACTIONS.md`, é só copiar e colar em **Add file
   > Create new file** com o caminho `.github/workflows/build-apk.yml`.
2. Abra https://github.com/abraao-cod/FiestaStreet-OS/actions/workflows/build-apk.yml
3. Clique em **Actions** > **Build APK** > **Run workflow** (branch `main`).
4. Aguarde o ✅ verde, abra a execução e baixe o artefato
   **fiestastreet-os-apk** em **Artifacts**.
5. Descompacte, copie o `.apk` para um pendrive e instale na multimídia.

Passo a passo completo e o que pode falhar no primeiro build:
ver `docs/BUILD-APK-GITHUB-ACTIONS.md`.

O workflow (`.github/workflows/build-apk.yml`) baixa o LiteDash 1.11.3
na hora do build, copia o módulo `fiesta/` para dentro dele, compila
com JDK 17 + Android SDK plataforma 37 (`./gradlew
:app:assembleGithubRelease`, com fallback para debug) e publica o APK
como artefato. O código-fonte do LiteDash **não** vive neste repositório:
ele é grande demais para o push via conector (limite de 2.000 arquivos /
16 MiB) e o clone local falhou numa checagem de risco de execução, por
isso ele é clonado no runner do GitHub a cada build.

## Status da v1 (10/12/2026)

- Plano completo no dash FiestaStreet-OS (todas as decisões fechadas).
- Módulo `fiesta/` com a lógica própria da v1 (este repositório).
- Workflow GitHub Actions para gerar o APK direto pelo GitHub.
- **Pendente (honesto):** o módulo `fiesta/` ainda não está ligado à
  interface do LiteDash (telas, Dashboard, `ObdRepository`). Os arquivos
  `fiesta/*.kt` entram na compilação, mas o APK que sai do build é, na
  prática, o LiteDash com o módulo fiesta/ compilado junto. Ligar as
  telas do FiestaStreet-OS é o próximo passo de código.

## Instalar na multimídia (quando o APK existir)

1. Copiar o APK para um pendrive e instalar na multimídia (permitir
   "fontes desconhecidas").
2. Abrir e tocar em **tornar tela inicial**.
3. Parear o ELM327 Mini por Bluetooth (PIN usual `1234` ou `0000`).
4. No app, ligar o OBD2 e escolher o adaptador pareado.
5. Baixar o mapa offline de Goiás (ou da região) para o minimapa funcionar
   sem internet.
6. Cadastrar a próxima troca de óleo (km + data) como ponto de partida.

## Testes no carro

Ver `docs/TESTES-NO-CARRO.md` — primeiro com o carro parado, depois andando,
sempre com atenção ao trânsito. Não mexer na tela dirigindo.

## Créditos

- LiteDash, de Irving Guerra — GPL-3.0. Nome e logo do LiteDash não estão
  incluídos na licença do código.
- Receitas de pressão de pneus de fábrica por OBD derivadas de OBDb (CC BY-SA 4.0).
- Rádio FM NWD/Hengchen com base em OpenRadioFM (Apache-2.0) e Radio+ (MIT).
