import 'package:flutter_test/flutter_test.dart';
import 'package:nevoz_ui/main.dart';

void main() {
  testWidgets('NEVOZ boot animation transitions to the desktop library',
      (tester) async {
    await tester.pumpWidget(const NevozApp());

    expect(find.text('INICIALIZANDO SEU AMBIENTE'), findsOneWidget);
    expect(find.text('SEUS AMBIENTES'), findsNothing);

    // Let the intro timer fire, then finish the cross-fade route animation.
    // The home ambient glow is intentionally infinite, so do not use pumpAndSettle.
    await tester.pump(const Duration(milliseconds: 2300));
    await tester.pump(const Duration(milliseconds: 600));
    await tester.pump();

    expect(find.text('NEVOZ'), findsOneWidget);
    expect(find.text('SEUS AMBIENTES'), findsOneWidget);
    expect(find.text('Arch Linux'), findsOneWidget);
    expect(find.text('Debian 13'), findsOneWidget);
    expect(find.text('Mint Edition'), findsOneWidget);
  });
}
