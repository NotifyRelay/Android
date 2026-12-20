# Agent Note: MSIX 开机自启必须显式注入 StartupTask TaskId

Status: implemented

## Problem

MSIX 安装包的关于页「开机自启」开关点击后不能保持勾选。`nucleus.autolaunch` 的 MSIX 后端按 `AutoLaunchConfig.taskId` → `NucleusApp.startupTaskId` → `NucleusApp.appId` 解析要操作的 `uap5:StartupTask`。桌面端未接入注入元数据的 Nucleus Gradle 插件，后两者取不到清单里的任务标识，`NucleusApp.appId` 回退到 `sun.java.command` 首词或 `NucleusApp`，与清单里声明的 `NotifyRelayStartup` 不一致，于是 `StartupTask` 的查询与启用请求作用在错误任务上。

## Decision

`DesktopAutoLaunch` 在对象初始化时把 `AutoLaunchConfig.taskId` 显式设为 `NotifyRelayStartup`，与 `desktop/msix/AppxManifest.template.xml` 的 `TaskId` 一致；赋值是纯内存操作且先于任何状态读取，后台线程只预加载原生库。`setEnabled` 返回结构化的 `Outcome`，把库的 `BLOCKED_BY_USER`、`BLOCKED_BY_POLICY`、`UNSUPPORTED`、`ERROR` 与成功态分开。关于页遇到 `BLOCKED_BY_USER` 时把勾选态回落为关闭、提示并打开系统「启动应用」页，程序不再尝试重新启用。

## Alternatives considered

**接入 Nucleus Gradle 插件以注入元数据。** 会让 `NucleusApp.startupTaskId` 自动可用，但桌面端已经用第三方 `gradle-msix-plugin` 生成同一份清单；两套插件都写清单会冲突，为单个标识替换整条打包链不划算。

**把清单里的 `TaskId` 改成 `NucleusApp.appId` 的回退值。** 让库默认解析命中，但回退值依赖 `sun.java.command`，不同启动方式结果不同，写入清单会产生不稳定的任务标识。

**遇到 `BLOCKED_BY_USER` 仍反复调用 `enable()`。** 库的契约是用户显式关闭后程序化启用无效，重试只会制造无意义的原生调用。

## Consequences

`TaskId` 在 Kotlin 常量与 MSIX 清单模板各有一份，改一处必须同步另一处；`DesktopAutoLaunchTest` 读取清单模板核对两者一致。`Outcome` 使界面能为「用户锁定」给出专门的手动启用指引，避免把所有失败都显示成同一种错误。
