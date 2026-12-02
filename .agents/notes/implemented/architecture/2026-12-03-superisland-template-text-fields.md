# Agent Note: 超级岛模板的共有文本字段在三处各自扁平声明

Status: implemented

## Problem

`coverInfo`、`iconTextInfo`、`highlightInfo` 三个模板模型共用 title、content、subContent 与 colorTitle、colorTitleDark、colorContent、colorContentDark、colorSubContent、colorSubContentDark 这组字段，字段声明与解析函数逐行相同，jscpd 把两两之间的字段表与解析片段记为 P1 重复点。

## Decision

三个 data class 保持扁平声明，不引入共有的嵌套文本类型。解析函数逐字段读写同名 JSON 键；序列化沿用已有的扁平形参 helper。

`SuperIslandComponentSerializer` 的 `putTextAndColors(title, content, timerInfo, colorTitle, colorTitleDark, colorContent, colorContentDark)` 说明本层把文本字段当扁平协议字段传递。`HighlightInfo` 另有第二处构造 `parseHighlightFromIconText`，从 `titleColor`、`contentColor`、`subtitleColor` 三个不同键读入配色；属性读取分布在 `CoverInfoCompose`、`IconTextInfoCompose`、`HighlightInfoCompose`、`PreviewData` 与 `ParamV2`。

## Alternatives considered

**引入嵌套的 `IslandTextFields` 并由三个模型持有。** 字段清单只留一份，但三处解析与序列化要多一跳，`putTextAndColors` 需要改为接收容器并让调用方先构造，全部字段读取改成两级；模型与模板 JSON 的层级也不再一一对应，而字段表正是模板契约的形状。

**让三个模型实现同一接口并以 `override val` 声明共有属性。** data class 的构造参数仍要逐行写出，只多出 `override` 关键字，重复点不减少。

## Consequences

jscpd 持续把这三处计为 P1 重复点，条目记在 `duplication-baseline.json` 的已接受指纹里。给三个模板同时新增同类字段会改变这些指纹，门禁要求重新接受并在提交信息里说明理由。新增模板字段要在三个模型的字段表、解析函数与序列化三处同步落地。
