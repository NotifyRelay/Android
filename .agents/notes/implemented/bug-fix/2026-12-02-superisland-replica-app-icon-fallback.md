# Agent Note: 复刻岛通知的应用图标回落为本应用图标

Status: implemented

## Problem

安卓端接收远端超级岛后复刻出的通知，息屏图标、OS2 状态栏图标与大岛 A 区 / 小岛的图标显示的是 NotifyRelay 自己的桌面图标，而不是来源应用的图标。

来源应用通常**已经**在载荷里提供了应用图标：发送端 `SuperIslandManager.extractSuperIslandData` 在 `miui.focus.pics` 缺 `miui.focus.pic_app_icon` 时用 `PackageManager.getApplicationIcon(来源包名)` 取桌面图标补入，并以 data URL 随 `pics` 一并传输。图标数据本身没有丢失。

问题在于系统对这组字段的取值规则：`aodPic`、`tickerPic`、`tickerPicDark` 与岛区域中 `picInfo.type` 为 1 的 `pic` 在**缺失或空白**时，系统取的是「发出通知的应用」的图标，而不是从 `miui.focus.pics` 里另挑一张。复刻通知由 NotifyRelay 发出，于是这些位置回落成本应用图标。接收端此前对复刻载荷做的是原样透传（`SuperIslandStructuredDataHelper.buildReplicaPayload` 只包一层 `param_v2`），来源未配置这些字段时，回落结果必然是错的。

发送端补齐图标数据无法解决：数据已经在报文里，缺的是 JSON 对它的**引用**。

## Decision

**接收端在透传前补全缺失的引用。** 新增 `SuperIslandAppIconFallback`，在 `addSuperIslandStructuredData` 中 `buildReplicaPayload` 之后、`validate` 之前调用一次。该方法同时是 `ReplicaSmallIconInjector`（超级岛通道）与 `LiveUpdatesNotificationManager`（Live Updates 通道）的唯一入口，两条通道一并生效。

补全范围限于文档写明「不传默认为应用图标」的字段：`param_v2` 的 `aodPic`、`tickerPic`、`tickerPicDark`，以及 `param_island` 下 `imageTextInfoLeft` 与 `smallIslandArea` 中 `picInfo.type == 1` 的 `pic`。补入值统一为 `miui.focus.pic_app_icon`。

**只补缺失，不覆盖已有值。** 缺失、JSON null 与空白字符串视为未配置；已有非空值的字段原样保留，来源显式配置的图标优先。

**小岛不含 `picInfo` 时不补。** 纯文本小岛补出图标会改变来源的排版。此时按厂商兜底顺序第 2 条取大岛 A 区图标，而 A 区已由本类补齐，小岛仍能显示来源应用图标。

**无改动时返回原字符串。** 无需补全或解析失败都原样返回入参，不重序列化。需要补全时按插入序重建，新键追加在末尾，输出经 `toOrgJsonString()` 与 `org.json` 逐字节一致。

**判据用 `picMap` 而非注入结果。** 补全以「`picMap` 中 `miui.focus.pic_app_icon` 非空白」为前提，不依赖 `injectPicMapIcons` 是否成功。顺序上 `writePicMap` 用 `putBundle` 整体覆盖 `miui.focus.pics`，图片注入必须留在其后的既有约束不变；图标编码超限被跳过时，JSON 引用的 key 在 Bundle 中不存在，系统回落应用图标——与本变更前的行为一致，无新增失败面。

## Alternatives considered

**在本机按包名重新取图标补齐。** 用 `AppIconRepository` 按 `sourceId` 中的包名查本机图标。对端都已传 `miui.focus.pic_app_icon`，重新取图会多一次数据库查询与一次图片入库，且拿到的可能不是来源设备当前展示的那张图标。

**在发送端补齐这些 JSON 字段。** 发送端拿到的是来源应用自己的载荷，它是否配置 `aodPic` 等字段由来源应用决定；发送端改写会伪造来源的意图。真正的缺口在接收端：本端发出通知时系统才按「发出应用」回落。

**为纯文本小岛也补 `picInfo`。** 能让小岛一定显示来源应用图标，但来源只给了文本时，凭空多出一个图标改变了排版。厂商兜底顺序已经能覆盖这种情形。

**改动 `bigIslandArea.picInfo` 与 `imageTextInfoRight.picInfo`。** 文档对这两处 `type` 的语义与大岛 A 区不一致（前者是「静态图片」，后者是「内置 key」），改动会改变既有渲染。

**把补全做成整包重建（走 `SuperIslandParamBuilder`）。** 会补默认值、重排键序，与来源载荷产生差异；系统按字段渲染大岛，任何差异都可能让大岛膨胀失败并回退小岛兜底数据。

## Consequences

息屏、状态栏、大岛 A 区与小岛的图标在来源未配置时显示来源应用图标，不再回落为本应用图标。来源显式配置的图标仍然优先。

补全依赖 `miui.focus.pic_app_icon` 存在于 `picMap`。旧版本对端或未注入该 key 的来源仍会回落本应用图标——这是发送端契约的一部分，不在此处兜底。

`SuperIslandAppIconFallback` 是这组字段的唯一补全处。厂商文档若新增同类「不传默认应用图标」的字段，加在它的补全列表里，不要在各通道分别处理。

## Testing

`SuperIslandAppIconFallbackTest`（`:app`，纯 JVM）覆盖：三个 `param_v2` 字段缺失时补全、已有值不覆盖、A 区与小岛 `picInfo` 补 `pic`、纯文本小岛不补、非 appIcon 类型不补、无 `pic_app_icon` 时返回原字符串、无可补字段时返回原字符串、解析失败返回原字符串、键序保持且新键追加在末尾。

`:app:compileDebugKotlin`、`:app:testDebugUnitTest --tests '*SuperIslandAppIconFallbackTest*'` 与 ktlint 通过。真机用 `SuperIslandTestSamples` 的样本核对三处图标。
