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
import subprocess
import sys
from pathlib import Path

try:
    import yaml
except ImportError as exc:  # pragma: no cover - CI installs PyYAML
    raise SystemExit("PyYAML is required. Install it with: python -m pip install pyyaml") from exc

UPSTREAM_COMMIT = "94249de31cd8051700182f60de8bb15086fab793"
VECTOR_ASSETS = ("nevoz-waterwall.svg", "nevoz-wordmark.svg", "archlinux.svg", "debian.svg", "windows10.svg", "windows-ambient.svg", "arch-landscape.svg", "debian-ambient.svg", "mint-console-tile.svg")
RASTER_ASSETS = ("nevoz-console-hero.webp", "windows-console-tile.webp", "arch-console-tile.webp", "debian-console-tile.webp")

PROGRESS_HTML = r'''<!doctype html>
<html lang="pt-BR">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="dark"><title>NEVOZ · Preparando desktop</title>
<style>
:root{--ink:#06101f;--panel:rgba(8,22,40,.86);--line:rgba(151,202,235,.25);--text:#f3f8ff;--muted:#b4c9dd;--cyan:#7ceaff;--blue:#46bdf4;--green:#74e3b6}
*{box-sizing:border-box}
html,body{margin:0;width:100%;height:100%;overflow:hidden}
body{font:14px Inter,system-ui,Arial,sans-serif;color:var(--text);background:#06101f}
.backdrop{position:fixed;inset:0;background:url("nevoz-waterwall.png") center/cover no-repeat;filter:saturate(.8);transform:scale(1.025)}
.backdrop:after{content:"";position:absolute;inset:0;background:linear-gradient(110deg,rgba(3,10,23,.78),rgba(4,17,34,.54) 48%,rgba(4,11,25,.88)),radial-gradient(ellipse at 80% 20%,rgba(77,177,236,.2),transparent 45%)}
.screen{position:relative;width:100%;height:100%;min-height:0;padding:3.5vh 5vw 3vh;display:flex;flex-direction:column;gap:2vh}
.header{height:42px;display:flex;align-items:center;gap:18px;flex-shrink:0}
.brand{width:118px;height:32px;object-fit:contain;object-position:left center}
.nav{display:flex;align-items:center;gap:8px}
.nav span{font-size:9px;font-weight:800;letter-spacing:1.5px;padding:8px 12px;border-radius:30px;color:#c0d3e4;background:rgba(18,39,63,.45);border:1px solid rgba(140,184,216,.12)}
.nav .active{color:#edfbff;background:rgba(47,110,151,.45);border-color:rgba(126,222,247,.45);box-shadow:0 0 22px rgba(46,179,227,.12)}
.live{margin-left:auto;display:flex;align-items:center;gap:8px;color:#a8d9e8;font-size:8px;font-weight:800;letter-spacing:1.5px}
.dot{width:7px;height:7px;border-radius:50%;background:var(--green);box-shadow:0 0 14px var(--green)}
.layout{flex:1;min-height:0;display:grid;grid-template-columns:minmax(250px,.85fr) minmax(380px,1.25fr);gap:2vw;align-items:stretch}
.feature{position:relative;overflow:hidden;border:1px solid var(--line);border-radius:24px;background:linear-gradient(145deg,rgba(17,44,72,.72),rgba(4,18,37,.65));box-shadow:0 26px 70px rgba(0,0,0,.28);display:flex;flex-direction:column;justify-content:space-between;padding:clamp(16px,2.4vw,32px)}
.feature:before{content:"";position:absolute;width:70%;height:70%;right:-20%;bottom:-15%;background:radial-gradient(circle,rgba(41,166,224,.27),transparent 70%);pointer-events:none}
.featureHead,.featureBottom{position:relative;z-index:1}
.eyebrow{font-size:9px;letter-spacing:2px;color:var(--cyan);font-weight:850}
h1{font-size:clamp(23px,3.2vw,43px);line-height:1.04;letter-spacing:-1.2px;margin:16px 0 10px}
.desc{font-size:clamp(10px,1.05vw,13px);line-height:1.55;color:var(--muted);max-width:390px;margin:0}
.art{position:relative;z-index:1;display:flex;align-items:center;justify-content:flex-start;height:36%;min-height:80px;overflow:hidden;border-radius:16px;border:1px solid rgba(145,205,235,.18);background:rgba(5,18,35,.5)}
.art .scene{position:absolute;inset:0;width:100%;height:100%;object-fit:cover;opacity:.72}
.art:after{content:"";position:absolute;inset:0;background:linear-gradient(90deg,rgba(5,15,31,.15),rgba(5,15,31,.55))}
.art .systemLogo{position:relative;z-index:1;width:clamp(72px,10vw,118px);height:86%;object-fit:contain;margin-left:16px;filter:drop-shadow(0 12px 22px rgba(0,0,0,.35))}
.featureBottom{display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.chip{border:1px solid rgba(143,203,231,.26);background:rgba(12,37,62,.55);border-radius:30px;padding:8px 12px;color:#cde6f3;font-size:8px;font-weight:800;letter-spacing:.7px}
.chip.primary{background:rgba(25,129,174,.25);border-color:rgba(89,210,239,.5);color:#baf5ff}
.progressPanel{min-width:0;border:1px solid rgba(151,202,235,.28);border-radius:24px;background:linear-gradient(150deg,rgba(10,28,50,.92),rgba(6,16,32,.9));box-shadow:0 26px 70px rgba(0,0,0,.32);padding:clamp(16px,2.5vw,32px);display:flex;flex-direction:column;justify-content:center}
.panelTop{display:flex;align-items:flex-start;justify-content:space-between;gap:12px}
.panelKicker{font-size:9px;color:var(--cyan);font-weight:850;letter-spacing:1.8px}
.percent{font-size:clamp(29px,4.5vw,54px);font-weight:850;line-height:1;font-variant-numeric:tabular-nums;letter-spacing:-2px}
.track{height:9px;background:rgba(128,166,198,.2);border-radius:30px;overflow:hidden;margin:18px 0 20px}
.fill{height:100%;width:0;border-radius:30px;background:linear-gradient(90deg,#348fe0,#61e3f4,#7ae4bb);box-shadow:0 0 20px rgba(67,198,238,.45);transition:width .25s}
.fill.busy{width:40%!important;animation:busy 1.2s ease-in-out infinite alternate}
.percent.waiting{animation:dotPulse 1.3s ease-in-out infinite}
@keyframes dotPulse{0%,100%{opacity:.55;transform:translateY(0)}50%{opacity:1;transform:translateY(-2px)}}
@keyframes busy{from{transform:translateX(-30%);opacity:.6}to{transform:translateX(160%);opacity:1}}
.phase{font-size:clamp(15px,1.75vw,22px);font-weight:800;line-height:1.2}
.message{min-height:38px;margin-top:7px;color:#a9bfd2;font-size:clamp(10px,1vw,13px);line-height:1.45;overflow:hidden;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical}
.steps{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;margin-top:24px}
.step{min-width:0;border-radius:12px;padding:11px 9px;background:rgba(29,51,75,.52);border:1px solid rgba(116,158,190,.12);color:#8da8c2;transition:.2s}
.step small{display:block;font-size:7px;letter-spacing:1px;font-weight:850;opacity:.8}
.step strong{display:block;font-size:clamp(8px,.9vw,11px);margin-top:5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.step.active{background:rgba(32,125,166,.28);border-color:rgba(94,215,245,.55);color:#eaffff;box-shadow:0 0 20px rgba(54,170,219,.13)}
.step.done{border-color:rgba(109,224,175,.35);color:#9be8c4}
.foot{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-top:18px;color:#7893ad;font-size:8px;letter-spacing:.5px}.returnLink{border:1px solid rgba(115,207,238,.45);background:rgba(31,112,155,.22);color:#d7f7ff;border-radius:999px;padding:9px 14px;font:800 9px system-ui;letter-spacing:.8px;text-decoration:none;box-shadow:0 0 20px rgba(40,174,222,.12)}.returnLink:active{transform:scale(.97);background:rgba(31,112,155,.42)}
@media(max-height:390px){.screen{padding:2.5vh 4vw;gap:1.2vh}.header{height:30px}.brand{height:26px}.layout{grid-template-columns:minmax(220px,.82fr) minmax(340px,1.3fr);gap:1.4vw}.feature,.progressPanel{padding:14px;border-radius:18px}.art{height:27%;min-height:42px}h1{margin:9px 0 6px;font-size:clamp(20px,2.9vw,32px)}.track{margin:11px 0 13px}.steps{margin-top:14px;gap:5px}.step{padding:8px 6px}.foot{margin-top:10px}}
@media(max-width:620px){.nav{display:none}.layout{grid-template-columns:1fr}.feature{display:none}.progressPanel{padding:18px}.screen{padding:12px}}
</style></head>
<body>
<div class="backdrop"></div>
<main class="screen">
<header class="header">
<img class="brand" src="nevoz-wordmark.png" alt="NEVOZ">
<nav class="nav"><span class="active">DESKTOPS</span><span>INSTALAÇÃO</span><span>LOCAL</span></nav>
<div class="live"><i class="dot"></i><span>NEVOZ SETUP</span></div>
</header>
<section class="layout">
<article class="feature">
<div class="featureHead">
<div class="eyebrow">SEU DESKTOP ESTÁ QUASE PRONTO</div>
<h1 id="heroTitle">Preparando seu<br>ambiente.</h1>
<p class="desc" id="heroDesc">O NEVOZ está configurando o sistema e preparando a área de trabalho local.</p>
</div>
<div class="art"><img class="scene" id="sceneArt" src="nevoz-waterwall.png" alt=""><img class="systemLogo" id="distroArt" src="nevoz-icon.png" alt="Sistema selecionado"></div>
<div class="featureBottom"><span class="chip primary" id="systemChip">LINUX ARM64</span><span class="chip">XFCE DESKTOP</span></div>
</article>
<section class="progressPanel">
<div class="panelTop"><div><div class="panelKicker">PROGRESSO DA INSTALAÇÃO</div><div class="phase" id="status" style="margin-top:12px">Conectando ao instalador…</div></div><div id="percent" class="percent">…</div></div>
<div class="track"><div class="fill busy" id="fill"></div></div>
<div class="message" id="message">Preparando o ambiente local do NEVOZ…</div>
<div class="steps">
<div class="step active" id="step0"><small>ETAPA 01</small><strong>BASE DO SISTEMA</strong></div>
<div class="step" id="step1"><small>ETAPA 02</small><strong>DESKTOP XFCE</strong></div>
<div class="step" id="step2"><small>ETAPA 03</small><strong>NAVEGADOR</strong></div>
<div class="step" id="step3"><small>ETAPA 04</small><strong>FINALIZAÇÃO</strong></div>
</div>
<div class="foot"><span id="footerState">MANTENHA O NEVOZ ABERTO</span><a class="returnLink" href="nevoz://return">VOLTAR AO NEVOZ</a></div>
</section>
</section>
</main>
<script>
(()=>{
const q=new URLSearchParams(location.search),port=q.get("port");
const fill=document.getElementById("fill"),percent=document.getElementById("percent"),
status=document.getElementById("status"),message=document.getElementById("message"),
steps=[0,1,2,3].map(i=>document.getElementById("step"+i)),
heroTitle=document.getElementById("heroTitle"),heroDesc=document.getElementById("heroDesc"),
distroArt=document.getElementById("distroArt"),sceneArt=document.getElementById("sceneArt"),systemChip=document.getElementById("systemChip"),
footerState=document.getElementById("footerState");
let selected="unknown",systemLocked=false;
function renderSystem(){
 if(selected==="mint"){
  distroArt.src="mint-console-tile.png";distroArt.alt="Mint Edition";
  sceneArt.src="mint-console-tile.png";
  heroTitle.innerHTML="Preparando a<br>Mint Edition.";
  heroDesc.textContent="Configurando o ambiente baseado em Debian ARM64 com visual Mint.";
  systemChip.textContent="MINT EDITION · ARM64";
 }else if(selected==="debian"){
  distroArt.src="debian.png";distroArt.alt="Debian 13";
  sceneArt.src="debian-ambient.png";
  heroTitle.innerHTML="Preparando o<br>Debian 13.";
  heroDesc.textContent="Baixando e configurando o Debian 13 com XFCE e Firefox ESR.";
  systemChip.textContent="DEBIAN 13 · ARM64";
 }else{
  selected="arch";
  distroArt.src="archlinux.png";distroArt.alt="Arch Linux";
  sceneArt.src="arch-landscape.png";
  heroTitle.innerHTML="Preparando o<br>Arch Linux.";
  heroDesc.textContent="Baixando e configurando o Arch Linux ARM64 com XFCE e Firefox.";
  systemChip.textContent="ARCH LINUX · ARM64";
 }
}
function setSystem(msg){
 const explicit=msg.match(/NEVOZ_DISTRO=(arch|debian|mint)/i);
 if(explicit){selected=explicit[1].toLowerCase();systemLocked=true;renderSystem();return;}
 if(systemLocked)return;
 if(/mint edition|mint-fs|papirus-icon-theme/i.test(msg)) selected="mint";
 else if(/debian|trixie|apt-get|apt /i.test(msg)) selected="debian";
 else if(/arch|pacman|xfce4-session/i.test(msg)) selected="arch";
 if(selected!=="unknown")renderSystem();
}
function setStep(value){
 const stage=Math.max(0,Math.min(3,value));
 steps.forEach((node,i)=>{
  node.classList.toggle("active",i===stage);
  node.classList.toggle("done",i<stage);
 });
}
if(!port){
 status.textContent="Instalador indisponível";
 message.textContent="Não foi possível encontrar a conexão de progresso.";
 footerState.textContent="ERRO DE CONEXÃO";
 return;
}
let ws;
try{ws=new WebSocket("ws://127.0.0.1:"+port,"rust-websocket")}
catch(e){status.textContent="Falha ao conectar";message.textContent=String(e);return;}
ws.onmessage=e=>{
 try{
  const d=JSON.parse(e.data),msg=String(d.message||"Processando…");
  setSystem(msg);
  const stage=Math.max(0,Math.min(100,Number(d.progress)||0));
  let shown=stage,indeterminate=false,phase="Preparando ambiente Linux",step=0;
  const download=msg.match(/Downloading (?:Arch Linux|Debian 13|Mint Edition|Linux) ARM64:\s*([0-9.]+)\s*\/\s*([0-9.]+)\s*MB/i);
  const downloadPercent=msg.match(/Downloading (?:Arch Linux|Debian 13|Mint Edition|Linux) ARM64:\s*([0-9]{1,3})%/i);
  const packageStep=msg.match(/\(([0-9]+)\/([0-9]+)\)\s*(installing|upgrading|removing)/i);
  const permissionWarning=/warning given when extracting .*Can't set permissions to 0777/i.test(msg);
  if(downloadPercent){shown=Number(downloadPercent[1])/100*15;phase=selected==="debian"?"Baixando a base do Debian 13":selected==="mint"?"Preparando a base da Mint Edition":"Baixando a base do Arch Linux";step=0}
  else if(download){shown=Math.max(0,Math.min(1,Number(download[1])/Math.max(1,Number(download[2]))))*15;phase=selected==="debian"?"Baixando a base do Debian 13":selected==="mint"?"Preparando a base da Mint Edition":"Baixando a base do Arch Linux";step=0}
  else if(/Downloading .* parallel connections/i.test(msg)){shown=1;indeterminate=true;phase="Conectando aos repositórios Linux";step=0}
  else if(/Extracting|Preparing extraction/i.test(msg)){shown=15;indeterminate=true;phase="Extraindo o sistema de arquivos";step=0}
  if(permissionWarning){indeterminate=true;phase="Ajustando permissões compatíveis com Android";}
  else if(packageStep){const ratio=Math.max(0,Math.min(1,Number(packageStep[1])/Math.max(1,Number(packageStep[2]))));shown=15+ratio*48;phase="Instalando componentes do desktop";step=1}
  else if(/synchronizing package databases|refreshing repositories|retrieving packages|resolving dependencies|looking for conflicting packages/i.test(msg)){shown=Math.max(15,stage);indeterminate=true;phase="Preparando pacotes do desktop";step=1}
  else if(/firefox|browser|navegador/i.test(msg)){shown=Math.max(64,stage);indeterminate=true;phase="Configurando o navegador";step=2}
  else if(stage>=15&&stage<70){shown=stage;indeterminate=true;phase="Instalando e configurando o desktop";step=1}
  else if(stage>=70){shown=stage;phase="Finalizando a configuração";step=3}
  shown=stage>=100?100:Math.max(0,Math.min(99.5,shown));
  fill.style.width=shown+"%";fill.classList.toggle("busy",indeterminate);
  percent.textContent=indeterminate?"…":Math.round(shown)+"%";
  percent.classList.toggle("waiting",indeterminate);
  status.textContent=d.isError?"A instalação encontrou um erro":stage>=100?"Instalação concluída":phase;
  message.textContent=permissionWarning?"Aviso não fatal do Android/PRoot: algumas permissões Linux não podem ser aplicadas no armazenamento do celular. A extração pode continuar.":msg;
  setStep(stage>=100?3:step);
  footerState.textContent=d.isError?"VERIFIQUE O ERRO":permissionWarning?"AVISO DE PERMISSÃO":stage>=100?"PRONTO PARA ABRIR":"MANTENHA O NEVOZ ABERTO";
  if(d.isError){status.style.color="#ff8995";percent.style.color="#ff8995"}
  else{status.style.color="#f3f8ff";percent.style.color="#f3f8ff"}
 }catch(_){message.textContent="Resposta inválida recebida do instalador."}
};
ws.onerror=()=>{status.textContent="Falha de comunicação";message.textContent="Verifique a conexão e tente abrir o desktop novamente.";footerState.textContent="ERRO DE CONEXÃO"};
ws.onclose=()=>{if(status.textContent!=="Instalação concluída")footerState.textContent="CONEXÃO ENCERRADA"};
})();
</script></body></html>'''

