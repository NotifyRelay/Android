---
editLink: false
title: 下载
comment: false
---

# 下载

NotifyRelay 的桌面端是本仓库产出的 JVM 桌面端（`:desktop`），与 Android 应用配对后局域网直连，数据不经公网服务器。

## Android

安装包由 [GitHub Releases](https://github.com/NotifyRelay/Android/releases) 分发。每次发布包含以下 APK：

| 文件 | 适用设备 |
| --- | --- |
| `app-arm64-v8a-release.apk` | 绝大多数 Android 手机与平板（64 位 ARM） |
| `app-x86_64-release.apk` | x86_64 模拟器或设备 |
| `app-universal-release.apk` | 不确定架构时使用，包含全部 ABI |
| `app-debug.apk` | 调试用途，体积较大 |

Android 端要求 Android 13 及以上（minSdk 33）。[全部发布记录](https://github.com/NotifyRelay/Android/releases)中标记为 Latest 的为正式版本，标记为 Pre-release 的为预发布版本。

## 桌面端

桌面端为本仓库产出的 JVM 桌面端（`:desktop`），以 MSIX 安装包分发，随本仓库的预发布版本提供 `NotifyRelay.msix` 与签名证书 `msix-signing.cer`。安装前需将证书导入受信任根存储，详见[桌面端分发与共享目标](./Docs/模块/desktop/共享目标.md)。

## 仓库

| 端 | 仓库 |
| --- | --- |
| Android 端与 JVM 桌面端（本仓库） | [NotifyRelay/Android](https://github.com/NotifyRelay/Android) |

## 文档

使用说明与开发文档见[文档索引](./Docs/)。
