# TODO：液态玻璃效果实施规划

> 基于 Backdrop 库（Kyant0/AndroidLiquidGlass）的调研结论制定，作为独立个性化设置落地。
> 调研时间：2026-10-14；实施时间：2026-12-02（见文末「实施状态」）。
> 实施前先重读本文件与「参考」一节。

## 0. 目标与范围

- 为**悬浮工具栏（Dock）**实现真实液态玻璃效果（背景模糊 + 折射 + 高光），落地为「设置 → 外观 → 界面风格 → 液态玻璃」。
- 主页通知卡片已接入 Compose Backdrop（API 31+）；API 24–30 保留 RecyclerView + 原生 View 样式回退。
- 卡片自身的「液态玻璃」仍属于「卡片样式」，与界面风格相互独立。

## 1. 硬约束（实施前必读）

| 约束 | 说明 | 对策 |
|---|---|---|
| 纯 Compose 库 | Backdrop 只有 Compose API，无 View 体系支持 | Dock 已是 Compose ✔；卡片是 View 体系 ✗ |
| API 版本 | 效果基于 RenderEffect，**仅 API 31+**；lens 折射/色差需 **API 33+**（RuntimeShader） | `SDK_INT >= 31` 才启用，低版本回退现有纯色 Dock；lens 单独按 33+ 判断 |
| 采样范围 | backdrop 只能看到**同一 Compose 树内**的内容；系统壁纸在 window 层采样不到 | 玻璃组件的 backdrop 必须先绘制壁纸/底色再 `drawContent()` |
| 循环捕获 | 玻璃上叠玻璃（如 Dock 上再有玻璃徽标）用 `layerBackdrop` 会形成绘制循环 → RenderThread SIGSEGV 崩溃 | 内层玻璃的宿主改用 `drawBackdrop(exportedBackdrop = ...)` |

## 2. 阶段一：Dock 液态玻璃（本期范围）

### 2.1 引入依赖

- [x] `app/build.gradle.kts` 已通过版本目录引入 `io.github.kyant0:backdrop:2.0.1`（`gradle/libs.versions.toml`），无需新增依赖
- [x] Compose 编译器与库版本兼容（主页卡片已稳定使用同一版本）

### 2.2 采样源结构（Activity 级 layerBackdrop）

- [x] `TingLiquidGlassShell`（`ui/components`）：仅在液态玻璃 + API 31+ 启用。
  `MainActivity.installLiquidGlassShell()` 把 ViewPager2 从 ConstraintLayout 摘下，
  交给 Compose AndroidView，形成：
  ```
  Box
   ├─ Box(layerBackdrop)          // 采样源：应用背景 + pager 全部内容
   │   ├─ Canvas(背景 + 应用内壁纸)
   │   └─ AndroidView(ViewPager2)
   └─ Dock(drawBackdrop)          // 采样层之外，读取滚动中的真实内容
  ```
- [x] Dock 因此能实时采样列表/顶栏/设置卡片等内容，而不是静态背景；
  Dock 自身不在 layer 内，避免「玻璃采样自己」的循环捕获。
- [x] 顶栏使用**页面内容层**作为采样源，而不是 Activity layer（后者包含顶栏自身）：
  - 主页：`ComposeNotificationPanel` 内部新增 header layer（背景 + 卡片），
    顶栏玻璃读取同一 GraphicsLayer；
  - 设置/统计：`TingLiquidGlassPageInstaller` 把滚动 View 包进
    `TingLiquidGlassContentLayer`（背景 + 页面内容），顶栏玻璃读取同一层；
  - 跨 ComposeView 绘制 GraphicsLayer 时按两者窗口原点手算平移，保证采样对齐。
- [x] 顶栏高度回填用 `content.bottom`（含状态栏偏移），玻璃覆盖整张顶栏卡片，
  展开/收缩两种状态位置一致。
- [x] 页面内容不再在顶栏/ Dock 处被 Y 轴裁切：卡片与滚动内容延伸到悬浮层下方，
  由顶栏与 Dock 的玻璃实时采样；早期 `clipToPadding`/`topClipDp` 收紧方案已移除。
- [x] 主页 `HFConfig.stackDockReserveDp` 两种风格统一为 40dp，
  卡片堆叠折叠区延伸到 Dock 上沿，风笺与液态玻璃的列表折叠位置一致，
  液态玻璃下 Dock 能采样到折叠卡片。

### 2.3 统一玻璃材质（TingLiquidGlass）

