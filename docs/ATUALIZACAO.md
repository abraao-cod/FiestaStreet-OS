# Atualizar o app direto pela multimídia (sem pendrive)

O LiteDash variante GitHub já tem atualizador próprio. O
`scripts/apply-fiesta.py` aponta ele pro nosso repositório
(`abraao-cod/FiestaStreet-OS`) e versiona a build pelo
`fiesta-version.txt` (sempre crescente a cada release).

## Na multimídia

1. Conecte a multimídia no Wi-Fi.
2. Abra o app: se houver versão nova, aparece aviso na home. Ou vá em
   **Ajustes → Sistema → Atualizações**.
3. Toque pra baixar e confirme a instalação.
4. Na primeira vez, o Android pede permissão de **instalar apps
   desconhecidos** pra esse app: permita uma vez.
5. Pendrive só na primeira instalação.

## Pra publicar uma atualização

1. Suba o número em `fiesta-version.txt` (ex.: 1.11.4 → 1.11.5).
2. Commit na `main` e crie a tag `v1.11.5` (mesmo número).
3. O workflow compila e publica a Release com `litedash-1.11.5.apk` +
   `SHA256SUMS.txt`, que é o que o atualizador procura.

## Assinatura fixa (obrigatório pra atualizar por cima)

Sem keystore fixo, cada build do GitHub Actions assina com uma chave
debug efêmera diferente e o Android recusa instalar por cima
(assinatura diferente). Uma única vez:

1. Gere um keystore (num computador com Java/Android Studio):
   `keytool -genkeypair -v -keystore fiesta.keystore -alias fiesta -keyalg RSA -keysize 2048 -validity 10000`
   Guarde o arquivo e as senhas num lugar seguro. **Nunca** coloque
   senha em chat, código ou commit.
2. No GitHub do repositório: **Settings → Secrets and variables →
   Actions → New repository secret**, crie:
   - `FIESTA_KEYSTORE_B64`: o keystore em base64
     (`base64 -w0 fiesta.keystore`)
   - `FIESTA_STORE_PASSWORD`: senha do keystore
   - `FIESTA_KEY_ALIAS`: `fiesta`
   - `FIESTA_KEY_PASSWORD`: senha da chave
3. Atualize o workflow pela interface web (o push de workflow pela API
   é bloqueado): cole o conteúdo de `docs/workflow-v2-build-apk.yml` em
   `.github/workflows/build-apk.yml`.

Atenção: a primeira instalação com assinatura fixa não instala por cima
de uma build debug antiga. Desinstale a antiga uma vez (perde ajustes
do app) e instale a nova pelo pendrive; daí em diante, atualiza pela
multimídia.
