# Agent Note: 安卓端口实现收敛到单一 `port` 包

Status: implemented

## Problem

`:domain` 与 `:shared` 定义的端口契约由 `:app` 实现，但实现文件原先跟着特性包走：应用列表端口在 `feature/appslist`，历史端口在 `feature/notification/history`，屏幕镜像端口在 `feature/scrcpy`，UI 端口另有一处 `ui/port`。同一层职责被拆成十余个互不相关的落点，读者判断「这个端口的安卓实现在哪」只能靠全仓搜索。

随端口一起散开的还有整条单文件包：`feature/display`、`feature/image`、`feature/platform`、`feature/preference`、`feature/settings`、`feature/ui` 六个包各只装一个 `Android*Port.kt`，为单个文件支付一整条目录层级。

## Decision

`:app` 的端口实现统一放在 `com.xzyht.notifyrelay.port`。该包同时容纳两个端口组装入口 `ProvideAndroidUiPorts` 与 `ProvidePairingDependencies`，以及引导页资源提供者 `ProvideGuideResources`。原 `ui/port` 目录随之撤销。

特性包只保留自身逻辑与接线：`feature/scrcpy` 留下全屏活动、快捷方式与图标位图化，`feature/share` 留下分享分流与文件通道，端口类型本身移入 `port`。上文六个单文件包因清空而删除。

## Alternatives considered

**继续按特性分包，只补一份索引文档。** 保持了「特性自包含」的表观一致性，但索引文档会与代码同时漂移，而搜索成本与目录层级一分未减。

**把端口实现下沉成独立 Gradle 模块。** 能在编译期强制端口层与特性层的边界，但 `:app` 的端口实现直接依赖安卓框架、`:core` 绑定与 `:shared` 的界面类型，单独成模块会引入大量 `implementation` 声明，且这些实现无跨模块复用需求。

**按契约来源再分 `port/domain` 与 `port/shared` 两级。** 需要逐个文件判定契约归属，且 `ProvideAndroidUiPorts` 同时组装两类端口，会产生跨级的同包循环引用。

## Consequences

端口的实现位置由目录固定，新增端口只需落在 `port`；`feature/` 下的包不再混有纯接线文件，包名与内容重新对齐。代价是 `port` 包与它所服务的特性包之间多了一跳目录，改特性时需要在两处之间跳转。

同一轮里 `:app` 的 `feature/audio` 并入 `feature/media/audio`：`:domain` 没有 audio 域，音频转发的契约在 `domain/feature/media/AudioRelayPort`，`feature/audio` 是唯一脱离所属域的顶层域。

`:shared` 的 `feature/notification/superisland` 下两个对象迁回 `:app`：`ReplicaDisplayCache` 的写入方与重建方都在 `:app` 的 `FloatingReplicaManager`，`LocalSuperIslandTracker` 只有安卓通知监听服务与 `SuperIslandProcessor` 使用，桌面端引用数为零。它们留在 `:shared` 只是历史落点，不是共享契约。
