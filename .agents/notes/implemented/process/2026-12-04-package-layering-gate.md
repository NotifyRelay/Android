# Agent Note: 包结构纳入门禁

Status: implemented

## Problem

包结构此前只由散文约定与评审记忆维持。端口实现散在十余个特性包、`ui/common` 混装三组无关组件、单文件包占据整条目录层级，这些状态都能长期存在而不触发任何编译错误或门禁失败。文档写了「一个事实一个家」，但没有一条会变红的规则把它变成约束。

## Decision

新增 `pnpm run verify-package-layering`，纳入 `verify-all`。门禁做两类判定：入口包（当前为 `:app` 的 `port`）内只允许 `Android*` 与 `Provide*` 命名的文件，其余文件属于特性逻辑；源码目录的最后一段必须等于 `package` 声明，覆盖 `:app`、`:base`、`:data`、`:domain`、`:shared`、`:superislandui` 六个模块。

规则正家是[模块结构](../../../../Docs/机制/模块结构.md#package-layout)，失败提示由 `gate-hint` 指向该处。门禁以两处故意违规自证：`port` 包内放入 `SomeFeatureLogic.kt` 触发第一条，包声明写成 `com.xzyht.notifyrelay.wrongplace` 触发第二条，删除后恢复通过。

## Alternatives considered

**只写文档、不加门禁。** 成本最低，但包结构退化的过程没有任何可见信号；本次重构能暴露出的散点，正是因为过去没有一条规则会因它们失败。

**用 detekt 或 ktlint 的自定义规则表达。** 两个工具都面向单文件内的语法结构，跨模块的包拓扑与文件命名归属不在其表达范围内，需要先搭一层自定义规则插件。

**只校验包声明与目录一致，不约束入口包内容。** 后者才是本次重构的收益所在：目录一致是编译器本来就会保证的，入口包的「只放接线」才是需要人守的规则。

## Consequences

包结构退化现在会在 `test:docs` 中失败。代价是 `ENTRY_PACKAGES` 是一份手工维护的清单，新增受约束的入口包要同步登记；把它做成自动推导会需要一套与构建脚本耦合的模块拓扑读取。
