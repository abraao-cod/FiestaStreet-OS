#!/usr/bin/env python3
"""Aplica os ajustes pequenos do FiestaStreet-OS no LiteDash original.

Uso (na raiz do repositório FiestaStreet-OS):
    python3 scripts/apply-fiesta.py litedash

Decisão do Abraão em 19/12/2026: retomar em cima do código original do
LiteDash, com "ajustes pequenos na interface" e trazendo TODAS as funções
originais. Portanto este script NÃO substitui a tela inicial nem esconde
painel nenhum do LiteDash (a v2 fazia isso com o FiestaNav em tela cheia).

O que faz:
  1. Copia fiesta/*.kt para
     litedash/app/src/main/java/com/fiestastreetos/fiesta/
     (o módulo inteiro continua compilando: OBD, diagnóstico, Jarvis,
     câmera de ré, viagens, óleo — nada é removido).
  2. Liga no Home.kt do LiteDash (commit a03f3d7), em 3 pontos pequenos:
     - importa o FiestaOverlay;
     - desenha o FiestaOverlay por cima da home original (pastilha de
       temperatura do arrefecimento + alerta acima de 110 °C), só quando
       nenhum painel está aberto;
     - favoritos padrão da barra (só quando o usuário ainda não
       personalizou a barra): Android Auto/Zlink, Maps, Waze e Spotify,
       no lugar das sugestões genéricas (YouTube/WhatsApp/Chrome).
       Rádio FM continua no botão de música/painel de mídia original.

É idempotente: rodar duas vezes não duplica nada. Se alguma âncora não
for encontrada (LiteDash mudou), falha com mensagem clara e não altera
nada — o build não deve seguir com a integração pela metade.
"""
import base64
import io
import pathlib
import shutil
import subprocess
import sys
import zipfile

EXPECTED_COMMIT = "a03f3d7"
HOME_REL = "app/src/main/java/com/irvingguerra/litedash/Home.kt"
FIESTA_PKG = "app/src/main/java/com/fiestastreetos/fiesta"
MARKER = "FiestaStreet-OS: ajuste pequeno sobre a home original"

# (âncora exata no Home.kt, substituição) — cada âncora deve ocorrer 1 vez.
PATCHES = [
    (
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository",
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository\n"
        "import com.fiestastreetos.fiesta.FiestaOverlay",
    ),
    (
        "        panel?.let { p ->",
        "        // FiestaStreet-OS: ajuste pequeno sobre a home original do LiteDash.\n"
        "        // Pastilha de temperatura do arrefecimento + alerta acima de 110 °C,\n"
        "        // por cima da home, sem esconder nem substituir nada do LiteDash.\n"
        "        if (panel == null) {\n"
        "            FiestaOverlay(d = d, onOpenObd = { panel = Panel.Workshop })\n"
        "        }\n"
        "\n"
        "        panel?.let { p ->",
    ),
    (
        "        d.apps.firstOf(apps, *NAVIGATION_PACKAGES),\n"
        "        // La app de música elegida en Ajustes, o la primera conocida que haya.\n"
        "        d.music.preferred?.let { d.apps.firstOf(apps, it) } ?: d.apps.firstOf(apps, *MUSIC_PACKAGES),\n"
        "        d.apps.firstOf(apps, \"com.google.android.youtube\"),\n"
        "        d.apps.firstOf(apps, \"com.whatsapp\", \"org.telegram.messenger\"),\n"
        "        d.apps.firstOf(apps, \"com.android.chrome\"),",
        "        // FiestaStreet-OS: favoritos padrão do Fiesta (só valem enquanto o\n"
        "        // usuário não personalizar a barra; a escolha dele sempre vence).\n"
        "        d.apps.firstOf(apps, \"com.google.android.apps.maps\"),\n"
        "        d.apps.firstOf(apps, \"com.waze\"),\n"
        "        // La app de música elegida en Ajustes, o Spotify primero.\n"
        "        d.music.preferred?.let { d.apps.firstOf(apps, it) }\n"
        "            ?: d.apps.firstOf(apps, \"com.spotify.music\", *MUSIC_PACKAGES),",
    ),
]