- [x] 新增 `ui/components/TingLiquidGlass.kt`：
  - `Modifier.tingLiquidGlass(...)`：vibrancy + `blur(16dp)` +
    API 33+ `lens(18dp/36dp)`；
  - `onDrawSurface`：半透明白色内衬（亮色 72% / 暗色 52%）+ 左上受光 +
    底部内阴影倒角；
  - 1dp 白色渐变高光边框（约 50%）；`lens` 的 shape 必须是 `CornerShape`。
- [x] Dock、三页顶栏、通知卡片共用该材质，视觉参数只维护一份。
- [x] `TingLiquidGlassTopBar`：在顶栏 MaterialCardView 内插入 Compose 玻璃层，
  用内容 View 的实际高度回填（避免 MATCH_PARENT 把 wrap_content 顶栏撑满全屏）。
- [x] 液态玻璃顶栏与屏幕齐宽（左右 inset = 0，底部圆角、顶部直角），
  风笺/非液态玻璃的 GLASS 变体保持原左右留白。
- [x] `TingLiquidGlassPageInstaller`：设置/统计页把滚动 View 替换为
  `TingLiquidGlassContentLayer`，保留原 View 的 padding/滚动行为，
  同时向顶栏提供内容采样层。
- [x] `TingLiquidGlassDialog`：底部弹窗使用 `Window.setBackgroundBlurRadius(16dp)` +
  半透明白色内衬 + 高光描边，降低系统遮罩（API 31+）。
- [x] `TingLiquidGlassFab`：主页「回到顶部」按钮改为圆形液态玻璃，
  采样通知面板内容层（背景 + 滚动卡片），按卡片实测尺寸回填宿主，
  白色背景下靠轻微悬浮阴影与内阴影倒角体现层次。
- [x] 选中态指示器只用半透明白色填充，不叠第二层 backdrop（避免循环捕获）

### 2.4 版本降级与开关

- [x] 不新增独立 `glassDockEnabled`；开关即「设置 → 外观 → 界面风格 → 液态玻璃」
  （`TingConfig.uiStyle = "liquid_glass"`，枚举见 `UiStyle.LIQUID_GLASS`）
- [x] 生效条件：`SDK_INT >= 31`；API 24–30 回退 AURORA 渐变胶囊与半透明顶栏
- [x] 切换后 `Activity.recreate()`，三页与 Dock 重新读取 `TingStyleSpec`，即时生效
- [x] 设置面板与入口摘要展示 API 31 / 33 门槛；低版本选择时 Toast 提示回退

### 2.5 与壁纸系统的配合

- [x] 应用内壁纸已绘制进 Activity 外壳 backdrop（`TingBackgroundPainter.draw` 含壁纸与遮罩）
- [ ] 系统壁纸模式（`windowShowWallpaper`）不在 Compose 采样范围内：
  玻璃会显示应用背景色而非系统壁纸，视觉降级，保留待后续评估

## 3. 主页卡片液态玻璃

实现状态：

- [x] API 31+ 通知卡片使用 Compose Backdrop；Compose 堆叠面板承接滚动、横滑删除、搜索结果和样式预览。
- [x] `CardStyleEngine` 保留原 View 样式作为 API 24–30 回退，现代设备由 Compose 根据 `TingConfig` 绘制。
- [x] 卡片液态玻璃表面不透明度降到约 63%~66%，与顶栏/Dock 共用 `tingLiquidGlass`
  （blur 16dp、白色内衬、高光边框、内阴影倒角）。
- [x] 折叠 peek 卡片也应用玻璃材质（不再用纯色 `foldedSurface` 直接填充）。
- [x] 每张玻璃卡拥有独立采样层：背景层 + 身后卡片轮廓，重叠区域看到的是
  「后面的卡片」而不是直接透到壁纸，形成堆叠层次。
  采样层用 `layerBackdrop` 每帧录制，坐标在绘制阶段读取最新值；
  早期用 `CanvasBackdrop` 时平移量是录制期固化的绘制指令，绘制节点命中缓存后
  滚动中仍截取旧位置壁纸，表现为玻璃内容不随滚动变化，已废弃该写法。
- [ ] 性能评估：长列表多张玻璃卡片（每张含独立 backdrop）+ Activity 级 layer
  的每帧采样成本，需在真机实测 `dumpsys gfxinfo`。

## 4. 验收标准

- [x] Dock 后方的滚动内容在玻璃中实时模糊，API 33+ 具备折射
  （实测：背后为白色设置卡片时 Dock 区域亮度由 R204.7 提升到 R220.7）
