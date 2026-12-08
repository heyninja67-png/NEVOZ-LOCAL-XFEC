#!/usr/bin/env python3
"""Stage repository artwork as Flutter module assets before building the AAR."""
from pathlib import Path
import shutil
import subprocess

ROOT = Path(__file__).resolve().parents[1]
FLUTTER_ASSETS = ROOT / "flutter_ui" / "assets"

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

    mint_svg = ROOT / "assets" / "visuals" / "mint-console-tile.svg"
    mint_png = FLUTTER_ASSETS / "mint-console-tile.png"
    if not mint_svg.is_file():
        raise SystemExit(f"Missing Mint artwork: {mint_svg}")
    subprocess.run(
        ["rsvg-convert", "--width", "1280", "--height", "800",
         "--output", str(mint_png), str(mint_svg)],
        check=True,
    )
    print(f"Prepared {len(COPY) + 1} Flutter visual assets in {FLUTTER_ASSETS}")

if __name__ == "__main__":
    main()
