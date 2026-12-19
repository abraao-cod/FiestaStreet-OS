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

1. **Pastilha de temperatura do arrefecimento** (PID OBD `0x05`) no canto
   da tela inicial original, legível em 1024×600; toque abre a
   Oficina/OBD original. Acima de **110 °C**: faixa vermelha + som + voz
   do Jarvis em pt-BR, tudo junto (`fiesta/FiestaOverlay.kt`).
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
para dentro dele e aplica os 3 ajustes pequenos no `Home.kt`), compila com JDK 17 +
Android SDK plataforma 37 (`./gradlew :app:assembleGithubRelease`, com
fallback para debug) e publica o APK como artefato. O código-fonte do
LiteDash **não** vive neste repositório: ele é grande demais para o push
via conector (limite de 2.000 arquivos / 16 MiB) e o clone local falhou
numa checagem de risco de execução, por isso ele é clonado no runner do
GitHub a cada build.

## Status (19/12/2026 — retomada sobre o código original)

- **Auditoria:** no upstream local (`litedash-upstream/`, LiteDash 1.11.3,
  commit `a03f3d7`), a v2 tinha alterado só o `Home.kt` (24 inserções) e
  copiado o módulo `fiesta/`; o resto do LiteDash estava intacto. O
  problema da v2 era de comportamento: ela escondia a home original e
  mostrava a tela Fiesta em tela cheia, no tema NFS pesado rejeitado.
- **Ajustes pequenos aplicados** (ver lista acima): pastilha de
  temperatura + alerta 110 °C sobre a home original
  (`fiesta/FiestaOverlay.kt`), favoritos padrão da barra e tema limpo
  como padrão. O `scripts/apply-fiesta.py` foi reduzido a 3 pontos no
  `Home.kt` (import, camada sobre a home, favoritos padrão); rodando
  sobre o upstream restaurado, o diff é 1 arquivo, 15 inserções e
  6 remoções, e o script continua idempotente.
- **Todas as funções originais do LiteDash continuam presentes** (ver
  inventário em `docs/PLANO-V1.md`): nada foi removido do upstream.
- **Compilação:** não compilou localmente porque esta máquina não tem
  JDK nem Android SDK (sem `java`); o caminho é o GitHub Actions já
  documentado. Falta a aprovação do Abraão para subir as mudanças e
  atualizar o workflow no GitHub — sem isso, o build remoto continua
  gerando a versão antiga.
- **Não validado no carro:** ELM327, PIDs 0x05 e 0x2F, Zlink, câmera de
  ré e os limiares 105/110/112 °C precisam do teste com o Fiesta — ver
  `docs/TESTES-NO-CARRO.md`.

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
