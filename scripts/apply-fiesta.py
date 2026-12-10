#!/usr/bin/env python3
"""Aplica a integração do FiestaStreet-OS no LiteDash clonado.

Uso (na raiz do repositório FiestaStreet-OS):
    python3 scripts/apply-fiesta.py litedash

O que faz:
  1. Copia fiesta/*.kt para
     litedash/app/src/main/java/com/fiestastreetos/fiesta/
  2. Aplica as ligações no Home.kt do LiteDash (commit a03f3d7):
     - importa FiestaNav/FiestaPrefs
     - cria o estado do modo Fiesta
     - o botão voltar/início volta ao Fiesta
     - o painel do LiteDash só aparece quando o Fiesta pede
       (botão "Voltar ao LiteDash" dentro do Fiesta, só nesta sessão)
     - renderiza o FiestaNav por cima do painel

É idempotente: rodar duas vezes não duplica nada. Se alguma âncora não
for encontrada (LiteDash mudou), falha com mensagem clara e não altera
nada — o build não deve seguir com a integração pela metade.
"""
import pathlib
import shutil
import subprocess
import sys

EXPECTED_COMMIT = "a03f3d7"
HOME_REL = "app/src/main/java/com/irvingguerra/litedash/Home.kt"
FIESTA_PKG = "app/src/main/java/com/fiestastreetos/fiesta"
MARKER = "FiestaStreet-OS: a tela inicial do Fiesta"

# (âncora exata no Home.kt, substituição) — cada âncora deve ocorrer 1 vez.
PATCHES = [
    (
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository",
        "import com.irvingguerra.litedash.feature.tpms.TpmsRepository\n"
        "import com.fiestastreetos.fiesta.FiestaNav\n"
        "import com.fiestastreetos.fiesta.FiestaPrefs",
    ),
    (
        "    val car = d.cars.pkg(d.prefs.carModel)",
        "    val car = d.cars.pkg(d.prefs.carModel)\n"
        "    // FiestaStreet-OS: a tela inicial do Fiesta. O painel do LiteDash continua\n"
        "    // acessível pelo botão \"LiteDash\" dentro do Fiesta (só nesta sessão).\n"
        "    val fiestaPrefs = remember { FiestaPrefs(context) }\n"
        "    val fiestaEnabled = fiestaPrefs.fiestaMode\n"
        "    var fiestaShowStock by remember { mutableStateOf(false) }",
    ),
    (
        "    fun backToDashboard() {\n        panel = null",
        "    fun backToDashboard() {\n"
        "        fiestaShowStock = false\n"
        "        panel = null",
    ),
    (
        "    BackHandler(enabled = (panel != null || editing || expanded != null || carLayer.open || tiresLayer.open) && d.prefs.welcomeSeen) {",
        "    BackHandler(enabled = (panel != null || editing || expanded != null || carLayer.open || tiresLayer.open || fiestaShowStock) && d.prefs.welcomeSeen) {",
    ),
    (
        "        when {\n            panel != null -> panel = backOf(panel)",
        "        when {\n"
        "            fiestaShowStock -> fiestaShowStock = false\n"
        "            panel != null -> panel = backOf(panel)",
    ),
    (
        "        if (panel == null) CompositionLocalProvider(LocalHomeCovered provides homeCovered, LocalCardLook provides homeLook) {",
        "        if (panel == null && (!fiestaEnabled || fiestaShowStock)) CompositionLocalProvider(LocalHomeCovered provides homeCovered, LocalCardLook provides homeLook) {",
    ),
    (
        "        panel?.let { p ->",
        "        if (fiestaEnabled && !fiestaShowStock && panel == null) {\n"
        "            FiestaNav(\n"
        "                d = d,\n"
        "                apps = currentApps,\n"
        "                onExitToLiteDash = { fiestaShowStock = true },\n"
        "                onOpenProjection = { openProjection() },\n"
        "                onOpenAppSettings = { openOfflineMaps(); panel = Panel.AppsSettings },\n"
        "                onOpenRadioSettings = { openRadioSettings(); panel = Panel.AppsSettings },\n"
        "                onOpenObdSettings = { panel = Panel.Workshop },\n"
        "                onShowGuide = { showGuide() },\n"
        "            )\n"
        "        }\n"
        "\n"
        "        panel?.let { p ->",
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

    # 2. Liga o Home.kt.
    home_path = litedash / HOME_REL
    if not home_path.is_file():
        return fail(f"Home.kt não encontrado: {home_path}")
    text = home_path.read_text(encoding="utf-8")
    if MARKER in text:
        print("apply-fiesta: Home.kt já ligado, nada a mudar.")
        return 0
    for anchor, replacement in PATCHES:
        count = text.count(anchor)
        if count != 1:
            return fail(
                f"âncora encontrada {count}x (esperado 1x) em {HOME_REL}:\n"
                f"    {anchor[:90]}..."
            )
        text = text.replace(anchor, replacement)
    home_path.write_text(text, encoding="utf-8")
    print(f"apply-fiesta: Home.kt ligado ({len(PATCHES)} pontos).")
    print("apply-fiesta: OK.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
