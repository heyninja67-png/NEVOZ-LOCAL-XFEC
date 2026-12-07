#!/usr/bin/env python3
"""Rebrand and integrate the pinned Local Desktop Android engine into NEVOZ.

The engine source is fetched by GitHub Actions at a fixed upstream commit.
This script copies NEVOZ's existing WebView UI, adds a small Java bridge and
configures the upstream NativeActivity as the local XFCE desktop renderer.
"""
from __future__ import annotations

import argparse
import re
import shutil
import sys
from pathlib import Path

try:
    import yaml
except ImportError as exc:  # pragma: no cover - CI installs PyYAML
    raise SystemExit("PyYAML is required. Install it with: python -m pip install pyyaml") from exc

UPSTREAM_COMMIT = "94249de31cd8051700182f60de8bb15086fab793"
UI_FILES = ("index.html", "styles.css", "app.js", "manifest.webmanifest")
UI_IMAGES = ("nevoz-cloud-server.png", "nevoz-hero.png")

PROGRESS_HTML = r'''<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="dark"><title>NEVOZ · Preparando Linux</title>
<style>
*{box-sizing:border-box}body{margin:0;min-height:100vh;background:#080d1b;color:#edf5ff;font:14px system-ui,Arial,sans-serif;display:grid;place-items:center;padding:22px}
.card{width:min(680px,100%);border:1px solid #20344f;border-radius:24px;background:linear-gradient(145deg,#13233a,#0d1729);padding:clamp(22px,5vw,42px);box-shadow:0 28px 80px #0008}
.brand{display:flex;gap:12px;align-items:center;font-weight:900;letter-spacing:3px;color:#71dff6}.mark{width:42px;height:42px;border-radius:13px;background:linear-gradient(145deg,#1b6a91,#172d51);display:grid;place-items:center;font-size:22px}
h1{font-size:clamp(25px,5vw,38px);line-height:1.1;margin:30px 0 10px}p{color:#9eb0c9;line-height:1.65}.progress{height:11px;border-radius:20px;background:#243852;overflow:hidden;margin:26px 0 10px}.fill{height:100%;width:0;background:linear-gradient(90deg,#52c8eb,#71d9a0);transition:width .25s}.meta{display:flex;justify-content:space-between;color:#92a7c2;font-size:12px}.message{margin-top:22px;padding:16px;border-radius:13px;background:#091426;border:1px solid #1d3451;min-height:72px;white-space:pre-wrap;line-height:1.55}.log{margin-top:16px;max-height:190px;overflow:auto;font:11px/1.55 ui-monospace,monospace;color:#8da5c1;white-space:pre-wrap}.warn{color:#ffd18a}.error{color:#ff8791}.foot{margin-top:20px;font-size:11px;color:#6e83a0}
</style></head><body><main class="card"><div class="brand"><span class="mark">N</span><span>NEVOZ <small style="display:block;font-size:9px;letter-spacing:2px;color:#7891ad">LOCAL DESKTOP</small></span></div>
<h1>Preparando seu Linux XFCE</h1><p>Na primeira abertura, o NEVOZ baixa o sistema base ARM64 e instala o ambiente gráfico. Mantenha a internet ligada e não feche o aplicativo durante a instalação.</p>
<div class="progress"><div class="fill" id="fill"></div></div><div class="meta"><span id="status">Conectando ao instalador…</span><b id="percent">0%</b></div><div class="message" id="message">Iniciando o ambiente local…</div><div class="log" id="log"></div><div class="foot">O Linux usa o processador, a memória, a bateria e o armazenamento deste celular. O primeiro início pode levar mais tempo.</div></main>
<script>
(()=>{const q=new URLSearchParams(location.search),port=q.get('port'),fill=document.getElementById('fill'),percent=document.getElementById('percent'),status=document.getElementById('status'),message=document.getElementById('message'),log=document.getElementById('log');
if(!port){message.textContent='Não foi possível localizar a porta de progresso do instalador.';return;}
let ws;try{ws=new WebSocket('ws://127.0.0.1:'+port,'rust-websocket')}catch(e){message.textContent='Falha ao conectar ao instalador: '+e;return;}
ws.onmessage=e=>{try{const d=JSON.parse(e.data);const p=Math.max(0,Math.min(100,Number(d.progress)||0));fill.style.width=p+'%';percent.textContent=p+'%';status.textContent=d.isError?'A instalação encontrou um erro':(p===100?'Preparação concluída':'Instalando o ambiente Linux');message.textContent=d.message||'Processando…';if(d.isError){message.classList.add('error')}else{message.classList.remove('error')}const row=document.createElement('div');row.textContent=new Date().toLocaleTimeString('pt-BR')+'  '+(d.message||'');row.className=d.isError?'error':'';log.prepend(row);while(log.children.length>35)log.lastChild.remove();if(p===100&&!d.isError){status.textContent='Pronto para reiniciar o desktop';message.textContent='Instalação concluída. Volte ao NEVOZ e toque em “Abrir Linux” novamente para iniciar o desktop XFCE.';}}catch(_){message.textContent='Resposta inválida recebida do instalador.'}};
ws.onerror=()=>{status.textContent='Falha de comunicação';message.textContent='Não foi possível receber o progresso. Verifique a conexão e tente abrir o desktop novamente.'};ws.onclose=()=>{if(Number(percent.textContent.replace('%',''))<100)status.textContent='Instalador desconectado';};})();
</script></body></html>'''

