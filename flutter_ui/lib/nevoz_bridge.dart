import 'package:flutter/services.dart';

/// Narrow interface between the Flutter presentation and the existing Android
/// runtime. Linux/Windows processes remain owned by the native engine.
class NevozBridge {
  NevozBridge._();

  static const MethodChannel _channel =
      MethodChannel('com.nevoz.app/nevoz_platform');

  static Future<Map<String, dynamic>> getStatus() async {
    try {
      final value = await _channel.invokeMapMethod<String, dynamic>('getStatus');
      return value ?? <String, dynamic>{};
    } on MissingPluginException {
      return <String, dynamic>{};
    } on PlatformException {
      return <String, dynamic>{};
    }
  }

  static Future<void> startLinux(String distroId) async {
    await _channel.invokeMethod<void>('startLinux', <String, dynamic>{
      'distro': distroId,
    });
  }

  static Future<void> startWindows() async {
    await _channel.invokeMethod<void>('startWindows');
  }

  static Future<String> getInstallerLogs(String distroId) async {
    try {
      return await _channel.invokeMethod<String>(
            'getInstallerLogs',
            <String, dynamic>{'distro': distroId},
          ) ??
          '';
    } on PlatformException catch (error) {
      return 'Não foi possível ler o diagnóstico: ${error.message ?? error.code}';
    } on MissingPluginException {
      return 'O canal nativo ainda não está disponível neste modo de execução.';
    }
  }

  static Future<void> shareInstallerLogs(String distroId) async {
    await _channel.invokeMethod<void>(
      'shareInstallerLogs',
      <String, dynamic>{'distro': distroId},
    );
  }
}
