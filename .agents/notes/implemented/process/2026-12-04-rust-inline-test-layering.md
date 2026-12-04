# Agent Note: 重复分层识别 Rust 的内联测试模块

Status: implemented

## Problem

`verify-duplication` 的分层决定一处重复由谁处理、按什么优先级处理。判定顺序是「import 块 → 子模块 → 测试 → 平台镜像 → 模块内/跨模块」，其中「是否测试代码」只看路径：`tests/` 目录、`tests.rs` 文件名、`androidTest|jvmTest|commonTest` 源集。

Rust 的测试常与实现同文件，靠 `#[cfg(test)] mod tests` 分隔。这类文件路径上看不出测试特征，于是测试函数之间因共享构造而相似的片段被归入「子模块生产代码」。实测 `openlogi-core/src/config/identity.rs` 里 9 条测试重复全部落在 P4，清单把它们描述成「两处重复实现」，读者会去改生产代码。

## Decision

新增 `isInsideRustTestModule`：从片段起始行往前找最近的 `mod tests`，跳过注释与空行确认其上方是 `#[cfg(test)]`。两侧片段都在内联测试模块内时，该克隆按测试代码分层。

该判定同时用于 `layerOfClone`（门禁按克隆比对基线）与 `mergeIntoBlocks`（清单按重复点渲染），两者口径必须一致，否则接受的条数与报告的条数对不上。

## Alternatives considered

**只按路径判定，接受测试重复混在生产层。** 分层本身就是「谁该处理」的答案；把测试重复算作生产代码，等于让人去改一个不需要改的地方。

**新增一个独立的 P7 层专放内联测试。** 内联测试与 `tests/` 目录下的测试处理归属相同（都在子模块仓、都不影响发布），分两层只会让总览多一行而没有新信息。

**按 `#[cfg(test)]` 全文件判定。** Rust 允许同一文件里既有生产代码又有测试模块，全文件判定会把该文件的生产部分也误判成测试。

## Consequences

P4 由 85 条 1860 行降为 55 条 756 行，30 条测试重复归入 P6。负向验证：临时去掉该文件的 `#[cfg(test)]` 标记后，P4 回到 63 条 1239 行，确认分层确实由该判定驱动。

代价是判定依赖 `mod tests` 这一命名习惯；把内联测试模块命名为别的名字（如 `mod test_helpers`）会退回路径判定，需要人工识别。
