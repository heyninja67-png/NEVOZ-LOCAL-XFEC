#!/usr/bin/env python3
"""Verify the built NEVOZ APK: launcher icon is the official logo and new assets are bundled."""
import io
import re
import subprocess
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageChops, ImageStat

REQUIRED_ASSETS = (
    "nevoz-icon.png", "ubuntu.png", "debian.png", "archlinux.png", "windows10.png",
    "ubuntu-card.png", "debian-card.png", "arch-landscape.png", "windows-ambient.png",
    "setup-progress.html",
    "lg-specular.png",
    "lg-bokeh.png",
    "lg-orb-cyan.png",
    "lg-orb-azure.png",
    "lg-caustic.png",
    "lg-grain.png",
    "lg-flare.png",
    "lg-rays.png",
    "lg-ring.png",
)


def main() -> int:
    apk = Path(sys.argv[1])
    aapt2 = sys.argv[2] if len(sys.argv) > 2 else ""
    logo = Path(sys.argv[3]) if len(sys.argv) > 3 else Path("assets/nevoz-icon.png")
    archive = zipfile.ZipFile(apk)
    names = archive.namelist()
    errors: list[str] = []

    if aapt2:
        badging = subprocess.run([aapt2, "dump", "badging", str(apk)], capture_output=True, text=True, check=True).stdout
        icons = re.findall(r"application-icon-(\d+):'([^']+)'", badging)
        print("Ícones declarados no manifest:", icons)
        if not icons:
            errors.append("O APK não declara ícone do aplicativo.")
        label = re.search(r"application-label:'([^']*)'", badging)
        print("Rótulo do app:", label.group(1) if label else "(não encontrado)")

    if not any(n.endswith("mipmap-anydpi-v26/ic_launcher.xml") for n in names):
        errors.append("Falta o ícone adaptativo res/mipmap-anydpi-v26/ic_launcher.xml.")
    if not any("ic_launcher_foreground" in n for n in names):
        errors.append("Falta a camada foreground do ícone adaptativo.")

    legacy = sorted(n for n in names if re.search(r"res/mipmap-xxxhdpi.*/ic_launcher\.png$", n))
    if not legacy:
        errors.append("Falta o ícone legado xxxhdpi (ic_launcher.png).")
    else:
        icon = Image.open(io.BytesIO(archive.read(legacy[0]))).convert("RGB")
        reference = Image.open(logo).convert("RGB").resize(icon.size, Image.LANCZOS)
        diff = sum(ImageStat.Stat(ImageChops.difference(icon, reference)).mean) / 3
        print(f"Ícone legado {legacy[0]} {icon.size}: diferença média para a logo oficial = {diff:.2f}/255")
        if diff > 14:
            errors.append(f"O ícone do APK NÃO corresponde à logo oficial (diferença {diff:.1f}).")

    for asset in REQUIRED_ASSETS:
        if not any(n.endswith("assets/" + asset) for n in names):
            errors.append(f"Asset ausente no APK: {asset}")

    if errors:
        print("\n".join("ERRO: " + e for e in errors))
        return 1
    print("ÍCONE OFICIAL E ASSETS VERIFICADOS NO APK.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
