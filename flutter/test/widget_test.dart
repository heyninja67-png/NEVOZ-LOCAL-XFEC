import 'dart:ui' show Size;

import 'package:flutter_test/flutter_test.dart';
import 'package:nevoz_flutter/main.dart';

void main() {
  testWidgets('NEVOZ home foundation renders its Linux and Windows cards', (tester) async {
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(const NevozApp());
    expect(find.text('NEVOZ'), findsOneWidget);
    expect(find.text('Arch Linux'), findsOneWidget);
    expect(find.text('Debian 13'), findsOneWidget);
    expect(find.text('Ubuntu 24.04'), findsOneWidget);
    expect(find.text('Windows 10'), findsOneWidget);
  });
}
