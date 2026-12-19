// Gallery for the FlClash motion samples. No network or native service calls.

import 'package:flutter/widgets.dart';
import 'package:prism_ui/icons/icons.dart';
import 'package:prism_ui/prism_ui.dart';
import 'app_glyphs.dart';
import 'start_toggle.dart';
import 'popup_demo.dart';
import 'strings.dart';

void main() => runApp(const MotionLab());

class MotionLab extends StatefulWidget {
  const MotionLab({super.key});

  @override
  State<MotionLab> createState() => _MotionLabState();
}

class _MotionLabState extends State<MotionLab> {
  bool dark = false;
  bool glass = true;

  ThemeData _theme(Brightness brightness) => ThemeData(
    colorScheme: ColorScheme.fromSeed(
      seedColor: const Color(0xFFF44847),
      style: ColorStyle.vivid,
      brightness: brightness,
    ),
  );

  late final lightTheme = _theme(Brightness.light);
  late final darkTheme = _theme(Brightness.dark);

  @override
  Widget build(BuildContext context) => PrismApp(
    title: 'FlClash · 动效实验室',
    debugShowCheckedModeBanner: false,
    theme: lightTheme,
    darkTheme: darkTheme,
    themeMode: dark ? ThemeMode.dark : ThemeMode.light,
    liquidGlass: glass ? LiquidGlassQuality.standard : null,
    localizationsDelegates: const [DemoStringsDelegate()],
    builder: (context, child) {
      final size = MediaQuery.sizeOf(context);
      return ViewScope(size: size, isMobile: size.width < 600, child: child!);
    },
    home: _Gallery(
      glass: glass,
      dark: dark,
      onGlass: (v) => setState(() => glass = v),
      onDark: (v) => setState(() => dark = v),
    ),
  );
}

class _Gallery extends StatefulWidget {
  const _Gallery({
    required this.glass,
    required this.dark,
    required this.onGlass,
    required this.onDark,
  });

  final bool glass;
  final bool dark;
  final ValueChanged<bool> onGlass;
  final ValueChanged<bool> onDark;

  @override
  State<_Gallery> createState() => _GalleryState();
}

class _GalleryState extends State<_Gallery> {
  bool running = false;
  int style = 1;
  int tab = 0;
  double scale = .5;

  void toggle() => setState(() => running = !running);

  Widget _hero(BuildContext context) {
    final colors = context.colorScheme;
    final size = 66 + 40 * scale;
    return Surface(
      color: colors.surfaceBright,
      shape: AppShape.xl,
      clipBehavior: Clip.antiAlias,
      child: SizedBox(
        height: 182,
        child: Stack(fit: StackFit.expand, children: [
          if (style == 1)
            GlowBackdrop(running: running, buttonSize: size, centerFromEnd: 82)
          else
            CookieBackdrop(running: running, size: 166, end: -1, top: 8),
          Align(
            alignment: AlignmentDirectional.centerEnd,
            child: SizedBox(
              width: 164,
              child: Center(
                child: style == 1
                    ? BloomStartToggle(
                        size: size, running: running, suspended: false, onTap: toggle,
                      )
                    : OutboundStartToggle(
                        size: size, running: running, suspended: false, onTap: toggle,
                      ),
              ),
            ),
          ),
          PositionedDirectional(
            start: 18, end: 155, top: 0, bottom: 0,
            child: FittedBox(
              fit: BoxFit.scaleDown,
              alignment: AlignmentDirectional.centerStart,
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(running ? '运行中' : '已停止',
                    style: const TextStyle(fontSize: 26, fontWeight: FontWeight.w700)),
                const SizedBox(height: 8),
                const Text('本地演示'),
              ]),
            ),
          ),
        ]),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    return Surface(
      color: colors.surfaceContainer,
      child: SafeArea(
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 540),
            child: ListView(
              padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 24),
              children: [
                const Text('FlClash  /  动效实验室',
                    style: TextStyle(fontSize: 24, fontWeight: FontWeight.w700)),
                const SizedBox(height: 24),
                SegmentedControl<int>(
                  segments: const [(0, '经典'), (1, '绽放')],
                  value: style,
                  onChanged: (i) => setState(() => style = i),
                ),
                const SizedBox(height: 18),
                _hero(context),
                const SizedBox(height: 16),
                Surface(
                  color: colors.surfaceBright,
                  shape: AppShape.xl,
                  child: Column(children: [
                    ListRow(
                      title: const Text('深色主题'),
                      trailing: Switch(value: widget.dark, onChanged: widget.onDark),
                    ),
                    ListRow(
                      title: const Text('液态玻璃'),
                      trailing: Switch(value: widget.glass, onChanged: widget.onGlass),
                    ),
                    Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
                      child: Row(children: [
                        const Text('按钮大小'),
                        const SizedBox(width: 20),
                        Expanded(child: Slider(
                          value: scale,
                          onChanged: (v) => setState(() => scale = v),
                        )),
                      ]),
                    ),
                    const ListRow(
                      leading: ActivityIndicator(size: 28),
                      title: SkeletonPill(width: 96, height: 14),
                      subtitle: SkeletonPill(width: 136, height: 9),
                    ),
                    const Padding(
                      padding: EdgeInsets.fromLTRB(16, 8, 16, 20),
                      child: LinearProgressIndicator(),
                    ),
                  ]),
                ),
                const SizedBox(height: 16),
                const PopupDemo(),
                const SizedBox(height: 16),
                _action(context, '打开弹层', () {
                  showSheet<void>(
                    context: context,
                    builder: (ctx) => _Detail(close: () => ctx.safeNestedPop()),
                  );
                }),
                for (final kind in OpenContainerTransition.values) ...[
                  const SizedBox(height: 12),
                  OpenContainer<void>(
                    closedShape: AppShape.lg,
                    transition: kind,
                    closedBuilder: (ctx, open) => _action(ctx,
                        kind == OpenContainerTransition.zoom ? '从卡片放大' : '推入页面',
                        open),
                    openBuilder: (_, close) => _Detail(close: () => close()),
                  ),
                ],
                const SizedBox(height: 20),
                Center(child: Text(['概览', '节点', '配置', '设置'][tab])),
                NavigationDock(
                  destinations: const [
                    NavigationDockDestination(glyph: AppGlyphs.dashboard, label: '概览'),
                    NavigationDockDestination(glyph: AppGlyphs.proxies, label: '节点'),
                    NavigationDockDestination(glyph: AppGlyphs.profiles, label: '配置'),
                    NavigationDockDestination(glyph: AppGlyphs.settings, label: '设置'),
                  ],
                  selectedIndex: tab,
                  onSelected: (i) => setState(() => tab = i),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

Widget _action(BuildContext context, String label, VoidCallback onTap) =>
    PressSurface(
      fill: context.colorScheme.surfaceBright,
      shape: AppShape.lg,
      onPressed: onTap,
      child: ListRow(
        title: Text(label),
        trailing: const GlyphIcon(Glyphs.chevronForward),
      ),
    );

class _Detail extends StatelessWidget {
  const _Detail({required this.close});
  final VoidCallback close;

  @override
  Widget build(BuildContext context) => Surface(
    color: context.colorScheme.surfaceContainer,
    child: SafeArea(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          const Text('接力加载', style: TextStyle(fontSize: 22)),
          const SizedBox(height: 16),
          const ActivityIndicator.page(),
          const SizedBox(height: 24),
          _action(context, '返回', close),
        ]),
      ),
    ),
  );
}
