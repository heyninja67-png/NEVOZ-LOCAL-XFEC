import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nevoz_ui/main.dart';

void main() {
  testWidgets('NEVOZ home screen renders its brand and desktop library',
      (tester) async {
    await tester.pumpWidget(const NevozApp());
    expect(find.byKey(const ValueKey<String>('nevoz-brand-logo')), findsOneWidget);
    expect(find.text('SEUS AMBIENTES'), findsOneWidget);
    expect(find.text('Arch Linux'), findsOneWidget);
    expect(find.text('Debian 13'), findsOneWidget);
    expect(find.text('Mint Edition'), findsOneWidget);
  });
}
