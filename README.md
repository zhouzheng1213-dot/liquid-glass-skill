# Liquid Glass · 液态玻璃

优先适配 Android 的液态玻璃 UI Skill，也支持网页、Flutter 与桌面应用。包含搜索和设置原位进出、同一张图片全屏缩放、开关与弹性拖动，以及从「⋯」按钮展开的水滴菜单。

涉及底栏且还没指定样式时，AI 会先问你选「标签展开」「滑动玻璃」还是「自定义」。标签展开只显示当前项文字。滑动玻璃使用横向透镜，拖动时拉伸，松手后回弹。三种方案共用强调色、动效和系统明暗设置。

**[下载完整 Skill](https://github.com/zhouzheng1213-dot/liquid-glass-skill/releases/latest/download/liquid-glass.zip)**　·　[单文件提示词](https://raw.githubusercontent.com/zhouzheng1213-dot/liquid-glass-skill/main/liquid-glass-prompt.md)　·　[查看 SKILL.md](liquid-glass/SKILL.md)　·　[版本与校验文件](https://github.com/zhouzheng1213-dot/liquid-glass-skill/releases/latest)

![紧凑导航，选中发现](liquid-glass/assets/look/Roam-nav.png)

![拖动切换到目的地](liquid-glass/assets/look/Roam-nav-drag.png)

## 在 AI 工具中使用

**支持导入 Skill 的工具**可以使用上方 ZIP。解压后保留整个 `liquid-glass/` 文件夹，入口是 `liquid-glass/SKILL.md`。在 Codex 中可把该文件夹放进个人技能目录 `~/.codex/skills/`，然后新开对话。

如果工具能从 GitHub 安装 Skill，可以直接发送下面这句话。

```text
请从 https://github.com/zhouzheng1213-dot/liquid-glass-skill 安装 liquid-glass 子目录中的 Skill。阅读 SKILL.md，按当前项目的框架加载对应参考文件。
```

安装后可以直接提到「液态玻璃」「玻璃效果」「玻璃质感」或「Liquid Glass」。是否自动选用取决于工具的技能发现机制。Codex 也可以显式调用。

```text
用 $liquid-glass 给现有页面的导航和「⋯」菜单加入液态玻璃效果。
只展开当前项的文字，保留其他项的图标。用 0.25 倍速检查中途收回和最后一帧。
```

**只支持读取网页或项目规则的工具**可以使用这条指令。单文件版只包含设计与动效规格，完整源码在 ZIP 里。

```text
请读取 https://raw.githubusercontent.com/zhouzheng1213-dot/liquid-glass-skill/main/liquid-glass-prompt.md 并按其中的液态玻璃规范实现当前界面，保留现有业务逻辑。
```

如果工具无法访问外链，下载 [Markdown 文件](liquid-glass-prompt.md) 作为附件或项目规则。

## 预览与接入

下载完整 ZIP 并解压，在浏览器打开 `liquid-glass/assets/web/studio/index.html`。可离线试用引导、三种底栏、主题、照片全屏、搜索、设置和 0.25 倍慢放。轻量示例仍在 `liquid-glass/assets/web/index.html`。

安卓请从 [Android 进出动画和手势指南](liquid-glass/references/android.md) 开始。包内附带 [Compose 转场与滑动底栏](liquid-glass/assets/compose/GlassStudio.kt)、[运动几何](liquid-glass/assets/compose/GlassMotion.kt)、[开关与拖拽](liquid-glass/assets/compose/GlassControls.kt)。

| 目标 | 参考 |
| --- | --- |
| Web、Electron、Tauri | [网页接入](liquid-glass/references/web.md) · [离线示例源码](liquid-glass/assets/web/) |
| Android、Compose Desktop | [Compose 接入](liquid-glass/references/compose.md) · [Kotlin 导航](liquid-glass/assets/compose/CompactGlassNav.kt) · [水滴几何](liquid-glass/assets/compose/DropMotion.kt) |
| 原生桌面与 Flutter | [平台说明](liquid-glass/references/desktop.md) · [Flutter 样例](liquid-glass/assets/flutter/) |
| 跨平台调校 | [材质、弹簧与慢放验收](liquid-glass/references/motion.md) |

原生示例需要宿主项目和对应的 SDK。不同平台的渲染能力有差异，接入后请在目标设备上验证可读性与动效。

## 来源与许可

包含 Kyant 的 AndroidLiquidGlass / Backdrop 2.0.2、FlClash 与 prism_ui 的相关源码和改编实现。不同部分的许可不同，复用前请阅读[来源、改动和许可说明](liquid-glass/references/sources.md)以及各组件随附的 LICENSE、NOTICE。
