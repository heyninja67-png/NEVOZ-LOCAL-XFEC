import 'dart:async';
import 'dart:math' as math;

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
  late final AnimationController _orbit;
  late final AnimationController _scan;
  late final Animation<double> _fade;
  late final Animation<double> _scale;
  Timer? _openTimer;
  Timer? _messageTimer;
  int _messageIndex = 0;
  bool _opened = false;

  static const List<String> _bootMessages = <String>[
    'PREPARANDO A INTERFACE',
    'ORGANIZANDO OS AMBIENTES',
    'ATIVANDO OS CONTROLES',
    'ABRINDO A BIBLIOTECA LOCAL',
  ];

  @override
  void initState() {
    super.initState();
    _intro = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1650),
    );
    _pulse = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 3200),
    )..repeat(reverse: true);
    _orbit = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 16),
    )..repeat();
    _scan = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 3600),
    )..repeat();
    _fade = CurvedAnimation(parent: _intro, curve: Curves.easeOutCubic);
    _scale = Tween<double>(begin: .94, end: 1).animate(
      CurvedAnimation(parent: _intro, curve: Curves.easeOutCubic),
    );
    _intro.forward();
    _messageTimer = Timer.periodic(const Duration(milliseconds: 760), (_) {
      if (!mounted || _opened) return;
      setState(() {
        _messageIndex = (_messageIndex + 1) % _bootMessages.length;
      });
    });
    _openTimer = Timer(const Duration(milliseconds: 3300), _openHome);
  }

  void _openHome() {
    if (!mounted || _opened) return;
    _opened = true;
    Navigator.of(context).pushReplacement(
      PageRouteBuilder<void>(
        pageBuilder: (_, __, ___) => const NevozHome(),
        transitionDuration: const Duration(milliseconds: 650),
        transitionsBuilder: (_, animation, __, child) {
          final curved = CurvedAnimation(
            parent: animation,
            curve: Curves.easeOutQuart,
          );
          return FadeTransition(
            opacity: curved,
            child: SlideTransition(
              position: Tween<Offset>(
                begin: const Offset(0, .018),
                end: Offset.zero,
              ).animate(curved),
              child: child,
            ),
          );
        },
      ),
    );
  }

  @override
  void dispose() {
    _openTimer?.cancel();
    _messageTimer?.cancel();
    _intro.dispose();
    _pulse.dispose();
    _orbit.dispose();
    _scan.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: _bg,
      body: LayoutBuilder(
        builder: (context, constraints) {
          final compact = constraints.maxHeight < 430 ||
              constraints.maxWidth < 760;
          final side = compact ? 18.0 : 52.0;
          return Stack(
            fit: StackFit.expand,
            children: <Widget>[
              Image.asset(
                'assets/nevoz-console-hero.webp',
                fit: BoxFit.cover,
                errorBuilder: (_, __, ___) =>
                    const ColoredBox(color: Color(0xFF091726)),
              ),
              const DecoratedBox(
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: <Color>[
                      Color(0xC908192C),
                      Color(0xED050D18),
                      Color(0xF8050A12),
                    ],
                  ),
                ),
              ),
              Positioned.fill(
                child: AnimatedBuilder(
                  animation: _pulse,
                  builder: (context, child) => CustomPaint(
                    painter: _BootAtmospherePainter(phase: _pulse.value),
                  ),
                ),
              ),
              Positioned(
                top: compact ? 28 : 42,
                left: side,
                right: side,
                child: Row(
                  children: <Widget>[
                    Image.asset(
                      'assets/nevoz-icon.png',
                      width: compact ? 33 : 42,
                      height: compact ? 33 : 42,
                      fit: BoxFit.contain,
                    ),
                    const SizedBox(width: 10),
                    const Text(
                      'NEVOZ',
                      style: TextStyle(
                        fontSize: 25,
                        fontWeight: FontWeight.w900,
                        letterSpacing: -1.1,
                      ),
                    ),
                    const SizedBox(width: 12),
                    Container(
                      width: 1,
                      height: 22,
                      color: Colors.white24,
                    ),
                    const SizedBox(width: 12),
                    const Text(
                      'LOCAL DESKTOP',
                      style: TextStyle(
                        color: _muted,
                        fontSize: 9,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1.8,
                      ),
                    ),
                    const Spacer(),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 8,
                      ),
                      decoration: BoxDecoration(
                        color: const Color(0x5515253A),
                        borderRadius: BorderRadius.circular(30),
                        border: Border.all(color: Colors.white12),
                      ),
                      child: const Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          Icon(Icons.shield_moon_outlined,
                              size: 13, color: _green),
                          SizedBox(width: 7),
                          Text(
                            'AMBIENTE PRIVADO',
                            style: TextStyle(
                              color: Color(0xFFD7E6F4),
                              fontSize: 8,
                              fontWeight: FontWeight.w800,
                              letterSpacing: 1.1,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              Positioned(
                top: compact ? 76 : 92,
                bottom: compact ? 22 : 34,
                left: side,
                right: side,
                child: Row(
                  children: <Widget>[
                    Expanded(
                      flex: 11,
                      child: FadeTransition(
                        opacity: _fade,
                        child: ScaleTransition(
                          scale: _scale,
                          alignment: Alignment.centerLeft,
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            mainAxisAlignment: MainAxisAlignment.center,
                            children: <Widget>[
                              Row(
                                mainAxisSize: MainAxisSize.min,
                                children: <Widget>[
                                  Container(
                                    width: 7,
                                    height: 7,
                                    decoration: const BoxDecoration(
                                      color: _cyan,
                                      shape: BoxShape.circle,
                                      boxShadow: <BoxShadow>[
                                        BoxShadow(
                                          color: Color(0x9975E5F4),
                                          blurRadius: 12,
                                        ),
                                      ],
                                    ),
                                  ),
                                  const SizedBox(width: 9),
                                  const Text(
                                    'SEU ESPAÇO DIGITAL',
                                    style: TextStyle(
                                      color: _cyan,
                                      fontSize: 9,
                                      fontWeight: FontWeight.w900,
                                      letterSpacing: 2.2,
                                    ),
                                  ),
                                ],
                              ),
                              SizedBox(height: compact ? 12 : 20),
                              Text(
                                'Seu mundo.\\nSeu desktop.',
                                style: TextStyle(
                                  fontSize: compact ? 30 : 48,
                                  height: .98,
                                  letterSpacing: -1.8,
                                  fontWeight: FontWeight.w900,
                                ),
                              ),
                              SizedBox(height: compact ? 10 : 16),
                              ConstrainedBox(
                                constraints: const BoxConstraints(maxWidth: 390),
                                child: Text(
                                  'Um espaço para iniciar seus sistemas, '
                                  'retomar suas sessões e manter tudo no seu '
                                  'próprio dispositivo.',
                                  style: TextStyle(
                                    color: const Color(0xFFC0D0E1),
                                    fontSize: compact ? 10 : 13,
                                    height: 1.55,
                                    fontWeight: FontWeight.w500,
                                  ),
                                ),
                              ),
                              SizedBox(height: compact ? 18 : 29),
                              AnimatedBuilder(
                                animation: _scan,
                                builder: (context, child) => Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: <Widget>[
                                    Container(
                                      width: 30,
                                      height: 30,
                                      decoration: BoxDecoration(
                                        color: const Color(0x3321C9D4),
                                        shape: BoxShape.circle,
                                        border: Border.all(
                                          color: _cyan.withValues(
                                            alpha: .35 + _scan.value * .4,
                                          ),
                                        ),
                                      ),
                                      child: const Icon(
                                        Icons.bolt_rounded,
                                        size: 17,
                                        color: _cyan,
                                      ),
                                    ),
                                    const SizedBox(width: 11),
                                    Column(
                                      crossAxisAlignment:
                                          CrossAxisAlignment.start,
                                      children: <Widget>[
                                        AnimatedSwitcher(
                                          duration: const Duration(
                                            milliseconds: 260,
                                          ),
                                          child: Text(
                                            _bootMessages[_messageIndex],
                                            key: ValueKey<int>(_messageIndex),
                                            style: const TextStyle(
                                              color: Color(0xFFEAF6FF),
                                              fontSize: 9,
                                              fontWeight: FontWeight.w900,
                                              letterSpacing: 1.1,
                                            ),
                                          ),
                                        ),
                                        const SizedBox(height: 5),
                                        Row(
                                          children: List<Widget>.generate(
                                            4,
                                            (index) => AnimatedContainer(
                                              duration: const Duration(
                                                milliseconds: 240,
                                              ),
                                              margin: const EdgeInsets.only(
                                                right: 5,
                                              ),
                                              width: 17,
                                              height: 2,
                                              decoration: BoxDecoration(
                                                color: index ==
                                                        (_messageIndex % 4)
                                                    ? _cyan
                                                    : Colors.white24,
                                                borderRadius:
                                                    BorderRadius.circular(4),
                                              ),
                                            ),
                                          ),
                                        ),
                                      ],
                                    ),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                    SizedBox(width: compact ? 4 : 20),
                    Expanded(
                      flex: 10,
                      child: Stack(
                        alignment: Alignment.center,
                        children: <Widget>[
                          Positioned.fill(
                            child: AnimatedBuilder(
                              animation: Listenable.merge(<Listenable>[
                                _orbit,
                                _scan,
                                _pulse,
                              ]),
                              builder: (context, child) => CustomPaint(
                                painter: _BootOrbitPainter(
                                  rotation: _orbit.value,
                                  scan: _scan.value,
                                  pulse: _pulse.value,
                                ),
                              ),
                            ),
                          ),
                          Positioned(
                            right: compact ? 2 : 18,
                            bottom: compact ? 20 : 38,
                            child: FadeTransition(
                              opacity: _fade,
                              child: Container(
                                width: compact ? 150 : 205,
                                padding: EdgeInsets.all(compact ? 10 : 14),
                                decoration: BoxDecoration(
                                  color: const Color(0xB80A1B2D),
                                  borderRadius: BorderRadius.circular(15),
                                  border: Border.all(
                                    color: const Color(0x4468C9E9),
                                  ),
                                  boxShadow: const <BoxShadow>[
                                    BoxShadow(
                                      color: Color(0x44000000),
                                      blurRadius: 24,
                                      offset: Offset(0, 12),
                                    ),
                                  ],
                                ),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: <Widget>[
                                    const Text(
                                      'NEVOZ CONTROL',
                                      style: TextStyle(
                                        color: _cyan,
                                        fontSize: 7,
                                        fontWeight: FontWeight.w900,
                                        letterSpacing: 1.5,
                                      ),
                                    ),
                                    const SizedBox(height: 8),
                                    const Row(
                                      children: <Widget>[
                                        Icon(Icons.devices_rounded,
                                            size: 17, color: Colors.white70),
                                        SizedBox(width: 8),
                                        Text(
                                          'LOCAL SESSION',
                                          style: TextStyle(
                                            fontSize: 9,
                                            fontWeight: FontWeight.w800,
                                          ),
                                        ),
                                      ],
                                    ),
                                    const SizedBox(height: 9),
                                    Row(
                                      children: <Widget>[
                                        _bootTinyDot(_green),
                                        const SizedBox(width: 5),
                                        const Text(
                                          'READY TO EXPLORE',
                                          style: TextStyle(
                                            color: _muted,
                                            fontSize: 7,
                                            fontWeight: FontWeight.w800,
                                            letterSpacing: .7,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ],
                                ),
                              ),
                            ),
                          ),
                          Positioned(
                            left: compact ? 2 : 16,
                            top: compact ? 30 : 54,
                            child: _bootSpecCard(
                              compact,
                              Icons.memory_rounded,
                              'PRIVATE',
                              'ON-DEVICE',
                            ),
                          ),
                          Positioned(
                            right: compact ? 5 : 22,
                            top: compact ? 25 : 42,
                            child: _bootSpecCard(
                              compact,
                              Icons.layers_outlined,
                              'SYSTEMS',
                              'ONE LIBRARY',
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              Positioned(
                bottom: compact ? 8 : 14,
                left: side,
                right: side,
                child: Row(
                  children: <Widget>[
                    const Text(
                      'NEVOZ  /  LOCAL DESKTOP EXPERIENCE',
                      style: TextStyle(
                        color: Color(0x778EA7BF),
                        fontSize: 7,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1.2,
                      ),
                    ),
                    const Spacer(),
                    Text(
                      'DESIGNED FOR YOUR DEVICE',
                      style: TextStyle(
                        color: const Color(0x778EA7BF),
                        fontSize: 7,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1.2,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  static Widget _bootTinyDot(Color color) => Container(
        width: 6,
        height: 6,
        decoration: BoxDecoration(
          color: color,
          shape: BoxShape.circle,
          boxShadow: <BoxShadow>[
            BoxShadow(color: color.withValues(alpha: .55), blurRadius: 8),
          ],
        ),
      );

  static Widget _bootSpecCard(
    bool compact,
    IconData icon,
    String title,
    String caption,
  ) {
    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 8 : 11,
        vertical: compact ? 7 : 9,
      ),
      decoration: BoxDecoration(
        color: const Color(0x8814263B),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: Colors.white12),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          Icon(icon, size: compact ? 14 : 17, color: _cyan),
          SizedBox(width: compact ? 6 : 8),
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Text(
                title,
                style: TextStyle(
                  color: Colors.white,
                  fontSize: compact ? 7 : 8,
                  fontWeight: FontWeight.w900,
                  letterSpacing: .9,
                ),
              ),
              const SizedBox(height: 3),
              Text(
                caption,
                style: const TextStyle(
                  color: _muted,
                  fontSize: 6,
                  fontWeight: FontWeight.w700,
                  letterSpacing: .7,
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _BootAtmospherePainter extends CustomPainter {
  const _BootAtmospherePainter({required this.phase});

  final double phase;

  @override
  void paint(Canvas canvas, Size size) {
    final line = Paint()
      ..color = const Color(0x0F8DCBEA)
      ..strokeWidth = 1;
    const spacing = 44.0;
    for (double x = 0; x <= size.width; x += spacing) {
      canvas.drawLine(Offset(x, 0), Offset(x, size.height), line);
    }
    for (double y = 0; y <= size.height; y += spacing) {
      canvas.drawLine(Offset(0, y), Offset(size.width, y), line);
    }

    final center = Offset(size.width * .76, size.height * .52);
    final glow = Paint()
      ..shader = RadialGradient(
        colors: <Color>[
          _cyan.withValues(alpha: .08 + phase * .035),
          const Color(0x0035A6D7),
        ],
      ).createShader(Rect.fromCircle(center: center, radius: size.height));
    canvas.drawCircle(center, size.height * .78, glow);

    final dash = Paint()
      ..color = const Color(0x2262D9ED)
      ..strokeWidth = 1.2
      ..style = PaintingStyle.stroke;
    canvas.drawArc(
      Rect.fromCircle(center: center, radius: size.height * .39),
      math.pi * (.1 + phase * .12),
      math.pi * 1.18,
      false,
      dash,
    );
  }

  @override
  bool shouldRepaint(covariant _BootAtmospherePainter oldDelegate) =>
      oldDelegate.phase != phase;
}

class _BootOrbitPainter extends CustomPainter {
  const _BootOrbitPainter({
    required this.rotation,
    required this.scan,
    required this.pulse,
  });

  final double rotation;
  final double scan;
  final double pulse;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width * .51, size.height * .49);
    final radius = math.min(size.width, size.height) * .32;
    final faint = Paint()
      ..color = const Color(0x3366D4EE)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1;
    final bright = Paint()
      ..color = _cyan.withValues(alpha: .55 + pulse * .3)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.2
      ..strokeCap = StrokeCap.round;
    final soft = Paint()
      ..color = const Color(0x227AC4E8)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.1;

    canvas.drawCircle(center, radius * 1.38, faint);
    canvas.drawCircle(center, radius * .98, soft);
    canvas.drawCircle(center, radius * .57, faint);

    canvas.save();
    canvas.translate(center.dx, center.dy);
    canvas.rotate(rotation * math.pi * 2);
    canvas.scale(1, .46);
    canvas.drawCircle(Offset.zero, radius * 1.2, soft);
    canvas.drawArc(
      Rect.fromCircle(center: Offset.zero, radius: radius * 1.2),
      scan * math.pi * 2,
      math.pi * .62,
      false,
      bright,
    );
    canvas.restore();

    canvas.drawArc(
      Rect.fromCircle(center: center, radius: radius * .98),
      scan * math.pi * 2,
      math.pi * .35,
      false,
      bright,
    );

    final ticks = Paint()
      ..color = const Color(0x6680D9EC)
      ..strokeWidth = 2
      ..strokeCap = StrokeCap.round;
    for (int i = 0; i < 48; i++) {
      final angle = (i / 48) * math.pi * 2;
      final inner = radius * (i % 4 == 0 ? 1.25 : 1.32);
      final outer = radius * 1.39;
      canvas.drawLine(
        Offset(center.dx + math.cos(angle) * inner,
            center.dy + math.sin(angle) * inner),
        Offset(center.dx + math.cos(angle) * outer,
            center.dy + math.sin(angle) * outer),
        ticks,
      );
    }

    final nodeAngle = scan * math.pi * 2;
    final node = Offset(
      center.dx + math.cos(nodeAngle) * radius * 1.38,
      center.dy + math.sin(nodeAngle) * radius * 1.38,
    );
    canvas.drawCircle(
      node,
      4.5 + pulse * 1.5,
      Paint()..color = _cyan.withValues(alpha: .25),
    );
    canvas.drawCircle(node, 2.2, Paint()..color = _cyan);

    final core = Paint()
      ..shader = const RadialGradient(
        colors: <Color>[
          Color(0xCCB3F7FF),
          Color(0xAA40BCEB),
          Color(0x0040BCEB),
        ],
      ).createShader(Rect.fromCircle(center: center, radius: radius * .44));
    canvas.drawCircle(center, radius * .44, core);
    canvas.drawCircle(center, radius * .2, faint);
  }

  @override
  bool shouldRepaint(covariant _BootOrbitPainter oldDelegate) =>
      oldDelegate.rotation != rotation ||
      oldDelegate.scan != scan ||
      oldDelegate.pulse != pulse;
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
      backgroundColor: _bg,
      body: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          const DecoratedBox(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: <Color>[
                  Color(0xFF102A43),
                  Color(0xFF091727),
                  Color(0xFF040A12),
                ],
              ),
            ),
          ),
          Positioned.fill(
            child: AnimatedBuilder(
              animation: _ambientPulse,
              builder: (context, child) => CustomPaint(
                painter: _NevozAtmospherePainter(
                  phase: _ambientPulse.value,
                ),
              ),
            ),
          ),
          SafeArea(
            child: LayoutBuilder(
              builder: (context, constraints) {
                final shortLandscape = constraints.maxHeight < 430;
                final compact = constraints.maxWidth < 850 || shortLandscape;
                return Padding(
                  padding: EdgeInsets.fromLTRB(
                    compact ? 12 : 30,
                    compact ? 5 : 14,
                    compact ? 12 : 30,
                    compact ? 5 : 12,
                  ),
                  child: Column(
                    children: <Widget>[
                      _buildHeader(compact),
                      SizedBox(height: shortLandscape ? 5 : 11),
                      Expanded(
                        child: AnimatedSwitcher(
                          duration: const Duration(milliseconds: 440),
                          switchInCurve: Curves.easeOutQuart,
                          switchOutCurve: Curves.easeInCubic,
                          transitionBuilder: (child, animation) {
                            final curved = CurvedAnimation(
                              parent: animation,
                              curve: Curves.easeOutCubic,
                            );
                            return FadeTransition(
                              opacity: curved,
                              child: SlideTransition(
                                position: Tween<Offset>(
                                  begin: const Offset(.025, .012),
                                  end: Offset.zero,
                                ).animate(curved),
                                child: child,
                              ),
                            );
                          },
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
        ],
      ),
    );
  }

  Widget _buildHeader(bool compact) {
    return SizedBox(
      height: compact ? 36 : 52,
      child: Row(
        children: <Widget>[
          Container(
            width: compact ? 29 : 40,
            height: compact ? 29 : 40,
            padding: const EdgeInsets.all(3),
            decoration: BoxDecoration(
              color: const Color(0x332B6790),
              borderRadius: BorderRadius.circular(10),
              border: Border.all(color: const Color(0x6658C9EE)),
              boxShadow: const <BoxShadow>[
                BoxShadow(color: Color(0x223DBBEF), blurRadius: 13),
              ],
            ),
            child: Image.asset('assets/nevoz-icon.png', fit: BoxFit.contain),
          ),
          const SizedBox(width: 9),
          Text(
            'NEVOZ',
            style: TextStyle(
              fontSize: compact ? 19 : 26,
              fontWeight: FontWeight.w900,
              letterSpacing: -1.1,
            ),
          ),
          SizedBox(width: compact ? 10 : 17),
          Container(width: 1, height: compact ? 20 : 27, color: Colors.white12),
          SizedBox(width: compact ? 9 : 15),
          _navButton('DESKTOPS', _Page.home, compact),
          const SizedBox(width: 7),
          _navButton('DIAGNÓSTICO', _Page.diagnostics, compact),
          const Spacer(),
          if (!compact)
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
              decoration: BoxDecoration(
                color: const Color(0x33172D45),
                borderRadius: BorderRadius.circular(30),
                border: Border.all(color: Colors.white10),
              ),
              child: const Row(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  Icon(Icons.memory_rounded, size: 13, color: _cyan),
                  SizedBox(width: 7),
                  Text(
                    'ANDROID HOST',
                    style: TextStyle(
                      color: Color(0xFFB6CBE0),
                      fontSize: 8,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 1.1,
                    ),
                  ),
                ],
              ),
            ),
          const SizedBox(width: 10),
          AnimatedContainer(
            duration: const Duration(milliseconds: 450),
            width: compact ? 7 : 8,
            height: compact ? 7 : 8,
            decoration: const BoxDecoration(
              color: _green,
              shape: BoxShape.circle,
              boxShadow: <BoxShadow>[
                BoxShadow(color: Color(0x996DE0B2), blurRadius: 11),
              ],
            ),
          ),
          if (!compact) ...<Widget>[
            const SizedBox(width: 7),
            const Text(
              'LOCAL',
              style: TextStyle(
                color: _muted,
                fontSize: 8,
                fontWeight: FontWeight.w900,
                letterSpacing: 1.3,
              ),
            ),
          ],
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
    final state = _systemState(system.id);
    return RepaintBoundary(
      child: ClipRRect(
        borderRadius: BorderRadius.circular(compact ? 18 : 26),
        child: Stack(
          fit: StackFit.expand,
          children: <Widget>[
            Image.asset(
              'assets/nevoz-console-hero.webp',
              fit: BoxFit.cover,
              errorBuilder: (_, __, ___) =>
                  const ColoredBox(color: Color(0xFF0B1D30)),
            ),
            const DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.centerLeft,
                  end: Alignment.centerRight,
                  colors: <Color>[
                    Color(0xF2071424),
                    Color(0xD50A1C2E),
                    Color(0x6A0A1C2E),
                  ],
                  stops: <double>[0, .58, 1],
                ),
              ),
            ),
            Positioned.fill(
              child: AnimatedBuilder(
                animation: _ambientPulse,
                builder: (context, child) => CustomPaint(
                  painter: _HeroHudPainter(
                    phase: _ambientPulse.value,
                    accent: system.accent,
                  ),
                ),
              ),
            ),
            Padding(
              padding: EdgeInsets.all(compact ? 12 : 24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  Row(
                    children: <Widget>[
                      Container(
                        padding: EdgeInsets.symmetric(
                          horizontal: compact ? 8 : 11,
                          vertical: compact ? 5 : 7,
                        ),
                        decoration: BoxDecoration(
                          color: const Color(0x5530A9CA),
                          borderRadius: BorderRadius.circular(30),
                          border: Border.all(
                            color: const Color(0x8867D7E9),
                          ),
                        ),
                        child: Row(
                          mainAxisSize: MainAxisSize.min,
                          children: <Widget>[
                            const Icon(Icons.dashboard_customize_rounded,
                                size: 11, color: _cyan),
                            const SizedBox(width: 6),
                            Text(
                              'NEVOZ CONTROL',
                              style: TextStyle(
                                color: _cyan,
                                fontSize: compact ? 6 : 8,
                                fontWeight: FontWeight.w900,
                                letterSpacing: 1.2,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const Spacer(),
                      _glassPill(system.kind, system.accent, compact),
                    ],
                  ),
                  const Spacer(),
                  Text(
                    'AMBIENTE SELECIONADO',
                    style: TextStyle(
                      color: system.accent,
                      fontSize: compact ? 7 : 9,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 1.8,
                    ),
                  ),
                  SizedBox(height: compact ? 5 : 8),
                  AnimatedSwitcher(
                    duration: const Duration(milliseconds: 360),
                    switchInCurve: Curves.easeOutCubic,
                    transitionBuilder: (child, animation) => FadeTransition(
                      opacity: animation,
                      child: SlideTransition(
                        position: Tween<Offset>(
                          begin: const Offset(0, .08),
                          end: Offset.zero,
                        ).animate(animation),
                        child: child,
                      ),
                    ),
                    child: Text(
                      system.name,
                      key: ValueKey<String>(system.id),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontSize: compact ? 25 : 39,
                        height: 1,
                        letterSpacing: -1.5,
                        fontWeight: FontWeight.w900,
                      ),
                    ),
                  ),
                  SizedBox(height: compact ? 5 : 9),
                  Text(
                    system.subtitle,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      color: const Color(0xFFD1E0ED),
                      fontSize: compact ? 8 : 11,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  SizedBox(height: compact ? 9 : 16),
                  Wrap(
                    spacing: 6,
                    runSpacing: 5,
                    children: <Widget>[
                      _heroInfoTag(
                        Icons.storage_rounded,
                        'LOCAL',
                        compact,
                      ),
                      _heroInfoTag(
                        Icons.circle,
                        state,
                        compact,
                        color: _green,
                      ),
                    ],
                  ),
                  SizedBox(height: compact ? 10 : 16),
                  Row(
                    children: <Widget>[
                      SizedBox(
                        height: compact ? 31 : 43,
                        child: FilledButton.icon(
                          onPressed: _starting ? null : _startSelected,
                          icon: Icon(
                            _starting
                                ? Icons.hourglass_top_rounded
                                : Icons.play_arrow_rounded,
                            size: compact ? 16 : 21,
                          ),
                          label: Text(
                            _starting ? 'ABRINDO…' : 'INICIAR AMBIENTE',
                            style: TextStyle(
                              fontSize: compact ? 8 : 10,
                              fontWeight: FontWeight.w900,
                              letterSpacing: .8,
                            ),
                          ),
                          style: FilledButton.styleFrom(
                            backgroundColor: _blue,
                            foregroundColor: const Color(0xFF061421),
                            padding: EdgeInsets.symmetric(
                              horizontal: compact ? 10 : 17,
                            ),
                            shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(10),
                            ),
                          ),
                        ),
                      ),
                      const Spacer(),
                      if (!compact)
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 10,
                            vertical: 7,
                          ),
                          decoration: BoxDecoration(
                            color: const Color(0x88344C63),
                            borderRadius: BorderRadius.circular(9),
                            border: Border.all(color: Colors.white12),
                          ),
                          child: const Row(
                            mainAxisSize: MainAxisSize.min,
                            children: <Widget>[
                              Icon(Icons.touch_app_rounded,
                                  size: 12, color: _cyan),
                              SizedBox(width: 6),
                              Text(
                                'TOQUE PARA SELECIONAR',
                                style: TextStyle(
                                  color: Color(0xFFD5E3F0),
                                  fontSize: 7,
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: .7,
                                ),
                              ),
                            ],
                          ),
                        ),
                    ],
                  ),
                ],
              ),
            ),
            Positioned(
              right: compact ? 10 : 18,
              bottom: compact ? 58 : 78,
              child: IgnorePointer(
                child: AnimatedBuilder(
                  animation: _ambientPulse,
                  builder: (context, child) => Transform.scale(
                    scale: .96 + (_ambientPulse.value * .055),
                    child: Container(
                      width: compact ? 68 : 104,
                      height: compact ? 68 : 104,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        border: Border.all(
                          color: system.accent.withValues(alpha: .45),
                          width: 1.2,
                        ),
                        boxShadow: <BoxShadow>[
                          BoxShadow(
                            color: system.accent.withValues(alpha: .16),
                            blurRadius: 24,
                            spreadRadius: 3,
                          ),
                        ],
                      ),
                      child: Center(
                        child: Icon(
                          system.id == 'windows'
                              ? Icons.window_rounded
                              : system.id == 'mint'
                                  ? Icons.eco_rounded
                                  : Icons.terminal_rounded,
                          size: compact ? 30 : 42,
                          color: system.accent.withValues(alpha: .95),
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            ),
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: Container(
                height: 3,
                decoration: BoxDecoration(
                  gradient: LinearGradient(
                    colors: <Color>[
                      system.accent.withValues(alpha: .12),
                      system.accent,
                      _cyan.withValues(alpha: .45),
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _heroInfoTag(
    IconData icon,
    String value,
    bool compact, {
    Color color = _cyan,
  }) {
    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 7 : 9,
        vertical: compact ? 4 : 6,
      ),
      decoration: BoxDecoration(
        color: const Color(0x77334E68),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: Colors.white12),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          Icon(icon, size: compact ? 8 : 10, color: color),
          const SizedBox(width: 5),
          Text(
            value,
            style: TextStyle(
              color: const Color(0xFFE2EDF7),
              fontSize: compact ? 6 : 7,
              fontWeight: FontWeight.w900,
              letterSpacing: .7,
            ),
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

class _NevozAtmospherePainter extends CustomPainter {
  const _NevozAtmospherePainter({required this.phase});

  final double phase;

  @override
  void paint(Canvas canvas, Size size) {
    final grid = Paint()
      ..color = const Color(0x0B91C7E8)
      ..strokeWidth = 1;
    const spacing = 52.0;
    for (double x = 0; x < size.width; x += spacing) {
      canvas.drawLine(Offset(x, 0), Offset(x, size.height), grid);
    }
    for (double y = 0; y < size.height; y += spacing) {
      canvas.drawLine(Offset(0, y), Offset(size.width, y), grid);
    }

    final glowCenter = Offset(size.width * .84, size.height * .18);
    final glow = Paint()
      ..shader = RadialGradient(
        colors: <Color>[
          _blue.withValues(alpha: .07 + phase * .025),
          const Color(0x000A3B65),
        ],
      ).createShader(
        Rect.fromCircle(center: glowCenter, radius: size.width * .48),
      );
    canvas.drawCircle(glowCenter, size.width * .48, glow);

    final ring = Paint()
      ..color = const Color(0x186EC5E2)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1;
    canvas.drawArc(
      Rect.fromCircle(
        center: Offset(size.width * .93, size.height * .84),
        radius: size.height * .52,
      ),
      math.pi * (1.08 + phase * .045),
      math.pi * .8,
      false,
      ring,
    );

    final cross = Paint()
      ..color = const Color(0x1D8BCDE9)
      ..strokeWidth = 1;
    for (int i = 0; i < 5; i++) {
      final x = size.width * (.07 + i * .045);
      final y = size.height * (.86 - i * .055);
      canvas.drawLine(Offset(x - 4, y), Offset(x + 4, y), cross);
      canvas.drawLine(Offset(x, y - 4), Offset(x, y + 4), cross);
    }
  }

  @override
  bool shouldRepaint(covariant _NevozAtmospherePainter oldDelegate) =>
      oldDelegate.phase != phase;
}

class _HeroHudPainter extends CustomPainter {
  const _HeroHudPainter({
    required this.phase,
    required this.accent,
  });

  final double phase;
  final Color accent;

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width * .83, size.height * .34);
    final radius = math.min(size.width, size.height) * .19;
    final ring = Paint()
      ..color = accent.withValues(alpha: .13 + phase * .045)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.1;
    final bright = Paint()
      ..color = accent.withValues(alpha: .5 + phase * .28)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2
      ..strokeCap = StrokeCap.round;

    canvas.drawCircle(center, radius * 1.55, ring);
    canvas.drawCircle(center, radius, ring);
    canvas.drawArc(
      Rect.fromCircle(center: center, radius: radius * 1.55),
      phase * math.pi * 2,
      math.pi * .43,
      false,
      bright,
    );
    canvas.drawArc(
      Rect.fromCircle(center: center, radius: radius),
      -phase * math.pi * 2,
      math.pi * .31,
      false,
      bright,
    );

    final guide = Paint()
      ..color = const Color(0x2C9FC8E2)
      ..strokeWidth = 1;
    canvas.drawLine(
      Offset(center.dx - radius * 1.9, center.dy),
      Offset(center.dx + radius * 1.9, center.dy),
      guide,
    );
    canvas.drawLine(
      Offset(center.dx, center.dy - radius * 1.9),
      Offset(center.dx, center.dy + radius * 1.9),
      guide,
    );

    final bracket = Paint()
      ..color = const Color(0x4482D3E9)
      ..strokeWidth = 1.4
      ..strokeCap = StrokeCap.square;
    const inset = 13.0;
    const length = 14.0;
    final corners = <Offset>[
      const Offset(inset, inset),
      Offset(size.width - inset, inset),
      Offset(inset, size.height - inset),
      Offset(size.width - inset, size.height - inset),
    ];
    for (int i = 0; i < corners.length; i++) {
      final p = corners[i];
      final sx = i.isEven ? 1.0 : -1.0;
      final sy = i < 2 ? 1.0 : -1.0;
      canvas.drawLine(p, p + Offset(length * sx, 0), bracket);
      canvas.drawLine(p, p + Offset(0, length * sy), bracket);
    }

    final trace = Paint()
      ..color = accent.withValues(alpha: .3)
      ..strokeWidth = 1;
    final path = Path()
      ..moveTo(size.width * .67, size.height * .68)
      ..lineTo(size.width * .76, size.height * .68)
      ..lineTo(size.width * .8, size.height * .74)
      ..lineTo(size.width * .94, size.height * .74);
    canvas.drawPath(path, trace);
    canvas.drawCircle(
      Offset(size.width * .94, size.height * .74),
      2.5,
      Paint()..color = accent.withValues(alpha: .8),
    );
  }

  @override
  bool shouldRepaint(covariant _HeroHudPainter oldDelegate) =>
      oldDelegate.phase != phase || oldDelegate.accent != accent;
}

class _SystemCardArtworkPainter extends CustomPainter {
  const _SystemCardArtworkPainter({
    required this.phase,
    required this.accent,
  });

  final double phase;
  final Color accent;

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()
      ..color = accent.withValues(alpha: .18 + phase * .04)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1;
    final center = Offset(size.width * .84, size.height * .24);
    canvas.drawCircle(center, size.height * .17, paint);
    canvas.drawCircle(center, size.height * .25, paint);
    canvas.drawArc(
      Rect.fromCircle(center: center, radius: size.height * .25),
      phase * math.pi * 2,
      math.pi * .55,
      false,
      Paint()
        ..color = accent.withValues(alpha: .75)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.8,
    );
    final beam = Paint()
      ..shader = LinearGradient(
        colors: <Color>[
          accent.withValues(alpha: 0),
          accent.withValues(alpha: .12),
          accent.withValues(alpha: 0),
        ],
      ).createShader(Rect.fromLTWH(0, size.height * .8, size.width, 2));
    canvas.drawRect(
      Rect.fromLTWH(0, size.height * .8, size.width, 2),
      beam,
    );
  }

  @override
  bool shouldRepaint(covariant _SystemCardArtworkPainter oldDelegate) =>
      oldDelegate.phase != phase || oldDelegate.accent != accent;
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
    final icon = switch (system.id) {
      'windows' => Icons.window_rounded,
      'mint' => Icons.eco_rounded,
      'debian' => Icons.layers_rounded,
      _ => Icons.terminal_rounded,
    };
    return AnimatedScale(
      scale: selected ? 1 : .985,
      duration: const Duration(milliseconds: 260),
      curve: Curves.easeOutCubic,
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 280),
        curve: Curves.easeOutCubic,
        decoration: BoxDecoration(
          color: selected ? const Color(0xDD143A54) : _panel,
          borderRadius: BorderRadius.circular(compact ? 13 : 18),
          border: Border.all(
            color: selected
                ? system.accent.withValues(alpha: .95)
                : const Color(0x44557B99),
            width: selected ? 1.5 : 1,
          ),
          boxShadow: selected
              ? <BoxShadow>[
                  BoxShadow(
                    color: system.accent.withValues(alpha: .19),
                    blurRadius: 22,
                    spreadRadius: 1,
                    offset: const Offset(0, 5),
                  ),
                  const BoxShadow(
                    color: Color(0x33000000),
                    blurRadius: 10,
                    offset: Offset(0, 6),
                  ),
                ]
              : const <BoxShadow>[
                  BoxShadow(
                    color: Color(0x22000000),
                    blurRadius: 8,
                    offset: Offset(0, 4),
                  ),
                ],
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(compact ? 12 : 17),
          child: Material(
            color: Colors.transparent,
            child: InkWell(
              onTap: onTap,
              child: Stack(
                fit: StackFit.expand,
                children: <Widget>[
                  Transform.scale(
                    scale: selected ? 1.065 : 1.015,
                    child: Image.asset(
                      system.asset,
                      fit: BoxFit.cover,
                      errorBuilder: (_, __, ___) => ColoredBox(
                        color: system.accent.withValues(alpha: .18),
                        child: Center(
                          child: Icon(icon, size: 44, color: system.accent),
                        ),
                      ),
                    ),
                  ),
                  const DecoratedBox(
                    decoration: BoxDecoration(
                      gradient: LinearGradient(
                        begin: Alignment.topCenter,
                        end: Alignment.bottomCenter,
                        colors: <Color>[
                          Color(0x77061420),
                          Color(0x22061420),
                          Color(0xD9061420),
                          Color(0xF5061420),
                        ],
                        stops: <double>[0, .34, .69, 1],
                      ),
                    ),
                  ),
                  Positioned.fill(
                    child: IgnorePointer(
                      child: TweenAnimationBuilder<double>(
                        tween: Tween<double>(
                          begin: 0,
                          end: selected ? 1 : .35,
                        ),
                        duration: const Duration(milliseconds: 450),
                        builder: (context, value, child) => CustomPaint(
                          painter: _SystemCardArtworkPainter(
                            phase: value,
                            accent: system.accent,
                          ),
                        ),
                      ),
                    ),
                  ),
                  Padding(
                    padding: EdgeInsets.all(compact ? 7 : 11),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        Row(
                          children: <Widget>[
                            Container(
                              padding: EdgeInsets.symmetric(
                                horizontal: compact ? 6 : 8,
                                vertical: compact ? 3 : 4,
                              ),
                              decoration: BoxDecoration(
                                color: const Color(0xAA081724),
                                borderRadius: BorderRadius.circular(20),
                                border: Border.all(
                                  color: system.accent.withValues(alpha: .5),
                                ),
                              ),
                              child: Text(
                                system.kind,
                                style: TextStyle(
                                  color: system.accent,
                                  fontSize: compact ? 5.5 : 7,
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: 1.1,
                                ),
                              ),
                            ),
                            const Spacer(),
                            if (selected)
                              Icon(
                                Icons.check_circle_rounded,
                                color: system.accent,
                                size: compact ? 13 : 17,
                              )
                            else
                              Icon(
                                icon,
                                color: Colors.white.withValues(alpha: .85),
                                size: compact ? 13 : 17,
                              ),
                          ],
                        ),
                        const Spacer(),
                        Text(
                          system.name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(
                            color: Colors.white,
                            fontSize: compact ? 10 : 14,
                            fontWeight: FontWeight.w900,
                            letterSpacing: -.25,
                            shadows: const <Shadow>[
                              Shadow(
                                color: Colors.black54,
                                blurRadius: 7,
                                offset: Offset(0, 1),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 3),
                        Text(
                          system.subtitle,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(
                            color: const Color(0xFFCFDFED),
                            fontSize: compact ? 5.5 : 7,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        SizedBox(height: compact ? 5 : 8),
                        Row(
                          children: <Widget>[
                            Container(
                              width: 5,
                              height: 5,
                              decoration: BoxDecoration(
                                color: state == 'INSTALADO'
                                    ? _green
                                    : const Color(0xFFFFC56B),
                                shape: BoxShape.circle,
                              ),
                            ),
                            const SizedBox(width: 5),
                            Expanded(
                              child: Text(
                                state,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: TextStyle(
                                  color: state == 'INSTALADO'
                                      ? _green
                                      : const Color(0xFFD6E6F3),
                                  fontSize: compact ? 5.5 : 7,
                                  fontWeight: FontWeight.w900,
                                  letterSpacing: .6,
                                ),
                              ),
                            ),
                            Material(
                              color: system.accent,
                              borderRadius: BorderRadius.circular(20),
                              child: InkWell(
                                onTap: onStart,
                                borderRadius: BorderRadius.circular(20),
                                child: Padding(
                                  padding: EdgeInsets.symmetric(
                                    horizontal: compact ? 7 : 10,
                                    vertical: compact ? 4 : 5,
                                  ),
                                  child: Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: <Widget>[
                                      Text(
                                        system.id == 'windows'
                                            ? 'ABRIR'
                                            : 'INICIAR',
                                        style: TextStyle(
                                          color: const Color(0xFF071321),
                                          fontSize: compact ? 5.5 : 7,
                                          fontWeight: FontWeight.w900,
                                          letterSpacing: .4,
                                        ),
                                      ),
                                      const SizedBox(width: 2),
                                      Icon(
                                        Icons.arrow_forward_rounded,
                                        size: compact ? 8 : 10,
                                        color: const Color(0xFF071321),
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                  Positioned(
                    left: 0,
                    right: 0,
                    bottom: 0,
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 280),
                      height: selected ? 2.5 : 1,
                      color: system.accent.withValues(
                        alpha: selected ? .95 : .4,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
