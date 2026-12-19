import 'dart:ui' show Offset;

import 'package:flutter/widgets.dart' show ValueKey;
import 'package:flutter_test/flutter_test.dart';
import 'package:motion_lab/popup_main.dart';
import 'package:prism_ui/prism_ui.dart' show PopupMenu;

void main() {
  testWidgets('Overflow returns before invoking the item', (tester) async {
    await tester.pumpWidget(const PopupLab());
    await tester.tap(find.byKey(const ValueKey('more')));
    await tester.pumpAndSettle();
    expect(find.byType(PopupMenu), findsOneWidget);
    await tester.tap(find.text('置顶'));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    expect(find.text('已选择 · 置顶'), findsNothing);
    await tester.pumpAndSettle();
    expect(find.byType(PopupMenu), findsNothing);
    expect(find.text('已选择 · 置顶'), findsOneWidget);
  });

  testWidgets('Dismiss early, then reopen and change the mode', (tester) async {
    await tester.pumpWidget(const PopupLab());
    final button = find.byKey(const ValueKey('mode'));
    await tester.tap(button);
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 100));
    await tester.tapAt(const Offset(8, 8));
    await tester.pumpAndSettle();
    expect(find.byType(PopupMenu), findsNothing);
    await tester.tap(button);
    await tester.pumpAndSettle();
    await tester.tap(find.text('全局'));
    await tester.pumpAndSettle();
    expect(find.text('全局'), findsOneWidget);
    expect(find.byType(PopupMenu), findsNothing);
  });
}
