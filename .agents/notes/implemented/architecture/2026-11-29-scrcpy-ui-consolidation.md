# Agent Note: 屏幕镜像 UI 的收入与配置结构的统一

Status: implemented

## Problem

屏幕镜像的设备页、设置页、高级参数页与虚拟按钮排序页都长在 `scrcpy` 子模块里，而 `shared` 里另有一份只给桌面端用的 `ScrcpySettingsPage`。两端各自维护同一批设置的界面，同一处交互改动要写两遍，子模块与主仓库之间也没有单向依赖可言。

配置同样分叉。子模块用 `ScrcpyPreferenceKeys` 逐键读写三十余个键，`:data` 的 `ScrcpySettings` 只有二十个字段且部分同名键含义不同（`video_codec` 在子模块是编解码器字符串，在 `:data` 是选项下标）。两套结构各自演进，桌面端启动外部 scrcpy 与子模块启动内置引擎拿到的是两份不同的设置。

## Decision

**页面收口进 `shared`。** 设备页、设置页、高级参数页与虚拟按钮排序页连同其小组件移到 `shared/src/commonMain/kotlin/notifyrelay/shared/ui/pages/scrcpy`；`UiSpacing`、`SectionSmallTitle`、`SuperSlide`、`AppPageLazyColumn`、`MiuixSpinnerOption` 与 `ReorderableList` 一并迁入 `shared/ui/common`。子模块只保留引擎、原生 ADB、录制与全屏控制页。

**依赖单向。** `shared` 不依赖 `scrcpy`，`scrcpy` 不依赖 `shared`。页面与引擎之间只经两个端口：`ScrcpySettingsPort` 管配置读写与工具路径，`ScrcpySessionPort` 管连接、配对、会话启停、编码器与摄像头尺寸刷新、全屏入口与快捷方式创建。实现分别落在 `:app`（内置引擎）与 `:desktop`（外部可执行文件）。

**全屏控制页不动。** 全屏页与视频表面、触摸注入、虚拟按钮条贴着原生实现，继续留在子模块，引擎侧不因本次收口而改造。

**配置统一到 `:data`。** `ScrcpySettings` 扩为两端字段并集，`@Serializable` 且字段名即存储键；编解码器一律存字符串标识，`ScrcpyOptions` 据此生成命令行。配置以单份 JSON 文档写入 `scrcpy_settings` 与 `scrcpy_settings_<deviceUuid>`，旧版逐键写入的 `scrcpy_<字段>` 在首次读取且文档缺失时一次性搬迁，之后不再回读。

**虚拟按钮模型下沉。** `VirtualButtonAction`（标识、文案、keycode）与布局编解码 `VirtualButtonLayout` 移入 `:data`，图标映射留在界面层，子模块全屏页与共享排序页共用同一份布局格式。

**导航接入应用级返回栈。** 设置页由 `Route.SettingsScrcpy` 打开，高级页由 `Route.ScrcpyAdvanced` 打开，排序页新增 `Route.SettingsScrcpyVirtualButtons`；子模块的 `ScrcpyScreenHost` 与其内层返回栈删除。

## Alternatives considered

**让 `scrcpy` 依赖 `shared` 复用公共组件。** 子模块随即需要整个仓库才能编译，与上游同步时删改冲突面变大，也违反「子模块可独立构建」。

**新建低层 UI 组件模块，两端向下依赖。** 依赖方向正确，但为一个子模块新增 Gradle 模块与一份清单的成本高于把保留页面压到最小；最终保留的仅全屏页，其所需的间距与图标都能就地表达。

**保留子模块内的脚手组件副本。** 重复门禁会把并行维护的两份 `UiSpacing`、`AppHaptics` 与下拉封装计为新增克隆，且这类重复正是本次要削减的维护成本。

**配置结构按桌面语义重组并整体迁移。** 桌面端读取点少，但会一次性搬动全部已有键，迁移风险与收益不成比例；沿用现有键名让两端已保存的配置直接可用。

**编解码器改存下标。** 下标依赖选项表顺序，增删选项即让已保存的值指向别的编码器；字符串标识与用户选择一一对应。

## Consequences

界面只有一份，两端共享布局与交互；子模块减少十一处 UI 源文件与五个脚手文件，上游合并时只剩引擎侧的改动。

配置读写集中到 `ScrcpySettingsStore`，任意一处新增字段只需改数据类与两个平台端口的方法体；桌面端的 `ScrcpyOptions.buildArguments` 与子模块的 `toClientOptions` 读同一份字段。

代价：`shared` 新增了两个端口与四个页面，`:app` 与 `:desktop` 各需实现端口；`scrcpy` 子模块与主仓库从此没有编译期关联，端口方法的实现错漏只在运行期暴露。

`ScrcpySettings` 的字段名即存储键，改字段名等于改持久化格式，须同时提供迁移。

## Testing

`:data:jvmTest` 覆盖命令行拼装与虚拟按钮布局编解码；`:shared:compileKotlinJvm`、`:shared:compileAndroidMain`、`:scrcpy:compileDebugKotlin`、`:app:compileDebugKotlin`、`:desktop:compileKotlinJvm` 与 `ktlintCheck` 通过，`pnpm run verify-all` 八项门禁通过。重复门禁对子模块层 `p4` 按层固定了迁移残留的克隆。

未覆盖：端口的平台实现没有单元测试，连接、配对与投屏的正确性依赖 `:app` 在真机上的手工验证。
