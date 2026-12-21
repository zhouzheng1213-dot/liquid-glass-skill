# 素音 UI 与动效

底栏选第 3 项或描述为图标和文字常驻、玻璃跟手滑动时用 B 的图文版。用户只说滑动时，先对比纯图标和图文常驻。用户只要播放器、菜单、按压或转场时，只取对应段。宿主已经有同类实现时移植差异，保持现有路由、主题和设置。

## 图文底栏

Android Compose 从 [PureGlassDock.kt](../assets/compose/pure/liquid/PureGlassDock.kt) 调用。延续 [Compose 接入](compose.md) 的单份 Backdrop 与 Shapes。包名为 `liquidglass.pure.liquid`。整套示例依赖 Compose UI、Foundation、Animation、Material 3、协程及 Material Icons 的 MoreHoriz 和 Favorite 系列图标，可替换成宿主矢量图。Android 传感器和 RuntimeShader 代码只放 androidMain。

只用底栏时取 [liquid 目录](../assets/compose/pure/liquid/) 的 PureGlassDock、LiquidBottomTabs、LiquidBottomTab、LiquidOpticsEngine、DampedDragAnimation、DragGestureInspector 和 InteractiveHighlight。另取 LiquidJellyDrag 中的 JellyTransform、LiquidJellyMath 和 [UiMoments](../assets/compose/pure/motion/UiMoments.kt) 中的 rememberElasticPressDip 及对应 import，同模块编译。整套采用时保留 [pure 的包结构](../assets/compose/pure/)，避免引入第二份依赖。通用版与素音版各有 GlassBox、DropMotion 等类型，显式导入或取别名。

`Page` 和 `NavIcon` 由宿主提供，`page` 为当前导航索引，实际接入时让路由持有唯一选中状态。图标的 contentDescription 置空，名称由常驻文字提供。图标槽只绘制，不能自行绑定点击、埋点或启动副作用。

```kotlin
val scene = rememberLayerBackdrop()
Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().layerBackdrop(scene)) { Page() }
    PureGlassDock(
        backdrop = scene,
        labels = listOf("发现", "曲库", "我的"),
        selected = page,
        onSelect = { page = it },
        accent = accent,
        dark = dark,
        motion = motion,
        elastic = elastic,
        modifier = Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding().padding(bottom = 16.dp)
    ) { i, active, tint, size ->
        NavIcon(i, active, tint, size)
    }
}
```

- [底栏实现](../assets/compose/pure/liquid/LiquidBottomTabs.kt) 用内容背景和强调色图文副本合成移动透镜。副本不接收点击，不进入无障碍树。切换时保持命中区不动，拖动选中透镜预览位置，松手只提交一次，取消或外部导航改变时以宿主为准。接到异步路由时先同步更新显示索引，路由拒绝后回滚。
- `elastic=false` 关闭整条底栏的外拉，保留透镜滑动。`motion=false` 直接切换图文，保留静态玻璃。API 31 以下用实色圆角底，31–32 使用可用的模糊及静态边缘，33 起视设备开启折射和扫光。字体比例超过 1.35 时用可增高图文行。窄屏、长文字要测真实字宽，放不下时扩宽或改布局，保证每项至少 48 dp。
- [光学实现](../assets/compose/pure/liquid/LiquidOpticsEngine.kt) 默认 45°。需要重力追光时仅在前台、允许动态效果时接入 ProvideTiltLightDirection。每个页面共用一个监听器，离开前台取消注册，优先重力感应，缺失时用加速度，均不可用时保留固定光。不要为网页自动索要运动权限。
- [浅色示例](../assets/compose/pure/theme/Theme.kt) 用暖瓷白 #F7F6F3、白卡片、#E9E7E2 细分隔线、#18181A 标题和 #6E6E73 次级正文。字号参考 32、21、16、14、12 sp。绯红 #FA233B 可换成 [其余强调色](../assets/compose/pure/theme/ThemeAccent.kt)。优先使用宿主主题和强调色，避免把示例的全局浅色主题覆盖到宿主或深色页面。动效启用时颜色可用 420 ms 过渡。

## 同一进度控制容器、封面与文字

