import 'dart:async';

import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

import 'nevoz_bridge.dart';

void main() => runApp(const NevozApp());

const Color _bg = Color(0xFF07111F);
const Color _panel = Color(0xFF101F32);
const Color _panel2 = Color(0xFF142943);
const Color _blue = Color(0xFF42AFFF);
const Color _cyan = Color(0xFF75E5F4);
const Color _muted = Color(0xFF9DB2C9);
const Color _green = Color(0xFF6DE0B2);

class NevozApp extends StatelessWidget {
  const NevozApp({super.key});

  @override
  Widget build(BuildContext context) {
    final base = ThemeData(
      brightness: Brightness.dark,
      useMaterial3: true,
      scaffoldBackgroundColor: _bg,
      colorScheme: ColorScheme.fromSeed(
        seedColor: _blue,
        brightness: Brightness.dark,
        surface: _panel,
      ),
      fontFamily: 'Roboto',
    );

    return MaterialApp(
      title: 'NEVOZ',
      debugShowCheckedModeBanner: false,
      theme: base.copyWith(
        textTheme: base.textTheme.apply(
          bodyColor: const Color(0xFFF4F8FF),
          displayColor: const Color(0xFFF4F8FF),
        ),
      ),
      home: const NevozBootScreen(),
    );
  }
}


class NevozBootScreen extends StatefulWidget {
  const NevozBootScreen({super.key});

  @override
  State<NevozBootScreen> createState() => _NevozBootScreenState();
}

