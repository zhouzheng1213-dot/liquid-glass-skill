# Web 与浏览器内核桌面

打开 [index.html](../assets/web/index.html) 即可离线体验。所有依赖位于同一目录。可单独复制整个 web 目录作为示例。背景由 demo.js 本地绘制，没有远程请求。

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
