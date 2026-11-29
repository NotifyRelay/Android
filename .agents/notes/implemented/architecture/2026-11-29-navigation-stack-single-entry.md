# Agent Note: 导航栈的单一入口与转场参数的归属

Status: implemented

## Problem

导航运行时换成 miuix-nav 后，返回栈、返回手势与转场参数分落在三处：`Navigator` 直接操作 `SnapshotStateList`，`AppNavDisplay` 只传 `NavTransitions.Expansion`，各页面自行绑定 `navTransitionSource`。三处各自成立，组合起来留下五个缺口。

**重复入栈。** 所有路由都是无参 `data object`，`push` 不判重。miuix-nav 按 contentKey 分配 `rememberSaveable` 槽位，同值 key 二次入栈会在 reconcile 时抛出异常；导航按钮双击即命中，属于稳定可复现的崩溃入口。

**转场绑定位置。** `navTransitionSource` 挂在外部 padding 之前时，采样区域把 padding 一并算入，展开的起跳帧比组件本身宽出左右各 16dp。该修饰符挂载顺序在文档中是硬约束：外部 padding 之后、组件 background/clip 之前。

**转场圆角与目标页底色。** `NavDisplayEffects` 全部取默认值时，`cornerClipRadius = 0.dp`、`backdropColor = Unspecified`、`blockInputDuringTransition = false`。`Expansion` 的移动帧圆角由宿主供给，默认值使展开帧始终是直角；缩放类转场露出宿主背后的区域也没有底色。

**不可达路由与结果通道。** `Route.History`、`Route.Settings`、`Route.ScrcpyVirtualButtonOrder` 在两端注册了 entry，但全仓没有 `push` 调用；前两者的内容与 `MainScreen` 内页签重复，后者在桌面端只是一句「暂未提供」的占位页。`Navigator` 上的结果通道（`navigateForResult` / `setResult` / `observeResult` / `clearResult`）同样零调用。

## Decision

**返回栈只有一个写入口。** `Navigator` 的 `push` 先判 `key in backStack`，命中即返回；去重放在这里而不是各个调用点，是因为双击与批量跳转都会绕过页面级判断。`pop` 与 `popUntil` 交给 `NavController`，它自身保证保留根项，空返回栈不会出现。

**Saver 恢复不接受空栈。** 恢复出空列表时回落到 `RootRoute`；空返回栈会让 `NavDisplay` 抛 IllegalArgumentException。

**转场参数归宿主。** `AppNavDisplay` 统一提供 `effects`：`cornerClipRadius` 取 `rememberNavSystemCornerRadius()` 并开放参数，`backdropColor` 取主题 `background`，`blockInputDuringTransition` 打开。分栏等非屏幕边缘布局传 `0.dp`——设备圆角只属于物理屏幕边缘。

**转场源按组件轮廓绑定。** `navTransitionSource` 一律挂在外部 padding 之后，`containerColor` 取组件自身背景，`cornerRadius` 取组件自身轮廓（设置项是无圆角整行，故传 `0.dp`）。

**不可达路由删除。** 三个路由连同对应 entry、Android 端的虚拟按钮排序页面包装与桌面端的占位页一并移除；`ScrcpyVirtualButtonOrder` 在应用级返回栈上不再存在，其页面由 `ScrcpyScreenHost` 的内层栈承载。

**结果通道删除。** 结果在页面之间用 `CompositionLocal` 承载的宿主状态（如 `HistoryTabRequest`）传递，`Navigator` 只保留返回栈与返回动作。

## Alternatives considered

**在 `push` 调用点各自判重。** 调用点有十余处，新增入口必然遗漏；且双击发生在同一帧内两次调用之间，页面级判断同样挡不住，去重必须落在栈的写入口。

**用 `entry(contentKey = { ... })` 为每次入栈生成唯一 key。** 所有路由都是无参对象，唯一 key 只能由自增序号或时间戳派生，而 contentKey 的 `toString()` 会进入 saveable 槽位名，进程重建后无法复现同一字符串，条目的 `rememberSaveable` 状态静默丢失。判重比为重复入栈发明新标识更简单，也不改变「一条路由至多一份状态」的语义。

**继续让各页面传 `NavDisplayEffects`。** 效果属于宿主容器而非页面内容，逐页传会让每个新页面都要重复一遍四项参数，且漏传的一页在视觉上与其余页不一致。

**保留结果通道供未来使用。** 它是 miuix-nav v1 明确不提供的能力，四个方法都没有调用方；需要结果传递的现有场景已用宿主状态实现，没有必须由导航运行时承担的用例。

**保留不可达 entry 以防御未注册路由。** miui-nav 在缺 entry 时已有明确失败路径，注册一份永不渲染的内容只会让 grep 结果指向不存在的行为；`Route.History` 与 `Route.Settings` 的内容还与 `MainScreen` 内的同一份实现重复，任一处改动都要同步。

## Consequences

同值路由二次入栈从崩溃变为空操作。代价是「把同一页面压两份」在应用层不再可能，需要并排两份状态时只能给路由加可序列化参数区分。

转场几何在宿主处统一：移动帧圆角跟随设备屏幕，展开页背后的区域有主题底色，过渡中的半动画页面不再接收点击。分栏布局必须显式传 `0.dp`，否则窗格边缘也会出现圆角。

设置项与叠加层子页的展开起跳帧与组件轮廓对齐。此前的差异只有左右各 16dp，因此没有截图留档可对比。

删除三个路由后，`Route` 的 `@Serializable` 全部成员都可达；`ScrcpyScreenHost` 的内层栈明确不参与应用级返回栈与状态恢复，进程重建后回到 `startScreen`。

## Testing

`:shared:compileKotlinJvm`、`:desktop:compileKotlinJvm`、`:app:compileDebugKotlin`、`:scrcpy:compileDebugKotlin` 通过，`ktlintFormat` 无差异。重复入栈的判重覆盖由 `Navigator.push` 的 `key in backStack` 保证，当前没有针对返回栈的单元测试。