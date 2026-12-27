# 第三方作品与许可证

NotifyRelay 自有源码自当前版本起以 GNU Affero General Public License v3.0 only（`AGPL-3.0-only`）发布；此前发布的版本继续按 MIT License 分发。第三方作品不因被本仓库引用或分发而改变其原有许可证。

## MiPlay 音频子模块

`core/notify-relay-core/third_party/MiPlayOut`（仓库 [MiPlayOut](https://github.com/xzy-nine-common/MiPlayOut)）按 `GPL-3.0-only` 分发，许可证见该子模块的 `LICENSE`。

`core/notify-relay-core/third_party/MiPlayOn`（仓库 [MiPlayOn](https://github.com/xzy-nine-common/MiPlayOn)）原创源码按 `AGPL-3.0-only` 分发，许可证见该子模块的 `LICENSE`，其第三方声明见 `THIRD_PARTY_NOTICES.md`。

NotifyRelay 的 AGPL-3.0-only 自有源码与 GPL-3.0-only 的 MiPlayOut 按 AGPLv3 第 13 条与 GPLv3 的兼容组合分发；两个 MiPlay 子模块的源码文件保留各自许可证。

## Rust 依赖

`rusty_aac` 2.3.1 按 Apache-2.0 分发，用于 MiPlay 发送侧 AAC-LC 编码。其余 Rust 依赖的许可证以 `core/notify-relay-core/Cargo.lock` 与各 crate 元数据为准。

## 仓库子模块

`scrcpy`、`desktop/winbridge`、`desktop/device-battery-lib` 与 `checkupdata` 各自保留仓库内的许可证和第三方声明。

## @deepseek-ai/dsh-client-ui-primitives

取自 `packages/client/ui-primitives` 的文件类型图标与分类表，用于 `shared/src/commonMain/composeResources/drawable/file_type_*.xml`、`shared/src/commonMain/kotlin/notifyrelay/shared/ui/common/FileTypeTables.kt` 与 `FileTypeGlyphData.kt`：文件为 `src/code-file-icon-artwork.ts`、`src/code-file-types.ts`、`src/FileTypeIcon.tsx` 的机械移植（含 SVG → Android VectorDrawable 的等价换算）。

MIT License

Copyright (c) 2026 DeepSeek

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
