# Agent Note: 通知与媒体域内部的子包按生命周期切分

Status: implemented

## Problem

`feature/notification`（42 个文件、36 个在 `superisland/` 下）与 `feature/media`（12 个根级文件）内部长期按「谁先写谁占位」组织。结果出现两类问题。

第一类是单文件包：`superisland/` 下曾有 `data`、`image`、`intent`、`list`、`receiver` 五个包各装一个文件，`feature/media` 根级则平铺 7 个互不相关的对象。目录层级为单个文件支付成本，读者也无法从包名判断该把新代码放哪。

第二类是职责错配：`superisland/data/` 装的是 `SuperIslandDataFormatter`（解析）与 `SuperIslandStructuredDataHelper`（透传），而真正的 `formatter/` 包只有 `SuperIslandDataFormatter` 一个文件；`intent/` 与 `receiver/` 是同一套通知生命周期（意图生产与广播消费）的两端，却分属两个包。

## Decision

`superisland/` 收敛为 `cache` / `config` / `floating` / `formatter` / `media` / `notification` / `pipeline` / `replica` / `store` 九个包。`data`、`image`、`intent`、`list`、`receiver` 五个单文件包撤销：载荷整理并入 `formatter`，图片存储并入 `cache`，意图工厂与广播接收器并入 `notification`（通知生命周期的生产与消费两端），列表模式薄壳并入 `replica`（它是复刻通道之一）。

`feature/media` 根级清空，按会话生命周期切分：`session`（会话管理、复传、超时清理、播放控制）、`sample`（采样去重键、位置推算、远端状态到展示模型的映射）、`service`（前台服务与控制器注册表）、`lyric`、`audio`。

## Alternatives considered

**保留单文件包，只补一份包索引文档。** 索引会与代码同时漂移，而目录层级成本一分未减。

**按技术类型切分（model / util / service）。** `superisland/` 下的对象几乎都是「单例 + Handler 调度」形态，技术类型区分不出职责；按生命周期切分才能让读者从包名判断「新增一个展示通道该放哪」。

**把 `superisland/` 整体拆成独立 Gradle 模块。** 这些类型大量互相引用，且与 `:app` 的端口实现、`:superislandui` 的渲染层纠缠，拆模块会引入循环依赖，收益只是编译期边界。

## Consequences

两个域的包名与其内容对齐：新增代码按「属于展示、存储、还是通道」落位，不再出现单文件包。代价是 `notification` 包涨到 13 个文件、`replica` 涨到 8 个，单个包的信息密度上升；读者需要靠类名前缀（`LiveUpdates*` / `Replica*` / `Floating*`）区分内部子族。
