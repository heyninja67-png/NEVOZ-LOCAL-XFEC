#!/usr/bin/env python3
"""Generates the NEVOZ launcher artwork (aurora backgrounds, glass hero, distro marks).

Run once and commit the output; the Flutter build only bundles the resulting files.
Distro marks come from the simple-icons npm package (CC0 data; trademarks belong to their owners
and are used here only to identify the operating system).
"""
import io, math, sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("flutter_ui/assets/art")
ICONS = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("/tmp/si/package/icons")
OUT.mkdir(parents=True, exist_ok=True)
rng = np.random.default_rng(7)


def hexrgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32) / 255.0


def aurora(w, h, base_a, base_b, blobs, grain=0.018, vignette=0.55, streak=True, gain=1.0):
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    t = (x / w * 0.35 + y / h * 0.65)[..., None]
    img = hexrgb(base_a) * (1 - t) + hexrgb(base_b) * t
    for (cx, cy, r, color, power) in blobs:
        d = np.sqrt(((x - cx * w) / (r * w)) ** 2 + ((y - cy * h) / (r * w)) ** 2)
        g = np.exp(-(d ** 2) * 2.2)[..., None]
        img = img + hexrgb(color) * g * power * 0.42 * gain
    if streak:
        d = (x / w - 0.15) * 0.8 + (y / h) * 0.6 - 0.55
        band = np.exp(-(d / 0.07) ** 2)[..., None]
        img = img + np.array([1.0, 1.0, 1.0], dtype=np.float32) * band * 0.035
    img = 1 - np.exp(-img * 1.6)  # soft tone map keeps colours rich, never clipped
    img = np.power(np.clip(img, 0, 1), 1.18)  # deepen the shadows: dark base, glowing highlights
    cx, cy = w / 2, h / 2
    v = 1 - vignette * (((x - cx) / cx) ** 2 + ((y - cy) / cy) ** 2) / 2
    img = img * np.clip(v, 0, 1)[..., None]
    img = img + rng.normal(0, grain, (h, w, 1)).astype(np.float32)
    return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))


def rounded_glass(canvas, box, radius, tint, alpha=70, edge=140):
    """A translucent glass pane with a bright rim and a soft top highlight."""
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box, radius, fill=tint + (alpha,))
    rim = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(rim).rounded_rectangle(box, radius, outline=(255, 255, 255, edge), width=3)
    hl = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    x0, y0, x1, y1 = box
    ImageDraw.Draw(hl).rounded_rectangle((x0 + 6, y0 + 6, x1 - 6, y0 + (y1 - y0) * 0.45), radius, fill=(255, 255, 255, 30))
    hl = hl.filter(ImageFilter.GaussianBlur(10))
    out = Image.alpha_composite(canvas.convert("RGBA"), layer)
    out = Image.alpha_composite(out, hl)
    out = Image.alpha_composite(out, rim)
    return out.convert("RGB")


def save(img, name, quality=86):
    path = OUT / name
    if name.endswith(".png"):
        img.save(path, optimize=True)
    else:
        img.save(path, quality=quality, optimize=True, progressive=True)
    print(f"{name}: {img.size}, {path.stat().st_size // 1024} KB")


# --- App background: violet / magenta / cyan, like the reference ---------------------------
bg = aurora(1920, 1080, "#07041A", "#120A2E", [
    (0.12, 0.18, 0.55, "#7C3AED", 0.85),
    (0.88, 0.22, 0.45, "#EC4899", 0.60),
    (0.62, 0.95, 0.60, "#4F46E5", 0.75),
    (0.30, 0.85, 0.35, "#22D3EE", 0.30),
    (0.95, 0.80, 0.30, "#A855F7", 0.45),
], gain=1.3)
save(bg, "app-bg.jpg", 84)

# --- Hero: aurora with floating glass panes ---------------------------------------------------
hero = aurora(1500, 820, "#0B0626", "#1A0B3D", [
    (0.20, 0.30, 0.55, "#8B5CF6", 0.95),
    (0.78, 0.25, 0.50, "#F472B6", 0.80),
    (0.55, 0.90, 0.55, "#6366F1", 0.80),
    (0.92, 0.85, 0.30, "#22D3EE", 0.45),
], vignette=0.4, gain=1.45)
hero = rounded_glass(hero, (760, 120, 1300, 470), 60, (255, 255, 255), 22, 150)
hero = rounded_glass(hero, (930, 300, 1420, 690), 70, (167, 139, 250), 34, 130)
hero = rounded_glass(hero, (560, 380, 960, 700), 56, (244, 114, 182), 30, 120)
save(hero, "hero.jpg", 88)

# --- Environment card art ----------------------------------------------------------------------
cards = {
    "windows": ("#04122E", "#08285C", [(0.25, 0.30, 0.55, "#2D7FF9", 0.95), (0.85, 0.75, 0.45, "#00C6FF", 0.70), (0.60, 0.10, 0.30, "#7C3AED", 0.40)]),
    "arch": ("#021824", "#043249", [(0.30, 0.35, 0.55, "#1793D1", 0.95), (0.88, 0.80, 0.45, "#22D3EE", 0.65), (0.55, 0.05, 0.30, "#6366F1", 0.40)]),
    "debian": ("#1A0310", "#3A0723", [(0.28, 0.30, 0.55, "#D70A53", 0.95), (0.90, 0.78, 0.45, "#F472B6", 0.60), (0.60, 0.08, 0.30, "#8B5CF6", 0.50)]),
    "mint": ("#02170F", "#05331F", [(0.28, 0.32, 0.55, "#3FB68B", 0.90), (0.88, 0.80, 0.45, "#87CF3E", 0.75), (0.60, 0.08, 0.30, "#22D3EE", 0.40)]),
}
for key, (a, b, blobs) in cards.items():
    img = aurora(900, 560, a, b, blobs, vignette=0.5, gain=1.8)
    img = rounded_glass(img, (520, 70, 860, 330), 44, (255, 255, 255), 30, 150)
    save(img, f"card-{key}.jpg", 86)

# --- Distro marks (white glyphs, 512px) ----------------------------------------------------------
import cairosvg


def mark_from_svg(name, fill="#FFFFFF"):
    svg = (ICONS / f"{name}.svg").read_text(encoding="utf-8")
    svg = svg.replace("<path ", f'<path fill="{fill}" ', 1)
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=512, output_height=512)
    return Image.open(io.BytesIO(png)).convert("RGBA")


for key, svg_name in (("arch", "archlinux"), ("debian", "debian"), ("mint", "linuxmint")):
    save(mark_from_svg(svg_name), f"mark-{key}.png")

# Windows 10 mark: four perspective panes (the simple-icons set does not ship it)
S = 512
win = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(win)
w = (255, 255, 255, 255)
d.polygon([(40, 98), (232, 72), (232, 240), (40, 240)], fill=w)
d.polygon([(256, 69), (472, 36), (472, 240), (256, 240)], fill=w)
d.polygon([(40, 272), (232, 272), (232, 440), (40, 414)], fill=w)
d.polygon([(256, 272), (472, 272), (472, 476), (256, 443)], fill=w)
save(win, "mark-windows.png")
