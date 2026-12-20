# Agent Note: 切换屏幕与窗口时的运行连续

Status: implemented

## Problem

Android 上旋转、改分屏比例与折叠屏展开都会重建 `MainActivity`；桌面端改窗口尺寸只重组。目录级指南要求「设计延续」与「运行连续」：布局随窗口实时改变，同时保留浏览位置、应用状态与播放进度，进行中的任务不中断，已输入的内容不丢失。

改造前只有页签下标与少数开关走 `rememberSaveable`，其余状态分落在三处并有各自的丢失方式。

**纯 `remember` 的输入与弹窗。** 筛选关键词、下载代理地址、Fcitx5 配对码、设备配对码输入、数值输入弹窗都是普通 `remember`，旋转后回到初始值或被存储中的旧值覆盖。设备配对与删除确认的弹窗开关在 `MainScreen` 的 `remember` 状态里，旋转直接关掉弹窗，另一端的配对请求仍在等待。

**回调晚于页面重建。** 设备配对与 Fcitx5 配对的回调闭包捕获发起时的组合状态；重建后新组合有自己的状态对象，回调写回旧对象，界面既不显示结果也无法收尾。

**会话对象随组合销毁。** `AndroidScrcpySessionPort` 在 `ScrcpyDeviceScreen` 里由 `remember` 创建并持有 `Scrcpy` 引擎；旋转重建后新端口 `scrcpy` 为 null，界面显示未启动，旧引擎失去引用既停不掉也接不回。

## Decision

**输入与浏览态用 `rememberSaveable`。** 覆盖筛选关键词与已选应用、下载代理地址、设备配对码与本地校验错误、手机号/数值输入弹窗、超岛设置页滚动位置、聊天列表位置、scrcpy 高级页已读取的编码器与尺寸列表。字段是派生显示的（应用图标）时按保留的键重新取，不进保存态。

**对话框状态用带 Saver 的页面状态。** `DeviceListScreenState` 用 `listSaver` 保存弹窗开关、配对模式与待配对/待删除设备的字段，旋转后配对码弹窗与删除确认不消失。

**进行中的请求状态交给 ViewModel。** `PairingViewModel` 新增 `submitting`，客户端与服务端配对的提交中状态、成功与失败都挂在它的 `StateFlow` 上；界面用 `LaunchedEffect` 观察终态再调用 `onPairingComplete`，不再依赖发起时的闭包。弹窗用 `rememberSaveable` 的 `sessionStarted` 区分「重新打开」与「旋转重建」：前者调用 `beginSession()` 重置，后者沿用进行中的状态。Fcitx5 配对新增 `ClipboardPairingViewModel` 持有配对码、进度与结果，端口回调只写状态，页面只读状态并提示一次结果。

**会话归属上移到应用级。** `AndroidScrcpySessionHolder` 持有唯一的 `AndroidScrcpySessionPort`，设备页与高级参数页取同一实例；页面以 `isSessionRunning()` 的真实值初始化运行态，不再假设「新组合即未启动」。

**瞬时态不保存。** `busy`、`adbConnecting`、`adbConnected` 改回普通 `remember`：它们的协程随组合取消，保存真值会让按钮永久禁用。连接态在每次组合由端口实测。

**更新检查与下载归进程级会话。** `UpdateCheckHandle` 用 `SupervisorJob` 自建作用域，实例由 `UpdateCheckSessionHolder` 持有；`rememberUpdateCheck` 离开页面只解除观察，探测、下载与校验继续完成，返回页面读取同一份状态，只有显式取消才终止下载。

## Alternatives considered

**给 `MainActivity` 加 `configChanges` 让旋转不重建。** 能一次性保住全部 `remember`，但同时绕开资源与配置变更流程，深色模式、字体缩放、语言切换都失去系统接管；且分屏与多窗口的尺寸变化仍可能触发重建。按需保存状态比关掉重建更可控。

**把对话框开关也放进 ViewModel。** `DeviceListScreenState` 还承载待处理设备与组合期写入的回调，整体搬进 ViewModel 会让回调归属变模糊；`listSaver` 只保存可恢复字段，组合期回调仍由页面写入。

**配对结果继续用回调传递。** 回调天然绑定发起时的组合，旋转后指向已销毁的状态对象；把结果落在 ViewModel 的单一状态流上，任意组合都能观察到同一份终态。

**把 scrcpy 端口放进 ViewModel。** ViewModel 随 Activity 存活但不跨进程，且端口还需要应用上下文与全屏页跳转；应用级单例与现有 `ScrcpySessionHolder`、`GlobalSelectedDeviceHolder` 同属进程级归属，语义更直接。

## Consequences

旋转、分屏比例变化与折叠展开后：页签、列表位置、筛选输入、配对码与配对进度都在原位；设备配对与 Fcitx5 配对即使结果晚于重建到达，页面也会收尾并提示；正在运行或正在启动的屏幕镜像会话保持连接，界面显示真实运行态；离开关于页后探测、下载与校验继续完成，返回页面仍看到进度或完成结果。

代价是状态归属变多：页面态、ViewModel 态与进程级会话各自负责一段，读代码时要按「谁在回调里写状态」判断该放哪一层。瞬时态与持久态的边界也需要人工判断，写错会把按钮卡在不可用。

## Testing

`:app:compileDebugKotlin`、`:desktop:compileKotlinJvm`、`:shared:jvmTest`、`ktlintCheck` 通过；`WindowWidthClassTest` 覆盖断点归属。真机旋转、分屏与折叠展开下的界面行为没有自动化测试层，证据来自手动验证与日志。
