# Android 和 Compose Desktop

先按 [Android 交互说明](android.md) 选择底栏和进出路径。方案 A 见下文。方案 B 使用同目录的 [GlassStudio.kt](../assets/compose/GlassStudio.kt) 与 [GlassMotion.kt](../assets/compose/GlassMotion.kt)，将示例里的 CompactGlassNav 改为 SlidingGlassNav，传入当前 accent、dark、motion 与 elastic。A 的 reduceMotion 与 B 的 motion 含义相反。A 的选中色替换为宿主强调色。两者的图标槽签名一致。

[Backdrop 2.0.2](../assets/compose/backdrop-2.0.2/) 包含库的 commonMain、androidMain、skikoMain 源码，示例 Kotlin 文件和依赖版本参考。它是源码快照，未包含完整 Gradle 工程、壁纸资源、APK 或预下载依赖。先查宿主版本。已有匹配库时直接复用，避免把同一库源码和 Maven 依赖重复加入。

## 素音图文版

底栏选第 3 项图文常驻时，Android 用 [PureGlassDock](../assets/compose/pure/liquid/PureGlassDock.kt) 替换下方的导航调用，传入 motion、elastic、dark、accent。完整示例、依赖边界和手势行为见 [素音接入说明](pure.md)。桌面端复用几何和光学参数，保留桌面图形接口。

## 接入常规控件

包内 [模块配置](../assets/compose/backdrop-2.0.2/backdrop/build.gradle.kts) 的坐标为 `io.github.kyant0:backdrop:2.0.2`。在应用已有依赖管理中确认能解析匹配的 Android 或桌面变体，再加入对应源集。使用上游 Capsule 等类型的组件还要核对 `io.github.kyant0:shapes:1.2.1`。不需要把上游发布、签名或应用插件移入目标项目。

- 在同一 Compose 绘制树内用 rememberLayerBackdrop() 记住背景。给背景内容加 Modifier.layerBackdrop(backdrop)，把玻璃控件放在上层兄弟节点。避免把控件自身录进背景。
- [紧凑导航模板](../assets/compose/CompactGlassNav.kt) 提供三项收展、拖动、取消与可访问性。调用时传入 labels、selected、onSelect、overImage 及图标槽。图标槽按 index、filled、tint、modifier 绘制，语义由父按钮承担。根据真实字宽调整宽度，尤其是长标签和放大字体。以下示意使用宿主已有的 Page 和 NavIcon。

```kotlin
val scene = rememberLayerBackdrop()
Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().layerBackdrop(scene)) { Page() }
    CompactGlassNav(
        backdrop = scene,
        labels = listOf("发现", "目的地", "收藏"),
        selected = selectedIndex,
        onSelect = { selectedIndex = it },
        overImage = navOverImage,
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp)
    ) { index, filled, tint, size ->
        NavIcon(index, filled, tint, size)
    }
}
```

背景 API 在 com.kyant.backdrop.backdrops 包，导航模板位于 liquidglass 包。Android Imports 与桌面 Imports 沿用宿主 Compose 版本。模板依赖 Compose Foundation、UI、Runtime 和 Animation Core。

## 水滴菜单

[DropMotion.kt](../assets/compose/DropMotion.kt) 是纯 Kotlin 几何模型。它不创建窗口，也不执行菜单动作。输入为同一坐标系内中心点 x、y、宽、高和圆角，单位 dp。参考以下调用约定。

```kotlin
val motion = DropMotion(anchor, target)
val openFrame = motion.opening(elapsedSeconds * speed, pressed)
// Save the last actually drawn frame once on dismiss, then reset elapsed time.
val returnFrame = motion.closing(returnSeconds * speed, frozenFrame)
```

使用帧时钟，speed 类型为 Double。展开在 0.45 秒封顶，回程在 0.50 秒封顶。关闭时保存的 frozenFrame 可以是任意中间帧。按 frame.plate 变换行内容，用 rows 和 contentScale 控制显示。圆点跟随 drop 和 dots。用 surface 和 originalSkin 交叠材质。distance 小于零即形状内部。将距离函数放到着色器或转成矢量遮罩，避免逐像素分配 Kotlin 对象。最后 100 ms 的收敛用 smoothstep 近似网页曲线，真实按键状态和焦点管理由宿主提供。

## 实现边界

- 按包内 androidMain/Platform.kt，API 33 起有 RuntimeShader 分支，31–32 可用 RenderEffect 模糊，较低版本用可读的实色或半透明底和轻阴影。运行时检查 isRuntimeShaderSupported() 与 isRenderEffectSupported()。skikoMain 有独立实现。
- 默认 lens 只接受受支持的圆角形状。水滴为两形状的平滑并集，须用自定义 SDF 或同源纹理加遮罩。参考 commonMain 下 backdrop/internal/Shaders.kt、app 的 catalog/utils/SdfShader.kt 和对应平台实现。跨窗口浮层不能假设能采集下层，优先同一根布局中的覆盖层。
- 在 app/src/commonMain/kotlin/com/kyant/backdrop/catalog 下可查 components/LiquidButton.kt、LiquidToggle.kt、LiquidSlider.kt、utils/InteractiveHighlight.kt 和 DampedDragAnimation.kt。LiquidBottomTabs.kt 只用作折射与手势参考。默认 A 方案没有原示例的移动透镜。
- 用项目已有测试和构建任务验证目标变体，检查返回手势、窗口缩放、系统导航区域、字号和减少动效。
