# `:checkupdata`

KMP 更新库：逻辑在 commonMain，平台实现在 jvmAndroidMain；不含仓库名、资产命名、渠道或镜像。

| 类 | 职责 |
|---|---|
| `CheckUpdateManager` | 检查与下载入口 |
| `GitHubApiClient`/`GitHubApiService` | Release API，`HttpTransport` 注入 |
| `SystemDownloader`/`DownloadSourceConfig` | 选资产、探测、优先镜像、回落直连 |
| `DigestVerifier` | 宽松校验大小与 sha256 |
| `AssetSpec`/`VersionComparator`/`VersionRule` | 资产规格、SemVer、渠道过滤 |
| `UpdateError`/`UpdateResult`/`ReleaseInfo` | 模型与失败分类 |

## 语义

检查请求完整 Release 列表，按 `prerelease` 分区并排除草稿；空列表、非 2xx、畸形 JSON、网络异常与超时返回 `Error`，`NoUpdate` 仅表示无更新。

下载前并行探测：Range GET 读开头片段，校验状态码、字节数、声明大小与 ZIP 头。`AUTO` 优先可用镜像，全不可用时回落直连。完成后宽松校验：大小大于 0 须一致，合法 `sha256` 须匹配，缺失或格式不符跳过并标记。Android 经 DownloadManager 写公共目录并按 URI 校验；JVM 写临时文件后原子替换。
