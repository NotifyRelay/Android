# Agent Note: 桌面端 adb 改为常驻服务

Status: implemented

## Problem

桌面端只在启动投屏或音频转发时解析 adb 序列号，其余时间不连接 adb server，也不跟踪设备上下线。Windows 端则在开机时拉起 adb server、常驻监控设备增删改，并在 USB 上线与握手时按设备配置自动建立无线 adb。差异导致同一套设备在两端行为不一致：Windows 上设备连上即具备无线 adb，桌面端要等到用户主动投屏；设备断开后桌面端也没有事件可依据。

## Decision

新增 `DesktopAdbService`：启动时执行 `adb start-server`，每 2 秒轮询 `adb devices -l` 维护设备表并做上下线差分，USB 上线清除该设备的无线失败冷却，并按设备级开关发起无线 adb 建立。设备管理与入口负责把 core 快照里的设备 IP 提供给该服务，握手路径经 `onDeviceConnected` 触发同一流程。轮询与编排在服务内，命令执行仍由 `DesktopAdbRunner` 承担。当前契约见[端口实现](../../../../Docs/模块/desktop/端口实现.md)与[设备与配对](../../../../Docs/模块/desktop/设备与配对.md)。

自动连接开关 `adbAutoConnect` 按设备持久化、默认开启，与 Windows 端 `AdbAutoConnect` 同语义。

## Alternatives considered

**进程内实现 adb 协议客户端。** Windows 端用 AdvancedSharpAdbClient 在进程内与 adb server 通信。JVM 端要复现同等能力需另写一套 adb 协议栈与服务端套接字管理，而现有 `DesktopAdbRunner` 已能覆盖本端所需的全部命令。

**只做按需连接，不引入常驻监控。** 这样改动最小，但设备上线无法触发任何动作，无线 adb 仍要等用户主动投屏，与本记录要消除的差异是同一个。

**沿用 Windows 的连接事件模型（DeviceMonitor 回调）。** 该模型依赖进程内的 adb 客户端接收 server 推送；外部命令方式下没有推送通道，轮询是取得同样信息的唯一途径。

**给 adb 自动连接加指数退避。** 仓库内的指数退避只出现在 core 的传输层（`reconnect.rs` 的 10s×2ⁿ、`heartbeat` 的 2s→60s、`sender_queue` 的发送失败冷却）与 BLE 心率服务，adb 子系统在 Windows 端一律用按设备的布尔冷却：失败置位，USB 重新连接时清除。对齐该语义而非自创退避，可避免对同一设备反复执行 `adb tcpip` 而打断对端正在进行的操作。

**把 adb 状态接入设备页。** 桌面设备页当前只呈现 core 的配对快照，引入 adb 维度需要新增端口与界面状态；本轮只保留内部状态供投屏与自动连接使用。

## Consequences

轮询间隔决定设备上线到无线 adb 建立的延迟，间隔越短 CPU 与进程创建开销越高。每轮对每台在线设备读一次 `device_info.txt`，结果在轮内共用；`adb devices` 命令失败时保留上一次设备表，避免把路径失效或超时误判为设备全部下线。

服务不关闭系统 adb server，退出后同机其它 adb 使用者不受影响。自动连接失败进入按设备的冷却，仅在 USB 重新上线时清除，避免对同一设备反复尝试 `adb tcpip` 而打断对端操作。

`adb tcpip` 会重启对端 adbd，此前的设备表不再代表现状。解析器在 tcpip 成功后经注入的回调让服务清空上下线差分基准与 AndroidId 缓存并重读设备表，对应 Windows 的 `RestartAdbClientAsync`；换 adb 路径走同一重建入口，对应 Windows 在选定新路径后调用 `AdbService.StartAsync`。外部命令方式下没有进程内客户端会话需要销毁，故重建不停止轮询循环。
