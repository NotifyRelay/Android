# UI 与交互约定

<a id="ui-and-interaction"></a>

Compose 组件优先使用 Miuix 主题库（`MiuixTheme`、`MiuixIcons`、`Button`、`Card` 等）；Miuix 用法一律走 `miuix-mcp`，不抓官方文档网页。导航使用 `miuix-nav`，`AppNavDisplay` 是唯一的 `NavDisplay` 宿主；返回手势由其内置，`PredictiveBackHandler` 只承载页内返回。

页面根容器默认背景统一使用 `MiuixTheme.colorScheme.background`：内容区一律用 `background`，TopAppBar 可保留默认 `surface` 形成色差。独立页面优先复用 `ScrollableTopAppBarPage`。

布局断点、导航与设备栏形态、正文限宽及与玻璃采样层的次序由[大屏适配](../../机制/大屏适配.md)约定。可滚动列表末尾要留 `bottomBarClearance()` 等高的垫块，否则紧凑宽度下最后一条被悬浮底栏遮住。

玻璃渲染按组件分流，调用方一律走 `com.xzyht.notifyrelay.shared.ui.common.glass` 下的 `App*` 封装，不直接引用 `Glass*` 组件；采样背景的玻璃组件不得放在向它提供采样源的录制层内。封装清单与采样层约束见[玻璃分流层](../../模块/shared/玻璃分流层.md)。

导航转场取 `NavTransitions.Expansion`：入口用 `Modifier.navTransitionSource(route)` 绑定路由，挂在 padding 之后、组件 background 之前，按轮廓传 `containerColor` 与 `cornerRadius`。移动帧圆角与页底底色由宿主 `NavDisplayEffects` 供给，依据见[归属记录](../../../.agents/notes/implemented/architecture/2026-11-29-navigation-stack-single-entry.md)。

列表滚动位置绑定数据源键：换了一份数据源即回到顶部，同一数据源内的增删保留位置。