- [x] 三页顶栏均可采样滑到其下方的页面内容（主页卡片、设置/统计滚动内容）
- [ ] `dumpsys gfxinfo` 滚动帧率与开启前对比无显著劣化（90th 帧时间涨幅 <20%）
- [x] API <31 设备/模拟器：选项可见，Dock 自动回退渐变胶囊，无崩溃（静态分流）
- [x] 风笺风格下顶栏越界绘制与现状一致（顶栏仍按原布局，不做玻璃宿主）
- [x] 三页顶栏在液态玻璃下均为圆角玻璃，顶栏高度/滚动压缩正常
- [x] 切换界面风格后 `recreate` 生效，切回风笺完全恢复现状

## 5. 已知风险清单

1. Activity layer + 各页内容 layer + 每张玻璃卡独立 backdrop 形成多层采样，
   长列表滚动与低端机的 GPU 成本需实测；卡片堆叠采样用「身后卡片轮廓」
   近似真实卡片内容，避免全量卡片互相录制造成更高开销。
2. 顶栏与页面内容层跨 ComposeView 共享 GraphicsLayer，依赖窗口原点手算平移；
   若后续出现窗口坐标异常，需优先检查 `positionInWindow` 与 layer 录制时机。
3. 首帧 `positionInWindow` 未就绪时跳过背景绘制，最多一帧只显示玻璃底色。
4. 系统窗口模糊（底部弹窗）在部分设备/模拟器可能不可用，内衬已提高不透明度保证可读性。
5. 库为 KMP 项目、版本迭代快，锁定 2.0.1，升级前查 changelog。
6. SIGSEGV 循环捕获崩溃：任何「玻璃上放玻璃」的场景必须用 exportedBackdrop；Dock 选中态因此不再叠 backdrop。
7. 模拟器软件渲染下 RenderEffect 性能数据失真，性能结论以真机为准。

## 6. 参考

- 文档：https://kyant.gitbook.io/backdrop （页面 URL 加 `.md` 可得 Markdown 版）
- 典型用法：tutorials/glass-bottom-bar（Dock 场景完全同构）、tutorials/glass-bottom-sheet（exportedBackdrop 防循环）
- 效果 API：api/backdrop-effects（顺序：colorFilter ⇒ blur ⇒ lens）
- 相关代码：`MainActivity.java`（pager 装配 / 液态玻璃外壳）、
  `ui/components/TingLiquidGlass.kt`（统一材质）、`TingLiquidGlassShell.kt`（Activity 采样层）、
  `TingLiquidGlassPage.kt`（设置/统计页面内容采样层）、
  `TingLiquidGlassTopBar.kt`（顶栏宿主）、`TingLiquidGlassDialog.kt`（弹窗）、
  `ui/navigation/FloatingDock.kt`（Dock）、`ui/home/ComposeNotificationPanel.kt`（卡片）、
  `ui/design/UiStyle.kt` + `TingStyleSpec.kt`（风格枚举/规格）、`service/TingConfig.kt`（ui_style 持久化）

## 7. 实施状态（2026-12-02）

- 设置路径：设置 → 外观 → 界面风格（风笺 / 液态玻璃）。
- 风笺：`PAPER` 背景 + `EDITORIAL` 透明顶栏 + `PAPER` Dock，保持原样。
- 液态玻璃：
  - 三页顶栏：`TingLiquidGlassTopBar` 在卡片内嵌 Compose 玻璃层，
    采样各页内容 layer（背景 + 卡片/滚动内容），玻璃覆盖整张顶栏卡片；
  - Dock：Activity 级 `layerBackdrop` 包裹 pager，Dock 采样滚动内容；
  - 通知卡片：`tingLiquidGlass`，表面约 66%，blur 16dp + vibrancy + lens；
    折叠 peek 同样应用玻璃材质；每张卡采样背景 + 身后卡片轮廓，形成堆叠层次；
  - 顶栏：与屏幕齐宽，底部圆角；
  - 底部弹窗：窗口模糊 + 半透明内衬 + 高光描边。
- 低版本回退：API <31 Dock 使用 AURORA 渐变胶囊、顶栏保持半透明表面；设置面板与摘要展示回退提示。
- 验证结果：`.\gradlew.bat :app:assembleDebug` 通过；API 36 模拟器验证
  三页顶栏玻璃、Dock 内容采样（亮度随背后卡片变化）、卡片通透度、
  界面风格双向切换与 `recreate`、底部弹窗玻璃背景。
  页面内容延伸至顶栏/Dock 下方并被玻璃采样（主页卡片堆叠 + 设置/统计滚动内容）；
  修复了玻璃宿主高度错误导致的顶栏位置偏移、Compose 外壳下懒加载页 insets 丢失、
  跨 ComposeView GraphicsLayer 采样对齐。
  API <31 回退分支仅静态检查，未在低版本设备实测；帧率数据因模拟器失真未作结论。
