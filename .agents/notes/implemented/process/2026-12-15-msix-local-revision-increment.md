# Agent Note: 本地 MSIX 构建递增 Revision 并原位升级

Status: implemented

## Problem

本地构建的 MSIX 版本只取 `version.properties` 的 `versionName` 前三段并补 `.0`，同一开发版本重复构建得到相同版本号，`Add-AppxPackage` 会以 `0x80073CFB` 拒绝安装。`gradlew :desktop:deployMsix` 因此先卸载旧包再安装，应用数据被移除，开机自启配置需要重设，部分系统权限需要重新授予。去掉卸载后，手工 `taskkill` 结束时部署仍可能把应用判为运行中并以 `0x80073D02` 拒绝升级。

## Decision

MSIX 清单仍为四段版本号，前三段取 `versionName`，第四段为修订号。构建配置阶段读取已有的 `desktop/build/NotifyRelay.msix` 清单：前三段与本次一致时第四段取原 Revision + 1，否则取 0；安装包不存在时取 0。Revision 为 65535 时构建失败，要求提升 `versionName`。`deployMsix` 不卸载旧包，直接以 `Add-AppxPackage -ForceTargetApplicationShutdown` 安装，由部署服务关闭目标包的应用进程并按更高版本升级，保留应用数据与用户配置。

## Alternatives considered

**每次部署先卸载旧包。** 版本号相同时能安装成功，但应用数据、开机自启配置与系统权限随包移除。

**用时间戳或随机数作为 Revision。** 版本号随构建变化，但同一构建产物不可复现，且退出、重建、再部署之间没有确定的递增关系；时间戳超过 65535 也无法放入 16 位修订号。

**读取已安装包的版本再递增。** 依赖本机 PowerShell 查询，CI 与非 Windows 环境无法计算同一清单版本；未安装时还要额外分支。

## Consequences

同一 `versionName` 下的连续本地构建版本严格递增，部署不再卸载旧包，应用数据、开机自启配置与系统权限跨越升级保留。删除 `desktop/build/NotifyRelay.msix` 或清理构建目录后修订号回到 0，若机器上已安装更高修订号则安装会被拒绝；需要重新构建得到高于已安装的修订号，或手工卸载旧包。CI 的干净工作区没有已有安装包，仍产出 `.0`。
