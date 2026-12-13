# P3：主页（Home）迁移为统一 Compose UI

## Context

P0/P1（设置页）、P2（统计页）已完成全 Compose 化，主页是目前唯一仍保留「View 外壳 + 双份 UI（API<31 RecyclerView / API31+ Compose 卡片）」的页面。目标是将主页迁移为与设置/统计一致的单套 Compose 实现：

- 全页只有一个 ComposeView，主页顶栏、内嵌搜索、卡片堆栈、FAB（回顶/多选/删除）全部在 Compose 中；
- API<31 保留同一套 Compose UI，只关闭玻璃高级效果（真实模糊/折射回退为半透明表面）；
- 页面层禁止 `if (style == ...)`，风格差异只存在于组件内部（读取 `TingTokens` / `TingStyleSpec`）；
- 通知监听、数据库、TingConfig、详情弹层等业务逻辑不动，保留现有交互与动画观感。

已确认的页面模板（设置/统计）：FrameLayout(root, clipChildren=false) + ComposeView(top/bottomMargin = -statusBarTop)，`TingStyleProvider { XxxPage(...) }`，insets 监听 + doOnAttach 关闭父链裁剪 / 补读 insets，`consumePendingTopBarEntrance()` 领取切页入场。

## 架构方案

```
HomeFragment（宿主，~250 行）
  职责：ViewModel 数据流、搜索/多选状态、返回键、详情弹层、Toast、
        通知权限/服务状态、insets、入场信号、refreshCardStyles
  └─ ComposeView
       TingStyleProvider
         └─ HomePage（新，ui/home/HomePage.kt）
              ├─ ComposeNotificationPanel（复用现有堆栈卡片 + 背景 + 空态）
              │     onScroll 回传 front/offset；输出 glassHeaderBackdrop + origin
              ├─ HomeTopBar（新，组件内处理 EDITORIAL/GLASS/COMPACT 差异）
              │     滚动压缩、标题块/日期/星期/服务胶囊、内嵌搜索、入场动画
              └─ HomeFloatingActions（新，BoxScope 组件）
                    回顶（含未读计数）/ 全选 / 删除，animateContentSize 高度过渡
```

关键点：
- ComposeView 已对齐窗口顶部，`ComposeNotificationPanel` 传 `windowTopOffsetPx = 0`，`topInsetPx = statusBarTop + headerExpandedDp + 8dp`（与旧逻辑同源）。
- 顶栏压缩进度由面板 `onScroll` 的 offset 驱动（`(expanded-collapsed)` 为量程），列表起点固定不随压缩变化。
- 顶栏/FAB 的液态玻璃用「面板 layerBackdrop + 窗口坐标对齐」的 CanvasBackdrop 采样（沿用 `TingLiquidGlassTopBar/TingLiquidGlassFab` 的坐标平移做法，改为 Compose 内实现）。
- API 门槛只影响材质：`GLASS && glassChrome && API31` 用 `tingLiquidGlass`；否则半透明 surface + 白描边 + 阴影。卡片 GLASS/LIQUID 样式在 API<31 用半透明渐变（对齐旧 View 回退配色）。
- 旧 `TingLiquidGlassTopBar.install / TingLiquidGlassFab.install / ValueAnimator` 高度动画全部由 Compose 组件替代。

## 文件变更

### 新增

1. `app/src/main/java/com/dreamct/tingfeng/ui/home/HomePage.kt`
   - `HomePage(...)`：页面状态串联、空态判定、滚动 offset → 顶栏 progress、面板/顶栏/FAB 叠放。
   - `HomeTopBar(...)`（private）：高度/字号插值、EDITORIAL chrome alpha（wallpaper 存在时 0.72 基底）、GLASS 液态玻璃/回退、搜索框（BasicTextField + FocusRequester + 键盘显隐）、搜索按钮 search↔close、服务状态胶囊（运行中/未运行·去开启）。
   - `HomeFloatingActions(...)`（private BoxScope）：胶囊容器 + 回顶/全选/删除，`AnimatedVisibility` + `animateContentSize`，玻璃/primaryContainer 两种材质，未读数字。
   - `alignedGlass` Modifier 扩展：用面板 layer + layerOrigin 建 CanvasBackdrop。
2. （可选）`app/src/main/java/com/dreamct/tingfeng/ui/components/HomeTopBar.kt` — 若 HomePage 过长则拆分；默认与 HomePage 同文件，避免过度拆包。

### 重写

