# Agent Note: 纯 import 重叠的判定豁免注解行

Status: implemented

## Problem

`verify-duplication` 把 import 块重复单列为 `p3` 层（`isImportOnlyClone`），因为 import 重叠无法通过重构消除。判定按行进行：去掉空行与注释后，每一行都必须以 `import ` / `use ` / `package ` / `#include ` / `extern crate ` / `mod ` 开头。

jscpd 的字节区间会在声明块末尾多圈进一段内容——实测是两个 Compose 文件的 import 块之后紧跟的 `@Composable` 注解行。注解不是语句，但不符合上述前缀，于是整条克隆被降级为逻辑重复，进入需要人工消除的 `p1` 层。这类误判无法靠重构消除：两个文件的 import 恰好重合是既成事实。

## Decision

`isDeclarationsOnly` 在前缀判定之前先跳过 `@` 开头的注解行，与跳过空行、注释同理。

## Alternatives considered

**给 `duplication-baseline.json` 增加一条 `--pin p1` 记录。** 能让门禁通过，但把「这是 import 重叠」这个事实表述成「这是已接受的一处重复」，后来者会去尝试消除它；而这类重复本来就消不掉。

**把 `@Composable` 加进声明前缀白名单。** 前缀白名单的后半段是「这是声明性内容」，把注解算作声明会让「注解 + 函数签名」的片段也被判为声明性，放过真实的签名复制。

**不改判定，改源码让重复消失（如写全限定名避免新增 import）。** 门禁确实通过了，但那是让扫描看不见问题，不是消除问题；代码里反而留下了一条为了躲开工具而写的全限定名。

## Consequences

含注解的纯 import 重叠归入 `p3`，不再需要人工处理。实测该修正只影响 155 条 import-only 克隆中的 1 条；有逻辑语句或有 `fun` 声明的片段仍判为逻辑重复，由负向验证固定。
