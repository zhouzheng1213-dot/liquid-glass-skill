// Adapted 2026-12-18 from concord-net/FlClash 75e06da (GPL-3.0).
// Local callbacks and theme colors replace Riverpod, network actions and dashboard state.
import 'dart:math' as math;
import 'dart:ui' show clampDouble, lerpDouble;

import 'package:flutter/widgets.dart';
import 'package:prism_ui/icons/icons.dart';
import 'package:prism_ui/prism_ui.dart';
import 'package:prism_ui/shapes/shapes.dart' hide Cubic;

import 'app_glyphs.dart';

const outboundMorphDuration = Duration(milliseconds: 450);
const _stateDuration = Duration(milliseconds: 150);

final _startMorph = Morph(MaterialShapes.circle, MaterialShapes.cookie9Sided);

Path _morphPath(double progress) => _startMorph.toPath(progress: progress);

double _morphTurn(double progress) => progress * 2 * math.pi / 9;

class _StartPress extends StatefulWidget {
  const _StartPress({
    required this.running,
    required this.suspended,
    required this.onTap,
    required this.builder,
  });

  final bool running;
  final bool suspended;
  final VoidCallback onTap;
  final Widget Function(double overlay, BorderSide? ring) builder;

  @override
  State<_StartPress> createState() => _StartPressState();
}

class _StartPressState extends State<_StartPress> {
  var _hovered = false;
  var _focused = false;

  double get _overlay => _focused
      ? 0.1
      : _hovered
      ? 0.08
      : 0;

  @override
  Widget build(BuildContext context) {
    final colorScheme = context.colorScheme;
    final ring = _focused
        ? focusRingSide(colorScheme, fill: colorScheme.primary, standsOff: true)
        : null;
    final tooltip = widget.suspended ? '已暂停' : widget.running ? '停止' : '启动';
    return Tooltip(
      message: tooltip,
      child: Semantics(
        button: true,
        enabled: true,
        label: tooltip,
        child: PressRegion(
          onTap: widget.onTap,
          onHover: (value) => setState(() => _hovered = value),
          onFocusChange: (value) => setState(() => _focused = value),
          child: ElasticPress(
            child: TweenAnimationBuilder<double>(
              tween: Tween(end: _overlay),
              duration: context.motionDuration(_stateDuration),
              builder: (_, overlay, _) => widget.builder(overlay, ring),
            ),
          ),
        ),
      ),
    );
  }
}

/// A circle with a play glyph while stopped that grows the cookie-9 of a
/// running tunnel, the way the M3 Expressive loader morphs between shapes.
class OutboundStartToggle extends StatefulWidget {
  const OutboundStartToggle({
    super.key,
    required this.size,
    required this.running,
    required this.suspended,
    required this.onTap,
  });

  final double size;
  final bool running;
  final bool suspended;
  final VoidCallback onTap;

  @override
  State<OutboundStartToggle> createState() => _OutboundStartToggleState();
}

class _OutboundStartToggleState extends State<OutboundStartToggle>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: outboundMorphDuration,
    value: widget.running ? 1 : 0,
  );
  late final CurvedAnimation _progress = CurvedAnimation(
    parent: _controller,
    curve: Curves.easeOutBack,
    reverseCurve: Curves.easeInCubic,
  );

  @override
  void didUpdateWidget(OutboundStartToggle oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.running != widget.running) {
      widget.running ? _controller.forward() : _controller.reverse();
    }
  }

  @override
  void dispose() {
    _progress.dispose();
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = context.colorScheme;
    final size = widget.size;
    final fill = colorScheme.primary;
    final ink = colorScheme.onPrimary;
    final glyph = SizedBox.square(
      dimension: size,
      child: Center(
        child: widget.suspended
            ? GlyphIcon(
                AppGlyphs.wifiOff,
                size: size * 0.34,
                color: ink,
                fill: 1,
              )
            : TweenAnimationBuilder<double>(
                tween: Tween(end: widget.running ? 1 : 0),
                duration: outboundMorphDuration,
                curve: Curves.easeOutBack,
                builder: (_, progress, _) => GlyphIcon(
                  AppGlyphs.playPause(progress),
                  size: size * 0.34,
                  color: ink,
                  fill: 1,
                ),
              ),
      ),
    );
    return _StartPress(
      onTap: widget.onTap,
      running: widget.running,
      suspended: widget.suspended,
      builder: (overlay, ring) => AnimatedBuilder(
        animation: _progress,
        builder: (_, child) => CustomPaint(
          painter: _MorphPainter(
            progress: _progress.value,
            color: Color.alphaBlend(ink.withValues(alpha: overlay), fill),
            shadow: colorScheme.primary.withValues(alpha: 0.3),
            ring: ring,
          ),
          child: child,
        ),
        child: glyph,
      ),
    );
  }
}

