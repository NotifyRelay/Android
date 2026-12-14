# Agent Note: 布局按窗口宽度分级而不是屏幕方向

Status: implemented

## Problem

主界面的形态切换只有一个判据：Android 读 `Configuration.orientation`，桌面端读窗口宽高比，两端都叫 `isLandscape`。它只回答「屏幕是不是横的」，不回答「这块窗口有多宽」，于是三种设备形态都判错。

平板竖屏宽度在 800dp 左右，是横向宽裕的窗口，却拿到悬浮底栏，设备栏收进一个 64dp 的按钮后面。窄的横屏窗口与分屏里的一条，反而得到左侧 rail 加一列恒占 220dp 的设备栏，正文只剩四百多dp。桌面窗口可以任意缩放，宽高比与可用宽度也没有固定关系。

宽度本身还决定了第二类问题：正文没有上限，设置行与历史卡片在 1200dp 宽的窗口上横跨整屏，左右两部分相距过远，读者无法把它们对应起来。

## Decision

**判据换成窗口宽度。** `windowWidthClassOf(width: Dp)` 把宽度分为 `Compact`（小于 600dp）、`Medium`（600dp 至 840dp）、`Expanded`（840dp 及以上）三级，取值来自 Google 的宽度断点。分级的入口只有一个：`MainScreen` 根部的 `BoxWithConstraints` 取 `maxWidth` 后调用它，再经 `LocalWindowWidthClass` 下发给子页。分行窗口因此按自身宽度判定，不由屏幕形状决定。

**端口不再承担布局决策。** `DeviceListPort` 删去 `isLandscape()`，安卓与桌面两处实现随之消失；桌面端专为它存在的 `isWindowLandscape()` 一并删除。端口只提供平台数据（电量、充电状态、图标字体）。

**三种形态的组合。** `Compact` 是底栏加可收起的设备面板；`Medium` 换成左侧 `NavigationRail`、设备面板仍可收起；`Expanded` 再加一列常驻设备栏。底栏只在 `Compact` 出现，`bottomBarClearance()` 因此改读宽度分级，返回 0 的分级不再为不存在的底栏垫高。

**设备栏宽度取窗格下限。** 常驻列与弹出面板共用 `DevicePanelBodyWidth`，由 220dp 提到 280dp，这是单窗格内容宽度的下限；收起态入口上限由 64dp 提到 96dp，设备名可用宽度由 28dp 提到 56dp，让名称在按钮里放得下两个词而不是两个汉字。

**正文上限 760dp，收敛在外壳。** `AppContentMaxWidth` 取 760dp，等于 1200dp 窗口下 12 栏栅格缩进 4 栏后剩下的 8 栏。`AppCenteredWidth` 负责收拢，`ScrollableTopAppBarPage`、`HistoryClearScaffold`、`TabbedScreen`、`AppPageLazyColumn` 与引导页的四个外壳统一套用；页面正文不再各自限宽。

**限宽必须落在录制层内侧。** 玻璃顶栏与底栏从 `AppGlassSource` 录制的内容里取景，录制层仍铺满窗口，只有内容被限宽，因此顶栏能取到身后被滚动经过的内容，两侧留白也不进入采样。

**跨重建保留的状态走 `rememberSaveable`。** 一级页签下标、通知历史的列表位置、设备栏展开态、未认证设备开关与转储页开关都在其中。列表位置按数据源键保存 `LazyListState.Saver`：换设备仍回顶部，同一设备内旋转保留位置。

## Alternatives considered

**保留方向判据，另加宽度兜底。** 两个判据并存时，页面内要同时回答「横向吗」与「多宽」，分支数量相乘；且方向判据在桌面端已用宽高比伪造，语义早已不统一。

**用 `LocalWindowInfo.containerSize` 与字节阈值比较。** 它不经 `Dp` 换算，密度与字体缩放都会被绕过，且容器尺寸的变化不一定驱动重组。`BoxWithConstraints` 的测量结果就是布局约束本身，分级与实际可用宽度同源。

**在 `DeviceListPort` 上继续暴露宽度分级。** 分级是布局决策，两个平台未来若有差别也只应来自窗口宽度，端口多一处实现就多一处漂移；把判据收敛到 `MainScreen` 之后，端口只剩平台数据。

**按 `Expanded` 直接做双窗格（列表加详情）。** 需要嵌套 `Navigator` 与二级 `NavDisplay`，返回语义、转场与玻璃采样都要重做；正文限宽与 rail 已经把可读性与横向利用率修到目标水平，双窗格留待有明确需求时再评估。

**历史页在大屏上增列成多列网格。** 通知与文件传输按时间倒序，有明确顺序性，指南对这类列表给的是缩进而不是增列；应用网格已经用 `GridCells.Adaptive` 自适应列数。

## Consequences

平板竖屏与桌面宽窗口得到 rail 加设备栏，底栏不再占纵向空间；窄横屏与分屏窗口退回可收起的设备面板，正文宽度提高约 220dp。代价是同一台手机旋转后一级导航形态会变化，视觉上的连续性依赖转场动画而不是恒定的组件位置。

设备栏加宽后，`Expanded` 下固定开销为 72dp rail 加 280dp 设备栏，剩余窗格宽度仍在一个栅格单元以上；`Medium` 下只有一个 72dp 的 rail。

删除方向判据后，`DeviceListScreenContent` 的横向 `LazyRow` 分支一并消失——它的唯一调用方此前恒传 `isLandscape = true`。手机横屏若要恢复顶部横向设备条，需要在 `MainScreen` 增加对应分支并重新引入该布局。

远程依赖里没有 `material3-window-size-class`，分级常数由本仓库持有，新增断点时改 `WindowWidthClass.kt` 一处即可。

## Testing

`WindowWidthClassTest` 覆盖 0、360、599、600、800、839、840、1200dp 的分级归属。`./gradlew :app:compileDebugKotlin --no-build-cache "-Pkotlin.incremental=false"`、`:desktop:compileKotlinJvm`、`:shared:jvmTest`、`ktlintCheck` 通过，`:app` 警告数不高于既有基线。`pnpm run verify-all` 覆盖文档门禁与重复代码门禁。

宽度分级在真实设备上的形态变化（旋转、分屏、桌面缩放）没有自动化测试层，证据来自真机与桌面端手动验证。