class _NevozBootScreenState extends State<NevozBootScreen>
    with TickerProviderStateMixin {
  late final AnimationController _intro;
  late final AnimationController _pulse;
  late final Animation<double> _fade;
  late final Animation<double> _scale;
  Timer? _openTimer;
  bool _opened = false;

  @override
  void initState() {
    super.initState();
    _intro = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1750),
    );
    _pulse = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2100),
    )..repeat(reverse: true);
    _fade = CurvedAnimation(parent: _intro, curve: Curves.easeOutCubic);
    _scale = Tween<double>(begin: .88, end: 1).animate(
      CurvedAnimation(parent: _intro, curve: Curves.easeOutBack),
    );
    _intro.forward();
    _openTimer = Timer(const Duration(milliseconds: 2250), _openHome);
  }

  void _openHome() {
    if (!mounted || _opened) return;
    _opened = true;
    Navigator.of(context).pushReplacement(
      PageRouteBuilder<void>(
        pageBuilder: (_, __, ___) => const NevozHome(),
        transitionDuration: const Duration(milliseconds: 520),
        transitionsBuilder: (_, animation, __, child) => FadeTransition(
          opacity: CurvedAnimation(parent: animation, curve: Curves.easeOut),
          child: child,
        ),
      ),
    );
  }

  @override
  void dispose() {
    _openTimer?.cancel();
    _intro.dispose();
    _pulse.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: _bg,
      body: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          Image.asset('assets/nevoz-console-hero.webp', fit: BoxFit.cover),
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: <Color>[
                  Color(0xD9071B31),
                  Color(0xEE050D19),
                  Color(0xF9050912),
                ],
              ),
            ),
          ),
          AnimatedBuilder(
            animation: _pulse,
            builder: (context, child) => Positioned(
              left: -90 + (_pulse.value * 55),
              top: -150 + (_pulse.value * 35),
              child: Container(
                width: 360,
                height: 360,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: RadialGradient(
                    colors: <Color>[
                      _blue.withValues(alpha: .23 + _pulse.value * .12),
                      _blue.withValues(alpha: 0),
                    ],
                  ),
                ),
              ),
            ),
          ),
          AnimatedBuilder(
            animation: _pulse,
            builder: (context, child) => Positioned(
              right: -120 + (_pulse.value * 35),
              bottom: -190,
              child: Container(
                width: 430,
                height: 430,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: RadialGradient(
                    colors: <Color>[
                      const Color(0xFF35D8CF).withValues(alpha: .17),
                      const Color(0xFF35D8CF).withValues(alpha: 0),
                    ],
                  ),
                ),
              ),
            ),
          ),
          SafeArea(
            child: Center(
              child: FadeTransition(
                opacity: _fade,
                child: ScaleTransition(
                  scale: _scale,
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: <Widget>[
                      Container(
                        width: 106,
                        height: 106,
                        padding: const EdgeInsets.all(13),
                        decoration: BoxDecoration(
                          color: const Color(0x55213F60),
                          borderRadius: BorderRadius.circular(30),
                          border: Border.all(color: const Color(0x775CCDF3)),
                          boxShadow: const <BoxShadow>[
                            BoxShadow(
                              color: Color(0x5534B6F2),
                              blurRadius: 38,
                              spreadRadius: 2,
                            ),
                          ],
                        ),
                        child: Image.asset(
                          'assets/nevoz-icon.png',
                          fit: BoxFit.contain,
                        ),
                      ),
                      const SizedBox(height: 18),
                      const Text(
                        'NEVOZ',
                        style: TextStyle(
                          fontSize: 38,
                          fontWeight: FontWeight.w900,
                          letterSpacing: 3.2,
                        ),
                      ),
                      const SizedBox(height: 5),
                      const Text(
                        'LOCAL DESKTOP EXPERIENCE',
                        style: TextStyle(
                          color: _cyan,
                          fontSize: 9,
                          fontWeight: FontWeight.w900,
                          letterSpacing: 2.6,
                        ),
                      ),
                      const SizedBox(height: 28),
                      SizedBox(
                        width: 190,
                        height: 3,
                        child: AnimatedBuilder(
                          animation: _intro,
                          builder: (context, child) => LinearProgressIndicator(
                            value: _intro.value,
                            backgroundColor: Colors.white12,
                            valueColor: const AlwaysStoppedAnimation<Color>(_cyan),
                            borderRadius: BorderRadius.circular(10),
                          ),
                        ),
                      ),
                      const SizedBox(height: 13),
                      Text(
                        'INICIALIZANDO SEU AMBIENTE',
                        style: TextStyle(
                          color: _muted.withValues(alpha: .9),
                          fontSize: 8,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 1.7,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

enum _Page { home, diagnostics }

class _SystemInfo {
  const _SystemInfo({
    required this.id,
    required this.name,
    required this.subtitle,
    required this.asset,
    required this.accent,
    required this.kind,
  });

  final String id;
  final String name;
  final String subtitle;
  final String asset;
  final Color accent;
  final String kind;
}

const List<_SystemInfo> _systems = <_SystemInfo>[
  _SystemInfo(
    id: 'windows',
    name: 'Windows 10',
    subtitle: 'PC virtual · QEMU',
    asset: 'assets/windows-console-tile.webp',
    accent: Color(0xFF4D91FF),
    kind: 'WINDOWS',
  ),
  _SystemInfo(
    id: 'arch',
    name: 'Arch Linux',
    subtitle: 'XFCE · ARM64',
    asset: 'assets/arch-console-tile.webp',
    accent: Color(0xFF55B9F4),
    kind: 'LINUX',
  ),
  _SystemInfo(
    id: 'debian',
    name: 'Debian 13',
    subtitle: 'XFCE · Firefox ESR',
    asset: 'assets/debian-console-tile.webp',
    accent: Color(0xFFE85D91),
    kind: 'LINUX',
  ),
  _SystemInfo(
    id: 'mint',
    name: 'Mint Edition',
    subtitle: 'Debian ARM64 · visual inspirado no Mint',
    asset: 'assets/mint-console-tile.png',
    accent: Color(0xFF68D59D),
    kind: 'LINUX',
  ),
];

class NevozHome extends StatefulWidget {
  const NevozHome({super.key});

  @override
  State<NevozHome> createState() => _NevozHomeState();
}

class _NevozHomeState extends State<NevozHome> with WidgetsBindingObserver, SingleTickerProviderStateMixin {
  _Page _page = _Page.home;
  String _selected = 'arch';
  Map<String, dynamic> _status = <String, dynamic>{};
  String _logs = '';
  bool _loadingStatus = true;
  bool _loadingLogs = false;
  bool _starting = false;
  bool _returningFromEnvironment = false;
  late final AnimationController _ambientPulse;

  _SystemInfo get _selectedSystem =>
      _systems.firstWhere((system) => system.id == _selected);

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _ambientPulse = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2600),
    )..repeat(reverse: true);
    unawaited(_refreshStatus());
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _ambientPulse.dispose();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      if (_returningFromEnvironment) {
        setState(() {
          _returningFromEnvironment = false;
          _starting = false;
          _loadingLogs = false;
          _page = _Page.home;
        });
      }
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
      final saved = status['selectedDistro'];
      if (saved is String && _systems.any((system) => system.id == saved)) {
        _selected = saved;
      }
    });
  }

  Future<void> _startSelected() async {
    if (_starting) return;
    setState(() => _starting = true);
    try {
      _returningFromEnvironment = true;
      if (_selected == 'windows') {
        await NevozBridge.startWindows();
      } else {
        await NevozBridge.startLinux(_selected);
      }
    } on PlatformException catch (error) {
      _returningFromEnvironment = false;
      _toast(error.message ?? 'Não foi possível iniciar o ambiente.');
    } catch (error) {
      _returningFromEnvironment = false;
      _toast('Falha ao iniciar: $error');
    } finally {
      if (mounted) setState(() => _starting = false);
    }
  }

  Future<void> _loadLogs() async {
    setState(() => _loadingLogs = true);
    try {
      final logs = await NevozBridge.getInstallerLogs(
        _selected == 'windows' ? 'debian' : _selected,
      );
      if (!mounted) return;
      setState(() {
        _logs = logs;
        _loadingLogs = false;
      });
    } catch (error) {
      if (!mounted) return;
      setState(() => _loadingLogs = false);
      _toast('Não foi possível atualizar o diagnóstico: $error');
    }
  }

  void _toast(String value) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(value),
        behavior: SnackBarBehavior.floating,
        backgroundColor: _panel2,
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

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: DecoratedBox(
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: <Color>[
              Color(0xFF10253B),
              _bg,
              Color(0xFF050B14),
            ],
          ),
        ),
        child: SafeArea(
          child: LayoutBuilder(
            builder: (context, constraints) {
              final shortLandscape = constraints.maxHeight < 430;
              final compact = constraints.maxWidth < 850 || shortLandscape;
              return Padding(
                padding: EdgeInsets.fromLTRB(
                  compact ? 12 : 28,
                  compact ? 5 : 14,
                  compact ? 12 : 28,
                  compact ? 5 : 12,
                ),
                child: Column(
                  children: <Widget>[
                    _buildHeader(compact),
                    SizedBox(height: shortLandscape ? 4 : 9),
                    Expanded(
                      child: AnimatedSwitcher(
                        duration: const Duration(milliseconds: 240),
                        child: _page == _Page.home
                            ? _buildHomeContent(compact, shortLandscape)
                            : _buildDiagnosticsContent(compact),
                      ),
                    ),
                    _buildFooter(compact),
                  ],
                ),
              );
            },
          ),
        ),
      ),
    );
  }

  Widget _buildHeader(bool compact) {
    return SizedBox(
      height: compact ? 34 : 48,
      child: Row(
        children: <Widget>[
          Image.asset(
            'assets/nevoz-icon.png',
            width: compact ? 27 : 38,
            height: compact ? 27 : 38,
            fit: BoxFit.contain,
          ),
          const SizedBox(width: 7),
          Text(
            'NEVOZ',
            style: TextStyle(
              fontSize: compact ? 18 : 25,
              fontWeight: FontWeight.w900,
              letterSpacing: -0.8,
            ),
          ),
          const SizedBox(width: 12),
          _navButton('DESKTOPS', _Page.home, compact),
          const SizedBox(width: 6),
          _navButton('DIAGNÓSTICO', _Page.diagnostics, compact),
          const Spacer(),
          if (!compact)
            const Text(
              'AMBIENTE LOCAL',
              style: TextStyle(
                color: _muted,
                fontSize: 9,
                fontWeight: FontWeight.w800,
                letterSpacing: 1.5,
              ),
            ),
          const SizedBox(width: 8),
          Container(
            width: 7,
            height: 7,
            decoration: const BoxDecoration(
              color: _green,
              shape: BoxShape.circle,
              boxShadow: <BoxShadow>[
                BoxShadow(color: Color(0x886DE0B2), blurRadius: 9),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _navButton(String label, _Page page, bool compact) {
    final active = _page == page;
    return Material(
      color: active ? const Color(0x443B9EDB) : const Color(0x2214263A),
      borderRadius: BorderRadius.circular(30),
      child: InkWell(
        borderRadius: BorderRadius.circular(30),
        onTap: () {
          setState(() => _page = page);
          if (page == _Page.diagnostics) unawaited(_loadLogs());
        },
        child: Container(
          padding: EdgeInsets.symmetric(
            horizontal: compact ? 10 : 16,
            vertical: compact ? 7 : 10,
          ),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(30),
            border: Border.all(
              color: active ? const Color(0xAA5AC8F5) : Colors.white10,
            ),
          ),
          child: Text(
            label,
            style: TextStyle(
              color: active ? Colors.white : _muted,
              fontSize: compact ? 8 : 10,
              fontWeight: FontWeight.w800,
              letterSpacing: 1.0,
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildHomeContent(bool compact, bool shortLandscape) {
    return Row(
      key: const ValueKey<String>('nevoz-home'),
      children: <Widget>[
        Expanded(
          flex: compact ? 5 : 6,
          child: _buildHero(compact),
        ),
        SizedBox(width: compact ? 9 : 15),
        Expanded(
          flex: compact ? 7 : 8,
          child: _buildLibrary(compact, shortLandscape),
        ),
      ],
    );
  }

  Widget _buildHero(bool compact) {
    final system = _selectedSystem;
    return ClipRRect(
      borderRadius: BorderRadius.circular(compact ? 17 : 25),
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          Image.asset(
            'assets/nevoz-console-hero.webp',
            fit: BoxFit.cover,
            errorBuilder: (_, __, ___) => const ColoredBox(color: _panel2),
          ),
          Positioned(
            right: compact ? -52 : -76,
            top: compact ? -52 : -78,
            child: AnimatedBuilder(
              animation: _ambientPulse,
              builder: (context, child) => Transform.scale(
                scale: .88 + (_ambientPulse.value * .23),
                child: Container(
                  width: compact ? 150 : 230,
                  height: compact ? 150 : 230,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    gradient: RadialGradient(
                      colors: <Color>[
                        system.accent.withValues(alpha: .22),
                        system.accent.withValues(alpha: 0),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ),
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.centerLeft,
                end: Alignment.centerRight,
                colors: <Color>[
                  Color(0xEE071321),
                  Color(0xBB0A1D31),
                  Color(0x260A1D31),
                ],
              ),
            ),
          ),
          Padding(
            padding: EdgeInsets.all(compact ? 11 : 25),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                Text(
                  'SEU AMBIENTE DIGITAL',
                  style: TextStyle(
                    color: _cyan,
                    fontSize: compact ? 7 : 10,
                    fontWeight: FontWeight.w900,
                    letterSpacing: 1.7,
                  ),
                ),
                const Spacer(),
                Text(
                  'Seu PC.\nSeu espaço.',
                  style: TextStyle(
                    fontSize: compact ? 18 : 32,
                    fontWeight: FontWeight.w900,
                    height: 1.02,
                    letterSpacing: -0.9,
                  ),
                ),
                SizedBox(height: compact ? 4 : 9),
                Text(
                  'NEVOZ · ${system.name}',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    color: const Color(0xFFE1EFFB),
                    fontSize: compact ? 8 : 12,
                    fontWeight: FontWeight.w600,
                  ),
                ),
                SizedBox(height: compact ? 7 : 13),
                SizedBox(
                  height: compact ? 27 : 39,
                  child: FilledButton.icon(
                    onPressed: _starting ? null : _startSelected,
                    icon: Icon(
                      _starting ? Icons.hourglass_top : Icons.play_arrow_rounded,
                      size: compact ? 15 : 20,
                    ),
                    label: Text(
                      _starting ? 'ABRINDO…' : 'INICIAR PC',
                      style: TextStyle(
                        fontSize: compact ? 8 : 11,
                        fontWeight: FontWeight.w900,
                        letterSpacing: .7,
                      ),
                    ),
                    style: FilledButton.styleFrom(
                      backgroundColor: _blue,
                      foregroundColor: Colors.white,
                      padding: EdgeInsets.symmetric(horizontal: compact ? 9 : 15),
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(10),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
          Positioned(
            right: compact ? 8 : 15,
            top: compact ? 8 : 15,
            child: _glassPill(system.kind, system.accent, compact),
          ),
        ],
      ),
    );
  }

  Widget _buildLibrary(bool compact, bool shortLandscape) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        Row(
          children: <Widget>[
            Text(
              'SEUS AMBIENTES',
              style: TextStyle(
                fontSize: compact ? 9 : 13,
                fontWeight: FontWeight.w900,
                letterSpacing: 1.1,
              ),
            ),
            const Spacer(),
            Text(
              '4 SISTEMAS',
              style: TextStyle(
                color: _muted,
                fontSize: compact ? 7 : 9,
                fontWeight: FontWeight.w800,
                letterSpacing: 1,
              ),
            ),
          ],
        ),
        const SizedBox(height: 7),
        Expanded(
          child: GridView.builder(
            padding: const EdgeInsets.only(bottom: 14),
            physics: const BouncingScrollPhysics(parent: AlwaysScrollableScrollPhysics()),
            itemCount: _systems.length,
            gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: 2,
              crossAxisSpacing: compact ? 7 : 11,
              mainAxisSpacing: compact ? 6 : 11,
              childAspectRatio: shortLandscape ? 1.9 : compact ? 1.65 : 1.75,
            ),
            itemBuilder: (context, index) {
              final system = _systems[index];
              return _SystemCard(
                system: system,
                selected: system.id == _selected,
                state: _systemState(system.id),
                compact: compact,
                onTap: () => setState(() => _selected = system.id),
                onStart: () {
                  setState(() => _selected = system.id);
                  unawaited(_startSelected());
                },
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildDiagnosticsContent(bool compact) {
    return Container(
      key: const ValueKey<String>('nevoz-diagnostics'),
      decoration: BoxDecoration(
        color: const Color(0xCC0D1D30),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: const Color(0x554C789E)),
      ),
      padding: EdgeInsets.all(compact ? 12 : 22),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Row(
            children: <Widget>[
              const Icon(Icons.monitor_heart_outlined, color: _cyan),
              const SizedBox(width: 8),
              Text(
                'DIAGNÓSTICO DE INSTALAÇÃO',
                style: TextStyle(
                  fontSize: compact ? 10 : 15,
                  fontWeight: FontWeight.w900,
                  letterSpacing: 1.1,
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
                onPressed: () => NevozBridge.shareInstallerLogs(
                  _selected == 'windows' ? 'debian' : _selected,
                ),
                icon: const Icon(Icons.share_outlined),
              ),
            ],
          ),
          Text(
            'Ambiente: ${_selectedSystem.name}',
            style: const TextStyle(color: _muted, fontSize: 11),
          ),
          const SizedBox(height: 10),
          Expanded(
            child: Container(
              width: double.infinity,
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: const Color(0xFF050C14),
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: Colors.white10),
              ),
              child: _loadingLogs
                  ? const Center(child: CircularProgressIndicator())
                  : SingleChildScrollView(
                      child: SelectableText(
                        _logs.isEmpty
                            ? 'Nenhum registro de instalação foi encontrado ainda.\n\nQuando uma instalação Linux começar, o NEVOZ salvará o processo e os erros originais nesta área.'
                            : _logs,
                        style: const TextStyle(
                          color: Color(0xFFB9D0E6),
                          fontFamily: 'monospace',
                          fontSize: 10,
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

  Widget _glassPill(String label, Color accent, bool compact) {
    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 7 : 10,
        vertical: compact ? 4 : 6,
      ),
      decoration: BoxDecoration(
        color: const Color(0xAA08182A),
        borderRadius: BorderRadius.circular(30),
        border: Border.all(color: accent.withValues(alpha: .55)),
      ),
      child: Text(
        label,
        style: TextStyle(
          color: accent,
          fontSize: compact ? 6 : 8,
          fontWeight: FontWeight.w900,
          letterSpacing: 1,
        ),
      ),
    );
  }

  Widget _buildFooter(bool compact) {
    final available = _status['availableBytes'];
    String storage = 'ARMAZENAMENTO LOCAL';
    if (available is num && available > 0) {
      storage = 'LIVRE ${(available / (1024 * 1024 * 1024)).toStringAsFixed(1)} GB';
    }
    return Padding(
      padding: EdgeInsets.only(top: compact ? 5 : 9),
      child: Row(
        children: <Widget>[
          Text(
            'NEVOZ  ·  LOCAL DESKTOP',
            style: TextStyle(
              color: _muted,
              fontSize: compact ? 7 : 9,
              fontWeight: FontWeight.w800,
              letterSpacing: 1,
            ),
          ),
          const Spacer(),
          if (_loadingStatus)
            const SizedBox(
              width: 10,
              height: 10,
              child: CircularProgressIndicator(strokeWidth: 1.5),
            )
          else
            const Icon(Icons.circle, color: _green, size: 7),
          const SizedBox(width: 5),
          Text(
            storage,
            style: TextStyle(
              color: _muted,
              fontSize: compact ? 7 : 9,
              fontWeight: FontWeight.w800,
              letterSpacing: .8,
            ),
          ),
          const SizedBox(width: 9),
          IconButton(
            visualDensity: VisualDensity.compact,
            tooltip: 'Atualizar estado',
            onPressed: _refreshStatus,
            icon: const Icon(Icons.sync_rounded, size: 16),
          ),
        ],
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
    required this.onTap,
    required this.onStart,
  });

  final _SystemInfo system;
  final bool selected;
  final String state;
  final bool compact;
  final VoidCallback onTap;
  final VoidCallback onStart;

  @override
  Widget build(BuildContext context) {
    return AnimatedContainer(
      duration: const Duration(milliseconds: 180),
      decoration: BoxDecoration(
        color: selected ? const Color(0xDD123753) : _panel,
        borderRadius: BorderRadius.circular(compact ? 12 : 17),
        border: Border.all(
          color: selected ? system.accent : const Color(0x334B7295),
          width: selected ? 1.5 : 1,
        ),
        boxShadow: selected
            ? <BoxShadow>[
                BoxShadow(
                  color: system.accent.withValues(alpha: .13),
                  blurRadius: 16,
                  spreadRadius: 1,
                ),
              ]
            : const <BoxShadow>[],
      ),
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          borderRadius: BorderRadius.circular(compact ? 12 : 17),
          onTap: onTap,
          child: Stack(
            fit: StackFit.expand,
            children: <Widget>[
              ClipRRect(
                borderRadius: BorderRadius.circular(compact ? 11 : 16),
                child: Image.asset(
                  system.asset,
                  fit: BoxFit.cover,
                  errorBuilder: (_, __, ___) => ColoredBox(
                    color: system.accent.withValues(alpha: .14),
                  ),
                ),
              ),
              DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: <Color>[
                      Colors.black.withValues(alpha: .12),
                      const Color(0x22071320),
                      const Color(0xEE071321),
                    ],
                  ),
                ),
              ),
              Padding(
                padding: EdgeInsets.all(compact ? 6 : 10),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Text(
                      system.kind,
                      style: TextStyle(
                        color: system.accent,
                        fontSize: compact ? 6 : 8,
                        fontWeight: FontWeight.w900,
                        letterSpacing: 1.2,
                      ),
                    ),
                    const Spacer(),
                    Text(
                      system.name,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontSize: compact ? 10 : 14,
                        fontWeight: FontWeight.w900,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Row(
                      children: <Widget>[
                        Expanded(
                          child: Text(
                            state,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              color: _green,
                              fontSize: compact ? 6 : 8,
                              fontWeight: FontWeight.w900,
                              letterSpacing: .5,
                            ),
                          ),
                        ),
                        InkWell(
                          onTap: onStart,
                          borderRadius: BorderRadius.circular(20),
                          child: Container(
                            padding: EdgeInsets.symmetric(
                              horizontal: compact ? 7 : 10,
                              vertical: compact ? 3 : 5,
                            ),
                            decoration: BoxDecoration(
                              color: system.accent,
                              borderRadius: BorderRadius.circular(20),
                            ),
                            child: Text(
                              system.id == 'windows' ? 'ABRIR' : 'INICIAR',
                              style: TextStyle(
                                color: const Color(0xFF071321),
                                fontSize: compact ? 6 : 8,
                                fontWeight: FontWeight.w900,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
              if (selected)
                Positioned(
                  right: compact ? 6 : 9,
                  top: compact ? 6 : 9,
                  child: Icon(
                    Icons.check_circle_rounded,
                    size: compact ? 12 : 16,
                    color: system.accent,
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}
