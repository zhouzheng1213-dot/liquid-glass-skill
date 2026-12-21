# Web 与浏览器内核桌面

完整交互用 [漫游志 Studio](../assets/web/studio/index.html)，保留整个 web 文件夹后可直接离线打开。首次体验可试选底栏和动效，右上角设置可重新引导。图片为缩小的场景预览。仅需轻量导航和菜单时打开 [基础示例](../assets/web/index.html)，背景由 demo.js 本地绘制。

## 完整交互移植

按 Studio 的 index.html 中的脚本顺序加载，文件共享顶层作用域。仅复制需要的逻辑到业务组件，保留必要依赖。两套示例独立运行，不混用全局初始化。

- [弹簧和滑动透镜](../assets/web/studio/studio.js) 与 [折射和手势](../assets/web/studio/optics.js) 配合。包含标签展开、横向弹性透镜及自定义，速度和主题集中在 S 中。
- [设置与引导](../assets/web/studio/studio-panel.js)、[开关和拖拽](../assets/web/studio/studio-touch.js) 及 [样式](../assets/web/studio/studio.css) 一起查看。可在原型里调整拖拽、强调色、跟随系统、折射强度和播放速度。
- [按钮到搜索或设置](../assets/web/studio/studio-tools.js) 先脱离临时图标再测真实面板。交接使用同一位置与玻璃参数。结果变化、旋转和收回时重新测量。返回路径见 [搜索结果](../assets/web/studio/studio-viewer.js)。
- [原图全屏](../assets/web/studio/studio-photo.js) 移动原有图片节点，分别插值像素和窗口。落位后恢复控件并刷新玻璃。检查快速反向时不残留第二个图层。

## 迁移

1. 以示例中的 DOM、SVG 符号、#filters、#stage 和 #nav 为模板。在页面样式后依次引入 anchor-menu.css、glass.css。DOM 就绪后依次加载 anchor-menu.js、glass.js。demo.js 只用于示例场景。默认脚本期望一套导航和一个 stage。只要菜单时抽取 AnchorMenu、menuGlass、movingGlass、refract、相关数学和样式依赖，移除导航初始化。
2. 使用单个 .hero 容器、img.pic 底图和 button.optic 触发器。原位菜单放到 document.body 顶层，避开 overflow 和 transform 祖先。菜单子按钮用 data-value。示例接入如下。

```js
const button = document.querySelector('#moreMenu')
const items = document.querySelector('#options')
const popup = LiquidGlass.attachMenu(button, items, value => {
  // Wire the action to the host application here.
})
LiquidGlass.configure({ glass: true, disp: true, strength: 24, speed: 1 })
document.querySelector('#nav').addEventListener('viewchange', e => {
  // Route by e.detail. Map data-view to real page IDs.
})
```

3. 改变布局或替换图片后调用 LiquidGlass.refresh()。路由卸载时 popup.destroy()。整页示例会注册全局监听，组件化时把它们移入生命周期并清理，避免多次初始化。给样式和 SVG ID 加项目作用域，保留菜单浮层样式。导航标签宽按实际文本测量。动态内容用 textContent。
4. Canvas 依赖可读的同源、嵌入图或已获跨域授权的图源。没有可用像素时跳过读取并退回实时背景滤镜。示例只对完整落在图片内的菜单使用动态距离场，其他区域采用背景滤镜。若图片无法访问、SVG 位移不生效或浏览器限制滤镜，使用柔和透光底色、局部高光和阴影。不要降低宿主安全设置。
5. 在 Electron、Tauri、WebView2 等宿主实际测试透明区域、窗口缩放、键盘焦点和弹层位置。应用内内容折射直接用组件背景，跨窗口模糊交给宿主已有接口。原生窗口表面见 [桌面说明](desktop.md)。

## 检查

键盘方向键切换标签，Esc 关闭菜单并恢复焦点。鼠标或触摸拖动时只能提交一次。嵌套滚动时对真实滚动容器监听，只有锚点确实移动才关闭或重新定位。处理动态背景和慢放细节见 [材质与运动](motion.md)。
