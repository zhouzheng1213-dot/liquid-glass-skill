# 来源、改动与许可文件

按使用的组件核对许可，不要把所有素材统一标成 Apache-2.0。资源只引用 UI 相关代码，未打包代理引擎、应用配置、签名或外部仓库历史。

| 范围 | 来源及本包改动 | 随附文件 |
|---|---|---|
| Compose | Kyant 的 [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 本地 2.0.2 源码。backdrop-2.0.2 下保留原 Kotlin 与构建参考。CompactGlassNav.kt 是新增的紧凑导航模板。 | [Apache-2.0](../assets/compose/backdrop-2.0.2/LICENSE) |
| Flutter | [FlClash 75e06da](https://github.com/concord-net/FlClash/tree/75e06dad8d33cb9967868e1c9e45e313b7fc7b99) 的启停和菜单样例改编，去除服务与状态管理依赖。[prism_ui 56c7cde](https://github.com/chen08209/prism_ui/tree/56c7cded544e94a50071433107fa3757db9b00b3) 为本地 UI 库。 | [FlClash 许可](../assets/flutter/LICENSE)、[prism_ui 许可](../assets/flutter/vendor/prism_ui/LICENSE)、[NOTICE](../assets/flutter/vendor/prism_ui/NOTICE) 和源文件内的第三方声明 |
| Web 与 DropMotion.kt | 光学采样改编自 Kyant 2.0.2，菜单弹簧与融合借鉴上述 prism_ui。网页新增单层紧凑导航、可中断的连续轮廓与慢放修复。Kotlin 水滴模型由该网页版本移植。 | [GPL-3.0](../assets/web/LICENSE-GPL-3.0.txt)、[Apache-2.0](../assets/web/LICENSE-Apache-2.0.txt)、[NOTICE](../assets/web/NOTICE) |
| 对照图 | assets/look 为漫游志网页局部渲染，背景取自 [Unsplash 山湖照片](https://images.unsplash.com/photo-1501785888041-af3ef285b470)。 | 仅用来核对样式。目标应用使用自己的内容。 |

导入源码时保留对应声明与修改记录。项目不接受 GPL 代码时，避免复制或翻译本包的 GPL 实现，选用符合项目要求的独立组件。只需要原生折射和导航时，可以单独使用 Compose 的 Backdrop 与 CompactGlassNav.kt，不必引入 DropMotion.kt、Flutter 或 Web 示例。