3. `app/src/main/java/com/dreamct/tingfeng/ui/home/HomeFragment.kt`
   - 改为纯宿主（参照 `StatsFragment`/`SettingsFragment`）：`FrameLayout + ComposeView`、`TingStyleProvider { HomePage(...) }`、insets/父链裁剪/入场。
   - 保留：HomeViewModel 收集（未读增量、搜索退出标志、多选剔除）、搜索/多选返回键、详情弹层、删除 Toast、权限/服务状态、`refreshCardStyles()`（MainActivity 调用）、`playTopBarEntrance()`。
   - 删除：ViewBinding、RecyclerView/LayoutManager/Adapter、ValueAnimator FAB 高度动画、applyTopBarGeometry/applyHeaderChrome/updateHeaderContent、XML 搜索控件操作。

### 修改

4. `app/src/main/java/com/dreamct/tingfeng/ui/home/ComposeNotificationPanel.kt`
   - 卡片 GLASS/LIQUID 样式加 `Build.VERSION.SDK_INT >= 31` 判断；低版本用半透明渐变 + 描边（对齐旧 View 卡片的回退配色），保证 API<31 同一套 Compose UI 可用。
   - 其余堆栈/空态/玻璃采样逻辑不变。

### 删除（旧 View 组件，P3 完成后不再被引用）

5. `res/layout/fragment_home.xml`
6. `ui/home/NotificationAdapter.kt`、`NotificationCardView.kt`、`StackedCardLayoutManager.kt`、`TopBarOutlineView.kt`
7. `ui/components/TingLiquidGlassTopBar.kt`、`tingliquidglassfab.kt`、`TingLiquidGlassPage.kt`（全局已无引用）
8. `ui/home/HFConfig.kt` 精简：删除 `NotificationCardStyle` 接口与 `cardStyle`（依赖将删除的 View 卡片），保留堆叠参数。
9. `ui/home/CardStyleEngine.kt` 精简：仅保留类型常量、渐变预设、`findPreset`、`themeColor`（SettingsScreen/SettingsFragment 仍在用）；删除 View 卡片应用逻辑与 `refreshAttachedCards`。

## 实施步骤（每步可独立编译）

### P3a 页面骨架 + 顶栏 + 搜索
1. 新增 `HomePage.kt`（先不含 FAB，或 FAB 用最简占位）。
2. 重写 `HomeFragment.kt` 为 Compose 宿主，保留全部状态与业务回调。
3. `assembleDebug`；模拟器验证：双风格顶栏外观、滚动压缩、搜索进入/退出/过滤/返回键、服务胶囊跳设置、切页入场、卡片点击详情。

### P3b FAB + 多选
1. 实现 `HomeFloatingActions`（回顶/全选/删除、未读数字、高度动画、玻璃/实心材质）。
2. 验证：滚动显隐、长按多选、全选/全不选、删除 Toast、回顶策略（>20 条先跳再平滑）、双风格玻璃采样。

### P3c 清理
1. 删除旧文件、精简 HFConfig/CardStyleEngine；`assembleDebug` 全量验证。
2. 双风格 + 深色模式回归，还原测试配置（液态玻璃、抽屉型）。

### 提交
- `refactor(home): 主页迁移为 Compose 页面`（P3a+P3b）
- `chore(home): 清理主页旧 View 组件`（P3c）

## 验证清单

- 构建：`.\gradlew.bat :app:assembleDebug --console=plain`
- 模拟器（emulator-5554，1280x2856，density 3，Dock 主页坐标 ≈ (640, 2615)）：
  - 风笺：顶栏静止透明、上滑渐显 surface、日期/星期/摘要/服务胶囊、搜索框、FAB 主色胶囊。
  - 液态玻璃（API31+）：顶栏/FAB 实时模糊卡片、滚动可采样、卡片玻璃样式正常。
  - 深色模式：顶栏与状态栏图标、胶囊、FAB 配色正确。
  - 交互：滚动压缩可逆、搜索原地过滤与空态、返回退出、卡片点击详情（抽屉/对话框）、长按多选、全选/删除、回顶与未读计数、切页入场。
  - 前置 API<31 仅能静态检查回退分支（本机模拟器为 API31+）：材质回退代码路径不依赖 RenderEffect。

## 风险与对策

- **状态句柄生命周期**：Compose 状态放在 Fragment 字段（随 fragment 常驻），onDestroyView 重置搜索/多选，避免视图重建后返回键回调失配。
- **顶栏玻璃采样坐标**：面板与顶栏均在 Compose 内，层原点约为窗口 (0,0)，仍按 `positionInWindow` 平移，避免依赖固定偏移。
- **未读逻辑**：仍按 `frontPosition` 变化估算，迁移后由面板 `onScroll` 回传，行为与旧版一致。
- **空态动作**：保持旧文案与跳转（无权限 → 通知使用权设置；有权限 → 设置 tab）。