class _MorphPainter extends CustomPainter {
  const _MorphPainter({
    required this.progress,
    required this.color,
    required this.shadow,
    required this.ring,
  });

  static const _shadowOffset = Offset(0, 6);
  static const _shadowBlur = 14.0;

  final double progress;
  final Color color;
  final Color shadow;
  final BorderSide? ring;

  @override
  void paint(Canvas canvas, Size size) {
    final path = _morphPath(progress);
    canvas
      ..save()
      ..translate(size.width / 2, size.height / 2)
      ..rotate(_morphTurn(progress))
      ..scale(size.width, size.height)
      ..translate(-0.5, -0.5);
    if (shadow.a > 0) {
      canvas
        ..save()
        ..translate(
          _shadowOffset.dx / size.width,
          _shadowOffset.dy / size.height,
        )
        ..drawPath(
          path,
          Paint()
            ..color = shadow
            ..maskFilter = MaskFilter.blur(
              BlurStyle.normal,
              _shadowBlur / 2 / size.width,
            ),
        )
        ..restore();
    }
    canvas.drawPath(path, Paint()..color = color);
    if (ring case final ring?) {
      strokeUnitShape(canvas, path, size.width, ring);
    }
    canvas.restore();
  }

  @override
  bool shouldRepaint(_MorphPainter oldDelegate) =>
      oldDelegate.progress != progress ||
      oldDelegate.color != color ||
      oldDelegate.shadow != shadow ||
      oldDelegate.ring != ring;
}

const _bloomSpan = Duration(milliseconds: 500);
const _discDelay = Duration(milliseconds: 40);
const _closeDuration = Duration(milliseconds: 420);
const _bloomCurve = Cubic(0.3, 1.25, 0.5, 1);

final _bloomDuration = _bloomSpan + _discDelay;

// How far through its own opening a layer that waits [delay] is at [time].
double _layerAt(double time, [Duration delay = Duration.zero]) {
  final elapsed = time * _bloomDuration.inMicroseconds - delay.inMicroseconds;
  return _bloomCurve.transform(
    clampDouble(elapsed / _bloomSpan.inMicroseconds, 0, 1),
  );
}

class BloomStartToggle extends StatefulWidget {
  const BloomStartToggle({
    super.key,
    required this.size,
    required this.running,
    required this.suspended,
    required this.onTap,
  });

  static const overhang = (_BloomPainter.cookieSize - 1) / 2;

  static const closedShare = 0.92;

  final double size;
  final bool running;
  final bool suspended;
  final VoidCallback onTap;

  @override
  State<BloomStartToggle> createState() => _BloomStartToggleState();
}

class _BloomStartToggleState extends State<BloomStartToggle>
    with SingleTickerProviderStateMixin {
  static const _glyphShare = 0.26;

  // The disc has grown past the glyph by here, so the glyph takes the color
  // that reads on it.
  static const _glyphOnDisc = 0.6;

  late final _controller = AnimationController(
    vsync: this,
    value: widget.running ? 1 : 0,
  );

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _controller
      ..duration = context.motionDuration(_bloomDuration)
      ..reverseDuration = context.motionDuration(_closeDuration);
  }

  @override
  void didUpdateWidget(BloomStartToggle oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.running != widget.running) {
      widget.running ? _controller.forward() : _controller.reverse();
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = context.colorScheme;
    final card = colorScheme.surfaceBright;
    final primary = colorScheme.primary;
    final ink = colorScheme.onPrimary;
    final size = widget.size;
    final glyph = widget.suspended ? AppGlyphs.wifiOff : AppGlyphs.power;
    return _StartPress(
      onTap: widget.onTap,
      running: widget.running,
      suspended: widget.suspended,
      builder: (overlay, ring) => AnimatedBuilder(
        animation: _controller,
        builder: (_, _) {
          final time = _controller.value;
          final disc = _layerAt(time, _discDelay);
          return CustomPaint(
            painter: _BloomPainter(
              cookie: _layerAt(time),
              disc: disc,
              color: Color.alphaBlend(ink.withValues(alpha: overlay), primary),
              discColor: card,
              ring: ring,
            ),
            child: SizedBox.square(
              dimension: size,
              child: Center(
                child: GlyphIcon(
                  glyph,
                  size: size * _glyphShare,
                  color: Color.lerp(
                    ink,
                    primary,
                    clampDouble(disc / _glyphOnDisc, 0, 1),
                  ),
                  fill: 1,
                ),
              ),
            ),
          );
        },
      ),
    );
  }
}

