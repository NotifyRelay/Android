# `:superislandui`

小米超级岛载荷的解析、构建与复刻渲染。平台无关代码在 `superislandui/src/commonMain/`，Android 专属代码在 `superislandui/src/androidMain/`（`island/build/SuperIslandManager.kt` 依赖 `Context` 读通知，`island/build/SuperIslandExtras.kt` 是 Bundle 门面）。

## 层

按依赖方向自下而上分层，层内再按调用关系分组：

| 包 | 职责 |
|---|---|
| `island/model/core` | `param_v2` 根结构与岛属性：`ParamV2`、`ParamIsland`、`BgInfo`，解析委托 `SuperIslandDtos` 与 `SuperIslandJson` 宽松序列化器 |
| `island/model/template` | 焦点模板：`BaseInfo`、`ChatInfo`、`HighlightInfo`、`HintInfo`、`PicInfo` 等，配色统一为 `TextColors` |
| `island/model/component` | 通用组件：`ActionInfo`、`ProgressInfo`、`MultiProgressInfo`、`TimerInfo`、媒体会话 |
| `island/parse` | 摘要态 A/B 区解析：`AParser`、`BParser` 与 `AComponent`、`BComponent`、`BigIslandArea` |
| `island/build` | 反向构建与 extras 约束：`SuperIslandParamBuilder`、各 `*Spec`、序列化器、`SuperIslandExtrasCore`、Android 门面 `SuperIslandManager` / `SuperIslandExtras` |
| `island/render` | 绘制原语：`TextBitmapRenderer`、`ProgressBitmapRenderer` 与共用缓存池 `BitmapPool`，`LocalSuperIslandClock`、`SuperIslandTextComponents` |
| `island/text` | 文本滚动与拆分：`CapsuleScrollManager`、`TextSplitter`、`DiffSystem` |
| `island/preview` | 预览数据 `PreviewData` |
| `ui/island/common` | 两态共用的绘制原语：`ActionInfoButton`、`SuperIslandExpandableCard`、`IslandMetrics`、图片加载 |
| `ui/island/big` | 展开态组件与总装 `SuperIslandTemplateCompose` |
| `ui/island/small` | 摘要态 `ACompose`/`BCompose` 与折叠胶囊 |

`IslandMetrics` 是共用比例、圆角与基准字号的唯一来源：改 `BASE_UNIT` 即按比例缩放这些派生值。组件仍各自写局部字面量尺寸（头像边长、兜底图边长、识别图形尺寸等），它们不随 `BASE_UNIT` 缩放。

## 渲染口径

卡片表面为半透明黑、圆角取 `SUPER_ISLAND_CARD_CORNER_RADIUS`，内容四边内缩 `0.293R`（内接于圆角的最大内缩），留白只由形变容器给，组件自身不叠加边距。

展开态按模板两种方向拼接：文本、IM 图文、强调图文、新图文、封面、动画文本、识别图形与按钮组件1 向右拼接或本身是主体；进度组件 1/2/3 与按钮组件 2/3/4/5 向下拼接并共享分割线。摘要态胶囊的 A 区贴左、B 区贴右，文本经 `SummaryTextRow` 单行横排。

## 验证

`commonTest` 的 `SuperIslandParseGoldenTest` 覆盖历史 `optXxx` 容错语义、A/B 区各分支、空/非法输入与摘要输出；`IslandMetrics` 的比例由消费方的界面回归覆盖。渲染效果用 `:desktop` 的 `SuperIslandPreviewTool` 导入真实载荷出对照图，命令见[超级岛](../机制/超级岛.md#verification)。
