import 'dart:ui';

import 'package:flutter/services.dart';
// ignore: deprecated_member_use
import 'package:flutter/material.dart';

const _launcherChannel = MethodChannel('com.nevoz.app/launcher');

void main() => runApp(const NevozApp());

class NevozApp extends StatelessWidget {
  const NevozApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'NEVOZ',
        debugShowCheckedModeBanner: false,
        theme: ThemeData(
          useMaterial3: true,
          brightness: Brightness.dark,
          scaffoldBackgroundColor: const Color(0xFF050A12),
          colorScheme: ColorScheme.fromSeed(
            seedColor: const Color(0xFF43D9F5),
            brightness: Brightness.dark,
          ),
        ),
        home: const NevozHome(),
      );
}

class NevozHome extends StatefulWidget {
  const NevozHome({super.key});

  @override
  State<NevozHome> createState() => _NevozHomeState();
}

class _NevozHomeState extends State<NevozHome> {
  Future<void> _launchLinux(String distro) =>
      _invokeLauncher('launchLinux', distro);

  Future<void> _launchWindows() => _invokeLauncher('launchWindows');

  Future<void> _invokeLauncher(String method, [String? argument]) async {
    try {
      await _launcherChannel.invokeMethod<void>(method, argument);
    } on MissingPluginException {
      _showMessage('A ponte Android ainda não está disponível neste ambiente.');
    } on PlatformException catch (error) {
      _showMessage(error.message ?? 'Não foi possível iniciar o ambiente.');
    }
  }

