import 'dart:async';
import 'dart:ui' show ImageFilter;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'nevoz_bridge.dart';

void main() => runApp(const NevozApp());

const Color _ink = Color(0xFF07041A);
const Color _violet = Color(0xFF8B5CF6);
const Color _pink = Color(0xFFF472B6);
const Color _cyan = Color(0xFF22D3EE);
const Color _text = Color(0xFFF7F5FF);
const Color _muted = Color(0xFFB9B1DC);
const Color _mint = Color(0xFF5EEAD4);

class NevozApp extends StatelessWidget {
  const NevozApp({super.key});

  @override
  Widget build(BuildContext context) {
    final base = ThemeData(
      brightness: Brightness.dark,
      useMaterial3: true,
      scaffoldBackgroundColor: _ink,
      colorScheme: ColorScheme.fromSeed(
        seedColor: _violet,
        brightness: Brightness.dark,
        surface: const Color(0xFF120A2E),
      ),
      fontFamily: 'Roboto',
    );

    return MaterialApp(
      title: 'NEVOZ',
      debugShowCheckedModeBanner: false,
      theme: base.copyWith(
        textTheme: base.textTheme.apply(bodyColor: _text, displayColor: _text),
      ),
      home: const NevozHome(),
    );
  }
}

enum _Page { home, diagnostics }

class _SystemInfo {
  const _SystemInfo({
    required this.id,
    required this.name,
    required this.subtitle,
    required this.tagline,
    required this.art,
    required this.mark,
    required this.accent,
    required this.kind,
  });

  final String id;
  final String name;
  final String subtitle;
  final String tagline;
  final String art;
  final String mark;
  final Color accent;
  final String kind;
}

const List<_SystemInfo> _systems = <_SystemInfo>[
  _SystemInfo(
    id: 'windows',
    name: 'Windows 10',
    subtitle: 'PC virtual completo',
    tagline:
        'ISO oficial da Microsoft rodando em um QEMU local, em tela cheia, '
        'com instalação de programas de verdade.',
    art: 'assets/art/card-windows.jpg',
    mark: 'assets/art/mark-windows.png',
    accent: Color(0xFF4DA3FF),
    kind: 'WINDOWS',
  ),
  _SystemInfo(
    id: 'arch',
    name: 'Arch Linux',
    subtitle: 'Rolling release · XFCE',
    tagline: 'Sempre atualizado, com área de trabalho XFCE e Firefox prontos.',
    art: 'assets/art/card-arch.jpg',
    mark: 'assets/art/mark-arch.png',
    accent: Color(0xFF38BDF8),
    kind: 'LINUX',
  ),
  _SystemInfo(
    id: 'debian',
    name: 'Debian 13',
    subtitle: 'Estável · XFCE',
    tagline: 'A base mais estável, com XFCE e Firefox ESR para o dia a dia.',
    art: 'assets/art/card-debian.jpg',
    mark: 'assets/art/mark-debian.png',
    accent: Color(0xFFFB7185),
    kind: 'LINUX',
  ),
  _SystemInfo(
    id: 'mint',
    name: 'Linux Mint',
    subtitle: 'XFCE · base Debian 13',
    tagline:
        'Visual do Linux Mint sobre o Debian 13, com tema Arc, ícones Papirus '
        'e menu clássico.',
    art: 'assets/art/card-mint.jpg',
    mark: 'assets/art/mark-mint.png',
    accent: Color(0xFF86EFAC),
    kind: 'LINUX',
  ),
];

class NevozHome extends StatefulWidget {
  const NevozHome({super.key});

  @override
  State<NevozHome> createState() => _NevozHomeState();
}

class _NevozHomeState extends State<NevozHome> with WidgetsBindingObserver {
  _Page _page = _Page.home;
  String _selected = 'arch';
  String _logTarget = 'arch';
  Map<String, dynamic> _status = <String, dynamic>{};
  String _logs = '';
  bool _loadingStatus = true;
  bool _loadingLogs = false;
  bool _starting = false;