UNSUPPORTED_HTML = r'''<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>NEVOZ · Compatibilidade</title><style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#080d1b;color:#edf5ff;font:15px system-ui;padding:24px}.card{max-width:560px;padding:30px;border:1px solid #29405f;border-radius:20px;background:#111e32}h1{margin:0 0 12px}p{color:#9eb0c9;line-height:1.65}</style></head><body><main class="card"><h1>Este aparelho não é compatível</h1><p>O NEVOZ Linux local requer Android 7 ou superior e arquitetura ARM64 (arm64-v8a). Nenhum arquivo do sistema foi instalado.</p></main></body></html>'''


def copy_ui(root: Path, engine: Path) -> None:
    ui = root / "app/src/main/assets"
    assets = engine / "assets"
    images = assets / "assets"
    assets.mkdir(parents=True, exist_ok=True)
    images.mkdir(parents=True, exist_ok=True)
    for filename in UI_FILES:
        source = ui / filename
        if not source.is_file():
            raise FileNotFoundError(f"UI asset missing: {source}")
        shutil.copy2(source, assets / filename)
    for filename in UI_IMAGES:
        source = ui / "assets" / filename
        if source.is_file():
            shutil.copy2(source, images / filename)
    shutil.copy2(root / "assets/nevoz-icon.png", assets / "nevoz-icon.png")
    (assets / "setup-progress.html").write_text(PROGRESS_HTML, encoding="utf-8")
    (assets / "unsupported.html").write_text(UNSUPPORTED_HTML, encoding="utf-8")


