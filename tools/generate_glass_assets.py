#!/usr/bin/env python3
"""Gera os PNGs originais de 'Liquid Glass' do NEVOZ (azul, preto e ciano). Sem recursos de terceiros."""
import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

OUT = Path(__file__).resolve().parent.parent / "assets" / "visuals"
CYAN = np.array([77, 227, 255], float)
AZURE = np.array([47, 140, 255], float)
WHITE = np.array([244, 250, 255], float)
rng = np.random.default_rng(2026)


def save(arr_rgb, alpha, name):
    rgba = np.dstack([np.clip(arr_rgb, 0, 255), np.clip(alpha, 0, 1) * 255]).astype(np.uint8)
    Image.fromarray(rgba, "RGBA").save(OUT / name, optimize=True)


def grid(w, h):
    y, x = np.mgrid[0:h, 0:w].astype(float)
    return x, y


def smooth(t):
    t = np.clip(t, 0, 1)
    return t * t * (3 - 2 * t)


def specular():
    """Reflexo curvo de vidro (canto superior esquerdo)."""
    w, h = 640, 320
    x, y = grid(w, h)
    outer = ((x - 250) / 300) ** 2 + ((y - 190) / 170) ** 2
    inner = ((x - 290) / 300) ** 2 + ((y - 235) / 170) ** 2
    crescent = smooth(1 - outer) * (1 - smooth(1 - inner * 1.0))
    img = Image.fromarray((crescent * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(5))
    a = np.asarray(img, float) / 255 * 0.85
    fade = smooth(1 - x / w * 0.9) * smooth(1 - y / h * 0.2)
    rgb = np.dstack([np.full((h, w), c) for c in WHITE])
    save(rgb, a * fade, "lg-specular.png")


def bokeh():
    w, h = 1280, 720
    base = np.zeros((h, w, 4), float)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    from PIL import ImageDraw
    d = ImageDraw.Draw(img, "RGBA")
    for _ in range(46):
        r = int(rng.uniform(22, 120))
        cx, cy = rng.uniform(0, w), rng.uniform(0, h)
        col = CYAN if rng.random() < 0.6 else AZURE
        a = int(rng.uniform(14, 40))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(*col.astype(int), a),
                  outline=(*col.astype(int), min(255, a * 4)), width=max(1, r // 22))
    img = img.filter(ImageFilter.GaussianBlur(1.4))
    img.save(OUT / "lg-bokeh.png", optimize=True)


def orb(name, tint):
    n = 512
    x, y = grid(n, n)
    nx, ny = (x - n / 2) / (n / 2 * 0.94), (y - n / 2) / (n / 2 * 0.94)
    r2 = nx ** 2 + ny ** 2
    inside = r2 < 1
    nz = np.sqrt(np.clip(1 - r2, 0, 1))
    fres = (1 - nz) ** 2.4
    # luz vinda do canto superior esquerdo
    spec = np.exp(-(((nx + 0.38) ** 2 + (ny + 0.42) ** 2) / 0.018))
    spec2 = np.exp(-(((nx - 0.45) ** 2 + (ny - 0.5) ** 2) / 0.05)) * 0.45
    bottom = smooth((ny - 0.2) / 0.8) * nz * 0.5   # refração/caústica inferior
    color = (np.dstack([np.full((n, n), c) for c in tint]) * (0.25 + 0.75 * fres[..., None] + 0.55 * bottom[..., None])
             + np.dstack([np.full((n, n), c) for c in WHITE]) * (spec + spec2)[..., None])
    alpha = (0.10 + 0.70 * fres + 0.55 * bottom + 0.95 * spec + spec2 * 0.5) * inside
    edge = smooth((1 - np.sqrt(np.clip(r2, 0, 2))) / 0.015)
    save(color, np.clip(alpha, 0, 0.97) * edge, name)


def caustic():
    n = 512
    x, y = grid(n, n)
    v = np.zeros((n, n))
    for _ in range(7):
        kx, ky = rng.uniform(-0.05, 0.05, 2)
        ph = rng.uniform(0, 6.28)
        v += np.sin(x * kx * 2 + y * ky * 2 + ph + np.sin(y * 0.02 + ph) * 2)
    v = 1 - np.abs(np.sin(v * 1.2))
    v = v ** 5
    img = Image.fromarray((v / v.max() * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.6))
    a = np.asarray(img, float) / 255
    vign = smooth(1 - np.sqrt(((x - n / 2) / (n / 2)) ** 2 + ((y - n / 2) / (n / 2)) ** 2))
    rgb = np.dstack([np.full((n, n), c) for c in (CYAN * 0.55 + WHITE * 0.45)])
    save(rgb, a * vign * 0.9, "lg-caustic.png")


def grain():
    n = 256
    noise = rng.normal(0, 1, (n, n))
    a = np.clip(np.abs(noise) * 0.05, 0, 0.18)
    rgb = np.dstack([np.full((n, n), 255.0)] * 3)
    save(rgb, a, "lg-grain.png")


def flare():
    n = 512
    x, y = grid(n, n)
    dx, dy = (x - n / 2) / (n / 2), (y - n / 2) / (n / 2)
    glow = np.exp(-(dx ** 2 + dy ** 2) / 0.012)
    halo = np.exp(-(dx ** 2 + dy ** 2) / 0.12) * 0.35
    h_streak = np.exp(-(dy ** 2) / 0.0006) * np.exp(-(dx ** 2) / 0.35)
    v_streak = np.exp(-(dx ** 2) / 0.0009) * np.exp(-(dy ** 2) / 0.12) * 0.7
    d1 = np.exp(-(((dx + dy) / 1.414) ** 2) / 0.0007) * np.exp(-(((dx - dy) / 1.414) ** 2) / 0.07) * 0.45
    d2 = np.exp(-(((dx - dy) / 1.414) ** 2) / 0.0007) * np.exp(-(((dx + dy) / 1.414) ** 2) / 0.07) * 0.45
    a = np.clip(glow + halo + h_streak + v_streak + d1 + d2, 0, 1)
    mix = np.clip(glow[..., None] * 1.5, 0, 1)
    rgb = CYAN * (1 - mix) + WHITE * mix
    save(rgb, a * 0.95, "lg-flare.png")


def rays():
    w, h = 1024, 512
    x, y = grid(w, h)
    t = (x + y * 0.9) / 1.0
    beams = np.zeros((h, w))
    for c, wd, amp in ((300, 40, 1.0), (520, 90, 0.7), (780, 30, 0.8), (1000, 120, 0.5), (130, 55, 0.6)):
        beams += amp * np.exp(-((t - c) ** 2) / (2 * wd ** 2))
    beams *= smooth(1 - y / h) * smooth(x / w * 2.5 + 0.2)
    img = Image.fromarray((np.clip(beams, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(10))
    a = np.asarray(img, float) / 255 * 0.55
    rgb = np.dstack([np.full((h, w), c) for c in (CYAN * 0.7 + WHITE * 0.3)])
    save(rgb, a, "lg-rays.png")


def ring():
    n = 512
    x, y = grid(n, n)
    dx, dy = (x - n / 2) / (n / 2), (y - n / 2) / (n / 2)
    r = np.sqrt(dx ** 2 + dy ** 2)
    band = np.exp(-((r - 0.78) ** 2) / 0.0035)
    ang = np.arctan2(dy, dx)
    light = 0.35 + 0.65 * np.clip(np.cos(ang + 2.4), 0, 1) ** 2 + 0.25 * np.clip(np.cos(ang - 0.7), 0, 1) ** 4
    inner = np.exp(-((r - 0.70) ** 2) / 0.0008) * 0.4
    a = np.clip(band * light + inner, 0, 1) * smooth((1 - r) / 0.02)
    mix = np.clip(light[..., None] - 0.4, 0, 1)
    rgb = CYAN * (1 - mix) + WHITE * mix
    save(rgb, a * 0.9, "lg-ring.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    specular(); bokeh()
    orb("lg-orb-cyan.png", CYAN); orb("lg-orb-azure.png", AZURE)
    caustic(); grain(); flare(); rays(); ring()
    print("PNGs gerados em", OUT)
