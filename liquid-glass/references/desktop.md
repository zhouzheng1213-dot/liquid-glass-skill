# 桌面与 Flutter

保持宿主现有技术栈，先确认需要的是应用内容上方的玻璃，还是窗口背景本身。默认只采样应用自身可见内容。

| 宿主 | 实现入口 |
|---|---|
| Electron、Tauri、WebView | 参考 [Web 示例](web.md)，在渲染层合成。保留宿主现有隔离与安全配置。 |
| Compose Desktop | 参考 [Compose](compose.md)，使用 skikoMain。根据窗口 density 把逻辑单位换成采样像素。 |
| Flutter Android 和桌面 | 使用下方本地 Dart 参考。 |
| Windows 原生、WinUI、WPF | 窗口底材按宿主已有系统材质处理。控件折射从独立内容层获得纹理，使用框架支持的像素着色器或合成层。不要递归捕获承载玻璃的根节点。 |
| macOS AppKit、SwiftUI | 优先用目标 SDK 实际提供的玻璃表面，保留自定义标签和锚点几何。没有目标 API 时使用应用内合成或系统视觉效果视图。 |
| Qt Quick、其他 GPU 场景 | 用独立背景层作为纹理源，着色器按局部坐标采样。将过渡参数作为 uniform，避免每帧重新编译或把显存读回 CPU。 |

## Flutter

[Flutter 样例](../assets/flutter/) 内含本地 vendor/prism_ui、着色器、菜单和动效组件。它是代码参考与 Flutter 包，平台 runner 需由目标工程提供。版本要求见 [pubspec.yaml](../assets/flutter/pubspec.yaml)。先在工作副本解析依赖和运行 flutter test；不要在 Skill 安装目录生成缓存。

- [popup_demo.dart](../assets/flutter/lib/popup_demo.dart) 展示菜单入口，vendor/prism_ui/lib/popup.dart、goo.dart、motion.dart 展示几何、融合与弹簧。liquid_glass_capture.dart、liquid_glass.dart 和 shaders/liquid_glass.frag 提供采样与折射。保留 shader 声明及 package 资源路径。
- [start_toggle.dart](../assets/flutter/lib/start_toggle.dart) 和 app_glyphs.dart 提供经典与绽放启停形变。只在任务需要时接入。
- 原 Flutter 分段控件与菜单保留上游逻辑。按 [材质与运动](motion.md) 应用已确认的 A 方案和慢放修复。A 方案用共享动画时钟、三个独立展开量和冻结的拖动命中区。菜单使用同一 OverlayEntry 或路由维护水滴与面板，回程保持已采样纹理，到原点再回收。

桌面检查鼠标悬停、键盘切换、Esc、窗口失焦、点外关闭、跨屏 DPI、窗口边缘及缩放。跨显示器时重新测量锚点与背景纹理，清理失效的图层。资源不足时降采样或关闭色散，保留文字清晰度和动效连续性。