def fail(msg: str) -> "SystemExit":
    print(f"apply-fiesta: ERRO: {msg}", file=sys.stderr)
    return sys.exit(1)


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    repo_root = pathlib.Path(__file__).resolve().parent.parent
    litedash = pathlib.Path(sys.argv[1])
    if not litedash.is_dir():
        return fail(f"diretório do LiteDash não encontrado: {litedash}")

    # Confere o commit esperado (aviso, não erro fatal: segue se não der
    # para conferir, mas registra no log).
    try:
        head = subprocess.run(
            ["git", "-C", str(litedash), "rev-parse", "--short", "HEAD"],
            capture_output=True, text=True, check=True,
        ).stdout.strip()
        print(f"apply-fiesta: LiteDash em {head} (esperado {EXPECTED_COMMIT})")
        if head != EXPECTED_COMMIT:
            print(
                "apply-fiesta: AVISO: commit diferente do esperado; "
                "as âncoras podem não bater.",
                file=sys.stderr,
            )
    except Exception as exc:  # noqa: BLE001 - git pode não existir
        print(f"apply-fiesta: AVISO: não conferi o commit ({exc})", file=sys.stderr)

    # 1. Copia o módulo fiesta/.
    fiesta_src = repo_root / "fiesta"
    fiesta_dst = litedash / FIESTA_PKG
    fiesta_dst.mkdir(parents=True, exist_ok=True)
    copied = sorted(p.name for p in fiesta_src.glob("*.kt"))
    if not copied:
        return fail(f"nenhum .kt em {fiesta_src}")
    for name in copied:
        shutil.copy2(fiesta_src / name, fiesta_dst / name)
    print(f"apply-fiesta: copiados {len(copied)} arquivos fiesta/: {', '.join(copied)}")

    # 1b. Pacote do carro (Rocam): os .webp são binários e o push via
    # conector do GitHub só aceita texto, então o pacote viaja em
    # carro-rocam/pacote.b64 (zip em base64) e é decodificado aqui para
    # os assets do app. Na primeira abertura, FiestaCarPackage copia
    # para filesDir/cars/ford-fiesta-rocam-sedan-2014/, onde o LiteDash
    # lê os carros do catálogo.
    b64_path = repo_root / "carro-rocam" / "pacote.b64"
    if b64_path.is_file():
        assets_dst = litedash / "app" / "src" / "main" / "assets" / "carro-rocam"
        if assets_dst.exists():
            shutil.rmtree(assets_dst)
        assets_dst.mkdir(parents=True)
        raw = base64.b64decode(b64_path.read_text(encoding="utf-8"))
        with zipfile.ZipFile(io.BytesIO(raw)) as zf:
            for name in zf.namelist():
                target = (assets_dst / name).resolve()
                if not str(target).startswith(str(assets_dst.resolve())):
                    return fail(f"caminho inseguro no pacote.b64: {name}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(zf.read(name))
        print(f"apply-fiesta: pacote do Rocam decodificado para {assets_dst}")
    else:
        print("apply-fiesta: AVISO: carro-rocam/pacote.b64 não encontrado; "
              "APK sai sem o pacote do carro.", file=sys.stderr)

    # 1c. Atualizador: apontar pro repo do Abraão (senão o app se
    # atualizaria pro LiteDash puro e perderia os ajustes) e versionar
    # a nossa build (fiesta-version.txt, sempre crescente a cada release;
    # o versionCode é calculado do nome pelo próprio LiteDash).
    gradle_path = litedash / "app" / "build.gradle.kts"
    gradle = gradle_path.read_text(encoding="utf-8")
    old_url = "https://api.github.com/repos/IrvingGuerra/litedash/releases?per_page=20"
    new_url = "https://api.github.com/repos/abraao-cod/FiestaStreet-OS/releases?per_page=20"
    if old_url in gradle:
        gradle_path.write_text(gradle.replace(old_url, new_url), encoding="utf-8")
        print("apply-fiesta: UPDATES_URL apontado para abraao-cod/FiestaStreet-OS.")
    elif new_url not in gradle:
        return fail("UPDATES_URL não encontrado em app/build.gradle.kts")
    version = (repo_root / "fiesta-version.txt").read_text(encoding="utf-8").strip()
    version_path = litedash / "version.properties"
    version_text = version_path.read_text(encoding="utf-8")
    import re as _re
    version_text, n = _re.subn(r"VERSION_NAME=.*", f"VERSION_NAME={version}", version_text)
    if n != 1:
        return fail("VERSION_NAME não encontrado em version.properties")
    version_path.write_text(version_text, encoding="utf-8")
    print(f"apply-fiesta: versão da build FiestaStreet-OS = {version}")

    # 2. Liga o Home.kt (3 pontos pequenos; ver PATCHES).
    home_path = litedash / HOME_REL
    if not home_path.is_file():
        return fail(f"Home.kt não encontrado: {home_path}")
    text = home_path.read_text(encoding="utf-8")
    if MARKER in text:
        print("apply-fiesta: Home.kt já ligado, nada a mudar.")
        return 0
    # Valida todas as âncoras antes de alterar qualquer coisa.
    for anchor, _ in PATCHES:
        count = text.count(anchor)
        if count != 1:
            return fail(
                f"âncora encontrada {count}x (esperado 1x) em {HOME_REL}:\n"
                f"    {anchor[:90]}..."
            )
    for anchor, replacement in PATCHES:
        text = text.replace(anchor, replacement)
    home_path.write_text(text, encoding="utf-8")
    print(f"apply-fiesta: Home.kt ligado ({len(PATCHES)} pontos pequenos).")
    print("apply-fiesta: OK.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
