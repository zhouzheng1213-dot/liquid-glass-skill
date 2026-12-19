import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';
import 'popup_demo.dart';
import 'strings.dart';

void main() => runApp(const PopupLab());

class PopupLab extends StatelessWidget {
  const PopupLab({super.key});

  @override
  Widget build(BuildContext context) => PrismApp(
    title: 'FlClash · 按钮菜单',
    theme: ThemeData(
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xFFF44847),
        style: ColorStyle.vivid,
      ),
    ),
    liquidGlass: LiquidGlassQuality.standard,
    localizationsDelegates: const [DemoStringsDelegate()],
    debugShowCheckedModeBanner: false,
    builder: (context, child) {
      final size = MediaQuery.sizeOf(context);
      return ViewScope(size: size, isMobile: size.width < 600, child: child!);
    },
    home: const _PopupPage(),
  );
}

class _PopupPage extends StatelessWidget {
  const _PopupPage();

  @override
  Widget build(BuildContext context) => Surface(
    color: context.colorScheme.surfaceContainer,
    child: SafeArea(
      child: Align(
        alignment: const Alignment(0, -0.48),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(18),
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 420),
            child: const Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text('按钮菜单', style: TextStyle(fontSize: 24, fontWeight: FontWeight.w700)),
                SizedBox(height: 16),
                PopupDemo(),
                SizedBox(height: 16),
                Text('点「⋯」或当前模式。选择一项或点空白处，观察菜单收回原位。'),
              ],
            ),
          ),
        ),
      ),
    ),
  );
}
