# Agent Note: Windows 端只以 MSIX 分发并统一共享目标注册

Status: implemented

## Problem
Windows 端需要同时解决两件事：应用分发与系统共享面板注册。共享面板要求 `windows.shareTarget` 扩展，而该扩展点只能写在 MSIX 清单里；若分发采用 jpackage 安装器，共享目标就没有清单可注册，两条链路会各自维护一套安装与权限材料。此外，共享激活内容只存在于被激活进程的激活上下文，不进入命令行；jpackage 的 `NotifyRelay.exe` 会用 CreateProcess 再起 JVM 子进程，子进程读不到这份上下文。原生库若只按文件名声明打包输入，重新编译后文件名不变就不会触发重打包，镜像会保留上一次的二进制。

## Decision
Windows 端只以 MSIX 分发。`nativeDistributions.targetFormats` 只保留 `AppImage`，它仅是 `createReleaseDistributable` 为 `createMsix` 提供的输入，不对外分发；不产出 jpackage 安装器。共享目标扩展、开机自启任务与网络能力统一写在 MSIX 清单模板中。清单的 `Executable` 指向 winbridge 的 `share-entry` 入口程序，而不是 jpackage 启动器：入口程序读取激活上下文并把内容折算为路径后，以 `--share-path` 参数拉起主程序。签名证书由 Android 签名密钥库在构建期派生，序列号与有效期固定，使派生结果只由密钥库内容决定，已导入信任存储的证书不会因重新构建而失效。原生库按内容判定输入（`PathSensitivity.RELATIVE`），使重新编译的库一定触发重打包。当前清单、签名与共享激活流程见[桌面端分发与共享目标](../../../../Docs/模块/desktop/共享目标.md)。

## Alternatives considered
**同时产出 jpackage 安装器与 MSIX。** 两套分发链要各自维护图标、签名、更新与权限材料，且 jpackage 安装器无法注册 `windows.shareTarget`；共享目标只能由 MSIX 承担，双轨分发只增加不一致面。

**让 jpackage 启动器直接处理共享激活。** 激活上下文只挂在被激活进程上，CreateProcess 派生的 JVM 子进程读不到它；不引入独立入口程序就无法把共享内容交给主程序。

**把共享激活内容编码进命令行。** 共享内容可以是文件、文本、链接与位图，路径与内容不适合作为命令行参数传递；现有方案统一折算为路径并按标记参数逐个传递。

**签名证书使用随机序列号或固定有效期。** 每次构建都派生出新证书，已导入的信任根立即失效，用户被迫在每次更新后重新安装信任材料。

**原生库按文件名判定打包输入。** 重新编译后文件名不变，compose 分发不会重新生成，镜像保留旧二进制，出现「代码已修但安装包行为未变」的静默失败。

## Consequences
安装、更新、共享目标、开机自启与签名都收敛到 MSIX 一套材料；共享入口不进入 JVM 之前就完成上下文读取，避免 CreateProcess 丢数据。代价是 Windows 端没有 jpackage 安装器，所有分发必须走 MSIX 签名与信任根安装；共享入口增加一个必须随包分发的原生可执行程序。固定证书字段与按内容判定的原生库输入分别消除信任根反复失效和镜像陈旧两类回归。