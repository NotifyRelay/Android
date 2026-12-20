# Agent Note: 玻璃表面常态均采样，仅自采样时走不采样回退

Status: implemented

## Problem
正文采样层录制页面内容，任何玻璃表面若画在录制层内并读取同一采样源，就会在录制自身时读到正在写的图层，桌面端栈溢出退出，Android 端 RenderThread 收到 SIGSEGV。此前为规避自采样，页内卡片与输入框只画半透明填充、不取景，`TabbedScreen` 页签栏另建第二份录制源；尝试把所有玻璃表面搬出录制层并在组合根统一重绘，又引入了根绘制层压在动态浮层之上、滚动定位滞后一帧、修饰符重复应用与交互语义搬移等问题。

## Decision
采用「常态均采样、仅自采样时不采样」的分层。每页只保留一份正文采样源，`AppGlassHost` 与各页面外壳按开关创建，`AppGlassSource` 把正文录进该源并把该源压入 `AppGlass.LocalRecordingBackdrops` 录制栈。所有玻璃封装读取采样源时统一经 `AppGlass.samplingBackdrop()` 或 `AppGlass.resolveBackdrop()`：请求的源出现在录制栈里（表面位于自己读取的录制层内部，即自采样）时返回 null，表面走各组件已有的不采样回退（`AppCard`、`AppTextField` 用 miuix 半透明填充，`GlassSegmentedTabRow` 等用普通形态）；其余状态一律取景，不隐藏、不切换形态、不按浮层开关录制。`TabbedScreen` 保持自建采样源录制分页内容，页签栏读它；动态浮窗（弹窗、抽屉、侧边面板）由 popup host 承载在录制层之外，内容把录制栈重置为空，其内卡片与输入框直接取景页面源。规则见[玻璃分流层](../../../../Docs/模块/shared/玻璃分流层.md)。

## Alternatives considered
**把页内玻璃表面统一移到组合根的绘制层重绘。** 所有表面都不在录制层内，看似彻底避免自采样；但根绘制层会盖住弹窗与抽屉，坐标依赖布局阶段旧值导致滚动抖动，调用方修饰符被占位与外观重复使用，点击与输入法语义也被搬到另一层，代价高于收益。

**让动态浮层出现时隐藏常驻玻璃表面或切回普通组件。** 需要全局显示状态与计数，浮层开关期间常驻表面反复切换形态，与「常态保持取景」的目标相反。

**让动态浮层跳过重叠区域不采样。** miuix 没有公开的遮罩或改写采样坐标入口，需要复制其着色管线，与只用 miuix-material 预设的决策冲突。

## Consequences
常态下所有玻璃表面按所属采样源正常取景；只有落在自己读取的录制层内部这一种特殊情况才降级为不采样，页面布局、点击、焦点与输入法保持在原位置。录制栈随 `AppGlassSource` 与 `TabbedScreen` 的录制层自动维护，新增玻璃封装时必须经 `samplingBackdrop()` 或 `resolveBackdrop()` 读取采样源，直接读 `AppGlass.LocalBackdrop` 会绕过守卫。守卫以身份比较判断同一源，`samplingBackdropOf` 有单元测试覆盖；运行期渲染仍需在真机与桌面验证。