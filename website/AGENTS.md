# AGENTS.md — 文档站

本目录拥有 VitePress 配置、展示资源、发布清单与站点门禁。文档正文的唯一归属是仓库根 [Docs/](../Docs/README.md)，这里不保留正文副本。

## 目录职责

| 路径 | 职责 |
|---|---|
| [docs.ts](docs.ts) | 发布清单：页面来源、站点路由、侧边栏分组、导航标签与 llms.txt 索引 |
| [build.ts](build.ts) | 生产构建入口：安全清理输出、调用投影器、写入原始 Markdown 孪生与 llms.txt |
| [scripts/project-docs.ts](scripts/project-docs.ts) | 构建期投影：AST 改写链接、注入 editSource 与 rawMarkdownPath、按引用拷贝图片 |
| [scripts/verify-doc-site.ts](scripts/verify-doc-site.ts) | 构建后校验：HTML fragment 目标、原始 Markdown 孪生与 llms.txt |
| [.vitepress/theme/](.vitepress/theme/index.ts) | 主题扩展：中文化阅读增强、giscus、长表格筛选、图片查看器、页面 Markdown 操作 |
| [.vitepress/config.ts](.vitepress/config.ts) | VitePress 配置：从发布清单派生侧边栏与导航、dev 原始 Markdown 中间件 |

## 约束

- 正文只写入 `Docs/`；新增或重命名文档时同步更新 [docs.ts](docs.ts) 的清单，侧边栏、导航、原始 Markdown 与 llms.txt 都从清单派生。
- `website/` 下只允许白名单内的受版本控制 Markdown：`AGENTS.md`、`index.md`、`download.md`；其余 Markdown 由站点门禁拒绝。
- `.vitepress/src/`、`.vitepress/dist/`、`.vitepress/cache/` 为派生物，不编辑、不入库。
- 站点产物须通过 `pnpm run docs:verify`；`docs:build` 完成后运行该校验。
- 编辑链接由投影写入的 `editSource` frontmatter 决定，不根据路由字符串推导。
- 页面 Markdown 操作只注入 `Docs/` 页面；`website/index.md` 与 `website/download.md` 没有 Docs 源，不提供该操作。