class _BloomPainter extends CustomPainter {
  const _BloomPainter({
    required this.cookie,
    required this.disc,
    required this.color,
    required this.discColor,
    required this.ring,
  });

  static const cookieSize = 1.1;
  static const _discSize = 0.66;

  static const _discShadow = Color(0x29000000);
  static const _discShadowOffset = Offset(0, 2);
  static const _discShadowSigma = 3.0;

  final double cookie;
  final double disc;
  final Color color;
  final Color discColor;
  final BorderSide? ring;

  @override
  void paint(Canvas canvas, Size size) {
    final center = size.center(Offset.zero);
    final path = _morphPath(cookie);
    final extent =
        size.width *
        lerpDouble(BloomStartToggle.closedShare, cookieSize, cookie)!;
    canvas
      ..save()
      ..translate(center.dx, center.dy)
      ..rotate(_morphTurn(cookie))
      ..scale(extent)
      ..translate(-0.5, -0.5)
      ..drawPath(path, Paint()..color = color);
    if (ring != null) {
      strokeUnitShape(canvas, path, extent, ring!);
    }
    canvas.restore();
    if (disc > 0) {
      final radius = size.width * _discSize / 2 * disc;
      canvas
        ..drawCircle(
          center + _discShadowOffset * disc,
          radius,
          Paint()
            ..color = _discShadow
            ..maskFilter = const MaskFilter.blur(
              BlurStyle.normal,
              _discShadowSigma,
            ),
        )
        ..drawCircle(center, radius, Paint()..color = discColor);
    }
  }

  @override
  bool shouldRepaint(_BloomPainter oldDelegate) =>
      oldDelegate.cookie != cookie ||
      oldDelegate.disc != disc ||
      oldDelegate.color != color ||
      oldDelegate.discColor != discColor ||
      oldDelegate.ring != ring;
}

const _decorationGrowth = 0.12;
const _decorationTurn = 2 * math.pi / 12;

/// The classic style's twelve lobed shape behind the start button, which turns
/// and takes the primary tint as the tunnel starts.
class CookieBackdrop extends StatelessWidget {
  const CookieBackdrop({
    super.key,
    required this.running,
    required this.size,
    required this.end,
    required this.top,
  });

  final bool running;
  final double size;
  final double end;
  final double top;

