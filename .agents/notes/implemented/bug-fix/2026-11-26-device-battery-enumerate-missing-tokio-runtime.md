# Agent Note: 电池库枚举入口自持 Tokio 运行时

Status: implemented

## Problem

桌面端叠加层的电池汇总岛始终为空，日志每 30 秒输出一条 `W/BatteryNative: 枚举设备失败`，异常为 `notifyrelay.battery.ffi.InternalException: there is no reactor running, must be called from the context of a Tokio 1.x runtime`，Rust 侧同时在 `crates/openlogi-device/src/inventory.rs:730` panic。

该行是 `tokio::time::timeout(budget, probe_one(...))`。整条探测链都要求运行时上下文：定时器来自 `tokio::time`，通道层的锁与分支来自 `tokio::sync::Mutex` 与 `tokio::select!`。没有运行时，第一个触点是 `timeout`，于是每个节点在探测开头就 panic，枚举返回空列表，界面上什么都看不到。

运行时缺失是导出形态造成的。`BatteryLib::enumerate_devices` 被声明为 `async`，UniFFI 生成的绑定只负责产出 future 并在宿主的调用线程上轮询它——JNA 从 Kotlin 协程线程直接调 `ffi_*rust_future_poll`，库内没有任何地方建 Tokio 运行时。异步化之前，入口用 `with_runtime` 在内部建 `new_current_thread` 运行时；改成 async 时那层被删掉，把「由谁提供运行时」留给了调用方，而调用方（UniFFI 绑定）并不提供。

飞智后端不依赖运行时，所以它的设备在同一个快照里照常出现；缺失的只有罗技一侧。这也是问题没有在只有飞智设备的机器上暴露的原因。

## Decision

`enumerate_devices` 不再是 async，改为在库自有的运行时上阻塞执行。

- 运行时是进程级 `OnceLock<Runtime>`，`Builder::new_multi_thread().enable_all()`。多线程调度器让阻塞式主机 IO 与探测并发能同时在多个工作线程上推进；当前线程调度器会把整轮探测串到一条线程上。
- 并发首次调用都走 `OnceLock::set`，先存者为唯一实例，其余丢弃自己的实例。丢弃不影响正确性：没有任何 future 曾在该实例上生成。
- 运行时不随调用创建或销毁。HID 后端与探测缓存是进程级状态，每次调用各建一个运行时会让这些共享状态在不同运行时之间迁移。
- 建运行时失败映射为 `BatteryError::Enumerate`，与其他枚举失败走同一条错误路径。

调用方一侧不变：`DesktopBatterySource` 本就在 `Dispatchers.IO` 的后台协程里轮询，阻塞返回正是它期望的形态；`BatteryNative.enumerate` 保持 `suspend` 签名。

## Alternatives considered

**给 `#[uniffi::export]` 加 `async_runtime = "tokio"`。** 这条路只包一层 `async_compat::Compat`，作用是在轮询期间把线程局部变量指向 async-compat 自己那条运行时的 handle，让 tokio 类型不 panic。它不提供 `block_on`，也不把 future 交给那条运行时执行，因此 `tokio::time::sleep` 这类需要有人推进定时器的操作仍然等不到唤醒。库内真正需要的是可阻塞、可推进定时器的自有运行时。

**在 Kotlin 侧 `withContext(Dispatchers.IO)` 包一层。** 换调度器换不出 Rust 运行时：Tokio 的线程局部上下文与 Kotlin 的调度器互不相干，异常照旧。而且 `DesktopBatterySource` 已经在 IO 调度器上，这一层本就是冗余的。

**每次调用建一个临时运行时（恢复旧 `with_runtime`）。** 一个 30 秒一轮的轮询会反复建销运行时，并让进程级 HID 句柄缓存与探测缓存在不同运行时之间迁移；一个已打开的通道若在其原运行时被丢弃后仍被复用，等待会被永久挂起。

**把枚举改成同步 Rust 实现，内部 `futures::executor::block_on`。** `block_on` 同样不提供 Tokio 运行时，改动更大却复现同一缺陷。

## Consequences

没有设备时枚举仍会完整走一遍探测退避，单次调用最长可达数十秒；它现在阻塞的是调用线程而非宿主调度器，因此只能在后台线程上调用。`docs/api.md` 的接口签名与 Kotlin、Rust 两段示例都已改为阻塞形态。

运行时随进程常驻意味着库在用完后不会释放它占用的线程；这是有意的——进程级 HID 状态与运行时同寿，销毁运行时反而会让遗留通道失去宿主。

## Testing

`tests/api.rs` 的 `enumerate_devices_supplies_its_own_runtime` 在没有外部运行时的测试线程上直接调用导出入口，断言不 panic、不返回错误。把入口临时改回 `async` 形态并让测试在无运行时线程上 `block_on`，该用例会精确复现原始 panic——`crates/openlogi-device/src/inventory.rs:730` 的 `there is no reactor running`。
