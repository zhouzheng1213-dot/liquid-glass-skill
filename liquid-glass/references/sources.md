# 来源、改动与许可文件

按使用的组件核对许可，不要把所有素材统一标成 Apache-2.0。资源只引用 UI 相关代码，未打包代理引擎、应用配置、签名或外部仓库历史。

| 范围 | 来源及本包改动 | 随附文件 |
|---|---|---|
| Compose | Kyant 的 [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 本地 2.0.2 源码。backdrop-2.0.2 下保留原 Kotlin 与构建参考。CompactGlassNav.kt 是新增的紧凑导航模板。 | [Apache-2.0](../assets/compose/backdrop-2.0.2/LICENSE) |
| Flutter | [FlClash 75e06da](https://github.com/concord-net/FlClash/tree/75e06dad8d33cb9967868e1c9e45e313b7fc7b99) 的启停和菜单样例改编，去除服务与状态管理依赖。[prism_ui 56c7cde](https://github.com/chen08209/prism_ui/tree/56c7cded544e94a50071433107fa3757db9b00b3) 为本地 UI 库。 | [FlClash 许可](../assets/flutter/LICENSE)、[prism_ui 许可](../assets/flutter/vendor/prism_ui/LICENSE)、[NOTICE](../assets/flutter/vendor/prism_ui/NOTICE) 和源文件内的第三方声明 |
| Web 与 DropMotion.kt | 光学采样改编自 Kyant 2.0.2，菜单弹簧与融合借鉴上述 prism_ui。网页新增单层紧凑导航、可中断的连续轮廓与慢放修复。Kotlin 水滴模型由该网页版本移植。 | [GPL-3.0](../assets/web/LICENSE-GPL-3.0.txt)、[Apache-2.0](../assets/web/LICENSE-Apache-2.0.txt)、[NOTICE](../assets/web/NOTICE) |
| 对照图 | assets/look 为漫游志网页局部渲染，背景取自 [Unsplash 山湖照片](https://images.unsplash.com/photo-1501785888041-af3ef285b470)。 | 仅用来核对样式。目标应用使用自己的内容。 |

新版 GlassMotion.kt 与 GlassStudio.kt 提供独立的转场几何、Compose 图片与面板层和横向透镜，采用 Apache-2.0。GlassControls.kt 改编 prism_ui 开关和阻尼拖拽，按 GPL-3.0 分发。Studio 的菜单、手势、开关沿用上述来源与声明，新增原图回位、修正弹窗末帧及主题偏好。网页示例代码按 GPL-3.0 提供。Studio 中的缩略照片仅作界面示例，来自 Unsplash，具体来源在离线示例页脚「影像与动效」中，图片不适用代码许可。移植时使用项目自己的素材。

## 素音参考移植

[素音组件](pure.md) 来自用户提供的 PureMusic AI Reference Kit 的 17 个界面文件、共享边界与弧线计算、强调色枚举。包内调整了命名空间、导航入口、取消与外部选择同步、扫光读取、动效开关和菜单交接。未引入音乐业务、网络接口、音频、安装包、签名材料或整套工程。

底栏及光学代码沿用 Kyant AndroidLiquidGlass 的基础组件，水滴及部分手势与上面的 FlClash、prism_ui 实现相关。UiMoments 源注释注明 Like Burst 与 Leaf Tabs 的设计参考为 guanmo-ai/ui-moments。此本地移植未给用户项目新增公开许可。再分发前逐项核对权利与第三方声明。

导入源码时保留对应声明与修改记录。项目不接受 GPL 代码时，避免复制或翻译本包的 GPL 实现，选用符合项目要求的独立组件。
