# Gerar o APK direto pelo GitHub Actions

Não precisa instalar Java nem Android SDK no computador. O build roda
no GitHub e o APK sai para download como artefato do workflow.

## Primeiro: criar o arquivo do workflow (passo manual, 2 minutos)

O arquivo `.github/workflows/build-apk.yml` **ainda não está no
repositório**. O GitHub bloqueia a criação de arquivos de workflow pela
API para esta integração (erro `403 Resource not accessible by
integration` nas duas tentativas de envio), então ele precisa ser criado
pela interface web do GitHub, uma única vez:

1. Abra https://github.com/abraao-cod/FiestaStreet-OS
2. Clique em **Add file** > **Create new file**.
3. Em "Name your file...", digite exatamente:
   `.github/workflows/build-apk.yml`
4. Cole o conteúdo YAML completo abaixo no editor.
5. Clique em **Commit changes** (pode deixar a mensagem como está).
6. Pronto: a aba **Actions** passa a mostrar o workflow **Build APK**.

Depois disso, siga o passo a passo normal logo abaixo. O workflow já
está pronto localmente em `.github/workflows/build-apk.yml` neste
repositório de trabalho — o conteúdo abaixo é uma cópia exata dele.

```yaml
# FiestaStreet-OS — Build APK no GitHub Actions
#
# O que este workflow faz:
#   1. Baixa este repositório (módulo fiesta/ + docs).
#   2. Baixa o LiteDash 1.11.3 (base GPL-3.0, Irving Guerra) na hora do build.
#      O código-fonte do LiteDash NÃO vive neste repositório: ele é grande
#      demais para o push via conector (limite de 2.000 arquivos / 16 MiB) e
#      o clone local falhou numa checagem de risco de execução, então ele é
#      clonado aqui, no runner do GitHub, a cada build.
#   3. Copia o módulo fiesta/ para dentro do projeto LiteDash clonado.
#   4. Compila com JDK 17 + Android SDK plataforma 37.
#   5. Publica o APK gerado como artefato do workflow para download.
#
# Limitação conhecida (honesta): o módulo fiesta/ ainda NÃO está ligado à
# interface do LiteDash (telas, Dashboard, ObdRepository). Os arquivos
# fiesta/*.kt são lógica pura em Kotlin e entram na compilação do app, mas
# a v1 que sai deste build é, na prática, o LiteDash com o módulo fiesta/
# compilado junto — as telas do FiestaStreet-OS (temperatura em destaque,
# Jarvis com reações, minimapa NFS, Diagnóstico) ainda precisam ser ligadas
# ao Dashboard do LiteDash numa próxima etapa. Se o build falhar, o log
# do step "Compilar APK (release)" diz onde.

name: Build APK

on:
  workflow_dispatch:
  push:
    branches: [main]
    paths:
      - "fiesta/**"
      - ".github/workflows/build-apk.yml"
      - "README.md"
      - "docs/**"

permissions:
  contents: read

jobs:
  build:
    name: Compilar APK
    runs-on: ubuntu-latest
    timeout-minutes: 60

    steps:
      - name: Baixar o FiestaStreet-OS
        uses: actions/checkout@v4

      - name: Baixar o LiteDash 1.11.3 (base GPL-3.0)
        run: |
          git clone https://github.com/IrvingGuerra/litedash.git litedash
          cd litedash
          # Tenta fixar o commit conhecido da v1; se não existir no clone,
          # segue com a main e registra qual commit foi usado no log.
          git checkout a03f3d7 || echo "Commit a03f3d7 não encontrado; usando a main."
          git rev-parse HEAD
          git log --oneline -1

      - name: Aplicar o módulo fiesta/
        run: |
          mkdir -p litedash/app/src/main/java/com/fiestastreetos/fiesta
          cp fiesta/*.kt litedash/app/src/main/java/com/fiestastreetos/fiesta/
          echo "Arquivos fiesta/ copiados:"
          ls -1 litedash/app/src/main/java/com/fiestastreetos/fiesta/

      - name: Configurar JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - name: Configurar Android SDK
        uses: android-actions/setup-android@v3

      - name: Compilar APK (release)
        id: build-release
        working-directory: litedash
        continue-on-error: true
        run: |
          chmod +x gradlew
          ./gradlew :app:assembleGithubRelease --stacktrace --no-daemon

      - name: Compilar APK (debug, só se o release falhar)
        if: steps.build-release.outcome == 'failure'
        working-directory: litedash
        run: |
          chmod +x gradlew
          ./gradlew :app:assembleGithubDebug --stacktrace --no-daemon

      - name: Listar APKs gerados
        run: |
          find litedash/app/build/outputs/apk -name "*.apk" -type f || echo "Nenhum APK encontrado."

      - name: Publicar APK como artefato
        uses: actions/upload-artifact@v4
        with:
          name: fiestastreet-os-apk
          path: |
            litedash/app/build/outputs/apk/github/release/*.apk
            litedash/app/build/outputs/apk/github/debug/*.apk
          if-no-files-found: warn
          retention-days: 30
```

## Passo a passo (depois do workflow criado)

1. Abra o repositório no navegador:
   https://github.com/abraao-cod/FiestaStreet-OS
