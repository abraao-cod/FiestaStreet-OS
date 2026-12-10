# Gerar o APK direto pelo GitHub Actions

Não precisa instalar Java nem Android SDK no computador. O build roda
no GitHub e o APK sai para download como artefato do workflow.

## Atualizar o workflow para a v2 (passo manual, 2 minutos)

O workflow **já existe** no GitHub (`.github/workflows/build-apk.yml`),
criado em 10/12/2026. A v2 troca o passo "copiar o módulo fiesta/" pelo
passo "rodar `scripts/apply-fiesta.py`", que além de copiar liga as telas
do FiestaStreet-OS ao LiteDash.

O GitHub bloqueia a criação/edição de arquivos de workflow pela API para
esta integração (erro `403 Resource not accessible by integration`), então
a atualização precisa ser feita pela interface web:

1. Abra https://github.com/abraao-cod/FiestaStreet-OS/blob/main/.github/workflows/build-apk.yml
2. Clique no lápis (**Edit this file**, canto direito).
3. Apague todo o conteúdo e cole o YAML completo de
   `docs/workflow-v2-build-apk.yml` (neste repositório).
4. Clique em **Commit changes** (pode deixar a mensagem como está).
5. Pronto: o push na `main` já dispara o build novo sozinho.

## Passo a passo (rodar o build)

1. Abra o repositório no navegador:
   https://github.com/abraao-cod/FiestaStreet-OS
2. Clique na aba **Actions** (no topo do repositório).
3. Na lista da esquerda, clique em **Build APK**.
4. Clique no botão **Run workflow** (canto direito), deixe a branch em
   `main` e clique em **Run workflow** de novo.
5. Aguarde o workflow terminar. Ele também roda sozinho a cada push na
   `main` que mexa em `fiesta/`, `scripts/`, no workflow, no README ou em `docs/`.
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

1. Baixa este repositório (módulo `fiesta/` + `scripts/` + docs).
2. Clona o LiteDash 1.11.3 (https://github.com/IrvingGuerra/litedash,
   GPL-3.0) na hora do build e tenta fixar o commit `a03f3d7`; se esse
   commit não existir no clone, segue com a `main` e registra no log
   qual commit foi usado.
3. Roda `python3 scripts/apply-fiesta.py litedash`, que:
   - copia `fiesta/*.kt` para dentro do projeto LiteDash clonado, em
     `app/src/main/java/com/fiestastreetos/fiesta/`;
   - liga as telas do FiestaStreet-OS ao `Home.kt` do LiteDash (a tela
     inicial do Fiesta vira a tela inicial do app; o painel do LiteDash
     continua acessível pelo botão "Voltar ao LiteDash" dentro do Fiesta).
   O script falha alto se alguma âncora do LiteDash não bater — nesse
   caso o build para antes de compilar.
4. Configura JDK 17 + Android SDK plataforma 37 (usa o SDK
   pré-instalado no runner).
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

## O que ainda pode falhar no build

Seja honesto com o log antes de dizer que "não funcionou":

1. **As âncoras do `apply-fiesta.py` não bateram.** Se o LiteDash mudou
   na `main` (o `Home.kt` mudou de lugar ou de texto), o script falha no
   step "Aplicar integração FiestaStreet-OS" e o build para. O log diz
   qual âncora não foi encontrada. A correção é atualizar o script com
   as âncoras novas (e fixar o commit no workflow).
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
6. **Compilação local não funciona nesta VM.** O daemon do Gradle não
   consegue se comunicar no ambiente local (erro "Could not dispatch a
   message to the daemon" em todas as tentativas, mesmo com o JDK e o
   SDK instalados). A verificação de compilação é o GitHub Actions.

## Se o build falhar

1. Abra a execução que falhou em Actions.
2. Abra o step vermelho (geralmente "Compilar APK (release)" ou
   "Aplicar integração FiestaStreet-OS") e leia as últimas 50 linhas
   do log — é lá que está o erro real.
3. Se o erro for no módulo fiesta/ ou no script, o problema está neste
   repositório. Se for no LiteDash, o problema está no upstream ou na
   versão das ferramentas.
4. O artefato só é publicado quando há APK gerado. Sem APK, não há
   artefato para baixar — isso não é erro de download, é build falho.
