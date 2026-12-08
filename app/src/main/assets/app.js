(() => {
  'use strict';

  const STORE_KEY = 'nevoz.settings.v1';
  const DEFAULTS = { name: 'Nicolas', notifications: true, pcs: [] };
  let data = loadData();
  let activePage = 'home';
  let selectedOS = 'linux';
  let toastTimer = null;

  const icons = {
    play: '<svg viewBox="0 0 24 24"><path d="m8 5 11 7-11 7z"/></svg>',
    home: '<svg viewBox="0 0 24 24"><path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
    monitor: '<svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8m-4-4v4"/></svg>',
    compass: '<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2.2 5-4.8 2 2-4.8z"/></svg>',
    settings: '<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="m19.4 15 .1.1 1.4 1.1-1.4 2.4-1.7-.6a8 8 0 0 1-1.7 1l-.3 1.8h-2.8l-.3-1.8a8 8 0 0 1-1.7-1l-1.7.6-1.4-2.4 1.4-1.1a8 8 0 0 1 0-2l-1.4-1.1 1.4-2.4 1.7.6a8 8 0 0 1 1.7-1l.3-1.8h2.8l.3 1.8a8 8 0 0 1 1.7 1l1.7-.6 1.4 2.4-1.4 1.1a8 8 0 0 1 0 2z" transform="translate(-1 -1)"/></svg>',
    cloud: '<svg viewBox="0 0 24 24"><path d="M6 18h12a4 4 0 0 0 .4-8 6.5 6.5 0 0 0-12.6 1.6A3.2 3.2 0 0 0 6 18Z"/></svg>',
    plus: '<svg viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></svg>',
    user: '<svg viewBox="0 0 24 24"><circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/></svg>',
    shield: '<svg viewBox="0 0 24 24"><path d="M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11Z"/><path d="m9 12 2 2 4-4"/></svg>',
    'mouse-pointer': '<svg viewBox="0 0 24 24"><path d="m5 3 14 10-7 1-3 7z"/></svg>',
    leaf: '<svg viewBox="0 0 24 24"><path d="M20 4c-8 0-14 3-14 10a6 6 0 0 0 6 6c7 0 8-8 8-16Z"/><path d="M4 21c3-5 7-8 12-11"/></svg>',
    lock: '<svg viewBox="0 0 24 24"><rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg>',
    bell: '<svg viewBox="0 0 24 24"><path d="M18 9a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/></svg>',
    info: '<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M12 11v5m0-8h.01"/></svg>'
  };

  function loadData() {
    try {
      const parsed = JSON.parse(localStorage.getItem(STORE_KEY) || '{}');
      return {
        name: typeof parsed.name === 'string' && parsed.name.trim() ? parsed.name.slice(0, 24) : DEFAULTS.name,
        notifications: parsed.notifications !== false,
        pcs: Array.isArray(parsed.pcs) ? parsed.pcs.filter(p => p && typeof p.id === 'string' && typeof p.name === 'string' && ['linux', 'linux-xfce-arm64'].includes(p.os)).slice(0, 1) : []
      };
    } catch (_) {
      return { ...DEFAULTS, pcs: [] };
    }
  }

  function persist() {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(data));
      return true;
    } catch (_) {
      showToast('Não foi possível salvar. Verifique o espaço disponível no dispositivo.');
      return false;
    }
  }

  function escapeHTML(value) {
    return String(value).replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
  }

  function initials(name) {
    const clean = String(name || 'N').trim();
    return clean ? clean.charAt(0).toUpperCase() : 'N';
  }

  function renderIcons() {
    document.querySelectorAll('[data-icon]').forEach(node => {
      const key = node.getAttribute('data-icon');
      if (icons[key]) node.innerHTML = icons[key];
    });
  }

  function renderVisuals() {
    const assets = window.NEVOZ_VISUALS || {};
    document.querySelectorAll('[data-nevoz-visual]').forEach(node => {
      const key = node.getAttribute('data-nevoz-visual');
      if (typeof assets[key] === 'string' && assets[key].startsWith('data:image/')) node.src = assets[key];
    });
  }

  function renderProfile() {
    const name = data.name || DEFAULTS.name;
    ['welcomeName', 'sideName', 'topName', 'profileDisplayName'].forEach(id => {
      const node = document.getElementById(id);
      if (node) node.textContent = name;
    });
    ['sideAvatar', 'topAvatar', 'profileAvatar', 'homeAvatar'].forEach(id => {
      const node = document.getElementById(id);
      if (node) node.textContent = initials(name);
    });
    const input = document.getElementById('displayName');
    if (input && document.activeElement !== input) input.value = name;
    const toggle = document.getElementById('notificationsToggle');
    if (toggle) toggle.checked = data.notifications;
  }

  function renderPcs() {
    const list = document.getElementById('pcsList');
    const empty = document.getElementById('emptyPcs');
    const count = document.getElementById('navPcCount');
    if (!list || !empty) return;
    if (count) count.textContent = String(data.pcs.length);
    if (data.pcs.length === 0) {
      list.innerHTML = '';
      list.style.display = 'none';
      empty.style.display = 'flex';
      return;
    }
    empty.style.display = 'none';
    list.style.display = 'grid';
    list.innerHTML = data.pcs.map(pc => `
      <article class="pc-card" data-pc-id="${escapeHTML(pc.id)}">
        <div class="pc-art"><svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8m-4-4v4"/></svg></div>
        <div class="pc-card-main"><b>${escapeHTML(pc.name)}</b><small>Arch Linux ARM64 + XFCE · Executado neste celular</small><span class="pc-card-status"><i></i> DESKTOP LOCAL</span></div>
        <div class="pc-card-actions"><button class="pc-action" data-action="open-local-pc" data-id="${escapeHTML(pc.id)}">Abrir Linux</button><button class="pc-action delete" data-action="delete-pc" data-id="${escapeHTML(pc.id)}" aria-label="Excluir ${escapeHTML(pc.name)}">Excluir</button></div>
      </article>`).join('');
  }

  function go(page) {
    const known = ['home', 'pcs', 'create', 'connection', 'discover', 'profile'];
    if (!known.includes(page)) return;
    activePage = page;
    document.body.classList.toggle('home-console', page === 'home');
    document.querySelectorAll('.console-nav-item').forEach(node => node.classList.toggle('active', node.dataset.page === page));
    document.querySelectorAll('.page').forEach(node => node.classList.toggle('active', node.id === `page-${page}`));
    document.querySelectorAll('.nav-item').forEach(node => node.classList.toggle('active', node.dataset.page === page || (page === 'create' && node.dataset.page === 'pcs') || (page === 'connection' && node.dataset.page === 'pcs')));
    const labels = { home: 'Início', pcs: 'Meus PCs', create: 'Criar PC', connection: 'PC local', discover: 'Descobrir', profile: 'Perfil' };
    const crumb = document.getElementById('crumb');
    if (crumb) crumb.textContent = labels[page] || 'Início';
    if (page === 'pcs') renderPcs();
    if (page === 'profile') renderProfile();
    if (page === 'create') {
      const nameInput = document.getElementById('pcName');
      if (nameInput && !nameInput.value.trim()) nameInput.value = 'Meu NEVOZ Linux';
    }
    const scroller = document.querySelector('.page-scroll');
    if (scroller) scroller.scrollTop = 0;
  }

  function showToast(message) {
    const node = document.getElementById('toast');
    if (!node) return;
    node.textContent = message;
    node.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => node.classList.remove('show'), 2700);
  }

  function createPc() {
    if (selectedOS !== 'linux') {
      showToast('No momento, apenas NEVOZ Linux XFCE ARM64 está disponível.');
      return;
    }
    const input = document.getElementById('pcName');
    const name = (input?.value || '').trim().slice(0, 24);
    if (!name) {
      showToast('Digite um nome para seu ambiente.');
      input?.focus();
      return;
    }
    if (data.pcs.length >= 1) {
      showToast('Este aparelho possui um ambiente Linux local. Abra o PC existente em Meus PCs.');
      return;
    }
    const pc = { id: `pc-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`, name, os: 'linux-xfce-arm64', createdAt: new Date().toISOString() };
    data.pcs.unshift(pc);
    if (!persist()) {
      data.pcs.shift();
      return;
    }
    renderPcs();
    openLocalPc(pc.id);
  }

  function deletePc(id) {
    const pc = data.pcs.find(item => item.id === id);
    if (!pc) return;
    if (!window.confirm(`Remover o perfil "${pc.name}" da lista? O sistema Linux instalado e os arquivos dele continuarão no armazenamento do aplicativo.`)) return;
    data.pcs = data.pcs.filter(item => item.id !== id);
    persist();
    renderPcs();
    showToast('Perfil removido. O Linux instalado continua no aparelho.');
  }

  function saveProfile() {
    const input = document.getElementById('displayName');
    const name = (input?.value || '').trim().slice(0, 24);
    if (!name) {
      showToast('Digite um nome antes de salvar.');
      input?.focus();
      return;
    }
    data.name = name;
    persist();
    renderProfile();
    showToast('Perfil atualizado neste dispositivo.');
  }

  function getNativeDeviceInfo() {
    try {
      if (!window.NevozBridge || typeof window.NevozBridge.getDeviceInfo !== 'function') return null;
      return JSON.parse(window.NevozBridge.getDeviceInfo());
    } catch (_) {
      return null;
    }
  }

  function launchNativeDesktop() {
    if (!window.NevozBridge || typeof window.NevozBridge.launchDesktop !== 'function') {
      showToast('O desktop Linux só pode ser aberto dentro do aplicativo Android NEVOZ.');
      return;
    }
    const device = getNativeDeviceInfo();
    if (!device || !device.supported) {
      showToast('Este aparelho não é compatível. O NEVOZ precisa de Android 7+ e processador ARM64.');
      return;
    }
    if (!device.runtimeInstalled && Number(device.freeStorageMb || 0) < 4096) {
      showToast('A primeira instalação precisa de pelo menos 4 GB livres no armazenamento interno.');
      return;
    }
    try {
      const result = JSON.parse(window.NevozBridge.launchDesktop());
      if (!result.ok) {
        showToast(result.message || 'Não foi possível iniciar o desktop Linux.');
        return;
      }
      showToast(device.runtimeInstalled
        ? 'Abrindo seu desktop Linux XFCE…'
        : 'Primeiro uso: o NEVOZ vai baixar e preparar o Linux. Mantenha a internet ligada.');
    } catch (_) {
      showToast('Não foi possível chamar o motor Linux neste momento.');
    }
  }

  function openLocalPc(id) {
    const pc = data.pcs.find(item => item.id === id) || data.pcs[0];
    if (!pc) {
      showToast('Crie um perfil antes de abrir o desktop Linux.');
      return;
    }
    const name = document.getElementById('activePcName');
    if (name) name.textContent = pc.name;
    go('connection');
    launchNativeDesktop();
  }

  function clearData() {
    if (!window.confirm('Apagar todas as configurações e o perfil salvos neste dispositivo?')) return;
    data = { ...DEFAULTS, pcs: [] };
    persist();
    renderProfile();
    renderPcs();
    go('home');
    showToast('Dados locais removidos.');
  }

  function handleAction(button) {
    const action = button.dataset.action;
    switch (action) {
      case 'go': go(button.dataset.page); break;
      case 'create-pc': createPc(); break;
      case 'delete-pc': deletePc(button.dataset.id); break;
      case 'open-local-pc': openLocalPc(button.dataset.id); break;
      case 'start-desktop': launchNativeDesktop(); break;
      case 'open-linux':
        if (data.pcs.length) openLocalPc(data.pcs[0].id);
        else go('create');
        break;
      case 'coming-soon':
        showToast(`${button.dataset.system || 'Este sistema'} ainda está em preparação. O ambiente disponível agora é Arch Linux ARM64 + XFCE.`);
        break;
      case 'save-profile': saveProfile(); break;
      case 'clear-data': clearData(); break;
      case 'dismiss-notice': button.closest('.notice-bar')?.remove(); break;
      case 'preview-refresh': launchNativeDesktop(); break;
      case 'select-os':
        if (button.dataset.os === 'linux') {
          selectedOS = 'linux';
          document.querySelectorAll('.os-option[data-os]').forEach(option => {
            option.classList.toggle('selected', option.dataset.os === selectedOS);
            option.setAttribute('aria-pressed', String(option.dataset.os === selectedOS));
          });
        }
        break;
      default: break;
    }
  }

  document.addEventListener('click', event => {
    const button = event.target.closest('[data-action]');
    if (button && !button.disabled) handleAction(button);
  });

  document.getElementById('notificationsToggle')?.addEventListener('change', event => {
    data.notifications = Boolean(event.target.checked);
    persist();
    showToast(data.notifications ? 'Notificações do aplicativo ativadas.' : 'Notificações do aplicativo desativadas.');
  });

  document.getElementById('displayName')?.addEventListener('keydown', event => {
    if (event.key === 'Enter') saveProfile();
  });

  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) renderProfile();
  });

  function updateClock() {
    const clock = document.getElementById('desktopClock');
    if (!clock) return;
    const now = new Date();
    clock.textContent = now.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
  }

  document.body.classList.toggle('home-console', activePage === 'home');
  renderVisuals();
  renderIcons();
  renderProfile();
  renderPcs();
  const nativeDevice = getNativeDeviceInfo();
  const deviceInfoLine = document.getElementById('deviceInfoLine');
  if (deviceInfoLine) {
    deviceInfoLine.textContent = nativeDevice && nativeDevice.supported
      ? `Dispositivo ARM64 detectado · ${Math.round(nativeDevice.totalRamMb / 1024)} GB RAM · ${Math.max(0, Math.round(nativeDevice.freeStorageMb / 1024))} GB livres`
      : 'Compatibilidade verificada quando o NEVOZ for aberto em um Android ARM64';
  }
  updateClock();
  setInterval(updateClock, 30000);

  // Em navegadores compatíveis, tenta manter a interface NEVOZ em paisagem após interação.
  document.addEventListener('click', () => {
    try {
      if (screen.orientation && screen.orientation.lock && screen.orientation.type.startsWith('portrait')) {
        screen.orientation.lock('landscape').catch(() => {});
      }
    } catch (_) { /* A orientação já é travada pelo Android no APK. */ }
  }, { once: true });
})();

// Console home visual mode is initialized before the first render.
