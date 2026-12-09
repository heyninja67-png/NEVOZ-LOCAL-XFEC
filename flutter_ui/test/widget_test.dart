import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nevoz_ui/main.dart';

void main() {
  testWidgets('NEVOZ cinematic boot opens the desktop library without a progress bar',
      (tester) async {
    tester.view.physicalSize = const Size(1280, 720);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(const NevozApp());

    expect(find.text('NEVOZ'), findsOneWidget);
    expect(find.text('SEU ESPAÇO DIGITAL'), findsOneWidget);
    expect(find.text('PREPARANDO A INTERFACE'), findsOneWidget);
    expect(find.byType(LinearProgressIndicator), findsNothing);
    expect(find.text('SEUS AMBIENTES'), findsNothing);

    // The intro hands off to the desktop library after its short animation.
    // Ambient glow and orbit animations loop, so pump fixed durations.
    await tester.pump(const Duration(milliseconds: 3400));
    await tester.pump(const Duration(milliseconds: 750));
    await tester.pump();

    expect(find.text('SEUS AMBIENTES'), findsOneWidget);
    expect(find.text('Arch Linux'), findsAtLeastNWidgets(1));
    expect(find.text('Debian 13'), findsOneWidget);
    expect(find.text('Mint Edition'), findsOneWidget);
    expect(find.text('Windows 10'), findsOneWidget);

    // Re-layout at a short landscape phone size similar to the NEVOZ target.
    tester.view.physicalSize = const Size(760, 340);
    await tester.pump(const Duration(milliseconds: 350));
    expect(find.text('SEUS AMBIENTES'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