UNSUPPORTED_HTML = r'''<!doctype html><html lang="pt-BR"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>NEVOZ · Compatibilidade</title><style>body{margin:0;min-height:100vh;display:grid;place-items:center;background:#080d1b;color:#edf5ff;font:15px system-ui;padding:24px}.card{max-width:560px;padding:30px;border:1px solid #29405f;border-radius:20px;background:#111e32}h1{margin:0 0 12px}p{color:#9eb0c9;line-height:1.65}</style></head><body><main class="card"><h1>Este aparelho não é compatível</h1><p>O NEVOZ Linux local requer Android 7 ou superior e arquitetura ARM64 (arm64-v8a). Nenhum arquivo do sistema foi instalado.</p></main></body></html>'''


def copy_ui(root: Path, engine: Path) -> None:
    # Vector art is rasterized once during the Android build.
    assets = engine / "assets"
    assets.mkdir(parents=True, exist_ok=True)
    shutil.copy2(root / "assets/nevoz-icon.png", assets / "nevoz-icon.png")
    for filename in VECTOR_ASSETS:
        source = root / "assets/visuals" / filename
        if not source.is_file():
            raise FileNotFoundError(f"NEVOZ visual asset missing: {source}")
        shutil.copy2(source, assets / filename)
        output = assets / (source.stem + ".png")
        widths = {
            "nevoz-waterwall": "1800",
            "nevoz-wordmark": "900",
            "archlinux": "192",
            "debian": "192",
            "windows10": "192",
            "windows-ambient": "1920",
            "arch-landscape": "1200",
            "debian-ambient": "1200",
            "mint-console-tile": "1280",
        }
        subprocess.run(
            ["rsvg-convert", "--width", widths[source.stem], "--output", str(output), str(source)],
            check=True,
        )
    for filename in RASTER_ASSETS:
        source = root / "assets/visuals" / filename
        if not source.is_file():
            raise FileNotFoundError(f"NEVOZ console artwork missing: {source}")
        shutil.copy2(source, assets / filename)
    (assets / "setup-progress.html").write_text(PROGRESS_HTML, encoding="utf-8")
    (assets / "unsupported.html").write_text(UNSUPPORTED_HTML, encoding="utf-8")