  @override
  Widget build(BuildContext context) {
    final colorScheme = context.colorScheme;
    final colors = (tone: colorScheme.surfaceContainer, card: colorScheme.surfaceBright);
    return Stack(
      clipBehavior: Clip.none,
      children: [
        PositionedDirectional(
          end: end,
          top: top,
          child: TweenAnimationBuilder<double>(
            tween: Tween(end: running ? 1 : 0),
            duration: context.motionDuration(outboundMorphDuration),
            curve: Curves.easeOutBack,
            builder: (_, progress, _) => Transform.rotate(
              angle: _decorationTurn * progress,
              child: Transform.scale(
                scale: 1 + _decorationGrowth * progress,
                child: ShapeBadge(
                  shape: MaterialShapes.cookie12Sided,
                  color: Color.lerp(
                    colors.tone,
                    Color.alphaBlend(
                      colorScheme.primary.withValues(alpha: 0.1),
                      colors.card,
                    ),
                    progress.clamp(0, 1),
                  )!,
                  size: size,
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}

const _glowSpan = Duration(milliseconds: 700);
const _glowTint = Duration(milliseconds: 450);
const _glowClose = Duration(milliseconds: 420);
const _glowCurve = Cubic(0.2, 0.9, 0.3, 1);

const _restRing = 8.0;

const _degree = math.pi / 180;

final _glowMorph = Morph(MaterialShapes.circle, MaterialShapes.cookie6Sided);

/// The bloom style's light: a disc that turns into a six-lobed cookie on start.
class GlowBackdrop extends StatefulWidget {
  const GlowBackdrop({
    super.key,
    required this.running,
    required this.centerFromEnd,
    required this.buttonSize,
  });

  final bool running;
  final double buttonSize;

  /// How far the button's center stands from the card's end edge.
  final double centerFromEnd;

  @override
  State<GlowBackdrop> createState() => _GlowBackdropState();
}

class _GlowBackdropState extends State<GlowBackdrop>
    with SingleTickerProviderStateMixin {
  late final _controller = AnimationController(
    vsync: this,
    value: widget.running ? 1 : 0,
  );

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _controller
      ..duration = context.motionDuration(_glowSpan)
      ..reverseDuration = context.motionDuration(_glowClose);
  }

  @override
  void didUpdateWidget(GlowBackdrop oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.running != widget.running) {
      widget.running ? _controller.forward() : _controller.reverse();
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = context.colorScheme;
    return RepaintBoundary(
      child: CustomPaint(
        painter: _GlowPainter(
          time: _controller,
          color: colorScheme.primary,
          strength: colorScheme.brightness == Brightness.dark ? 1.4 : 1,
          centerFromEnd: widget.centerFromEnd,
          rest:
              widget.buttonSize * BloomStartToggle.closedShare + 2 * _restRing,
          textDirection: Directionality.of(context),
        ),
      ),
    );
  }
}

class _GlowPainter extends CustomPainter {
  _GlowPainter({
    required this.time,
    required this.color,
    required this.strength,
    required this.centerFromEnd,
    required this.rest,
    required this.textDirection,
  }) : super(repaint: time);

  static const _openExtent = 1.4;
  static const _openShift = -0.064;
  static const _restTurn = -88 * _degree;
  static const _openTurn = -28 * _degree;
  static const _restCenter = 0.2;
  static const _restEdge = 0.1;
  static const _openCenter = 0.16;
  static const _openEdge = 0.03;

  final Animation<double> time;
  final Color color;
  final double strength;
  final double centerFromEnd;
  final double rest;
  final TextDirection textDirection;

  @override
  void paint(Canvas canvas, Size size) {
    final tint = clampDouble(
      time.value * _glowSpan.inMicroseconds / _glowTint.inMicroseconds,
      0,
      1,
    );
    final open = _glowCurve.transform(time.value);
    final rtl = textDirection == TextDirection.rtl;
    final paint = Paint()
      ..shader = RadialGradient(
        radius: 0.5,
        colors: [
          color.withValues(
            alpha: strength * lerpDouble(_restCenter, _openCenter, tint)!,
          ),
          color.withValues(
            alpha: strength * lerpDouble(_restEdge, _openEdge, tint)!,
          ),
        ],
      ).createShader(const Rect.fromLTWH(0, 0, 1, 1));
    canvas
      ..save()
      ..translate(
        rtl ? centerFromEnd : size.width - centerFromEnd,
        size.height / 2,
      )
      ..scale(rtl ? -1 : 1, 1)
      ..translate(_openShift * size.height * open, 0)
      ..rotate(lerpDouble(_restTurn, _openTurn, open)!)
      ..scale(lerpDouble(rest, _openExtent * size.height, open)!)
      ..translate(-0.5, -0.5)
      ..drawPath(_glowMorph.toPath(progress: open), paint)
      ..restore();
  }

  @override
  bool shouldRepaint(_GlowPainter oldDelegate) =>
      oldDelegate.color != color ||
      oldDelegate.strength != strength ||
      oldDelegate.centerFromEnd != centerFromEnd ||
      oldDelegate.rest != rest ||
      oldDelegate.textDirection != textDirection;
}

class ShapeBadge extends StatelessWidget {
  const ShapeBadge({
    super.key,
    required this.shape,
    required this.color,
    required this.size,
    this.child,
  });

  final RoundedPolygon shape;
  final Color color;
  final double size;
  final Widget? child;

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      painter: ShapePainter(path: shapePathOf(shape), color: color),
      child: SizedBox.square(
        dimension: size,
        child: child == null ? null : Center(child: child),
      ),
    );
  }
}

final _shapePaths = Expando<Path>();

Path shapePathOf(RoundedPolygon shape) => _shapePaths[shape] ??= shape.toPath();

/// Paints a path laid out in the unit square, the space [MaterialShapes]
/// are normalized to.
class ShapePainter extends CustomPainter {
  const ShapePainter({required this.path, required this.color});

  final Path path;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    canvas
      ..save()
      ..scale(size.width, size.height)
      ..drawPath(path, Paint()..color = color)
      ..restore();
  }

  @override
  bool shouldRepaint(ShapePainter oldDelegate) =>
      oldDelegate.path != path || oldDelegate.color != color;
}

/// Strokes [side] along a unit-square [path] drawn at [extent], placing it by
/// [BorderSide.strokeAlign] with a scale about the center rather than an offset.
void strokeUnitShape(Canvas canvas, Path path, double extent, BorderSide side) {
  final scale = 1 + side.width * side.strokeAlign / extent;
  canvas
    ..save()
    ..translate(0.5, 0.5)
    ..scale(scale)
    ..translate(-0.5, -0.5)
    ..drawPath(path, side.toPaint()..strokeWidth = side.width / extent / scale)
    ..restore();
}


