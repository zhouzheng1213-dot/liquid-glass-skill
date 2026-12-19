import 'dart:ui' show Offset;

import 'package:flutter_test/flutter_test.dart';
import 'package:motion_lab/main.dart';
import 'package:prism_ui/prism_ui.dart' show SegmentedControl;
import 'package:motion_lab/start_toggle.dart';

void main() {
  testWidgets('Toggle both styles without starting a network service', (tester) async {
    await tester.pumpWidget(const MotionLab());
    expect(find.text('已停止'), findsOneWidget);
    await tester.tap(find.byType(BloomStartToggle));
    // This page has repeating loading indicators, so avoid pumpAndSettle.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 750));
    expect(find.text('运行中'), findsOneWidget);
    final control = find.byType(SegmentedControl<int>);
    final size = tester.getSize(control);
    await tester.tapAt(tester.getTopLeft(control) + Offset(size.width * .25, size.height / 2));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));
    expect(find.byType(OutboundStartToggle), findsOneWidget);
    await tester.tap(find.byType(OutboundStartToggle));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 450));
    expect(find.text('已停止'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}