def configure_manifest(engine: Path) -> None:
    path = engine / "manifest.yaml"
    config = yaml.safe_load(path.read_text(encoding="utf-8"))
    android = config.setdefault("android", {})
    android["gradle"] = True
    # QEMU's ARM64 package installer uses a safe Debian archive extractor and XZ decoder.
    dependencies = list(android.get("dependencies", []))
    for dependency in (
        "org.apache.commons:commons-compress:1.26.0",
        "org.tukaani:xz:1.9",
        "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1",
        "com.nevoz.flutter_ui:flutter_debug:1.0",
    ):
        if dependency not in dependencies:
            dependencies.append(dependency)
    android["dependencies"] = dependencies
    # Do not package the retired WebView launcher. The native Activity owns the app UI.
    android["assets"] = [
        item for item in android.get("assets", [])
        if Path(str(item)).name not in {
            "index.html", "styles.css", "app.js", "manifest.webmanifest",
            "nevoz-cloud-server.png", "nevoz-hero.png", "nevoz-waterwall.png",
            "nevoz-wordmark.png", "windows10.png", "archlinux.png",
            "debian.png", "windows-ambient.png", "arch-landscape.png",
            "debian-ambient.png", "mint-console-tile.png", "nevoz-console-hero.webp", "windows-console-tile.webp",
            "arch-console-tile.webp", "debian-console-tile.webp", "setup-progress.html", "unsupported.html",
        }
    ]
    android["assets"] = list(dict.fromkeys(android["assets"] + [
        "assets/nevoz-icon.png", "assets/nevoz-waterwall.png",
        "assets/nevoz-wordmark.png", "assets/archlinux.png", "assets/debian.png",
        "assets/windows10.png", "assets/windows-ambient.png",
        "assets/arch-landscape.png", "assets/debian-ambient.png", "assets/mint-console-tile.png",
        "assets/nevoz-console-hero.webp", "assets/windows-console-tile.webp",
        "assets/arch-console-tile.webp", "assets/debian-console-tile.webp",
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
        "name": "com.nevoz.app.NevozFlutterActivity",
        "config_changes": config_changes,
        "launch_mode": "singleTop",
        "orientation": "landscape",
        "window_soft_input_mode": "adjustResize",
        "exported": True,
        "hardware_accelerated": True,
    }
    legacy_activity = {
        "name": "com.nevoz.app.MainActivity",
        "config_changes": config_changes,
        "launch_mode": "singleTop",
        "orientation": "landscape",
        "window_soft_input_mode": "adjustResize",
        "exported": False,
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
    windows_activity = {
        "name": "com.nevoz.app.windows.NevozWindowsVmActivity",
        "label": "NEVOZ Windows 10",
        "config_changes": config_changes,
        "launch_mode": "singleTop",
        "orientation": "landscape",
        "window_soft_input_mode": "adjustResize",
        "exported": False,
        "hardware_accelerated": True,
    }
    previous = application.get("activities", [])
    keep = []
    for activity in previous:
        if not isinstance(activity, dict):
            continue
        name = activity.get("name")
        if name in {
            "com.nevoz.app.MainActivity",
            "com.nevoz.app.NevozFlutterActivity",
            "android.app.NativeActivity",
            "com.nevoz.app.windows.NevozWindowsVmActivity",
        }:
            continue
        keep.append(activity)
    application["activities"] = [main_activity, legacy_activity, native_activity, windows_activity] + keep
    application.setdefault("meta_data", [])
    if not any(item.get("name") == "flutterEmbedding" for item in application["meta_data"] if isinstance(item, dict)):
        application["meta_data"].append({"name": "flutterEmbedding", "value": "2"})

    permission_names = {p.get("name") for p in manifest.get("uses_permission", []) if isinstance(p, dict)}
    for name in (
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.POST_NOTIFICATIONS",
        "com.termux.permission.RUN_COMMAND",
    ):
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
/// Download the root filesystem as six independent resumable HTTP ranges.
fn download_arch_fs_parallel(
    url: &str,
    distro_id: &str,
    destination: &Path,
    sender: &Sender<SetupMessage>,
) -> Result<(), String> {
    const PARTS: u64 = 6;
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
        return download_arch_fs(url, distro_id, destination, sender);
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
        "Downloading {} ARM64 using 6 parallel connections ({:.0} MB)...",
        distro_download_name(distro_id),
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
                                        "Downloading {} ARM64: {:.0} / {:.0} MB (6 connections)",
                                        distro_download_name(distro_id),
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
        let fallback = download_arch_fs(url, distro_id, destination, sender);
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
        "Linux ARM64 downloaded. Preparing extraction...".to_string()
    ));
    Ok(())
}

fn distro_download_name(distro_id: &str) -> &'static str {
    match distro_id {
        "debian" => "Debian 13",
        "mint" => "Mint Edition",
        _ => "Arch Linux",
    }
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
    distro_id: &str,
    destination: &Path,
    sender: &Sender<SetupMessage>,
) -> Result<(), String> {
    const MAX_ATTEMPTS: u32 = 5;
    const BUFFER_SIZE: usize = 1024 * 1024;
    const REPORT_INTERVAL: u64 = 8 * 1024 * 1024;
    let distro_name = distro_download_name(distro_id);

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
                                "Downloading {distro_name} ARM64: {percent}% ({downloaded_mb:.1} / {total_mb:.1} MB)"
                            )));
                            last_percent = percent;
                        }
                    } else if downloaded >= next_report {
                        let downloaded_mb = downloaded as f64 / 1024.0 / 1024.0;
                        let _ = sender.send(SetupMessage::Progress(format!(
                            "Downloading {distro_name} ARM64: {downloaded_mb:.0} MB received"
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
            "Linux ARM64 download finished. Extracting files...".to_string()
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
        '                    download_arch_fs_parallel(config::rootfs_archive_url(&distro_id), &distro_id, &partial_file, &mpsc_sender)\n'
        '                        .expect("Failed to download Linux FS after resumable retries");\n'
        '                    fs::rename(&partial_file, &temp_file)\n'
        '                        .expect("Failed to finalize downloaded Linux archive");'
    ) + source[end:]

    source = source.replace("Downloading Arch Linux FS...", "Downloading Linux ARM64 root filesystem...")
    source = source.replace("Extracting Arch Linux FS...", "Extracting Linux ARM64 system files...")
    source = source.replace("Failed to extract Arch Linux FS:", "Failed to extract Linux ARM64 root filesystem:")

    extraction_progress_marker = """                mpsc_sender
                    .send(SetupMessage::Progress(
                        "Extracting Linux ARM64 system files...".to_string(),
                    ))
                    .expect("Failed to send log message");"""
    checksum_gate = r"""                let expected_sha256 = if distro_id == "arch" {
                    "08d74365213e647c558e561b0a2a7afb6fa3dfe345a1994c62ccac5af1a1cdc6"
                } else {
                    "3834a11cbc6496935760bdc20cca7e2c25724d0cd8f5e4926da8fd5ca1857918"
                };
                let actual_sha256 = match nevoz_sha256_file(&temp_file) {
                    Ok(value) => value,
                    Err(error) => {
                        let _ = mpsc_sender.send(SetupMessage::Error(format!(
                            "Could not verify the downloaded {} ARM64 base: {}",
                            distro_id, error
                        )));
                        return;
                    }
                };
                if actual_sha256 != expected_sha256 {
                    let _ = fs::remove_file(&temp_file);
                    let _ = mpsc_sender.send(SetupMessage::Error(format!(
                        "The downloaded {} ARM64 base failed its official SHA-256 check. The invalid archive was removed; try the download again.",
                        distro_id
                    )));
                    return;
                }"""
    if source.count(extraction_progress_marker) == 1:
        source = source.replace(
            extraction_progress_marker,
            checksum_gate + "\n\n" + extraction_progress_marker,
            1,
        )
    elif "nevoz_sha256_file(&temp_file)" not in source:
        raise RuntimeError("Could not insert the rootfs SHA-256 validation before extraction")

    extraction_marker = '                if let Err(e) = archive.unpack(context.data_dir.clone()) {'
    extraction_replacement = r"""                let extraction_result = (|| -> std::io::Result<u64> {
                    let entries = archive.entries()?;
                    let mut extracted_count = 0u64;
                    for entry_result in entries {
                        let mut entry = entry_result?;
                        entry.unpack_in(context.data_dir.clone())?;
                        extracted_count += 1;
                        if extracted_count == 1 || extracted_count % 64 == 0 {
                            let _ = mpsc_sender.send(SetupMessage::Progress(format!(
                                "Extracting Linux ARM64: {} files processed...",
                                extracted_count
                            )));
                        }
                    }
                    Ok(extracted_count)
                })();
                if let Err(e) = extraction_result {
                    // Keep the completed archive. The upstream retry loop deletes it and
                    // downloads hundreds of megabytes again after any extraction warning.
                    let _ = fs::remove_dir_all(&extracted_dir);
                    let _ = mpsc_sender.send(SetupMessage::Error(format!(
                        "Extraction of the downloaded {} ARM64 base failed: {}. The archive was preserved; reopening NEVOZ will retry extraction without downloading it again.",
                        distro_id, e
                    )));
                    return;
                }"""
    if source.count(extraction_marker) != 1:
        if "Extracting Linux ARM64: {} files processed..." not in source:
            raise RuntimeError("Could not instrument root filesystem extraction progress")
    else:
        source = source.replace(extraction_marker, extraction_replacement, 1)

    # The upstream failure handler remains after replacing only its opening
    # condition. Remove the obsolete body and closing brace to keep the
    # generated Rust balanced and preserve the verified archive on retry.
    legacy_retry_body = r"""                    // Clean up the failed extraction
                    let _ = fs::remove_dir_all(&extracted_dir);
                    let _ = fs::remove_file(&temp_file);

                    mpsc_sender
                        .send(SetupMessage::Error(format!(
                            "Failed to extract Linux ARM64 root filesystem: {}. Restarting download...",
                            e
                        )))
                        .unwrap_or(());

                    // Continue the outer loop to retry the download
                    continue;
                }"""
    if source.count(legacy_retry_body) == 1:
        source = source.replace(legacy_retry_body, "", 1)
    elif "Restarting download..." in source:
        raise RuntimeError("Could not remove the obsolete rootfs extraction retry handler")

    setup_marker = '    let progress = Arc::new(Mutex::new(0));\n\n    if ArchProcess::is_supported(&android_app) {'
    if source.count(setup_marker) != 1:
        if "NEVOZ_DISTRO=" not in source:
            raise RuntimeError("Could not insert the selected distro into setup progress")
    else:
        source = source.replace(
            setup_marker,
            '    let progress = Arc::new(Mutex::new(0));\n'
            '    let selected_distro = get_application_context().local_config.distro_id.clone();\n'
            '    let _ = sender.send(SetupMessage::Progress(format!("NEVOZ_DISTRO={selected_distro}")));\n\n'
            '    if ArchProcess::is_supported(&android_app) {',
            1,
        )
    path.write_text(source, encoding="utf-8")


def patch_lean_install(engine: Path) -> None:
    """Install only the core XFCE desktop on first run and parallelize package downloads."""
    config_path = engine / "src/core/config.rs"
    config = config_path.read_text(encoding="utf-8")

    check = r'''fn default_check() -> String {
    "pacman -Q ttf-dejavu && pacman -Q xfce4-session && pacman -Q xfce4-panel && pacman -Q xfce4-settings && pacman -Q xfce4-terminal && pacman -Q thunar && pacman -Q xfdesktop && pacman -Q xfconf && pacman -Q labwc && pacman -Q wlr-randr && pacman -Q xorg-xwayland && pacman -Q pipewire && pacman -Q pipewire-audio && pacman -Q pipewire-alsa && pacman -Q wl-clipboard && pacman -Q squeekboard"
        .to_string()
}'''
    install = r'''fn default_install() -> String {
    "stdbuf -oL pacman -Syu --needed --noconfirm --noprogressbar ttf-dejavu xfce4-session xfce4-panel xfce4-settings xfce4-terminal thunar xfdesktop xfconf labwc wlr-randr xorg-xwayland pipewire pipewire-audio pipewire-alsa wl-clipboard squeekboard"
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
                output.push_str("ParallelDownloads = 6\n");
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
        output.push_str("\n[options]\nParallelDownloads = 6\n");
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
        call_marker + "    if get_application_context().local_config.distro_id == \"arch\" { configure_pacman_parallel_downloads(); }\n",
        1,
    )
    setup_path.write_text(setup, encoding="utf-8")



def patch_multi_distro_support(engine: Path) -> None:
    """Add separate Arch and Debian Trixie ARM64 rootfs installations."""
    config_path = engine / "src/core/config.rs"
    config_text = config_path.read_text(encoding="utf-8")

    archive_constants = r'''
pub const DEBIAN_FS_ARCHIVE: &str = "https://github.com/termux/proot-distro/releases/download/v4.29.0/debian-trixie-aarch64-pd-v4.29.0.tar.xz";

pub fn rootfs_archive_url(distro_id: &str) -> &'static str {
    match distro_id {
        "debian" | "mint" => DEBIAN_FS_ARCHIVE,
        _ => ARCH_FS_ARCHIVE,
    }
}

pub fn rootfs_extracted_dir(distro_id: &str) -> &'static str {
    match distro_id {
        "debian" | "mint" => "debian-trixie-aarch64",
        _ => "archlinux-aarch64",
    }
}

pub fn default_distro_check(distro_id: &str) -> String {
    match distro_id {
        "debian" => "command -v xfce4-session && command -v xfce4-panel && command -v xfce4-settings-manager && command -v xfce4-terminal && command -v thunar && command -v xfdesktop && command -v labwc && command -v wlr-randr && command -v Xwayland && command -v pipewire && command -v wl-paste && command -v squeekboard && command -v firefox-esr".to_string(),
        "mint" => "command -v cinnamon-session-cinnamon && command -v cinnamon && command -v muffin && command -v nemo && command -v cinnamon-settings && command -v labwc && command -v wlr-randr && command -v xwayland && command -v pipewire && command -v wl-paste && command -v squeekboard && command -v firefox-esr && test -d /usr/share/icons/Papirus-Dark && test -d /usr/share/themes/Arc-Dark".to_string(),
        _ => "pacman -Q ttf-dejavu && pacman -Q xfce4-session && pacman -Q xfce4-panel && pacman -Q xfce4-settings && pacman -Q xfce4-terminal && pacman -Q thunar && pacman -Q xfdesktop && pacman -Q xfconf && pacman -Q labwc && pacman -Q wlr-randr && pacman -Q xorg-xwayland && pacman -Q pipewire && pacman -Q pipewire-audio && pacman -Q pipewire-alsa && pacman -Q wl-clipboard && pacman -Q squeekboard && pacman -Q firefox".to_string(),
    }
}

pub fn default_distro_install(distro_id: &str) -> String {
    match distro_id {
        "debian" => r###"set -e; mkdir -p /etc/apt/apt.conf.d; printf '%s\n' 'Acquire::Queue-Mode "access";' 'Acquire::Retries "3";' 'Acquire::Languages "none";' > /etc/apt/apt.conf.d/99nevoz-download; printf '%s\n' '#!/bin/sh' 'exit 101' > /usr/sbin/policy-rc.d; chmod +x /usr/sbin/policy-rc.d; trap 'rm -f /usr/sbin/policy-rc.d' EXIT; DEBIAN_FRONTEND=noninteractive apt-get update; DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends xfce4-session xfce4-panel xfce4-settings xfce4-terminal thunar xfdesktop4 xfconf labwc wlr-randr xwayland dbus-x11 pipewire pipewire-audio pipewire-pulse pipewire-alsa wl-clipboard squeekboard fonts-dejavu-core firefox-esr; apt-get clean; rm -rf /var/lib/apt/lists/*"###.to_string(),
        "mint" => r###"set -e; mkdir -p /etc/apt/apt.conf.d; printf '%s\n' 'Acquire::Queue-Mode "access";' 'Acquire::Retries "3";' 'Acquire::Languages "none";' > /etc/apt/apt.conf.d/99nevoz-download; printf '%s\n' '#!/bin/sh' 'exit 101' > /usr/sbin/policy-rc.d; chmod +x /usr/sbin/policy-rc.d; trap 'rm -f /usr/sbin/policy-rc.d' EXIT; DEBIAN_FRONTEND=noninteractive apt-get update; DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends cinnamon-core cinnamon-session cinnamon-settings-daemon cinnamon-control-center cinnamon cinnamon-common cinnamon-desktop-data nemo muffin labwc wlr-randr dbus-x11 xwayland pipewire pipewire-audio pipewire-pulse pipewire-alsa wl-clipboard squeekboard fonts-dejavu-core firefox-esr arc-theme papirus-icon-theme; apt-get clean; rm -rf /var/lib/apt/lists/*; mkdir -p /etc/dconf/db/local.d; printf '%s\n' '[org/cinnamon/desktop/interface]' 'gtk-theme="Arc-Dark"' 'icon-theme="Papirus-Dark"' > /etc/dconf/db/local.d/00-nevoz-mint; dconf update || true"###.to_string(),
        _ => "stdbuf -oL pacman -Syu --needed --noconfirm --noprogressbar ttf-dejavu xfce4-session xfce4-panel xfce4-settings xfce4-terminal thunar xfdesktop xfconf labwc wlr-randr xorg-xwayland pipewire pipewire-audio pipewire-alsa wl-clipboard squeekboard firefox".to_string(),
    }
}
'''
    archive_marker = 'pub const ARCH_FS_ARCHIVE: &str = "https://github.com/termux/proot-distro/releases/download/v4.29.0/archlinux-aarch64-pd-v4.29.0.tar.xz";'
    if "pub fn rootfs_archive_url" not in config_text:
        if config_text.count(archive_marker) != 1:
            raise RuntimeError("Could not locate ARCH_FS_ARCHIVE constant")
        config_text = config_text.replace(archive_marker, archive_marker + "\n" + archive_constants, 1)

    old_init_start = "pub fn init_arch_fs_root(files_dir: &Path) {"
    new_init_start = "pub fn init_arch_fs_root(files_dir: &Path, distro_id: &str) {"
    if old_init_start in config_text:
        config_text = config_text.replace(old_init_start, new_init_start, 1)
        start = config_text.index(new_init_start)
        end = config_text.index("\n}\n\n/// Absolute host path", start) + 2
        new_init = r'''pub fn init_arch_fs_root(files_dir: &Path, distro_id: &str) {
    let root = if distro_id == "arch" {
        // Preserve the historical Arch location so existing installations remain usable.
        files_dir
            .parent()
            .and_then(|app_dir| app_dir.file_name())
            .map(|package| Path::new("/data/data").join(package).join("files"))
            .filter(|legacy_files_dir| {
                match (
                    fs::canonicalize(legacy_files_dir),
                    fs::canonicalize(files_dir),
                ) {
                    (Ok(legacy), Ok(current)) => legacy == current,
                    _ => false,
                }
            })
            .unwrap_or_else(|| files_dir.to_path_buf())
            .join("arch")
    } else {
        // Keep each extra distro in its own directory; switching distros never overwrites Arch.
        files_dir.join("linux").join(distro_id)
    };
    let _ = ARCH_FS_ROOT.set(root.to_string_lossy().into_owned());
}'''
        config_text = config_text[:start] + new_init + config_text[end:]

    config_text = config_text.replace(
        "pub struct LocalConfig {\n    pub user: UserConfig,",
        "pub struct LocalConfig {\n    pub distro_id: String,\n    pub user: UserConfig,",
        1,
    )
    config_text = config_text.replace(
        "        Self {\n            user: UserConfig::default(),",
        '        Self {\n            distro_id: "arch".to_string(),\n            user: UserConfig::default(),',
        1,
    )
    config_path.write_text(config_text, encoding="utf-8")

    context_path = engine / "src/android/utils/application_context.rs"
    context = context_path.read_text(encoding="utf-8")
    old_context = '''        init_arch_fs_root(&data_dir);
        // libxkbcommon is built with the owner's (user 0) Arch FS paths, point it at this user's
        std::env::set_var(
            "XKB_CONFIG_ROOT",
            format!("{}/usr/share/X11/xkb", arch_fs_root()),
        );
        std::env::set_var(
            "XLOCALEDIR",
            format!("{}/usr/share/X11/locale", arch_fs_root()),
        );
        let local_config = settings::load(&mut env, &activity);'''
    new_context = '''        let local_config = settings::load(&mut env, &activity);
        init_arch_fs_root(&data_dir, &local_config.distro_id);
        // Point native libxkbcommon at the selected guest's keyboard data.
        std::env::set_var(
            "XKB_CONFIG_ROOT",
            format!("{}/usr/share/X11/xkb", arch_fs_root()),
        );
        std::env::set_var(
            "XLOCALEDIR",
            format!("{}/usr/share/X11/locale", arch_fs_root()),
        );'''
    if old_context in context:
        context = context.replace(old_context, new_context, 1)
    elif "init_arch_fs_root(&data_dir, &local_config.distro_id)" not in context:
        raise RuntimeError("Could not safely move distro settings before rootfs initialization")
    context_path.write_text(context, encoding="utf-8")

    settings_path = engine / "src/android/utils/settings.rs"
    settings = settings_path.read_text(encoding="utf-8")
    settings = settings.replace(
        "use crate::core::config::LocalConfig;",
        "use crate::core::config::{default_distro_check, default_distro_install, LocalConfig};",
        1,
    )
    old_settings = '''        let settings = preferences(env, activity, PREFERENCES)?;
        let mut config = defaults.clone();
        if let Some(username) = get_string(env, &settings, "username")? {
            config.user.username = username;
        }
        if let Some(check) = get_string(env, &settings, "check")? {
            config.command.check = check;
        }
        if let Some(install) = get_string(env, &settings, "install")? {
            config.command.install = install;
        }
        if let Some(launch) = get_string(env, &settings, "launch")? {
            config.command.launch = launch;
        }'''
    new_settings = '''        let settings = preferences(env, activity, PREFERENCES)?;
        let nevoz = preferences(env, activity, "nevoz.native")?;
        let mut config = defaults.clone();
        config.distro_id = match get_string(env, &nevoz, "linux_distro")?.as_deref() {
            Some("debian") => "debian".to_string(),
            Some("mint") => "mint".to_string(),
            _ => "arch".to_string(),
        };
        let command_preferences_name = format!("nevoz.commands.{}", config.distro_id);
        let commands = preferences(env, activity, &command_preferences_name)?;
        if let Some(username) = get_string(env, &settings, "username")? {
            config.user.username = username;
        }
        config.command.check = get_string(env, &commands, "check")?
            .unwrap_or_else(|| default_distro_check(&config.distro_id));
        config.command.install = get_string(env, &commands, "install")?
            .unwrap_or_else(|| default_distro_install(&config.distro_id));
        let default_launch = if config.distro_id == "mint" {
            "dbus-launch --exit-with-session cinnamon-session-cinnamon --wayland".to_string()
        } else {
            config.command.launch.clone()
        };
        config.command.launch = get_string(env, &commands, "launch")?
            .unwrap_or(default_launch);'''
    if old_settings in settings:
        settings = settings.replace(old_settings, new_settings, 1)
    elif 'let command_preferences_name = format!("nevoz.commands.{}", config.distro_id);' not in settings:
        raise RuntimeError("Could not update Android settings for distro-specific commands")
    settings_path.write_text(settings, encoding="utf-8")

    setup_path = engine / "src/android/proot/setup.rs"
    setup = setup_path.read_text(encoding="utf-8")
    setup = setup.replace("CommandConfig, ARCH_FS_ARCHIVE, DOCS_HOME_URL,", "CommandConfig, DOCS_HOME_URL,")

    # PRoot validates bind targets against the guest rootfs. The upstream stage
    # creates /proc and /sys lazily, but does not guarantee /tmp or /dev exists
    # before the first launch. Prepare all four mount points even for older
    # installations whose proc/.version marker skips the remaining setup stage.
    sysdata_marker = """fn simulate_linux_sysdata_stage(options: &SetupOptions) -> StageOutput {
    let fs_root = Path::new(arch_fs_root());
    let mpsc_sender = options.mpsc_sender.clone();"""
    sysdata_ready = sysdata_marker + """

    for directory in ["tmp", "proc", "dev", "sys"] {
        fs::create_dir_all(fs_root.join(directory))
            .expect("Failed to prepare a required PRoot mount point");
    }"""
    if sysdata_marker in setup:
        setup = setup.replace(sysdata_marker, sysdata_ready, 1)
    elif 'for directory in ["tmp", "proc", "dev", "sys"]' not in setup:
        raise RuntimeError("Could not safely prepare the Linux PRoot mount-point directories")
    if "use sha2::{Digest, Sha256};" not in setup:
        setup = setup.replace(
            "use tar::Archive;",
            "use sha2::{Digest, Sha256};\nuse tar::Archive;",
            1,
        )
    hash_helper = r"""fn nevoz_sha256_file(path: &Path) -> std::io::Result<String> {
    let mut file = File::open(path)?;
    let mut hasher = Sha256::new();
    let mut buffer = [0u8; 1024 * 1024];
    loop {
        let count = file.read(&mut buffer)?;
        if count == 0 { break; }
        hasher.update(&buffer[..count]);
    }
    Ok(hasher.finalize().iter().map(|byte| format!("{byte:02x}")).collect())
}

"""
    if "fn nevoz_sha256_file(" not in setup:
        setup = setup.replace("fn setup_arch_fs(options: &SetupOptions) -> StageOutput {", hash_helper + "fn setup_arch_fs(options: &SetupOptions) -> StageOutput {", 1)
    old_labwc_dir = '    let labwc_dir = home_dir.join(".config/xfce4/labwc");'
    new_labwc_dir = """    let distro_id = get_application_context().local_config.distro_id.clone();
    let labwc_dir = if distro_id == "mint" {
        home_dir.join(".config/labwc")
    } else {
        home_dir.join(".config/xfce4/labwc")
    };"""
    if old_labwc_dir in setup:
        setup = setup.replace(old_labwc_dir, new_labwc_dir, 1)
    elif 'let labwc_dir = if distro_id == "mint"' not in setup:
        raise RuntimeError("Could not select the Cinnamon Wayland compositor configuration directory")

    # Cinnamon uses ~/.config/labwc as its actual compositor configuration directory.
    # The upstream XFCE cleanup below would otherwise delete the autostart file just written.
    stale_labwc_autostart = '    let _ = fs::remove_file(home_dir.join(".config/labwc/autostart"));'
    mint_safe_labwc_cleanup = '    if distro_id != "mint" { let _ = fs::remove_file(home_dir.join(".config/labwc/autostart")); }'
    if stale_labwc_autostart in setup:
        setup = setup.replace(stale_labwc_autostart, mint_safe_labwc_cleanup, 1)
    elif mint_safe_labwc_cleanup not in setup:
        raise RuntimeError("Could not preserve Cinnamon labwc autostart configuration")

    old_labwc_environment = """    fs::write(
        labwc_dir.join("environment"),
        "XDG_SESSION_TYPE=wayland\\nXDG_CURRENT_DESKTOP=XFCE\\n",
    )"""
    new_labwc_environment = """    let desktop_id = if distro_id == "mint" { "Cinnamon" } else { "XFCE" };
    fs::write(
        labwc_dir.join("environment"),
        format!("XDG_SESSION_TYPE=wayland\\nXDG_CURRENT_DESKTOP={desktop_id}\\n"),
    )"""
    if old_labwc_environment in setup:
        setup = setup.replace(old_labwc_environment, new_labwc_environment, 1)
    elif "XDG_CURRENT_DESKTOP={desktop_id}" not in setup:
        raise RuntimeError("Could not set the desktop identity for the selected Linux environment")

    cinnamon_keyboard_marker = '    .expect("Failed to write Squeekboard autostart entry");'
    cinnamon_keyboard_entry = '''
    if distro_id == "mint" {
        let _ = fs::write(
            autostart_dir.join("localdesktop-cinnamon-squeekboard.desktop"),
            "[Desktop Entry]\\nType=Application\\nName=NEVOZ On-screen Keyboard\\nExec=squeekboard\\nOnlyShowIn=Cinnamon;\\nX-GNOME-Autostart-enabled=true\\n",
        );
    }'''
    if setup.count(cinnamon_keyboard_marker) == 1:
        setup = setup.replace(cinnamon_keyboard_marker, cinnamon_keyboard_marker + cinnamon_keyboard_entry, 1)
    elif "localdesktop-cinnamon-squeekboard.desktop" not in setup:
        raise RuntimeError("Could not add the Android keyboard to the Cinnamon session")
    old_temp = '''    let temp_file = context.data_dir.join("archlinux-fs.tar.xz");
    let fs_root = Path::new(arch_fs_root());
    let extracted_dir = context.data_dir.join("archlinux-aarch64");'''
    new_temp = '''    let distro_id = context.local_config.distro_id.clone();
    // Keep the historical Arch archive filename so partial downloads from old NEVOZ builds resume.
    let archive_name = if distro_id == "arch" { "archlinux-fs.tar.xz" }
        else if distro_id == "mint" { "mint-fs.tar.xz" }
        else { "debian-fs.tar.xz" };
    let temp_file = context.data_dir.join(archive_name);
    let partial_file = context.data_dir.join(format!("{archive_name}.part"));
    let fs_root = Path::new(arch_fs_root());
    let extracted_dir = context.data_dir.join(config::rootfs_extracted_dir(&distro_id));'''
    if old_temp in setup:
        setup = setup.replace(old_temp, new_temp, 1)
    elif "let distro_id = context.local_config.distro_id.clone();" not in setup:
        raise RuntimeError("Could not make rootfs download path distro-specific")

    setup = setup.replace(
        "fn setup_pipewire_package_lock(_: &SetupOptions) -> StageOutput {\n    release_pipewire_package_lock();",
        'fn setup_pipewire_package_lock(_: &SetupOptions) -> StageOutput {\n    if get_application_context().local_config.distro_id != "arch" { return None; }\n    release_pipewire_package_lock();',
        1,
    )
    setup = setup.replace(
        "fn setup_account_files(_: &SetupOptions) -> StageOutput {\n    let hooks_dir",
        'fn setup_account_files(_: &SetupOptions) -> StageOutput {\n    if get_application_context().local_config.distro_id != "arch" { return None; }\n    let hooks_dir',
        1,
    )
    # Firefox ESR uses a different library directory on Debian than Firefox on Arch.
    setup = setup.replace(
        'let firefox_root = format!("{}/usr/lib/firefox", arch_fs_root());',
        '''let guest_root = Path::new(arch_fs_root());
    let firefox_dir = if guest_root.join("usr/lib/firefox").is_dir() { "firefox" }
        else if guest_root.join("usr/lib/firefox-esr").is_dir() { "firefox-esr" }
        else { "firefox" };
    let firefox_root = format!("{}/usr/lib/{}", arch_fs_root(), firefox_dir);''',
        1,
    )

    rename_marker = (
        '            fs::rename(&extracted_dir, fs_root)\n'
        '                .expect("Failed to rename extracted files to final destination");'
    )
    if "fs::create_dir_all(fs_root.parent().unwrap())" not in setup:
        setup = setup.replace(
            rename_marker,
            '            fs::create_dir_all(fs_root.parent().unwrap())\n'
            '                .expect("Failed to create the selected Linux environment directory");\n'
            + rename_marker,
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


def patch_mobile_keyboard(engine: Path) -> None:
    """Keep the Android IME enabled and run Firefox as a native Wayland client."""
    settings_path = engine / "src/android/utils/settings.rs"
    settings = settings_path.read_text(encoding="utf-8")
    old_setting = (
        'config.android_keyboard =\n'
        '            get_boolean(env, &settings, "android_keyboard", config.android_keyboard)?;'
    )
    if old_setting in settings:
        settings = settings.replace(old_setting, "config.android_keyboard = true;", 1)
    elif "config.android_keyboard = true;" not in settings:
        raise RuntimeError("Could not enable the Android keyboard preference")
    settings_path.write_text(settings, encoding="utf-8")

    launch_path = engine / "src/android/proot/launch.rs"
    launch = launch_path.read_text(encoding="utf-8")
    old_user = "        let username = local_config.user.username;\n\n        ArchProcess {"
    new_user = (
        "        let username = local_config.user.username;\n"
        "        // Firefox must use the native Wayland backend so text-input focus reaches the Android IME relay.\n"
        '        let launch_command = format!("export MOZ_ENABLE_WAYLAND=1; {}", local_config.command.launch);\n\n'
        "        ArchProcess {"
    )
    if old_user in launch:
        launch = launch.replace(old_user, new_user, 1)
    elif "let launch_command = format!" not in launch:
        raise RuntimeError("Could not prepare the Linux session for Android keyboard input")
    if "command: local_config.command.launch," in launch:
        launch = launch.replace("command: local_config.command.launch,", "command: launch_command,", 1)
    elif "command: launch_command," not in launch:
        raise RuntimeError("Could not route the Wayland-enabled Linux session command")
    launch_path.write_text(launch, encoding="utf-8")

    # The Android IME relay depends on Squeekboard reporting focused text fields.
    setup_path = engine / "src/android/proot/setup.rs"
    setup = setup_path.read_text(encoding="utf-8")
    required_keyboard_hooks = (
        'Exec=squeekboard',
        'localdesktop-keyboard-relay >/tmp/localdesktop-keyboard-relay.log 2>&1 &',
    )
    missing = [hook for hook in required_keyboard_hooks if hook not in setup]
    if missing:
        raise RuntimeError("Android keyboard relay setup is incomplete: " + ", ".join(missing))


def patch_low_memory_rendering(engine: Path) -> None:
    """Cap mobile guest rendering resolution without changing external monitor output."""
    wayland_path = engine / "src/android/backend/wayland/mod.rs"
    wayland = wayland_path.read_text(encoding="utf-8")
    marker = "pub use winit_backend::{bind, WinitGraphicsBackend};"
    helper = r'''
/// Keep the nested Linux framebuffer near 1.15 megapixels on high-density phones.
/// The native Android window remains full size; only the guest desktop mode is reduced.
pub fn optimize_mobile_output(width: i32, height: i32) -> (i32, i32, f64) {
    let width = width.max(1);
    let height = height.max(1);
    let scale = (1600.0 / width as f64)
        .min(900.0 / height as f64)
        .min((1_152_000.0 / (width as f64 * height as f64)).sqrt())
        .min(1.0);
    (
        (width as f64 * scale).round().max(1.0) as i32,
        (height as f64 * scale).round().max(1.0) as i32,
        scale,
    )
}
'''
    if "pub fn optimize_mobile_output(" not in wayland:
        if wayland.count(marker) != 1:
            raise RuntimeError("Could not locate the Wayland module export point")
        wayland = wayland.replace(marker, marker + "\n" + helper, 1)
        wayland_path.write_text(wayland, encoding="utf-8")

    run_path = engine / "src/android/app/run.rs"
    run = run_path.read_text(encoding="utf-8")
    import_marker = "            bind, centralize, centralize_injected_keyboard, dispatch_clients, handle, idle,"
    if "optimize_mobile_output," not in run:
        if run.count(import_marker) != 1:
            raise RuntimeError("Could not add the low-memory output helper to run.rs")
        run = run.replace(
            import_marker,
            "            bind, centralize, centralize_injected_keyboard, dispatch_clients, handle, idle,\n"
            "            optimize_mobile_output,",
            1,
        )
    old_size = "    let window_size = winit.output_size();\n    let size = (window_size.w, window_size.h);"
    new_size = '''    let window_size = winit.output_size();
    let (output_width, output_height, resolution_scale) =
        if winit.external_surface().is_none() {
            optimize_mobile_output(window_size.w, window_size.h)
        } else {
            (window_size.w, window_size.h, 1.0)
        };
    let size = (output_width, output_height);'''
    if old_size in run:
        run = run.replace(old_size, new_size, 1)
    elif "optimize_mobile_output(window_size.w, window_size.h)" not in run:
        raise RuntimeError("Could not cap the nested Linux output resolution")
    old_density = "            ndk::scale_factor(&backend.android_app),"
    new_density = "            ndk::scale_factor(&backend.android_app) * resolution_scale,"
    if old_density in run:
        run = run.replace(old_density, new_density, 1)
    elif "ndk::scale_factor(&backend.android_app) * resolution_scale" not in run:
        raise RuntimeError("Could not preserve guest UI scaling after output optimization")
    run = run.replace(
        "write_guest_output_state(window_size.w, window_size.h, guest_scale, touch_keyboard);",
        "write_guest_output_state(size.0, size.1, guest_scale, touch_keyboard);",
        1,
    )
    run = run.replace(
        "configure_toplevel(surface, window_size.w, window_size.h);",
        "configure_toplevel(surface, size.0, size.1);",
        1,
    )
    run_path.write_text(run, encoding="utf-8")

    handler_path = engine / "src/android/backend/wayland/event_handler.rs"
    handler = handler_path.read_text(encoding="utf-8")
    import_marker = "        hardware_buffer, write_guest_output_state, CentralizedEvent, FrameClock, TouchMode,"
    if "optimize_mobile_output," not in handler:
        if handler.count(import_marker) != 1:
            raise RuntimeError("Could not add output optimization to keyboard resizing")
        handler = handler.replace(
            import_marker,
            "        hardware_buffer, optimize_mobile_output, write_guest_output_state, CentralizedEvent, FrameClock, TouchMode,",
            1,
        )
    old_resize = "    let size: Size<i32, Physical> = (window.w, (window.h - backend.keyboard_inset).max(1)).into();"
    new_resize = '''    let (width, height, scale) = optimize_mobile_output(window.w, window.h);
    let scaled_inset = (backend.keyboard_inset as f64 * scale).round() as i32;
    let size: Size<i32, Physical> = (width, (height - scaled_inset).max(1)).into();'''
    if old_resize in handler:
        handler = handler.replace(old_resize, new_resize, 1)
    elif "let scaled_inset = (backend.keyboard_inset as f64 * scale).round() as i32;" not in handler:
        raise RuntimeError("Could not preserve keyboard insets with the reduced desktop resolution")
    handler_path.write_text(handler, encoding="utf-8")


def add_java_bridge(root: Path, engine: Path) -> None:
    destination = engine / "src/android/java/com/nevoz/app/MainActivity.java"
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(root / "engine-integration/java/com/nevoz/app/MainActivity.java", destination)

    # QEMU, its Windows VM manager, and the embedded VNC display are Kotlin sources.
    kotlin_source = root / "engine-integration/kotlin"
    kotlin_destination = engine / "src/android/kotlin"
    if kotlin_source.is_dir():
        shutil.copytree(kotlin_source, kotlin_destination, dirs_exist_ok=True)

    progress_view = root / "engine-integration/java/io/github/localdesktop/SetupWebView.java"
    progress_destination = engine / "src/android/java/io/github/localdesktop/SetupWebView.java"
    if progress_view.is_file():
        progress_destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(progress_view, progress_destination)




def patch_install_diagnostics(engine: Path) -> None:
    """Persist full APT output (stdout + stderr) so failures can be diagnosed in-app."""
    process_path = engine / "src/android/proot/process.rs"
    process = process_path.read_text(encoding="utf-8")
    old_command = '        process.arg("-c").arg(&self.command);'
    new_command = '''        // In streamed install commands, merge stderr into stdout so the diagnostic
        // callback receives the original APT/pacman error lines as well.
        if self.log.is_some() {
            process.arg("-c").arg(format!("{} 2>&1", self.command));
        } else {
            process.arg("-c").arg(&self.command);
        }'''
    if old_command in process:
        process = process.replace(old_command, new_command, 1)
    elif 'format!("{} 2>&1", self.command)' not in process:
        raise RuntimeError("Could not merge installer stderr into the streamed output")
    process_path.write_text(process, encoding="utf-8")

    setup_path = engine / "src/android/proot/setup.rs"
    setup = setup_path.read_text(encoding="utf-8")
    start_marker = "fn install_dependencies(options: &SetupOptions) -> StageOutput {"
    end_marker = "\n}\n\n/// Drop the offline User Manual"
    start = setup.find(start_marker)
    end = setup.find(end_marker, start)
    if start < 0 or end < 0:
        raise RuntimeError("Could not locate install_dependencies for diagnostic logging")
    block = setup[start:end]
    block = block.replace(
        "    let context = get_application_context();",
        '''    let context = get_application_context();
    let distro_id = context.local_config.distro_id.clone();
    let diagnostic_dir = context.data_dir.join("nevoz-logs");
    let _ = fs::create_dir_all(&diagnostic_dir);
    let log_path = diagnostic_dir.join(format!("{}-install.log", distro_id));
    if let Ok(mut file) = OpenOptions::new().create(true).append(true).open(&log_path) {
        let _ = writeln!(file, "\\n--- NEVOZ {} install session ---", distro_id);
    }''',
        1,
    )
    block = block.replace("const MAX_INSTALL_ATTEMPTS: usize = 10;", "const MAX_INSTALL_ATTEMPTS: usize = 3;", 1)
    old_install = '''            let sender = mpsc_sender.clone();
            ArchProcess {
                command: install.clone(),
                user: None,
                log: Some(Arc::new(move |it| {
                    sender
                        .send(SetupMessage::Progress(it))
                        .expect("Failed to send log message");
                })),
            }
            .run();'''
    new_install = '''            let sender = mpsc_sender.clone();
            let callback_log_path = log_path.clone();
            let install_output = ArchProcess {
                command: install.clone(),
                user: None,
                log: Some(Arc::new(move |it| {
                    if let Ok(mut file) = OpenOptions::new().create(true).append(true).open(&callback_log_path) {
                        let _ = writeln!(file, "{}", it);
                    }
                    let _ = sender.send(SetupMessage::Progress(it));
                })),
            }
            .run();
            if !install_output.status.success() {
                if let Ok(mut file) = OpenOptions::new().create(true).append(true).open(&log_path) {
                    let _ = writeln!(file, "APT/pacman transaction exited with status: {}", install_output.status);
                }
            }'''
    if old_install not in block:
        if "callback_log_path" not in block:
            raise RuntimeError("Could not safely attach persistent installer log callback")
    else:
        block = block.replace(old_install, new_install, 1)
    old_error = '''                    "Failed to install desktop dependencies after {} attempts. Please check your net connection and try restarting the app.",
                    MAX_INSTALL_ATTEMPTS'''
    new_error = '''                    "Failed to install desktop dependencies after {} attempts. Diagnostic log: {}",
                    MAX_INSTALL_ATTEMPTS,
                    log_path.display()'''
    if old_error in block:
        block = block.replace(old_error, new_error, 1)
    elif "Diagnostic log:" not in block:
        raise RuntimeError("Could not include the diagnostic path in the installer error")
    setup = setup[:start] + block + setup[end:]
    setup_path.write_text(setup, encoding="utf-8")


def patch_flutter_gradle(engine: Path) -> None:
    """Expose the Flutter add-to-app AAR repository to xbuild's generated Gradle project."""
    settings_path = engine / "patches/xbuild/xbuild/src/gradle/settings.gradle"
    settings = settings_path.read_text(encoding="utf-8")
    anchor = """dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}"""
    replacement = """dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        def nevozFlutterRepo = System.getenv("NEVOZ_FLUTTER_AAR_REPO")
        if (nevozFlutterRepo != null) {
            maven { url = uri(nevozFlutterRepo) }
        }
        maven { url = uri("https://storage.googleapis.com/download.flutter.io") }
    }
}"""
    if anchor in settings:
        settings = settings.replace(anchor, replacement, 1)
    elif "NEVOZ_FLUTTER_AAR_REPO" not in settings:
        raise RuntimeError("Could not add the local Flutter Maven repository to xbuild")
    settings_path.write_text(settings, encoding="utf-8")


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
    patch_flutter_gradle(engine)
    patch_lean_install(engine)
    patch_multi_distro_support(engine)
    patch_fast_arch_download(engine)
    patch_install_diagnostics(engine)
    disable_telemetry(engine)
    patch_mobile_keyboard(engine)
    patch_low_memory_rendering(engine)
    add_java_bridge(root, engine)
    print(f"NEVOZ integration prepared against Local Desktop commit {UPSTREAM_COMMIT}")
    print("Launcher: com.nevoz.app.NevozFlutterActivity | Linux desktop: android.app.NativeActivity")
    print("UI: Flutter AAR hosted by the existing Android application")
    print("Guests: Arch Linux ARM64, Debian Trixie ARM64, Mint-styled Debian XFCE and separate Windows 10 QEMU TCG VM")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
