# Agent Note: 通知判定与报文构造收敛到 Rust core

Status: implemented

## Problem

本机通知转发与聊天测试在 Android 与 Windows 各有一份判定与报文构造实现，迁到公共端后仍留在 Kotlin：过滤规则在 `:data` 的 `LocalForwardRules`，报文在 `:core` 的 `buildNewPayload` 与 `ChatSendGateway` 内联构造。两边靠注释与对 Windows 源码的逐条对照维持一致，任何一处改动都要人工确认另一处。配对侧同样如此：认证状态与「公钥变更需重新配对」的判定分散在平台侧的 `authenticatedDeviceTable` 与 `PairingCallbackHandler`，而 core 已经持有同一事实（`crypto.device_keys` 的 `remote_pub_key`）。

## Decision

六类纯判定与报文构造的唯一实现移入 Rust core，平台侧只保留需要平台资源的编排：数据库读写、通知对象字段读取、已认证设备集合与设备端口。

| 能力 | core 模块 | UniFFI 出口 |
|---|---|---|
| 本机通知是否转发 | `notify_forward::should_forward` | `shouldForwardLocalNotification` |
| 通知历史记录键 | `notify_forward::notification_record_key` | `notificationRecordKey` |
| `DATA_NOTIFICATION` 报文 | `notify_forward::build_local_notification_payload` | `buildLocalNotificationPayload` |
| 聊天测试报文 | `notify_forward::build_chat_payload` | `buildChatPayload` |
| 标题括注前缀归一 | `notify_forward::normalize_title` | `normalizeNotificationTitle` |
| 自身通知判定 | `notify_forward::is_self_notification` | `isSelfNotification` |
| 锁屏延迟复刻占位 | `placeholder_queue` | `placeholderAdd` 等五个 |
| 配对认证与公钥变更判定 | `pairing_auth` | `evaluatePresentedKey` / `completePairingWithLongTermKeys` |

Kotlin 侧删除对应实现：`LocalForwardRules` 与其单测、`RemoteFilterPlaceholderQueue`、`buildNewPayload` 的字段构造、`ChatSendGateway` 的 JSON 构造、`PairingCallbackHandler` 的公钥比对、`InboundNotificationProcessor.buildKey` 的字符串拼接、`:base` 的 `TextUtils.normalizeTitle`。

## 跨模块边界的处理

`:data` 不能依赖 `:core`（`:core` 已 `api` 依赖 `:data`，反向会成环），而判定的 Kotlin 实现原本在 `:data`。因此新增 `:domain` 的 `LocalForwardPort` 与 `LocalForwardPortRegistry`，由 `:core` 的 `LocalForwardBridge` 实现并在两平台的应用入口注册。调用点全部上移：`:core` 的 `LocalNotificationForwardGateway` 与 `:app` 的 `BackendLocalFilter` 直接经端口取判定，`:data` 只留条目与开关的读写。

端口在 core 未就绪时返回 `null`，调用方按 fail-open 放行，与过滤配置既有的 fail-open 口径一致；端口实现内不做本地兜底，否则判定口径会重新分裂回平台侧。

判定入口接收 `:domain` 的 `toCoreEntries()` 展开后的扁平序列 `[关键词, 包名, ...]`。平台侧需要以自身标识做捷径判定（包名已命中时跳过应用名查询）时调 `LocalForwardPort.isSelfNotification`，不另存标识常量：该判定是纯字符串比较，不读核心实例，没有未就绪分支。

## 报文顺序不引入 `preserve_order`

`serde_json` 的 `Value` 对象默认按字典序输出，直接以 `json!` 构造会打乱对端解析契约里的字段顺序。两个报文构造器改为按给定顺序拼接键值对后输出，不启用 `preserve_order`：该特性会全局改变所有 `serde_json::Value` 的对象键顺序，波及 `state_merge` 等既有报文。拼接两侧都不走 `to_string()` 的 `Result` 分支：键经 `Value::String` 的 `Display` 转义，值直接 `Display`，因此没有失败路径，也不在 cdylib 边界留 `panic`。

## 条目的匹配口径

关键词按原文子串比较并忽略大小写；含空格时按空白分词，每个词各自命中标题或正文之一即算命中，允许不同词分别落在两栏。内置条目里 `米家 手表`、`应用商店 正在安装` 一类两词条目依赖该口径：通知常把前半截放标题、后半截放正文。