2. Clique na aba **Actions** (no topo do repositório).
3. Na lista da esquerda, clique em **Build APK**.
4. Clique no botão **Run workflow** (canto direito), deixe a branch em
   `main` e clique em **Run workflow** de novo.
5. Aguarde o workflow terminar. Ele também roda sozinho a cada push na
   `main` que mexa em `fiesta/`, no workflow, no README ou em `docs/`.
6. Quando aparecer o ✅ verde, abra a execução do workflow e desça até
   **Artifacts**. Baixe o artefato **fiestastreet-os-apk**.
7. Descompacte o arquivo baixado. Dentro vai um `.apk`.
8. Copie o `.apk` para um pendrive.
9. Na multimídia Essgoo, instale o APK (permitir "fontes desconhecidas"
   quando o Android pedir).
10. Abra o app e toque em **tornar tela inicial** (definir como launcher
    padrão). Dá para voltar ao launcher de fábrica a qualquer momento.
11. Pareie o ELM327 Mini por Bluetooth (PIN usual `1234` ou `0000`),
    ligue o OBD2 no app e escolha o adaptador pareado.
12. Baixe o mapa offline de Goiás para o minimapa funcionar sem internet
    e cadastre a próxima troca de óleo (km + data) como ponto de partida.

Link direto do workflow:
https://github.com/abraao-cod/FiestaStreet-OS/actions/workflows/build-apk.yml

## O que o workflow faz

1. Baixa este repositório (módulo `fiesta/` + docs).
2. Clona o LiteDash 1.11.3 (https://github.com/IrvingGuerra/litedash,
   GPL-3.0) na hora do build e tenta fixar o commit `a03f3d7`; se esse
   commit não existir no clone, segue com a `main` e registra no log
   qual commit foi usado.
3. Copia `fiesta/*.kt` para dentro do projeto LiteDash clonado, em
   `app/src/main/java/com/fiestastreetos/fiesta/`.
4. Configura JDK 17 + Android SDK plataforma 37.
5. Roda `./gradlew :app:assembleGithubRelease`. Se o release falhar,
   tenta `./gradlew :app:assembleGithubDebug` e publica o APK de debug.
6. Publica o APK gerado como artefato **fiestastreet-os-apk** (fica
   disponível por 30 dias).

## Por que o LiteDash não está neste repositório

O código-fonte completo do LiteDash não foi enviado para cá por dois
motivos:

- O push via conector tem limite de 2.000 arquivos / 16 MiB de conteúdo
  UTF-8, e o LiteDash tem mais de 1.200 arquivos e ~23 MB.
- O clone local do LiteDash falhou numa checagem de risco de execução,
  então ele não foi copiado nem movido para dentro deste repositório.

A solução é o workflow baixar o LiteDash na hora do build, no runner
do GitHub. Isso está explícito aqui e no README. Nada do Dashwheel foi
copiado (o código atual dele não é open source).

## O que ainda pode falhar no primeiro build

Seja honesto com o log antes de dizer que "não funcionou":

1. **Integração do módulo fiesta/ com o LiteDash ainda não está ligada.**
   Os arquivos `fiesta/*.kt` são lógica pura em Kotlin e entram na
   compilação, mas as telas do FiestaStreet-OS (temperatura em
   destaque, Jarvis com reações, minimapa NFS, Diagnóstico) ainda não
   estão ligadas ao Dashboard nem ao `ObdRepository` do LiteDash.
   O APK que sai deste build é, na prática, o LiteDash com o módulo
   fiesta/ compilado junto. Ligar as telas é o próximo passo de código.
2. **O LiteDash pode ter mudado na `main`.** Se o commit `a03f3d7` não
   existir mais ou a `main` tiver quebrado, o build pode falhar por
   motivo do upstream, não do FiestaStreet-OS. O log mostra o commit
   usado no step "Baixar o LiteDash 1.11.3".
3. **Dependências do LiteDash.** O projeto pode precisar de arquivos
   de configuração que não estão no repositório público (por exemplo,
   `google-services.json` / Firebase) ou de acesso à rede para baixar
   dependências do Gradle. Se o log reclamar disso, o erro vai estar
   no step "Compilar APK (release)".
4. **Assinatura do release.** Sem keystore configurado, o release é
   assinado com a chave de debug (é o comportamento do próprio
   LiteDash). O APK instala normalmente na multimídia, mas não serve
   para publicar na Play Store. Se o release falhar por assinatura,
   o workflow tenta o debug automaticamente.
5. **Versão do Gradle / AGP.** O workflow usa JDK 17 e o Android SDK
   mais recente do runner. Se o LiteDash subir a versão mínima do JDK
   ou do AGP, o step de JDK precisa ser ajustado no workflow.

## Se o build falhar

1. Abra a execução que falhou em Actions.
2. Abra o step vermelho (geralmente "Compilar APK (release)") e leia
   as últimas 50 linhas do log — é lá que está o erro real do Gradle.
3. Se o erro for no módulo fiesta/, o problema está neste repositório.
   Se for no LiteDash, o problema está no upstream ou na versão das
   ferramentas.
4. O artefato só é publicado quando há APK gerado. Sem APK, não há
   artefato para baixar — isso não é erro de download, é build falho.
