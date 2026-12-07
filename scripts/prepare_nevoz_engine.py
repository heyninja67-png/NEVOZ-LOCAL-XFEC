#!/usr/bin/env python3
"""Rebrand and integrate the pinned Local Desktop Android engine into NEVOZ.

The engine source is fetched by GitHub Actions at a fixed upstream commit.
This script packages the NEVOZ native Android launcher, its brand assets and the
upstream NativeActivity used to render the local XFCE desktop.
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
UI_IMAGES = ("nevoz-hero.png",)

PROGRESS_HTML = r'''<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta name="color-scheme" content="dark"><title>NEVOZ · Instalação</title>
<style>
:root{color-scheme:dark}*{box-sizing:border-box}
html,body{width:100%;height:100%;margin:0;overflow:hidden}
body{background:radial-gradient(ellipse at 12% 8%,#123f5b 0%,transparent 48%),radial-gradient(ellipse at 90% 92%,#172451 0%,transparent 42%),#060c19;color:#eef7ff;font:13px system-ui,Arial,sans-serif;padding:10px}
.shell{height:100%;width:100%;display:grid;grid-template-columns:minmax(190px,.8fr) minmax(260px,1.2fr);gap:10px}
.brand,.work{border:1px solid #254766;border-radius:17px;background:linear-gradient(145deg,#122a43eF,#0c1729f5);box-shadow:0 16px 40px #0006;min-height:0}
.brand{display:flex;flex-direction:column;justify-content:center;padding:clamp(14px,3vw,28px);position:relative;overflow:hidden}
.brand:after{content:"";position:absolute;width:190px;height:190px;border-radius:50%;border:1px solid #45c5e533;right:-90px;top:-90px;box-shadow:0 0 0 18px #45c5e511,0 0 0 38px #45c5e509}
.logo{width:54px;height:54px;object-fit:contain;background:#071323;border:1px solid #2a5572;border-radius:15px;padding:5px}
.name{font-weight:900;letter-spacing:3px;color:#7ae6f5;margin-top:12px;font-size:13px}
h1{font-size:clamp(18px,3vw,29px);line-height:1.08;margin:8px 0}
.note{color:#9eb5ce;line-height:1.45;font-size:11px;max-width:34ch}
.tag{display:inline-flex;align-items:center;width:max-content;margin-top:14px;padding:6px 9px;border-radius:20px;background:#0c3b3a;border:1px solid #226e60;color:#8af1c9;font-size:9px;font-weight:800}
.work{padding:clamp(13px,2.6vw,24px);display:flex;flex-direction:column;justify-content:center;gap:12px}
.top{display:flex;align-items:center;justify-content:space-between;gap:8px}
.kicker{font-size:9px;letter-spacing:1.5px;font-weight:800;color:#6edaf2}
.step{color:#a7bfd7;font-size:10px}
.state{font-size:clamp(14px,2.5vw,19px);font-weight:800;margin-top:3px}
.message{font-size:11px;color:#a9bdd4;line-height:1.45;min-height:32px;max-height:58px;overflow:hidden}
.bar{height:10px;border-radius:20px;background:#1c304a;border:1px solid #2c4869;overflow:hidden}
.fill{height:100%;width:0;background:linear-gradient(90deg,#36acd8,#7ce9d4);box-shadow:0 0 18px #4acbe888;transition:width .25s}
.stats{display:flex;justify-content:space-between;align-items:center;font-size:10px;color:#9eb5ce}
.stats b{font-size:16px;color:#eafaff}
.log{height:46px;overflow:hidden;border-top:1px solid #29415c;padding-top:7px;font:9px/1.5 ui-monospace,monospace;color:#6e8ba9}
.footer{font-size:9px;line-height:1.4;color:#748ca8}
@media(max-height:300px){body{padding:6px}.shell{gap:6px}.brand,.work{border-radius:12px}.work{gap:7px;padding:10px}.logo{width:38px;height:38px}.name{margin-top:6px}.tag{margin-top:7px}.message{min-height:24px;max-height:34px}.log{height:30px}}
</style></head>
<body><main class="shell">
<section class="brand">
<img class="logo" src="nevoz-icon.png" alt="NEVOZ">
<div class="name">NEVOZ · LOCAL DESKTOP</div>
<h1>Preparando seu Linux.</h1>
<div class="note">O ambiente Arch Linux ARM64 + XFCE está sendo preparado neste aparelho. Não feche o aplicativo.</div>
<div class="tag">● INSTALAÇÃO NO DISPOSITIVO</div>
</section>
<section class="work">
<div class="top"><span class="kicker">CONFIGURAÇÃO DO AMBIENTE</span><span class="step" id="status">CONECTANDO…</span></div>
<div class="state" id="headline">Iniciando o instalador</div>
<div class="message" id="message">Conectando ao serviço local de instalação…</div>
<div class="bar"><div class="fill" id="fill"></div></div>
<div class="stats"><span id="detail">Aguardando dados do instalador</span><b id="percent">0%</b></div>
<div class="log" id="log">O progresso aparecerá aqui.</div>
<div class="footer">A primeira instalação pode demorar conforme a conexão e o armazenamento. Depois, o sistema fica salvo e não precisa ser baixado novamente.</div>
</section>
</main>
<script>
(()=>{const q=new URLSearchParams(location.search),port=q.get('port');const fill=document.getElementById('fill'),percent=document.getElementById('percent'),status=document.getElementById('status'),message=document.getElementById('message'),log=document.getElementById('log'),headline=document.getElementById('headline'),detail=document.getElementById('detail');
if(!port){message.textContent='Não foi possível localizar a porta do instalador.';status.textContent='ERRO';return;}
let ws;try{ws=new WebSocket('ws://127.0.0.1:'+port,'rust-websocket')}catch(e){message.textContent='Falha ao conectar: '+e;status.textContent='ERRO';return;}
ws.onmessage=e=>{try{const d=JSON.parse(e.data),p=Math.max(0,Math.min(100,Number(d.progress)||0));fill.style.width=p+'%';percent.textContent=p+'%';status.textContent=d.isError?'ATENÇÃO':(p===100?'CONCLUÍDO':'EM ANDAMENTO');headline.textContent=d.isError?'A instalação encontrou um problema':(p===100?'Ambiente preparado':'Instalando o ambiente Linux');message.textContent=d.message||'Processando…';detail.textContent=d.message||'Processando';log.textContent=(new Date().toLocaleTimeString('pt-BR')+'  '+(d.message||''));if(d.isError){log.style.color='#ff969d';}else{log.style.color='#6e8ba9';}}catch(_){message.textContent='Resposta inválida recebida do instalador.'}};
ws.onerror=()=>{status.textContent='SEM CONEXÃO';message.textContent='Não foi possível receber o progresso. Verifique a conexão e tente novamente.'};ws.onclose=()=>{if(Number(percent.textContent.replace('%',''))<100)status.textContent='PAUSADO';};})();
</script></body></html>'''

UNSUPPORTED_HTML = r'''<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>NEVOZ · Compatibilidade</title><style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#080d1b;color:#edf5ff;font:15px system-ui;padding:24px}.card{max-width:560px;padding:30px;border:1px solid #29405f;border-radius:20px;background:#111e32}h1{margin:0 0 12px}p{color:#9eb0c9;line-height:1.65}</style></head><body><main class="card"><h1>Este aparelho não é compatível</h1><p>O NEVOZ Linux local requer Android 7 ou superior e arquitetura ARM64 (arm64-v8a). Nenhum arquivo do sistema foi instalado.</p></main></body></html>'''


def copy_ui(root: Path, engine: Path) -> None:
    # The main launcher is native Android. Only the first-install progress page
    # remains HTML because the pinned upstream installer reports progress over WebSocket.
    ui = root / "app/src/main/assets"
    assets = engine / "assets"
    assets.mkdir(parents=True, exist_ok=True)
    shutil.copy2(root / "assets/nevoz-icon.png", assets / "nevoz-icon.png")
    hero = ui / "assets" / "nevoz-hero.png"
    if not hero.is_file():
        raise FileNotFoundError(f"NEVOZ hero image missing: {hero}")
    shutil.copy2(hero, assets / "nevoz-hero.png")
    (assets / "setup-progress.html").write_text(PROGRESS_HTML, encoding="utf-8")
    (assets / "unsupported.html").write_text(UNSUPPORTED_HTML, encoding="utf-8")


def configure_manifest(engine: Path) -> None:
    path = engine / "manifest.yaml"
    config = yaml.safe_load(path.read_text(encoding="utf-8"))
    android = config.setdefault("android", {})
    android["gradle"] = True
    # Do not package the retired WebView launcher. The native Activity owns the app UI.
    android["assets"] = [
        item for item in android.get("assets", [])
        if Path(str(item)).name not in {
            "index.html", "styles.css", "app.js", "manifest.webmanifest",
            "nevoz-cloud-server.png", "nevoz-hero.png", "setup-progress.html", "unsupported.html",
        }
    ]
    android["assets"] = list(dict.fromkeys(android["assets"] + [
        "assets/nevoz-icon.png", "assets/nevoz-hero.png",
        "assets/setup-progress.html", "assets/unsupported.html",
    ]))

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


def patch_fast_arch_download(engine: Path) -> None:
    """Use larger buffered writes and resume interrupted rootfs downloads."""
    path = engine / "src/android/proot/setup.rs"
    source = path.read_text(encoding="utf-8")
    source = source.replace("fs::{self, File},", "fs::{self, File, OpenOptions},")
    source = source.replace("io::{ErrorKind, Read, Write},", "io::{BufWriter, ErrorKind, Read, Write},")
    source = source.replace("time::{SystemTime, UNIX_EPOCH},", "time::{Duration, SystemTime, UNIX_EPOCH},")
    source = source.replace(
        'let temp_file = context.data_dir.join("archlinux-fs.tar.xz");\n    let fs_root',
        'let temp_file = context.data_dir.join("archlinux-fs.tar.xz");\n    let partial_file = context.data_dir.join("archlinux-fs.tar.xz.part");\n    let fs_root',
        1,
    )
    if "fn download_arch_fs(" not in source:
        insertion = r'''
/// Download the root filesystem as four independent resumable HTTP ranges.
fn download_arch_fs_parallel(
    url: &str,
    destination: &Path,
    sender: &Sender<SetupMessage>,
) -> Result<(), String> {
    const PARTS: u64 = 4;
    const MIN_SIZE: u64 = 16 * 1024 * 1024;

    let client = reqwest::blocking::Client::builder()
        .connect_timeout(Duration::from_secs(30))
        .timeout(Duration::from_secs(6 * 60 * 60))
        .tcp_nodelay(true)
        .build()
        .map_err(|error| format!("Could not create HTTP client: {error}"))?;

    let probe = client.get(url)
        .header(reqwest::header::RANGE, "bytes=0-0")
        .send();
    let total = match probe {
        Ok(response) if response.status().as_u16() == 206
            && content_range_start(&response) == Some(0) => content_range_total(&response),
        _ => None,
    };

    let Some(total) = total.filter(|size| *size >= MIN_SIZE) else {
        let _ = sender.send(SetupMessage::Progress(
            "Using the standard resumable download connection...".to_string()
        ));
        return download_arch_fs(url, destination, sender);
    };

    let chunk_size = (total + PARTS - 1) / PARTS;
    let mut chunks: Vec<(PathBuf, u64, u64)> = Vec::new();
    let mut already_downloaded = 0u64;

    for index in 0..PARTS {
        let start = index * chunk_size;
        if start >= total { continue; }
        let end = ((index + 1) * chunk_size).min(total) - 1;
        let mut name = destination.as_os_str().to_os_string();
        name.push(format!(".chunk{index}"));
        let path = PathBuf::from(name);
        let expected = end - start + 1;
        let mut existing = fs::metadata(&path).map(|meta| meta.len()).unwrap_or(0);
        if existing > expected {
            let _ = fs::remove_file(&path);
            existing = 0;
        }
        already_downloaded += existing;
        chunks.push((path, start, end));
    }

    let progress = Arc::new(Mutex::new(already_downloaded));
    let last_report = Arc::new(Mutex::new(already_downloaded / (8 * 1024 * 1024)));
    let _ = sender.send(SetupMessage::Progress(format!(
        "Downloading Arch Linux ARM64 using 4 parallel connections ({:.0} MB)...",
        total as f64 / 1024.0 / 1024.0
    )));

    let parallel_result: Result<(), String> = thread::scope(|scope| {
        let mut handles = Vec::new();

        for (path, start, end) in chunks.iter().cloned() {
            let client = client.clone();
            let url = url.to_string();
            let progress = Arc::clone(&progress);
            let last_report = Arc::clone(&last_report);
            let sender = sender.clone();

            handles.push(scope.spawn(move || -> Result<(), String> {
                const MAX_ATTEMPTS: u32 = 5;
                const BUFFER_SIZE: usize = 1024 * 1024;
                const REPORT_INTERVAL: u64 = 8 * 1024 * 1024;

                let target = end - start + 1;
                let mut have = fs::metadata(&path).map(|meta| meta.len()).unwrap_or(0);
                if have > target {
                    let _ = fs::remove_file(&path);
                    have = 0;
                }
                if have == target { return Ok(()); }

                for attempt in 1..=MAX_ATTEMPTS {
                    let range_start = start + have;
                    let mut response = match client.get(&url)
                        .header(reqwest::header::RANGE, format!("bytes={range_start}-{end}"))
                        .send()
                    {
                        Ok(response) => response,
                        Err(error) => {
                            if attempt == MAX_ATTEMPTS {
                                return Err(format!("Download chunk failed: {error}"));
                            }
                            thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
                            continue;
                        }
                    };

                    if response.status().as_u16() != 206
                        || content_range_start(&response) != Some(range_start)
                    {
                        return Err(format!("HTTP range unsupported at byte {range_start}"));
                    }

                    let file = OpenOptions::new()
                        .create(true)
                        .write(true)
                        .append(have > 0)
                        .truncate(have == 0)
                        .open(&path)
                        .map_err(|error| format!("Could not open download chunk: {error}"))?;
                    let mut writer = BufWriter::with_capacity(BUFFER_SIZE, file);
                    let mut buffer = vec![0u8; BUFFER_SIZE];
                    let mut read_error: Option<String> = None;

                    while have < target {
                        match response.read(&mut buffer) {
                            Ok(0) => break,
                            Ok(count) => {
                                writer.write_all(&buffer[..count])
                                    .map_err(|error| format!("Could not write download chunk: {error}"))?;
                                have += count as u64;

                                let total_now = {
                                    let mut current = progress.lock().map_err(|_| "Progress lock poisoned".to_string())?;
                                    *current += count as u64;
                                    *current
                                };
                                let bucket = total_now / REPORT_INTERVAL;
                                let should_report = {
                                    let mut previous = last_report.lock().map_err(|_| "Progress report lock poisoned".to_string())?;
                                    if bucket > *previous {
                                        *previous = bucket;
                                        true
                                    } else {
                                        false
                                    }
                                };
                                if should_report {
                                    let _ = sender.send(SetupMessage::Progress(format!(
                                        "Downloading Arch Linux ARM64: {:.0} / {:.0} MB (4 connections)",
                                        total_now as f64 / 1024.0 / 1024.0,
                                        total as f64 / 1024.0 / 1024.0
                                    )));
                                }
                            }
                            Err(error) => {
                                read_error = Some(error.to_string());
                                break;
                            }
                        }
                    }

                    writer.flush().map_err(|error| format!("Could not flush download chunk: {error}"))?;
                    drop(writer);

                    if have == target { return Ok(()); }
                    if attempt == MAX_ATTEMPTS {
                        return Err(format!("Incomplete download chunk: {have}/{target} bytes ({:?})", read_error));
                    }
                    let _ = sender.send(SetupMessage::Progress(format!(
                        "Resuming interrupted download segment ({attempt}/{MAX_ATTEMPTS})..."
                    )));
                    thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
                }
                Err("Download chunk retry limit reached.".to_string())
            }));
        }

        let mut failure: Option<String> = None;
        for handle in handles {
            match handle.join() {
                Ok(Ok(())) => {}
                Ok(Err(error)) => if failure.is_none() { failure = Some(error); },
                Err(_) => if failure.is_none() {
                    failure = Some("A parallel download worker stopped unexpectedly.".to_string());
                },
            }
        }
        match failure {
            Some(error) => Err(error),
            None => Ok(()),
        }
    });

    if let Err(error) = parallel_result {
        let _ = sender.send(SetupMessage::Progress(format!(
            "Parallel download unavailable ({error}); switching to resumable download..."
        )));
        let fallback = download_arch_fs(url, destination, sender);
        if fallback.is_ok() {
            for (path, _, _) in &chunks {
                let _ = fs::remove_file(path);
            }
        }
        return fallback;
    }

    let output = File::create(destination)
        .map_err(|error| format!("Could not assemble Linux archive: {error}"))?;
    let mut writer = BufWriter::with_capacity(1024 * 1024, output);
    for (path, _, _) in &chunks {
        let mut input = File::open(path)
            .map_err(|error| format!("Could not open completed download chunk: {error}"))?;
        std::io::copy(&mut input, &mut writer)
            .map_err(|error| format!("Could not assemble Linux archive: {error}"))?;
    }
    writer.flush().map_err(|error| format!("Could not flush Linux archive: {error}"))?;
    drop(writer);

    let actual = fs::metadata(destination)
        .map_err(|error| format!("Could not verify Linux archive: {error}"))?
        .len();
    if actual != total {
        let _ = fs::remove_file(destination);
        return Err(format!("Linux archive size mismatch: {actual} of {total} bytes."));
    }

    for (path, _, _) in chunks {
        let _ = fs::remove_file(path);
    }
    let _ = sender.send(SetupMessage::Progress(
        "Arch Linux ARM64 downloaded. Preparing extraction...".to_string()
    ));
    Ok(())
}

fn content_range_start(response: &reqwest::blocking::Response) -> Option<u64> {
    let value = response.headers().get(reqwest::header::CONTENT_RANGE)?.to_str().ok()?;
    let range = value.strip_prefix("bytes ")?;
    range.split_once('/')?.0.split_once('-')?.0.parse().ok()
}

fn content_range_total(response: &reqwest::blocking::Response) -> Option<u64> {
    let value = response.headers().get(reqwest::header::CONTENT_RANGE)?.to_str().ok()?;
    value.rsplit('/').next()?.parse().ok()
}

/// Downloads through one HTTP stream with a 1 MiB buffer and resumes partial files.
fn download_arch_fs(
    url: &str,
    destination: &Path,
    sender: &Sender<SetupMessage>,
) -> Result<(), String> {
    const MAX_ATTEMPTS: u32 = 5;
    const BUFFER_SIZE: usize = 1024 * 1024;
    const REPORT_INTERVAL: u64 = 8 * 1024 * 1024;

    let client = reqwest::blocking::Client::builder()
        .connect_timeout(Duration::from_secs(30))
        .timeout(Duration::from_secs(6 * 60 * 60))
        .tcp_nodelay(true)
        .build()
        .map_err(|error| format!("Could not create HTTP client: {error}"))?;

    let mut attempt = 0;
    loop {
        attempt += 1;
        let existing = fs::metadata(destination).map(|metadata| metadata.len()).unwrap_or(0);
        let mut request = client.get(url);
        if existing > 0 {
            request = request.header(reqwest::header::RANGE, format!("bytes={existing}-"));
        }

        let mut response = match request.send() {
            Ok(response) => response,
            Err(error) => {
                if attempt >= MAX_ATTEMPTS {
                    return Err(format!("Download failed after {attempt} attempts: {error}"));
                }
                let _ = sender.send(SetupMessage::Progress(format!(
                    "Connection interrupted. Resuming download (attempt {attempt}/{MAX_ATTEMPTS})..."
                )));
                thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
                continue;
            }
        };

        let status = response.status();
        if status.as_u16() == 416 {
            if existing > 0 && content_range_total(&response) == Some(existing) {
                let _ = sender.send(SetupMessage::Progress(
                    "Root filesystem archive already downloaded. Verifying archive...".to_string()
                ));
                return Ok(());
            }
            let _ = fs::remove_file(destination);
            if attempt >= MAX_ATTEMPTS {
                return Err("The download server rejected the resume request (HTTP 416).".to_string());
            }
            continue;
        }

        if !status.is_success() {
            let message = format!("Download server returned HTTP {status}");
            if attempt >= MAX_ATTEMPTS {
                return Err(message);
            }
            let _ = sender.send(SetupMessage::Progress(format!(
                "{message}. Retrying ({attempt}/{MAX_ATTEMPTS})..."
            )));
            thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
            continue;
        }

        let resumed = existing > 0 && status.as_u16() == 206;
        if resumed && content_range_start(&response) != Some(existing) {
            let _ = fs::remove_file(destination);
            if attempt >= MAX_ATTEMPTS {
                return Err("The server returned an invalid byte range while resuming.".to_string());
            }
            continue;
        }

        let base = if resumed { existing } else { 0 };
        let content_length = response.content_length().unwrap_or(0);
        let total_size = content_range_total(&response)
            .unwrap_or_else(|| if resumed { base + content_length } else { content_length });

        let file = OpenOptions::new()
            .create(true)
            .write(true)
            .append(resumed)
            .truncate(!resumed)
            .open(destination)
            .map_err(|error| format!("Could not create download file: {error}"))?;
        let mut writer = BufWriter::with_capacity(BUFFER_SIZE, file);
        let mut buffer = vec![0u8; BUFFER_SIZE];
        let mut downloaded = base;
        let mut last_percent = u8::MAX;
        let mut next_report = base + REPORT_INTERVAL;
        let mut read_error: Option<String> = None;

        loop {
            match response.read(&mut buffer) {
                Ok(0) => break,
                Ok(count) => {
                    writer.write_all(&buffer[..count])
                        .map_err(|error| format!("Could not write archive: {error}"))?;
                    downloaded += count as u64;

                    if total_size > 0 {
                        let percent = ((downloaded.saturating_mul(100) / total_size).min(100)) as u8;
                        if percent != last_percent {
                            let downloaded_mb = downloaded as f64 / 1024.0 / 1024.0;
                            let total_mb = total_size as f64 / 1024.0 / 1024.0;
                            let _ = sender.send(SetupMessage::Progress(format!(
                                "Downloading Arch Linux ARM64: {percent}% ({downloaded_mb:.1} / {total_mb:.1} MB)"
                            )));
                            last_percent = percent;
                        }
                    } else if downloaded >= next_report {
                        let downloaded_mb = downloaded as f64 / 1024.0 / 1024.0;
                        let _ = sender.send(SetupMessage::Progress(format!(
                            "Downloading Arch Linux ARM64: {downloaded_mb:.0} MB received"
                        )));
                        next_report = downloaded + REPORT_INTERVAL;
                    }
                }
                Err(error) => {
                    read_error = Some(error.to_string());
                    break;
                }
            }
        }

        writer.flush().map_err(|error| format!("Could not flush archive to storage: {error}"))?;
        drop(writer);

        if let Some(error) = read_error {
            if attempt >= MAX_ATTEMPTS {
                return Err(format!("Download interrupted after {attempt} attempts: {error}"));
            }
            let _ = sender.send(SetupMessage::Progress(format!(
                "Download interrupted; keeping received data and resuming ({attempt}/{MAX_ATTEMPTS})..."
            )));
            thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
            continue;
        }

        if total_size > 0 && downloaded != total_size {
            if attempt >= MAX_ATTEMPTS {
                return Err(format!(
                    "Incomplete download: received {downloaded} of {total_size} bytes."
                ));
            }
            let _ = sender.send(SetupMessage::Progress(format!(
                "Download incomplete ({downloaded}/{total_size} bytes). Resuming..."
            )));
            thread::sleep(Duration::from_secs(u64::from(attempt) * 2));
            continue;
        }

        let _ = sender.send(SetupMessage::Progress(
            "Arch Linux ARM64 download finished. Extracting files...".to_string()
        ));
        return Ok(());
    }
}
'''
    marker = 'const GUEST_MESA_ASSET: &str = "guest-mesa.tar.xz";'
    if source.count(marker) != 1:
        raise RuntimeError("Could not safely locate the rootfs download insertion point")
    source = source.replace(marker, marker + "\n" + insertion, 1)

    start_marker = "                    let response = reqwest::blocking::get(ARCH_FS_ARCHIVE)"
    end_marker = "\n                }\n\n                mpsc_sender"
    start = source.find(start_marker)
    end = source.find(end_marker, start + 1)
    if start < 0 or end < 0:
        raise RuntimeError("Could not safely locate the original Arch Linux download block")
    source = source[:start] + (
        '                    download_arch_fs_parallel(ARCH_FS_ARCHIVE, &partial_file, &mpsc_sender)\n'
        '                        .expect("Failed to download Arch Linux FS after resumable retries");\n'
        '                    fs::rename(&partial_file, &temp_file)\n'
        '                        .expect("Failed to finalize downloaded Arch Linux FS archive");'
    ) + source[end:]
    path.write_text(source, encoding="utf-8")


def patch_lean_install(engine: Path) -> None:
    """Install only the core XFCE desktop on first run and parallelize package downloads."""
    config_path = engine / "src/core/config.rs"
    config = config_path.read_text(encoding="utf-8")

    check = r'''fn default_check() -> String {
    "pacman -Q noto-fonts && pacman -Q xfce4-session && pacman -Q xfce4-panel && pacman -Q xfce4-settings && pacman -Q xfce4-terminal && pacman -Q thunar && pacman -Q xfdesktop && pacman -Q xfconf && pacman -Q labwc && pacman -Q wlr-randr && pacman -Q xorg-xwayland && pacman -Q xdg-desktop-portal && pacman -Q xdg-desktop-portal-gtk && pacman -Q squeekboard && pacman -Q pipewire && pacman -Q pipewire-audio && pacman -Q pipewire-alsa && pacman -Q wl-clipboard"
        .to_string()
}'''
    install = r'''fn default_install() -> String {
    "stdbuf -oL pacman -Syu --needed --noconfirm --noprogressbar noto-fonts xfce4-session xfce4-panel xfce4-settings xfce4-terminal thunar xfdesktop xfconf labwc wlr-randr xorg-xwayland xdg-desktop-portal xdg-desktop-portal-gtk squeekboard pipewire pipewire-audio pipewire-alsa wl-clipboard"
        .to_string()
}'''
    config, count_check = re.subn(
        r"fn default_check\(\) -> String \{.*?\n\}",
        lambda _: check,
        config,
        count=1,
        flags=re.S,
    )
    config, count_install = re.subn(
        r"fn default_install\(\) -> String \{.*?\n\}",
        lambda _: install,
        config,
        count=1,
        flags=re.S,
    )
    if count_check != 1 or count_install != 1:
        raise RuntimeError("Could not safely replace the upstream XFCE install/check commands")
    config_path.write_text(config, encoding="utf-8")

    setup_path = engine / "src/android/proot/setup.rs"
    setup = setup_path.read_text(encoding="utf-8")
    helper_name = "fn configure_pacman_parallel_downloads()"
    if helper_name not in setup:
        helper_code = r'''
fn configure_pacman_parallel_downloads() {
    let path = Path::new(arch_fs_root()).join("etc/pacman.conf");
    let Ok(current) = fs::read_to_string(&path) else {
        log::warn!("Could not read pacman.conf; keeping its current download settings");
        return;
    };

    let mut output = String::with_capacity(current.len() + 32);
    let mut in_options = false;
    let mut inserted = false;

    for line in current.lines() {
        let trimmed = line.trim();
        if trimmed == "[options]" {
            in_options = true;
            output.push_str(line);
            output.push('\n');
            if !inserted {
                output.push_str("ParallelDownloads = 5\n");
                inserted = true;
            }
            continue;
        }
        if trimmed.starts_with('[') {
            in_options = false;
        }
        if in_options
            && (trimmed.starts_with("ParallelDownloads")
                || trimmed.starts_with("#ParallelDownloads"))
        {
            continue;
        }
        output.push_str(line);
        output.push('\n');
    }

    if !inserted {
        output.push_str("\n[options]\nParallelDownloads = 5\n");
    }
    if let Err(error) = fs::write(&path, output) {
        log::warn!("Could not enable parallel pacman downloads: {error}");
    }
}
'''
        setup_marker = "fn install_dependencies(options: &SetupOptions) -> StageOutput {"
        if setup.count(setup_marker) != 1:
            raise RuntimeError("Could not locate install_dependencies in upstream setup.rs")
        setup = setup.replace(setup_marker, helper_code + "\n" + setup_marker, 1)

    call_marker = "fn install_dependencies(options: &SetupOptions) -> StageOutput {\n"
    if setup.count(call_marker) != 1:
        raise RuntimeError("Could not safely insert pacman tuning call")
    setup = setup.replace(
        call_marker,
        call_marker + "    configure_pacman_parallel_downloads();\n",
        1,
    )
    setup_path.write_text(setup, encoding="utf-8")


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
    patch_fast_arch_download(engine)
    patch_lean_install(engine)
    disable_telemetry(engine)
    add_java_bridge(root, engine)
    print(f"NEVOZ integration prepared against Local Desktop commit {UPSTREAM_COMMIT}")
    print("Launcher: com.nevoz.app.MainActivity | Linux desktop: android.app.NativeActivity")
    print("Guest: Arch Linux ARM64 + XFCE via PRoot; telemetry DSN disabled")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
