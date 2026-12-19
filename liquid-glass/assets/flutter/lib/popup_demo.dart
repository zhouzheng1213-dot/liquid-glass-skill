// GPL-3.0. Adapted from FlClash 75e06da, scaffold_actions.dart and list_item.dart.
import 'package:flutter/widgets.dart';
import 'package:prism_ui/icons/icons.dart';
import 'package:prism_ui/prism_ui.dart';

/// FlClash's top-bar overflow button and option picker share one route.
class AnchorMenu extends StatelessWidget {
  const AnchorMenu({
    super.key,
    required this.items,
    this.value,
    this.placement = PopupPlacement.overAnchorEnd,
  });

  final List<PopupMenuItem> items;
  final String? value;
  final PopupPlacement placement;

  @override
  Widget build(BuildContext context) {
    final label = value;
    return PopupAnchor(
      placement: placement,
      targetBuilder: (open) => label == null
          ? IconButton(
              tooltip: UiLocalizations.of(context).more,
              onPressed: open,
              icon: const BarItemGlyph(child: GlyphIcon(Glyphs.more)),
            )
          : TextButton(
              onPressed: open,
              style: ButtonStyle.from(
                foregroundColor: context.colorScheme.onSurfaceVariant,
                textStyle: context.listTitleStyle,
                padding: const EdgeInsets.symmetric(horizontal: 8),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                spacing: 4,
                children: [
                  Flexible(
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 128),
                      child: PopupValueText(
                        label,
                        alignment: AlignmentDirectional.centerEnd,
                      ),
                    ),
                  ),
                  const GlyphIcon(Glyphs.picker),
                ],
              ),
            ),
      popupBuilder: (_) => PopupMenu(items: items),
    );
  }
}

class PopupDemo extends StatefulWidget {
  const PopupDemo({super.key});

  @override
  State<PopupDemo> createState() => _PopupDemoState();
}

class _PopupDemoState extends State<PopupDemo> {
  static const modes = ['规则', '全局', '直连'];
  String mode = modes.first;
  String selected = '点击右侧按钮';

  void pick(String label) {
    if (mounted) setState(() => selected = '已选择 · $label');
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    return Surface(
      shape: AppShape.xl,
      color: colors.surfaceBright,
      child: Padding(
        padding: const EdgeInsets.fromLTRB(18, 12, 12, 12),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Row(children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Text('更多操作', style: TextStyle(fontWeight: FontWeight.w600)),
                    Text(selected, style: TextStyle(fontSize: 12, color: colors.onSurfaceVariant)),
                  ],
                ),
              ),
              AnchorMenu(
                key: const ValueKey('more'),
                items: [
                  PopupMenuItem(label: '搜索', glyph: Glyphs.search, onPressed: () => pick('搜索')),
                  PopupMenuItem(label: '置顶', glyph: Glyphs.pin, onPressed: () => pick('置顶')),
                  PopupMenuItem(label: '复制', glyph: Glyphs.copy, onPressed: () => pick('复制')),
                ],
              ),
            ]),
            const SizedBox(height: 12),
            Row(children: [
              const Expanded(child: Text('出站模式')),
              AnchorMenu(
                key: const ValueKey('mode'),
                value: mode,
                items: [
                  for (final option in modes)
                    PopupMenuItem(
                      label: option,
                      checked: mode == option,
                      onPressed: () {
                        if (mounted) setState(() => mode = option);
                      },
                    ),
                ],
              ),
            ]),
          ],
        ),
      ),
    );
  }
}
