# Atualizar o app direto pela multimídia (sem pendrive)

O LiteDash variante GitHub já tem atualizador próprio. O
`scripts/apply-fiesta.py` aponta ele pro nosso repositório
(`abraao-cod/FiestaStreet-OS`) e versiona a build pelo
`fiesta-version.txt` (sempre crescente a cada release). O atualizador
procura nas releases do repo uma tag `vX.Y.Z` maior que a versão
instalada, com o asset `litedash-X.Y.Z.apk` + `SHA256SUMS.txt`, e
confere o checksum antes de instalar.

## Na multimídia

1. Conecte a multimídia no Wi-Fi.
2. Abra o app: se houver versão nova, aparece aviso na home. Ou vá em
   **Ajustes → Sistema → Atualizações**.
3. Toque pra baixar e confirme a instalação.
4. Na primeira vez, o Android pede permissão de **instalar apps
   desconhecidos** pra esse app: permita uma vez.
5. Pendrive só na primeira instalação com assinatura fixa (abaixo).

## Pra publicar uma atualização

1. Suba o número em `fiesta-version.txt` (ex.: 1.11.17 → 1.11.18).
2. Commit na `main` e crie a tag `v1.11.18` (mesmo número).
3. O workflow compila e publica a Release com `litedash-1.11.18.apk` +
   `SHA256SUMS.txt`, que é o que o atualizador procura.
4. Tag sem os secrets de assinatura **falha de propósito** no workflow:
   release com assinatura efêmera quebraria a atualização por cima.

## Assinatura fixa (obrigatório pra atualizar por cima)

Sem keystore fixo, cada build do GitHub Actions assina com uma chave
debug efêmera diferente e o Android recusa instalar por cima
(assinatura diferente). O workflow já está pronto: com os 4 secrets
cadastrados ele assina fixo; sem nenhum, gera só artefato debug; com
secret faltando, falha avisando. Falta só gerar o keystore e cadastrar
os secrets, uma única vez, no Vaio:

1. Abra o PowerShell e gere o keystore (o keytool vem com o Android
   Studio; ajuste o caminho se o seu Studio estiver em outro lugar):

   ```powershell
   mkdir $HOME\fiesta-signing -Force; cd $HOME\fiesta-signing
   & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore fiesta.keystore -alias fiesta -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=FiestaStreet-OS"
   ```

   Ele pede uma senha pro keystore e outra pra chave: use **a mesma
   senha** nas duas (simplifica e o Gradle aceita). Guarde a senha e
   uma cópia do `fiesta.keystore` num lugar seguro (gerenciador de
   senhas / backup). **Nunca** mande senha ou o arquivo em chat, e
   nunca commite o keystore no repo. Se perder a senha ou o arquivo,
   nenhuma atualização futura instala por cima: teria que desinstalar
   e começar de novo na central.

2. Copie o keystore em base64 pra área de transferência, sem mostrar
   na tela:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\fiesta-signing\fiesta.keystore")) | Set-Clipboard
   ```

3. Abra https://github.com/abraao-cod/FiestaStreet-OS/settings/secrets/actions
   e crie os 4 secrets (**New repository secret**), um por vez:
   - `FIESTA_KEYSTORE_B64`: cole (Ctrl+V) o base64 do passo 2.
   - `FIESTA_STORE_PASSWORD`: a senha que você criou.
   - `FIESTA_KEY_ALIAS`: `fiesta`
   - `FIESTA_KEY_PASSWORD`: a mesma senha.

4. Avise no chat só "secrets cadastrados" (sem senha nenhuma). Aí a
   gente sobe a versão, cria a tag e o workflow publica a primeira
   release com assinatura fixa. O resumo do build no Actions mostra
   "Assinatura fixa ativa." pra confirmar.

Atenção: a primeira instalação com assinatura fixa não instala por cima
de uma build debug antiga. Desinstale a antiga uma vez (perde ajustes
do app) e instale a nova pelo pendrive; daí em diante, atualiza pela
multimídia, sem pendrive.
