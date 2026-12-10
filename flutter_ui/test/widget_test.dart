import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nevoz_ui/main.dart';

void main() {
  testWidgets('NEVOZ home screen renders its brand and system library',
      (tester) async {
    await tester.pumpWidget(const NevozApp());
    await tester.pump(const Duration(milliseconds: 800));
    expect(find.byKey(const ValueKey<String>('nevoz-brand-logo')), findsOneWidget);
    expect(find.byKey(const ValueKey<String>('nevoz-library')), findsOneWidget);
    expect(find.text('Windows 10'), findsWidgets);
    expect(find.text('Arch Linux'), findsWidgets);
    expect(find.text('Debian 13'), findsWidgets);
    expect(find.text('Linux Mint'), findsWidgets);
  });
}