条目包名与通知包名逐字相等才命中；大小写差异与前缀包名都不算命中。

「过滤无标题或无内容」取「任一为空」，与开关文案一致。

## 配对判定的归属

`isDeviceAccepted` 以库内设备行的 `is_accepted` 与已锁定密钥共同判定，与 `build_device_row` 的取值口径一致。`evaluatePresentedKey` 返回 `unpaired` / `matched` / `changed`；`changed` 覆盖「对端出示的公钥与已锁定值不同」与「对端未出示公钥」两种情形，两者都必须走重新配对。`PairingCallbackHandler` 的 `HANDSHAKE` 分支与 `processing::process_handshake` 的 `already_paired` 分支因此读同一事实。

平台侧 `authenticatedDeviceTable` 保留，但降为投影：它承载 UI 展示元数据与平台侧拒绝集合，不再承载判定口径。

两个入口各自负责自己的前置条件：`evaluatePresentedKey` 自行加载持久化，因为它可能先于任何其它 core 调用到达（首个 HANDSHAKE），未加载时会把库内设备行读成空集、把已配对设备判成未配对。`completePairingWithLongTermKeys` 的返回值是「密钥已派生且认证态已生效」：派生流程自身已写过一次设备行，末尾重写只补展示元数据，失败降级为告警与后续 flush 兜底；据其失败返回 `false` 会让平台侧唤醒等待者并提示配对失败，与 core 已认定的配对结果相反。

`completePairingWithLongTermKeys` 只在调用方给出真实名称时写入库行 `display_name`；占位名「未知设备」不落库。库行名称会覆盖同轮快照里心跳带来的真实名称，写入占位名会让设备长期显示为未知，而名称的常规来源是心跳与 `renameDevice`。

## Alternatives considered

**整文件职责入 core，含落库与广播。** 通知历史在 Room、已认证设备经 `DeviceAuthTablePort`，两者都是平台独占资源。搬过去要么把历史表迁进 Rust 私有库，要么让 core 经回调反向调平台持久化——后者已有记录：从回调中同步调用 `NativeCore.getDeviceList()` 造成 Rust 核心重入崩溃。放弃。

**保留 Kotlin 实现，内部改调 core（薄委托）。** 适用于调用点不便改动的场景，但这六处都是可以就地改写的自有代码。薄委托会让「实现在哪里」与「调用在哪里」分裂，之后的读者仍要穿过一层才发现真正实现。放弃。

**双实现加开关切换。** 便于灰度对比，但两套口径会长期并存，正是本次要消除的问题。放弃。

**启用 `serde_json` 的 `preserve_order`。** 需要为两个报文改动全局序列化行为，既有报文的键顺序随之变化。放弃，改为局部有序拼接。

## Consequences

判定与报文只在一处定义，改规则或改字段顺序不会再漏掉另一端。代价是三条新约束：

core 未就绪时转发判定与报文构造不可用，调用方必须显式处理 `null`；现有实现按 fail-open 放行或直接不发送。

`:data` 不再能回答「这条通知该不该转发」，需要它的调用方必须经 `LocalForwardPort`。新增此类判定时同样要落在 core，不能再加一个 `:data` 内的纯函数。

报文构造从结构化 API 变成有序字符串拼接，新增字段必须显式插入到契约位置；`notify_forward` 的单测断言了完整报文串与 `appIcon` 的插入位置，改字段顺序会让它变红。

## Verification

`cargo test --lib` 覆盖判定规则（含多词条目的跨字段分词、条目包名逐字相等、任一字段为空）、报文顺序与转义、记录键拼接、自身通知判定、标题归一、占位队列的窗口与失配、配对状态三态与占位名不落库。Kotlin 侧 `LocalForwardRulesTest` 的断言迁入 `notify_forward` 的 `tests`。四个用例各自锁住一条易退化的事实：`multi_word_keyword_matches_across_title_and_text` 在把分词改回整体子串匹配时变红；`placeholder_display_name_is_not_persisted` 在写回占位名时变红；`complete_pairing_succeeds_even_when_row_write_fails` 在把返回值改回落库结果时变红，`evaluate_presented_key_loads_persisted_rows_on_first_call` 在删掉入口的持久化加载时变红。

门禁：`cargo fmt --check`、`:data` 与 `:domain` 与 `:core` 与 `:app` 编译、`ktlintCheck`、`:data:jvmTest` 与 `:desktop:jvmTest`。