[几何](../assets/compose/pure/liquid/GlassFluidMotion.kt) 使用相对同一根布局的物理 px。源和目标有效后再启动，避免把 dp、屏幕绝对坐标与根坐标混在一起。所有状态由一个进度驱动，拖动返回和系统返回共用该进度。

1. 搜索、设置和二级页面用 [rememberGlassPanelFlight 与 GlassPanelFlightOverlay](../assets/compose/pure/liquid/GlassFluidComponents.kt)。持续组合进度对象，将 `progressProvider = { progress.value }` 传给绘制层。按钮用 computeToolFlightBounds，整张卡片用 CardExpandFlightOverlay 与 computeCardExpandBounds。给定最终约束，不逐帧重排列表。首个打开动作前先以关闭状态挂载，收回后在 onLanded(false) 中释放内容和焦点。禁用动效时直达目标。
2. 迷你播放器或悬浮摘要展开详情用 `computeSynchronizedPlayerFlight(mini, full, miniCover, fullCover, p, density, lyricsMode)`。按 shell 裁切，按 cover 对同一张方图做真实位置与大小变换。层内坐标要减去 shell 的左上角。分清容器材质的透明度和封面本身的透明度。歌词模式传入顶部小封面终点。收回时用 computeCollapseFlipDeg 同步翻回正面，用 computeCapsuleTuck 让标题和控制键回到胶囊。不要再平行启动第二条封面动画。
3. 独立卡片封面使用 [HeroArcMath.interpolate](../assets/compose/pure/HeroBounds.kt) 的二次贝塞尔弧线。BadgeFlightMath 负责角标。自由比例图片全屏继续用通用 photoFrame，保留原始裁切和不透明图像。回位后再恢复源标题和操作。
4. [WaterDropMenuOverlay](../assets/compose/pure/liquid/WaterDropMenu.kt) 用中心点和宽高、圆角均为 dp 的 DropPane。提供同根 backdrop、anchorSkinAlphaState、可选 anchorRimSweepState 和 onDismiss。根据空间选 TOP_END、BOTTOM_END 或 BOTTOM_CENTER，先约束宽高及安全区。把图标和边光分别绑定到对应状态，不能再画完整按钮边框。弹层保持挂载，关闭时保留锚点。`motionEnabled` 接入动效偏好，`durationScale` 传手写循环使用的时长倍率，0 直接到终点，4 为四分之一速度。收回期间阻止重复打开，路由和焦点由宿主负责。

## 小控件

- 有背景采样时优先 GlassLiquidSwitch，传 label、checked、onCheckedChange、backdrop、accent、motion。另有 [简化开关](../assets/compose/pure/motion/LiquidSwitch.kt)，不叠加。整行只设置一个切换动作。进度条用 [LiquidSlider](../assets/compose/pure/liquid/LiquidSlider.kt)，拖动更新预览，松手提交，取消恢复已提交值。
- [LiquidButton](../assets/compose/pure/liquid/LiquidButton.kt) 和 [liquidJellyDrag](../assets/compose/pure/liquid/LiquidJellyDrag.kt) 用于搜索、更多和卡片。拖拽修饰符放在裁切和材质之前，保留滚动优先级。已有弹性的按钮无需第二个拖动识别器。
- UiMoments 提供 pressScaleClickable、LikeBurstIcon 和 LeafSegmentedControl。另有 [轻触闪光](../assets/compose/pure/motion/InkSparkle.kt) 和 [下拉刷新](../assets/compose/pure/motion/ElasticPullToRefresh.kt)。按需选一种反馈。关闭动效时对未内置开关的组件改用普通语义控件，保留点击、选中、刷新和进度修改。

## 验收

检查原位来回、快速反向、外部切页、取消、RTL、字体放大、切换主题和低版本降级。0.25× 下逐帧核对搜索框、首行、封面和关闭键。检查菜单中途回收是否闪白，拖动时透镜及底板是否分离，TalkBack 是否只读出一组标签。编译和几何测试无法验证手机的折射、传感器响应或帧率，设备验收单独记录。复用前读 [来源与许可](sources.md)。
