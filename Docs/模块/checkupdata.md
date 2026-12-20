# `:checkupdata`

KMP 库：业务逻辑在 commonMain，平台实现集中在 jvmAndroidMain，androidMain/jvmMain 仅提供工厂。库不含特定应用的仓库名、资产命名或渠道配置。

| 类 | 职责 |
|---|---|
| `CheckUpdateManager` | 检查与下载入口 |
| `GitHubApiClient`/`GitHubApiService` | Release API，HTTP 经 `HttpTransport` 注入 |
| `SystemDownloader`/`DownloadUrl`/`DigestVerifier` | 选资产、代理归一化、大小与 sha256 校验 |
| `AssetSpec` | 资产规格与选择算法 |
| `UpdateError`/`UpdateResult`/`ReleaseInfo` | 失败分类、结果与模型 |
| `VersionComparator`/`VersionRule` | 严格 SemVer 与渠道过滤 |

## 语义

检查请求完整 Release 列表，`STABLE` 取非预发布、`PRERELEASE` 取预发布、`LATEST` 合并，草稿排除；人工转正式后自动进入正式分区。传入 `assetSpec` 时过滤无兼容资产的发布。空列表、非 2xx、畸形 JSON、网络异常与超时返回 `Error`；`NoUpdate` 仅表示无更新。总超时默认 15 秒；`githubToken` 只发给 GitHub。

下载时 `assetSpec` 未命中返回 `NoAsset`；代理须为 http/https，自动补结尾斜杠。JVM 校验大小与 `sha256:<hex>` 摘要后替换目标文件；Android 交给系统 DownloadManager。
