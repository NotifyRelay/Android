# Agent Note: 更新检查以发布列表分区并集中到公共层

Status: implemented

## Problem

原检查路径只直连 `/releases/latest` 或 `/releases`，代理只作用于安装包下载；结果缓存按 `owner/repo` 保存过滤后的列表，切换渠道或手动重查可能读到过期数据；资产在下载时才按名称筛选，桌面端未命中时会回退到首个 APK。legado-with-MD3 采用静态更新清单与清单/安装包同链路的镜像策略，但该策略依赖发布侧生成裁剪清单并固定镜像域名，不适合独立通用的更新库。

## Decision

`:checkupdata` 保持独立通用库：不修改发布工作流，不引入静态清单、固定白名单或哈希清单生成；发布仍由现有工作流创建，预发布转正式由人工在 GitHub 操作。检查统一请求 Release 列表并按 `prerelease` 标志分区，`STABLE`/`PRERELEASE`/`LATEST` 决定合并范围，同一 tag 转正式后自动进入正式渠道。

版本比较严格按 SemVer，无法解析的版本不参与“有新版本”判断；资产规格 `AssetSpec` 与选择算法位于 commonMain，检查与下载共用，未命中不再回退任意资产；检查路径移除结果缓存，每次直接请求；失败以 `UpdateError` 结构化分类并保留限流重置时间等细节；HTTP 传输经 `HttpTransport` 注入，OkHttp 实现、下载落盘与摘要校验位于 jvmAndroidMain；NotifyRelay 的渠道映射、Android/MSIX 资产规格与失败提示集中在 `:shared` 的 `UpdateCheck.kt`，下载源固定为 `AUTO` 并配置 `gh-proxy.org`、`gh.llkk.cc`、`ghfast.top` 镜像列表，关于页不提供外置代理配置。

下载前 `SystemDownloader` 并行探测候选源，以带 Range 的 GET 读取安装包开头片段校验状态码、字节数、声明大小与 ZIP 文件头；`AUTO` 优先选择第一个可用镜像，全部镜像不可用时回落到可用直连。下载完成后按宽松策略校验大小与 `sha256` 摘要，摘要缺失或格式不符时跳过并标记未校验；运行期失败按已通过源回落，Android 通过系统 DownloadManager 写入公共下载目录并校验后拉起安装入口。

## Alternatives considered

**静态更新清单与镜像回落（legado 方案）。** 需要发布侧改动与固定渠道文件，镜像模式仍无法解决 GitHub API 被墙时的清单获取；库不应绑定发布流程，放弃。

**保留一小时结果缓存并补全缓存键。** 手动检查应反映最新状态，且缓存会延迟人工转正式后的渠道变化；维护多键缓存与离线标识的成本高于直接请求，放弃。

**各平台各自实现资产筛选与提示。** 两端重复且易漂移，桌面端曾因此回退到 APK；集中到公共源集后平台只传 ABI 或资产规格，放弃平台各自实现。

## Consequences

检查依赖 GitHub API 可达性，匿名请求受 60 次/小时/IP 限额，限流时明确提示重试或额度重置时间，可选 `githubToken` 只发给 GitHub。正式渠道只在人工转正式后前进。镜像只作用于安装包下载，不解决 API 限流。严格 SemVer 会忽略非标准 tag。下载前探测只读取开头片段，完整摘要与大小仍在下载完成后校验；第三方镜像可用性受外部服务影响。Android 完成校验后拉起系统安装器，未知来源授权由系统设置处理。验证：`:checkupdata:jvmTest` 覆盖分区、人工转正式、草稿排除、严格版本、结构化错误与限流、资产规格、URL 幂等、宽松校验与源优先级；`:shared`、`:desktop`、`:app` 编译通过。
