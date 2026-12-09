#!/usr/bin/env python3
"""Stage NEVOZ artwork as Flutter module assets before building the AAR."""
from pathlib import Path
import shutil
import subprocess
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
FLUTTER_ASSETS = ROOT / "flutter_ui" / "assets"
BRAND_LOGO_URL = (
    "https://raw.githubusercontent.com/heyninja67-png/Imagens-Anexos-"
    "/main/Picsart_26-12-09_13-51-40-926.png"
)

COPY = {
    "nevoz-icon.png": ROOT / "assets" / "nevoz-icon.png",
    "nevoz-console-hero.webp": ROOT / "assets" / "visuals" / "nevoz-console-hero.webp",
    "windows-console-tile.webp": ROOT / "assets" / "visuals" / "windows-console-tile.webp",
    "arch-console-tile.webp": ROOT / "assets" / "visuals" / "arch-console-tile.webp",
    "debian-console-tile.webp": ROOT / "assets" / "visuals" / "debian-console-tile.webp",
}


def main() -> None:
    FLUTTER_ASSETS.mkdir(parents=True, exist_ok=True)
    for name, source in COPY.items():
        if not source.is_file():
            raise SystemExit(f"Missing NEVOZ artwork: {source}")
        shutil.copy2(source, FLUTTER_ASSETS / name)

    # The original user-provided logo lives in the companion image repository.
    # Bundle it into the APK at build time; keep a local icon fallback for offline
    # source builds if GitHub is temporarily unavailable.
    brand_logo = FLUTTER_ASSETS / "nevoz-brand-logo.png"
    try:
        with urlopen(BRAND_LOGO_URL, timeout=25) as response:
            if response.status != 200:
                raise RuntimeError(f"HTTP {response.status}")
            data = response.read()
        if len(data) < 1024:
            raise RuntimeError("Downloaded logo is unexpectedly small")
        brand_logo.write_bytes(data)
        print(f"Downloaded original NEVOZ logo ({len(data)} bytes)")
    except Exception as error:
        fallback = ROOT / "assets" / "nevoz-icon.png"
        shutil.copy2(fallback, brand_logo)
        print(f"WARNING: original logo unavailable ({error}); using bundled icon fallback")

    mint_svg = ROOT / "assets" / "visuals" / "mint-console-tile.svg"
    mint_png = FLUTTER_ASSETS / "mint-console-tile.png"
    if not mint_svg.is_file():
        raise SystemExit(f"Missing Mint artwork: {mint_svg}")
    subprocess.run(
        ["rsvg-convert", "--width", "1280", "--height", "800",
         "--output", str(mint_png), str(mint_svg)],
        check=True,
    )
    print(f"Prepared {len(COPY) + 2} Flutter visual assets in {FLUTTER_ASSETS}")


if __name__ == "__main__":
    main()