  void _showMessage(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(message), behavior: SnackBarBehavior.floating),
    );
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        body: Stack(
          children: [
            const Positioned.fill(
              child: DecoratedBox(
                decoration: BoxDecoration(
                  gradient: RadialGradient(
                    center: Alignment(-.8, -.9),
                    radius: 1.3,
                    colors: [Color(0xFF123453), Color(0xFF050A12)],
                  ),
                ),
              ),
            ),
            SafeArea(
              child: Padding(
                padding:
                    const EdgeInsets.symmetric(horizontal: 34, vertical: 22),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Container(
                          width: 40,
                          height: 40,
                          decoration: BoxDecoration(
                            borderRadius: BorderRadius.circular(13),
                            gradient: const LinearGradient(
                              colors: [
                                Color(0xFF43D9F5),
                                Color(0xFF2878F0)
                              ],
                            ),
                          ),
                          child: const Icon(Icons.bolt_rounded,
                              color: Color(0xFF06111D)),
                        ),
                        const SizedBox(width: 12),
                        const Text(
                          'NEVOZ',
                          style: TextStyle(
                            fontSize: 19,
                            fontWeight: FontWeight.w900,
                            letterSpacing: 2.5,
                          ),
                        ),
                        const Spacer(),
                        const _Pill(label: 'INÍCIO', icon: Icons.grid_view_rounded),
                        const SizedBox(width: 9),
                        const _Pill(label: 'AJUSTES', icon: Icons.settings_rounded),
                      ],
                    ),
                    const SizedBox(height: 30),
                    const Text(
                      'SEU ESPAÇO. SEU SISTEMA.',
                      style: TextStyle(
                        color: Color(0xFF43D9F5),
                        fontSize: 10,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 2.4,
                      ),
                    ),
                    const SizedBox(height: 8),
                    const Text(
                      'O que vamos iniciar?',
                      style: TextStyle(
                        fontSize: 30,
                        fontWeight: FontWeight.w800,
                        letterSpacing: -.8,
                      ),
                    ),
                    const SizedBox(height: 20),
                    Expanded(
                      child: Row(
                        children: [
                          Expanded(
                            flex: 5,
                            child: _HeroCard(onTap: _launchWindows),
                          ),
                          const SizedBox(width: 16),
                          Expanded(
                            flex: 4,
                            child: Column(
                              children: [
                                Expanded(
                                  child: _SystemCard(
                                    name: 'Arch Linux',
                                    detail: 'Rápido e personalizável',
                                    icon: Icons.terminal_rounded,
                                    accent: const Color(0xFF43D9F5),
                                    onTap: () => _launchLinux('arch'),
                                  ),
                                ),
                                const SizedBox(height: 10),
                                Expanded(
                                  child: _SystemCard(
                                    name: 'Debian 13',
                                    detail: 'Estável e confiável',
                                    icon: Icons.layers_rounded,
                                    accent: const Color(0xFF8EA8FF),
                                    onTap: () => _launchLinux('debian'),
                                  ),
                                ),
                                const SizedBox(height: 10),
                                Expanded(
                                  child: _SystemCard(
                                    name: 'Ubuntu 24.04',
                                    detail: 'LTS com XFCE',
                                    icon: Icons.blur_circular_rounded,
                                    accent: const Color(0xFFFFB454),
                                    onTap: () => _launchLinux('ubuntu'),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 14),
                    const Row(
                      children: [
                        Icon(Icons.shield_moon_outlined,
                            size: 14, color: Color(0xFF43D9F5)),
                        SizedBox(width: 7),
                        Text(
                          'AMBIENTE LOCAL',
                          style: TextStyle(
                              color: Color(0xFF91A7BD),
                              fontSize: 9,
                              letterSpacing: 1.2),
                        ),
                        Spacer(),
                        Icon(Icons.circle, size: 7, color: Color(0xFF53D99A)),
                        SizedBox(width: 7),
                        Text(
                          'MOTOR NATIVO PRESERVADO',
                          style: TextStyle(
                              color: Color(0xFF91A7BD),
                              fontSize: 9,
                              letterSpacing: 1),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      );
}

class _Glass extends StatelessWidget {
  const _Glass({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => ClipRRect(
        borderRadius: BorderRadius.circular(23),
        child: BackdropFilter(
          filter: ImageFilter.blur(sigmaX: 16, sigmaY: 16),
          child: Container(
            decoration: BoxDecoration(
              color: const Color(0xB30C1A2B),
              border: Border.all(color: const Color(0x334BD9F5)),
              borderRadius: BorderRadius.circular(23),
              gradient: const LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  Color(0x333CE0FF),
                  Color(0x080B1525),
                  Color(0x221D5B91)
                ],
              ),
            ),
            child: child,
          ),
        ),
      );
}

class _Pill extends StatelessWidget {
  const _Pill({required this.label, required this.icon});

  final String label;
  final IconData icon;

  @override
  Widget build(BuildContext context) => _Glass(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          child: Row(
            children: [
              Icon(icon, size: 14, color: const Color(0xFF43D9F5)),
              const SizedBox(width: 7),
              Text(
                label,
                style: const TextStyle(
                    fontSize: 9,
                    fontWeight: FontWeight.w800,
                    letterSpacing: 1),
              ),
            ],
          ),
        ),
      );
}

class _HeroCard extends StatelessWidget {
  const _HeroCard({required this.onTap});

  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => GestureDetector(
        onTap: onTap,
        child: _Glass(
          child: Padding(
            padding: const EdgeInsets.all(25),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const _Tag('AMBIENTE EM DESTAQUE'),
                const Spacer(),
                const Icon(Icons.window_rounded,
                    size: 45, color: Color(0xFF43D9F5)),
                const SizedBox(height: 10),
                const Text('Windows 10',
                    style:
                        TextStyle(fontSize: 28, fontWeight: FontWeight.w800)),
                const SizedBox(height: 5),
                const Text(
                  'Seu ambiente x86_64 virtual.',
                  style: TextStyle(color: Color(0xFF91A7BD), fontSize: 12),
                ),
                const SizedBox(height: 16),
                const Row(
                  children: [
                    _Tag('QEMU'),
                    SizedBox(width: 8),
                    _Tag('TCG / KVM'),
                    Spacer(),
                    Text(
                      'TOQUE PARA ABRIR',
                      style: TextStyle(
                        color: Color(0xFF43D9F5),
                        fontSize: 8,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1,
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      );
}

class _SystemCard extends StatelessWidget {
  const _SystemCard({
    required this.name,
    required this.detail,
    required this.icon,
    required this.accent,
    required this.onTap,
  });

  final String name;
  final String detail;
  final IconData icon;
  final Color accent;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => GestureDetector(
        onTap: onTap,
        child: _Glass(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 14),
            child: Row(
              children: [
                Container(
                  width: 46,
                  height: 46,
                  decoration: BoxDecoration(
                    color: accent.withValues(alpha: .12),
                    borderRadius: BorderRadius.circular(14),
                  ),
                  child: Icon(icon, color: accent),
                ),
                const SizedBox(width: 13),
                Expanded(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'LINUX',
                        style: TextStyle(
                          color: accent,
                          fontSize: 9,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 1.5,
                        ),
                      ),
                      const SizedBox(height: 4),
                      Text(name,
                          style: const TextStyle(
                              fontSize: 17, fontWeight: FontWeight.w800)),
                      Text(detail,
                          style: const TextStyle(
                              color: Color(0xFF91A7BD), fontSize: 10)),
                    ],
                  ),
                ),
                Icon(Icons.chevron_right_rounded, color: accent),
              ],
            ),
          ),
        ),
      );
}

class _Tag extends StatelessWidget {
  const _Tag(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 5),
        decoration: BoxDecoration(
          color: const Color(0x1643D9F5),
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: const Color(0x3343D9F5)),
        ),
        child: Text(
          text,
          style: const TextStyle(
            color: Color(0xFF43D9F5),
            fontSize: 8,
            fontWeight: FontWeight.w800,
            letterSpacing: 1,
          ),
        ),
      );
}