  _SystemInfo get _selectedSystem =>
      _systems.firstWhere((system) => system.id == _selected);

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    unawaited(_refreshStatus());
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      unawaited(_refreshStatus());
      if (_page == _Page.diagnostics) unawaited(_loadLogs());
    }
  }

  Future<void> _refreshStatus() async {
    final status = await NevozBridge.getStatus();
    if (!mounted) return;
    setState(() {
      _status = status;
      _loadingStatus = false;
    });
  }

  Future<void> _start(String id) async {
    if (_starting) return;
    setState(() {
      _selected = id;
      _starting = true;
    });
    try {
      if (id == 'windows') {
        await NevozBridge.startWindows();
      } else {
        await NevozBridge.startLinux(id);
      }
    } on PlatformException catch (error) {
      _toast(error.message ?? 'Não foi possível iniciar o ambiente.');
    } catch (error) {
      _toast('Falha ao iniciar: $error');
    } finally {
      if (mounted) setState(() => _starting = false);
    }
  }

  Future<void> _loadLogs() async {
    setState(() => _loadingLogs = true);
    final logs = await NevozBridge.getInstallerLogs(_logTarget);
    if (!mounted) return;
    setState(() {
      _logs = logs;
      _loadingLogs = false;
    });
  }

  void _toast(String value) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(value),
        behavior: SnackBarBehavior.floating,
        backgroundColor: const Color(0xFF1E1250),
      ),
    );
  }

  bool _isInstalled(String id) {
    if (id == 'windows') return _status['windowsInstalled'] == true;
    return _status['${id}Installed'] == true;
  }

  bool _hasRootfs(String id) {
    if (id == 'windows') return _status['windowsDiskExists'] == true;
    return _status['${id}RootfsExists'] == true;
  }

  String _systemState(String id) {
    if (_isInstalled(id)) return 'INSTALADO';
    if (_hasRootfs(id)) return 'CONTINUAR';
    return id == 'windows' ? 'CONFIGURAR' : 'DISPONÍVEL';
  }

  String _actionLabel(String id) {
    if (_isInstalled(id)) return 'ABRIR';
    if (_hasRootfs(id)) return 'CONTINUAR';
    return id == 'windows' ? 'CONFIGURAR' : 'INSTALAR';
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          Image.asset(
            'assets/art/app-bg.jpg',
            fit: BoxFit.cover,
            cacheWidth: 1280,
            errorBuilder: (_, __, ___) => const ColoredBox(color: _ink),
          ),
          const _GlowOrb(alignment: Alignment(-0.9, -0.8), color: _violet),
          const _GlowOrb(alignment: Alignment(0.95, 0.9), color: _pink),
          SafeArea(
            child: LayoutBuilder(
              builder: (context, constraints) {
                final compact = constraints.maxHeight < 420;
                return Padding(
                  padding: EdgeInsets.fromLTRB(
                    compact ? 14 : 28,
                    compact ? 8 : 14,
                    compact ? 14 : 28,
                    compact ? 6 : 12,
                  ),
                  child: Column(
                    children: <Widget>[
                      _buildHeader(compact),
                      SizedBox(height: compact ? 8 : 14),
                      Expanded(
                        child: AnimatedSwitcher(
                          duration: const Duration(milliseconds: 260),
                          child: _page == _Page.home
                              ? _buildHome(compact)
                              : _buildDiagnostics(compact),
                        ),
                      ),
                      _buildFooter(compact),
                    ],
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildHeader(bool compact) {
    final available = _status['availableBytes'];
    String storage = 'Armazenamento local';
    if (available is num && available > 0) {
      storage = '${(available / (1024 * 1024 * 1024)).toStringAsFixed(1)} GB livres';
    }
    return SizedBox(
      height: compact ? 38 : 46,
      child: Row(
        children: <Widget>[
          Image.asset(
            'assets/nevoz-brand-logo.png',
            key: const ValueKey<String>('nevoz-brand-logo'),
            semanticLabel: 'NEVOZ',
            height: compact ? 30 : 38,
            cacheHeight: 160,
            fit: BoxFit.contain,
            errorBuilder: (_, __, ___) => Image.asset(
              'assets/nevoz-icon.png',
              height: compact ? 28 : 36,
              fit: BoxFit.contain,
            ),
          ),
          SizedBox(width: compact ? 14 : 22),
          _NavPill(
            label: 'Início',
            icon: Icons.grid_view_rounded,
            active: _page == _Page.home,
            compact: compact,
            onTap: () => setState(() => _page = _Page.home),
          ),
          const SizedBox(width: 8),
          _NavPill(
            label: 'Diagnóstico',
            icon: Icons.monitor_heart_outlined,
            active: _page == _Page.diagnostics,
            compact: compact,
            onTap: () {
              setState(() => _page = _Page.diagnostics);
              unawaited(_loadLogs());
            },
          ),
          const Spacer(),
          _Glass(
            radius: 30,
            blur: true,
            padding: EdgeInsets.symmetric(
              horizontal: compact ? 10 : 14,
              vertical: compact ? 6 : 8,
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                if (_loadingStatus)
                  const SizedBox(
                    width: 10,
                    height: 10,
                    child: CircularProgressIndicator(strokeWidth: 1.6),
                  )
                else
                  const Icon(Icons.circle, size: 8, color: _mint),
                const SizedBox(width: 7),
                Text(
                  storage,
                  style: TextStyle(
                    color: _muted,
                    fontSize: compact ? 10 : 11.5,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ],
            ),
          ),
          IconButton(
            tooltip: 'Atualizar estado',
            onPressed: _refreshStatus,
            icon: const Icon(Icons.sync_rounded, size: 20, color: _muted),
          ),
        ],
      ),
    );
  }

  Widget _buildHome(bool compact) {
    return Row(
      key: const ValueKey<String>('nevoz-home'),
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        Expanded(flex: 11, child: _buildHero(compact)),
        SizedBox(width: compact ? 12 : 18),
        Expanded(flex: 10, child: _buildGrid(compact)),
      ],
    );
  }

  Widget _buildHero(bool compact) {
    final system = _selectedSystem;
    final state = _systemState(system.id);
    final radius = BorderRadius.circular(compact ? 24 : 30);
    return ClipRRect(
      borderRadius: radius,
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          AnimatedSwitcher(
            duration: const Duration(milliseconds: 420),
            child: Image.asset(
              system.art,
              key: ValueKey<String>('hero-${system.id}'),
              fit: BoxFit.cover,
              width: double.infinity,
              height: double.infinity,
              cacheWidth: 1000,
            ),
          ),
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.centerLeft,
                end: Alignment.centerRight,
                colors: <Color>[
                  Color(0xE607041A),
                  Color(0x6607041A),
                  Color(0x0007041A),
                ],
              ),
            ),
          ),
          Positioned.fill(
            child: IgnorePointer(
              child: DecoratedBox(
                decoration: BoxDecoration(
                  borderRadius: radius,
                  border: Border.all(
                    color: Colors.white.withValues(alpha: 0.22),
                  ),
                ),
              ),
            ),
          ),
          Positioned(
            right: compact ? 16 : 28,
            bottom: compact ? 16 : 28,
            child: _MarkBadge(
              system: system,
              size: compact ? 74 : 104,
            ),
          ),
          LayoutBuilder(
            builder: (context, box) {
              final showTagline = box.maxHeight > 215;
              return Padding(
                padding: EdgeInsets.all(compact ? 16 : 26),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Row(
                      children: <Widget>[
                        _Chip(label: system.kind, color: system.accent),
                        const SizedBox(width: 8),
                        _Chip(label: state, color: Colors.white, filled: true),
                      ],
                    ),
                    const Spacer(),
                    FittedBox(
                      fit: BoxFit.scaleDown,
                      alignment: Alignment.centerLeft,
                      child: Text(
                        system.name,
                        style: TextStyle(
                          fontSize: compact ? 30 : 40,
                          fontWeight: FontWeight.w800,
                          height: 1.02,
                          letterSpacing: -0.6,
                        ),
                      ),
                    ),
                    const SizedBox(height: 4),
                    Text(
                      system.subtitle,
                      style: TextStyle(
                        fontSize: compact ? 12.5 : 15,
                        fontWeight: FontWeight.w600,
                        color: _text.withValues(alpha: 0.88),
                      ),
                    ),
                    if (showTagline) ...<Widget>[
                      const SizedBox(height: 8),
                      ConstrainedBox(
                        constraints: const BoxConstraints(maxWidth: 340),
                        child: Text(
                          system.tagline,
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(
                            fontSize: compact ? 11.5 : 13,
                            color: _muted,
                            height: 1.35,
                          ),
                        ),
                      ),
                    ],
                    SizedBox(height: compact ? 12 : 18),
                    _PrimaryButton(
                      label: _actionLabel(system.id),
                      busy: _starting,
                      compact: compact,
                      onTap: () => _start(system.id),
                    ),
                  ],
                ),
              );
            },
          ),
        ],
      ),
    );
  }

  Widget _buildGrid(bool compact) {
    final gap = compact ? 10.0 : 14.0;
    Widget card(int index) {
      final system = _systems[index];
      return _SystemCard(
        system: system,
        selected: system.id == _selected,
        state: _systemState(system.id),
        compact: compact,
        delay: index * 70,
        onTap: () => setState(() => _selected = system.id),
        onStart: () => _start(system.id),
      );
    }

    Widget row(int a, int b) => Expanded(
          child: Row(
            children: <Widget>[
              Expanded(child: card(a)),
              SizedBox(width: gap),
              Expanded(child: card(b)),
            ],
          ),
        );

    return Column(
      key: const ValueKey<String>('nevoz-library'),
      children: <Widget>[
        row(0, 1),
        SizedBox(height: gap),
        row(2, 3),
      ],
    );
  }

  Widget _buildDiagnostics(bool compact) {
    return _Glass(
      key: const ValueKey<String>('nevoz-diagnostics'),
      radius: 28,
      strength: 0.7,
      padding: EdgeInsets.all(compact ? 14 : 22),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Row(
            children: <Widget>[
              const Icon(Icons.monitor_heart_outlined, color: _cyan),
              const SizedBox(width: 10),
              Text(
                'Diagnóstico de instalação',
                style: TextStyle(
                  fontSize: compact ? 14 : 18,
                  fontWeight: FontWeight.w800,
                ),
              ),
              const Spacer(),
              IconButton(
                tooltip: 'Atualizar logs',
                onPressed: _loadingLogs ? null : _loadLogs,
                icon: const Icon(Icons.refresh_rounded),
              ),
              IconButton(
                tooltip: 'Compartilhar diagnóstico',
                onPressed: () => NevozBridge.shareInstallerLogs(_logTarget),
                icon: const Icon(Icons.share_outlined),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Wrap(
            spacing: 8,
            children: <Widget>[
              for (final system in _systems.where((s) => s.id != 'windows'))
                ChoiceChip(
                  label: Text(system.name),
                  selected: _logTarget == system.id,
                  onSelected: (_) {
                    setState(() => _logTarget = system.id);
                    unawaited(_loadLogs());
                  },
                ),
            ],
          ),
          const SizedBox(height: 10),
          Expanded(
            child: Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: const Color(0xCC050213),
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: Colors.white12),
              ),
              child: _loadingLogs
                  ? const Center(child: CircularProgressIndicator())
                  : SingleChildScrollView(
                      child: SelectableText(
                        _logs.isEmpty
                            ? 'Nenhum registro de instalação foi encontrado ainda.\n\n'
                                'Quando uma instalação Linux começar, o NEVOZ salvará o '
                                'processo e os erros originais nesta área.'
                            : _logs,
                        style: const TextStyle(
                          color: Color(0xFFD8D0FF),
                          fontFamily: 'monospace',
                          fontSize: 11,
                          height: 1.45,
                        ),
                      ),
                    ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildFooter(bool compact) {
    final installed = _systems.where((s) => _isInstalled(s.id)).length;
    final base = TextStyle(
      color: _muted.withValues(alpha: 0.8),
      fontSize: compact ? 9.5 : 11,
      fontWeight: FontWeight.w600,
      letterSpacing: 0.4,
    );
    return Padding(
      padding: EdgeInsets.only(top: compact ? 4 : 10),
      child: Row(
        children: <Widget>[
          Flexible(
            child: Text(
              'NEVOZ  ·  $installed de ${_systems.length} ambientes instalados',
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: base,
            ),
          ),
          const SizedBox(width: 16),
          Flexible(
            child: Text(
              'Mantenha o NEVOZ aberto durante instalações',
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              textAlign: TextAlign.end,
              style: base.copyWith(
                color: _muted.withValues(alpha: 0.6),
                fontWeight: FontWeight.w400,
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _GlowOrb extends StatelessWidget {
  const _GlowOrb({required this.alignment, required this.color});

  final Alignment alignment;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return IgnorePointer(
      child: Align(
        alignment: alignment,
        child: Container(
          width: 360,
          height: 360,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            gradient: RadialGradient(
              colors: <Color>[
                color.withValues(alpha: 0.28),
                color.withValues(alpha: 0.0),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Frosted-glass surface: translucent gradient fill, bright rim, optional blur.
class _Glass extends StatelessWidget {
  const _Glass({
    super.key,
    required this.child,
    this.radius = 22,
    this.padding = EdgeInsets.zero,
    this.blur = false,
    this.strength = 1,
  });

  final Widget child;
  final double radius;
  final EdgeInsets padding;
  final bool blur;
  final double strength;

  @override
  Widget build(BuildContext context) {
    final borderRadius = BorderRadius.circular(radius);
    final surface = Container(
      padding: padding,
      decoration: BoxDecoration(
        borderRadius: borderRadius,
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[
            Colors.white.withValues(alpha: 0.16 * strength),
            Colors.white.withValues(alpha: 0.05 * strength),
          ],
        ),
        border: Border.all(color: Colors.white.withValues(alpha: 0.18)),
      ),
      child: child,
    );
    if (!blur) return surface;
    return ClipRRect(
      borderRadius: borderRadius,
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: 18, sigmaY: 18),
        child: surface,
      ),
    );
  }
}

class _NavPill extends StatelessWidget {
  const _NavPill({
    required this.label,
    required this.icon,
    required this.active,
    required this.compact,
    required this.onTap,
  });

  final String label;
  final IconData icon;
  final bool active;
  final bool compact;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        borderRadius: BorderRadius.circular(30),
        onTap: onTap,
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          padding: EdgeInsets.symmetric(
            horizontal: compact ? 12 : 16,
            vertical: compact ? 7 : 9,
          ),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(30),
            gradient: active
                ? LinearGradient(
                    colors: <Color>[
                      _violet.withValues(alpha: 0.55),
                      _pink.withValues(alpha: 0.35),
                    ],
                  )
                : null,
            color: active ? null : Colors.white.withValues(alpha: 0.06),
            border: Border.all(
              color: Colors.white.withValues(alpha: active ? 0.38 : 0.12),
            ),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              Icon(icon, size: compact ? 15 : 17, color: _text),
              const SizedBox(width: 7),
              Text(
                label,
                style: TextStyle(
                  fontSize: compact ? 11.5 : 13,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Chip extends StatelessWidget {
  const _Chip({required this.label, required this.color, this.filled = false});

  final String label;
  final Color color;
  final bool filled;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(20),
        color: filled
            ? Colors.white.withValues(alpha: 0.16)
            : color.withValues(alpha: 0.18),
        border: Border.all(color: color.withValues(alpha: filled ? 0.35 : 0.7)),
      ),
      child: Text(
        label,
        style: TextStyle(
          color: filled ? _text : color,
          fontSize: 10,
          fontWeight: FontWeight.w800,
          letterSpacing: 0.9,
        ),
      ),
    );
  }
}

class _MarkBadge extends StatelessWidget {
  const _MarkBadge({required this.system, required this.size});

  final _SystemInfo system;
  final double size;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      padding: EdgeInsets.all(size * 0.24),
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[
            Colors.white.withValues(alpha: 0.26),
            Colors.white.withValues(alpha: 0.06),
          ],
        ),
        border: Border.all(color: Colors.white.withValues(alpha: 0.35)),
        boxShadow: <BoxShadow>[
          BoxShadow(
            color: system.accent.withValues(alpha: 0.55),
            blurRadius: 34,
          ),
        ],
      ),
      child: Image.asset(
        system.mark,
        fit: BoxFit.contain,
        cacheWidth: 256,
        errorBuilder: (_, __, ___) => const SizedBox.shrink(),
      ),
    );
  }
}

class _PrimaryButton extends StatelessWidget {
  const _PrimaryButton({
    required this.label,
    required this.busy,
    required this.compact,
    required this.onTap,
  });

  final String label;
  final bool busy;
  final bool compact;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.transparent,
      child: InkWell(
        borderRadius: BorderRadius.circular(40),
        onTap: busy ? null : onTap,
        child: Ink(
          padding: EdgeInsets.symmetric(
            horizontal: compact ? 20 : 26,
            vertical: compact ? 10 : 13,
          ),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(40),
            gradient: const LinearGradient(colors: <Color>[_violet, _pink]),
            boxShadow: <BoxShadow>[
              BoxShadow(
                color: _violet.withValues(alpha: 0.55),
                blurRadius: 24,
                offset: const Offset(0, 8),
              ),
            ],
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              if (busy)
                const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: Colors.white,
                  ),
                )
              else
                const Icon(Icons.play_arrow_rounded, size: 20),
              const SizedBox(width: 8),
              Text(
                label,
                style: TextStyle(
                  fontSize: compact ? 12.5 : 14,
                  fontWeight: FontWeight.w800,
                  letterSpacing: 0.8,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _SystemCard extends StatelessWidget {
  const _SystemCard({
    required this.system,
    required this.selected,
    required this.state,
    required this.compact,
    required this.delay,
    required this.onTap,
    required this.onStart,
  });

  final _SystemInfo system;
  final bool selected;
  final String state;
  final bool compact;
  final int delay;
  final VoidCallback onTap;
  final VoidCallback onStart;

  @override
  Widget build(BuildContext context) {
    final radius = BorderRadius.circular(compact ? 20 : 26);
    return TweenAnimationBuilder<double>(
      tween: Tween<double>(begin: 0, end: 1),
      duration: Duration(milliseconds: 450 + delay),
      curve: Curves.easeOutCubic,
      builder: (context, value, child) => Opacity(
        opacity: value,
        child: Transform.translate(
          offset: Offset(0, (1 - value) * 18),
          child: child,
        ),
      ),
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 220),
        decoration: BoxDecoration(
          borderRadius: radius,
          border: Border.all(
            color: selected
                ? system.accent
                : Colors.white.withValues(alpha: 0.16),
            width: selected ? 2 : 1,
          ),
          boxShadow: selected
              ? <BoxShadow>[
                  BoxShadow(
                    color: system.accent.withValues(alpha: 0.45),
                    blurRadius: 26,
                  ),
                ]
              : const <BoxShadow>[],
        ),
        child: ClipRRect(
          borderRadius: radius,
          child: Stack(
            fit: StackFit.expand,
            children: <Widget>[
              Image.asset(
                system.art,
                fit: BoxFit.cover,
                cacheWidth: 600,
              ),
              const DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: <Color>[Color(0x0007041A), Color(0xCC07041A)],
                  ),
                ),
              ),
              Positioned.fill(
                child: Material(
                  color: Colors.transparent,
                  child: InkWell(onTap: onTap),
                ),
              ),
              Padding(
                padding: EdgeInsets.all(compact ? 11 : 15),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Row(
                      children: <Widget>[
                        _MarkBadge(
                          system: system,
                          size: compact ? 34 : 44,
                        ),
                        const Spacer(),
                        Material(
                          color: Colors.white.withValues(alpha: 0.18),
                          shape: const CircleBorder(),
                          child: InkWell(
                            customBorder: const CircleBorder(),
                            onTap: onStart,
                            child: Padding(
                              padding: EdgeInsets.all(compact ? 6 : 8),
                              child: Icon(
                                Icons.play_arrow_rounded,
                                size: compact ? 18 : 22,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                    const Spacer(),
                    FittedBox(
                      fit: BoxFit.scaleDown,
                      alignment: Alignment.centerLeft,
                      child: Text(
                        system.name,
                        style: TextStyle(
                          fontSize: compact ? 16 : 20,
                          fontWeight: FontWeight.w800,
                          letterSpacing: -0.2,
                        ),
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      state,
                      style: TextStyle(
                        fontSize: compact ? 9.5 : 11,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1,
                        color: system.accent,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