def configure_manifest(engine: Path) -> None:
    path = engine / "manifest.yaml"
    config = yaml.safe_load(path.read_text(encoding="utf-8"))
    android = config.setdefault("android", {})
    android["gradle"] = True
    android["assets"] = list(dict.fromkeys(list(android.get("assets", [])) + [
        "assets/index.html", "assets/styles.css", "assets/app.js", "assets/manifest.webmanifest",
        "assets/assets/nevoz-cloud-server.png", "assets/assets/nevoz-hero.png",
    ]))
    android["assets"] = [x for x in android["assets"] if Path(str(x)).name not in {"setup-progress.html", "unsupported.html"}]
    android["assets"].extend(["assets/setup-progress.html", "assets/unsupported.html"])

    manifest = android.setdefault("manifest", {})
    manifest["package"] = "com.nevoz.app"
    sdk = manifest.setdefault("sdk", {})
    sdk["min_sdk_version"] = 24
    sdk["target_sdk_version"] = 36
    application = manifest.setdefault("application", {})
    application["label"] = "NEVOZ"
    application["has_code"] = True
    application["extract_native_libs"] = True
    application["use_cleartext_traffic"] = True

    config_changes = "orientation|keyboardHidden|keyboard|screenSize|smallestScreenSize"
    main_activity = {
        "name": "com.nevoz.app.MainActivity",
        "config_changes": config_changes,
        "launch_mode": "singleTop",
        "orientation": "landscape",
        "window_soft_input_mode": "adjustResize",
        "exported": True,
        "hardware_accelerated": True,
    }
    native_activity = {
        "name": "android.app.NativeActivity",
        "label": "NEVOZ Linux Desktop",
        "config_changes": config_changes,
        "launch_mode": "singleTop",
        "orientation": "landscape",
        "window_soft_input_mode": "adjustResize",
        "exported": False,
        "hardware_accelerated": True,
        "meta_data": [{"name": "android.app.lib_name", "value": "localdesktop"}],
    }
    previous = application.get("activities", [])
    keep = []
    for activity in previous:
        if not isinstance(activity, dict):
            continue
        name = activity.get("name")
        if name in {"com.nevoz.app.MainActivity", "android.app.NativeActivity"}:
            continue
        keep.append(activity)
    application["activities"] = [main_activity, native_activity] + keep

    permission_names = {p.get("name") for p in manifest.get("uses_permission", []) if isinstance(p, dict)}
    for name in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.POST_NOTIFICATIONS"):
        if name not in permission_names:
            manifest.setdefault("uses_permission", []).append({"name": name})

    config["icon"] = "assets/nevoz-icon.png"
    path.write_text(yaml.safe_dump(config, sort_keys=False, allow_unicode=True, width=120), encoding="utf-8")


def disable_telemetry(engine: Path) -> None:
    config_path = engine / "src/core/config.rs"
    text = config_path.read_text(encoding="utf-8")
    updated, count = re.subn(r'pub const SENTRY_DSN: &str = "[^"]*";', 'pub const SENTRY_DSN: &str = "";', text)
    if count != 1:
        raise RuntimeError("Could not safely disable the upstream Sentry DSN")
    config_path.write_text(updated, encoding="utf-8")

    main_path = engine / "src/android/main.rs"
    text = main_path.read_text(encoding="utf-8")
    text = text.replace("use sentry::integrations::log::{LogFilter, SentryLogger};\n", "")
    text = text.replace("    core::config,\n", "")
    start_marker = "    let _guard = sentry::init(("
    end_marker = "    ApplicationContext::build(&android_app);"
    start = text.find(start_marker)
    end = text.find(end_marker)
    if start < 0 or end < 0 or start >= end:
        raise RuntimeError("Could not safely locate the upstream Sentry initialization block")
    replacement = (
        "    // NEVOZ build: Android local logger only; no Sentry client or device telemetry.\n"
        "    #[cfg(debug_assertions)]\n"
        "    let log_level = log::LevelFilter::Trace;\n"
        "    #[cfg(not(debug_assertions))]\n"
        "    let log_level = log::LevelFilter::Info;\n"
        "    android_logger::init_once(android_logger::Config::default().with_max_level(log_level));\n\n"
    )
    updated = text[:start] + replacement + text[end:]
    main_path.write_text(updated, encoding="utf-8")


def add_java_bridge(root: Path, engine: Path) -> None:
    destination = engine / "src/android/java/com/nevoz/app/MainActivity.java"
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(root / "engine-integration/java/com/nevoz/app/MainActivity.java", destination)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--engine", type=Path, required=True, help="Path to the pinned Local Desktop checkout")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    engine = args.engine.resolve()
    required = [engine / "Cargo.toml", engine / "manifest.yaml", engine / "src/core/config.rs", engine / "src/android/main.rs"]
    missing = [str(p) for p in required if not p.is_file()]
    if missing:
        raise SystemExit("Engine checkout is incomplete: " + ", ".join(missing))
    copy_ui(root, engine)
    configure_manifest(engine)
    disable_telemetry(engine)
    add_java_bridge(root, engine)
    print(f"NEVOZ integration prepared against Local Desktop commit {UPSTREAM_COMMIT}")
    print("Launcher: com.nevoz.app.MainActivity | Linux desktop: android.app.NativeActivity")
    print("Guest: Arch Linux ARM64 + XFCE via PRoot; telemetry DSN disabled")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
