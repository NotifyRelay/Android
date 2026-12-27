# Agent Note: MiPlay 音频与 AGPL-3.0-only 许可

Status: implemented

## Problem

NotifyRelay 原有音频转发依赖 core 自有的 Opus/UDP 中继与 NotifyRelay 配对通道，平台侧还需维护 PCM 编解码、播放器和模式选择，无法与局域网内的小米妙播设备和发送端互通。引入 MiPlay 收发能力会同时带入 GPL-3.0-only 与 AGPL-3.0-only 源码，必须明确仓库自有代码与子模块的许可边界。

## Decision

`core/notify-relay-core` 以嵌套子模块固定 `MiPlayOut` 与 `MiPlayOn`（子模块路径 `third_party/MiPlayOut` 与 `third_party/MiPlayOn`），删除自有 `audio_codec`、`audio_stream`、`AudioRelayPort`、平台 PCM 播放与旧音频控制报文，改为单一的 `MiPlayManager`。发送侧由 core 用 MiPlayOut 编排发现、控制与 RTSP/TS，并支持 DLNA 发现与 AVTransport 发送，平台只送入采集到的 PCM，由 core 用 `rusty_aac` 编码 AAC-LC 或发送 PCM；接收侧同时启用 MiPlay、AirPlay 与 DLNA 接收，由 MiPlayOn 负责协议、解码与音频输出，core 持有生命周期、身份、事件和协议优先级。

同一时刻只允许发现、发送或接收一个角色。管理器按 `Core` 实例持有，锁内只读写状态，网络与 SDK 调用在独立线程执行，发送与接收输入使用有界队列。接收端身份与上次音量保存在 core 私有 SQLite，接收端开关持久化在偏好存储，启动时按上次状态恢复；平台负责局域网 IPv4/接口选择、Android 屏幕捕获授权、组播锁、音频焦点和前台服务。发送与接收不依赖 NotifyRelay 配对或 QUIC/TCP 通道。

同一 IP 同时提供 MiPlay 与 DLNA 时，发送目标只保留 MiPlay；接收端同时运行 MiPlay、AirPlay 与 DLNA，MiPlay 进入媒体会话后向 MiPlayOn 发送 takeover 命令，并在 MiPlay 活动期间忽略 AirPlay/DLNA 事件。接收端展示名称直接使用 Android `DeviceUtils.getLocalDeviceName` 与桌面 `MachineName.resolve`，core 和子模块不另存设备名；AirPlay 状态文件只保存配对密钥、身份种子与 MAC。

NotifyRelay 自有源码改为 `AGPL-3.0-only`；旧版本继续按 MIT 分发。`MiPlayOut` 保持 `GPL-3.0-only`，`MiPlayOn` 保持 `AGPL-3.0-only`，不修改子模块源码的许可标识。整体按 AGPLv3 第 13 条与 GPLv3 的兼容组合分发，许可证、子模块声明和源码地址写入两份仓库的 `THIRD_PARTY_NOTICES.md`、README 与关于页许可入口。

## Alternatives considered

**保留旧音频中继。** 保留会同时维护两套发现、传输与编解码链路，旧通道也无法与 MiPlay 设备互通。

**只接入一个 MiPlay 子模块。** MiPlayOut 不含高层发送编排与 AirPlay/DLNA 接收端，MiPlayOn 只覆盖接收；两者职责互补，缺少任一侧都无法完成替换。

**为发送端加入 AirPlay。** 发送端只增加 DLNA；AirPlay 发送需要额外的发现、加密与配对实现，不在本轮范围。

**在各平台实现 AAC 编码。** Android MediaCodec 与桌面系统编码器增加平台差异和测试面，纯 Rust 的 `rusty_aac` 以 Apache-2.0 提供同一编码路径。

**把子模块源码一并改标为 AGPL。** 这会覆盖 GPL-3.0-only 子模块的既有许可；组合分发只需保留各自的许可声明。

## Consequences

音频不再兼容旧版 NotifyRelay 的音频中继，两端必须同时升级；通知、剪贴板、媒体状态、远程媒体控制与 scrcpy 投屏音频不受影响。构建必须递归同步子模块，Android 还需要 NDK CMake 与 Oboe 所需 C++ 运行库；Linux 不提供 MiPlay 接收，macOS 只提供接收。接收端在局域网内没有 NotifyRelay 配对门槛，默认关闭且必须由用户在前台开启。

## Verification

core 的 MiPlay 单元测试覆盖 ADTS 头、PCM 声道转换与队列上界、发现记录去重、同址 MiPlay 优先、AirPlay/DLNA 事件优先级、DLNA 描述解析、未知发送目标和接收配置校验；`cargo test`、`:core:compileKotlinJvm`、`:app:compileDebugKotlin` 与 `:desktop:compileKotlinJvm` 构成当前构建证据。真实音箱、DLNA 渲染器、AirPlay 发送端与 NotifyRelay 两端互投需要在具备局域网和音频设备的环境中人工验证。
