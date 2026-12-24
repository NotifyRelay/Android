/**
 * 文档站发布清单：页面来源、站点路由、侧边栏分组与导航标签的唯一声明处。
 *
 * 正文只存在于仓库 Docs/；本清单把每个页面映射到站点路由，并供投影器、
 * 侧边栏、导航与 llms.txt 共同读取。website/index.md 与 website/download.md
 * 是站点自有汇总页，不属于 Docs 文档集合。
 */

export type DocsSidebar = 'index' | 'engineering' | 'rules' | 'mechanisms' | 'modules' | 'reference';

export interface DocsPage {
  /** 仓库根为基准的 Markdown 源文件。 */
  source: string;
  /** 相对站点源码根的 VitePress 路由，含 .md 后缀。 */
  route: string;
  /** 侧边栏显示的标题。 */
  label: string;
  /** 所属侧边栏集合；站点汇总页为 null。 */
  sidebar: DocsSidebar | null;
  /** 侧边栏分组标题。 */
  section: string;
  /** 分组内排序，从 0 开始。 */
  order: number;
  /** 额外解析到该页面的仓库路径，例如目录链接。 */
  sourceAliases?: string[];
}

export interface DocsSection {
  /** 分组标题，与页面 section 一致。 */
  label: string;
  /** 初始折叠。 */
  collapsed?: boolean;
}

const sections: Record<DocsSidebar, DocsSection> = {
  index: { label: '文档索引' },
  engineering: { label: '工程' },
  rules: { label: '规则与测试' },
  mechanisms: { label: '机制' },
  modules: { label: '模块' },
  reference: { label: '参考' },
};

/** 侧边栏集合的固定展示顺序。 */
export const sidebarCollections: readonly DocsSidebar[] = [
  'index', 'engineering', 'rules', 'mechanisms', 'modules', 'reference',
];

export function sectionSpec(collection: DocsSidebar): DocsSection & { index: number } {
  return { ...sections[collection], index: sidebarCollections.indexOf(collection) };
}

function p(source: string, route: string, label: string, sidebar: DocsSidebar, order: number, sourceAliases?: string[]): DocsPage {
  return {
    source,
    route: `Docs/${route}.md`,
    label,
    sidebar,
    section: sections[sidebar].label,
    order,
    ...(sourceAliases === undefined ? {} : { sourceAliases }),
  };
}

/** Docs/ 下发布的全部文档页，顺序不承载语义。 */
export const docsPages: DocsPage[] = [
  p('Docs/README.md', 'index', '总览', 'index', 0, ['Docs']),

  p('Docs/工程/开发约定.md', '工程/开发约定', '开发约定', 'engineering', 0, ['Docs/工程']),
  p('Docs/工程/开发约定/UI与交互约定.md', '工程/开发约定/UI与交互约定', '开发约定 — UI 与交互', 'engineering', 1),
  p('Docs/工程/开发约定/模块API版本边界.md', '工程/开发约定/模块API版本边界', '开发约定 — 模块 API 版本边界', 'engineering', 2),
  p('Docs/工程/开发约定/Git工作流.md', '工程/开发约定/Git工作流', '开发约定 — Git 工作流', 'engineering', 3),
  p('Docs/工程/构建与验证.md', '工程/构建与验证', '构建与验证', 'engineering', 4),
  p('Docs/工程/构建与验证/构建环境与工作树.md', '工程/构建与验证/构建环境与工作树', '构建与验证 — 构建环境与工作树', 'engineering', 5),
  p('Docs/工程/构建与验证/构建产物与版本注入.md', '工程/构建与验证/构建产物与版本注入', '构建与验证 — 构建产物与版本注入', 'engineering', 6),
  p('Docs/工程/KMP与绑定.md', '工程/KMP与绑定', 'KMP 与 Rust 绑定', 'engineering', 7),

  p('Docs/规则/缺陷类别规则.md', '规则/缺陷类别规则', '缺陷类别规则', 'rules', 0, ['Docs/规则']),
  p('Docs/规则/测试策略.md', '规则/测试策略', '测试策略', 'rules', 1),

  p('Docs/机制/模块结构.md', '机制/模块结构', '模块结构', 'mechanisms', 0, ['Docs/机制']),
  p('Docs/机制/配对.md', '机制/配对', '配对', 'mechanisms', 1),
  p('Docs/机制/超级岛.md', '机制/超级岛', '超级岛', 'mechanisms', 2),
  p('Docs/机制/桌面端.md', '机制/桌面端', '桌面端', 'mechanisms', 3),
  p('Docs/机制/桌面端/窗口托盘与主题.md', '机制/桌面端/窗口托盘与主题', '桌面端 — 窗口、托盘与主题', 'mechanisms', 4),
  p('Docs/机制/桌面端/设备配对与电量.md', '机制/桌面端/设备配对与电量', '桌面端 — 设备配对与电量', 'mechanisms', 5),
  p('Docs/机制/桌面端/剪贴板同步.md', '机制/桌面端/剪贴板同步', '桌面端 — 剪贴板同步', 'mechanisms', 6),
  p('Docs/机制/桌面端/控制台编码与打包.md', '机制/桌面端/控制台编码与打包', '桌面端 — 控制台编码与打包', 'mechanisms', 7),
  p('Docs/机制/桌面端/叠加层与设置.md', '机制/桌面端/叠加层与设置', '桌面端 — 叠加层与设置', 'mechanisms', 8),
  p('Docs/机制/大屏适配.md', '机制/大屏适配', '大屏适配', 'mechanisms', 9),

  p('Docs/模块/README.md', '模块/README', '模块清单', 'modules', 0, ['Docs/模块']),
  p('Docs/模块/app.md', '模块/app', ':app', 'modules', 1),
  p('Docs/模块/base.md', '模块/base', ':base', 'modules', 2),
  p('Docs/模块/core.md', '模块/core', ':core', 'modules', 3),
  p('Docs/模块/core/目标与源集.md', '模块/core/目标与源集', ':core — 目标与源集', 'modules', 4),
  p('Docs/模块/core/门面与跨平台编排.md', '模块/core/门面与跨平台编排', ':core — 门面与跨平台编排', 'modules', 5),
  p('Docs/模块/core/去重存储.md', '模块/core/去重存储', ':core — 去重存储', 'modules', 6),
  p('Docs/模块/core/实时状态合并.md', '模块/core/实时状态合并', ':core — 实时状态合并', 'modules', 7),
  p('Docs/模块/core/锁与阻塞边界.md', '模块/core/锁与阻塞边界', ':core — 锁与阻塞边界', 'modules', 8),
  p('Docs/模块/core/剪贴板同步.md', '模块/core/剪贴板同步', ':core — 剪贴板同步', 'modules', 9),
  p('Docs/模块/core/文件传输.md', '模块/core/文件传输', ':core — 文件传输', 'modules', 10),
  p('Docs/模块/data.md', '模块/data', ':data', 'modules', 11),
  p('Docs/模块/desktop.md', '模块/desktop', ':desktop', 'modules', 12),
  p('Docs/模块/desktop/窗口与打包.md', '模块/desktop/窗口与打包', ':desktop — 窗口与打包', 'modules', 13),
  p('Docs/模块/desktop/叠加层.md', '模块/desktop/叠加层', ':desktop — 叠加层', 'modules', 14),
  p('Docs/模块/desktop/叠加层/布局与内容渲染.md', '模块/desktop/叠加层/布局与内容渲染', ':desktop — 叠加层：布局与内容渲染', 'modules', 15),
  p('Docs/模块/desktop/叠加层/矢量场景管道.md', '模块/desktop/叠加层/矢量场景管道', ':desktop — 叠加层：矢量场景管道', 'modules', 16),
  p('Docs/模块/desktop/叠加层/扩展点与开关口径.md', '模块/desktop/叠加层/扩展点与开关口径', ':desktop — 叠加层：扩展点与开关口径', 'modules', 17),
  p('Docs/模块/desktop/端口实现.md', '模块/desktop/端口实现', ':desktop — 端口实现', 'modules', 18),
  p('Docs/模块/desktop/共享目标.md', '模块/desktop/共享目标', '桌面端分发与共享目标', 'modules', 19),
  p('Docs/模块/desktop/共享目标/打包与分发.md', '模块/desktop/共享目标/打包与分发', '桌面端分发与共享目标 — 打包与分发', 'modules', 20),
  p('Docs/模块/desktop/共享目标/共享目标与拖放.md', '模块/desktop/共享目标/共享目标与拖放', '桌面端分发与共享目标 — 共享目标与拖放', 'modules', 21),
  p('Docs/模块/desktop/入口与数据层.md', '模块/desktop/入口与数据层', ':desktop — 入口与数据层', 'modules', 22),
  p('Docs/模块/desktop/设备与配对.md', '模块/desktop/设备与配对', ':desktop — 设备与配对', 'modules', 23),
  p('Docs/模块/domain.md', '模块/domain', ':domain', 'modules', 24),
  p('Docs/模块/overlay-api.md', '模块/overlay-api', ':overlay-api', 'modules', 25),
  p('Docs/模块/shared.md', '模块/shared', ':shared', 'modules', 26),
  p('Docs/模块/shared/玻璃分流层.md', '模块/shared/玻璃分流层', ':shared — 玻璃分流层', 'modules', 27),
  p('Docs/模块/superislandui.md', '模块/superislandui', ':superislandui', 'modules', 28),
  p('Docs/模块/checkupdata.md', '模块/checkupdata', ':checkupdata', 'modules', 29),
  p('Docs/模块/lsp.md', '模块/lsp', ':lsp（独立仓库）', 'modules', 30),

  p('Docs/参考/超级岛.md', '参考/超级岛', '小米澎湃OS 岛通知开发指南', 'reference', 0, ['Docs/参考']),
  p('Docs/参考/超级岛/模板库.md', '参考/超级岛/模板库', '小米超级岛通知模板库', 'reference', 1),
  p('Docs/参考/超级岛/实时更新通知.md', '参考/超级岛/实时更新通知', '实时更新通知', 'reference', 2),
  p('Docs/参考/大屏应用UX设计指南.md', '参考/大屏应用UX设计指南', '大屏应用UX设计指南', 'reference', 3),
];
/** website/ 下的站点自有汇总页，不属于 Docs 文档侧边栏，也不提供页面 Markdown 操作。 */
export const sitePages: DocsPage[] = [
  { source: 'website/index.md', route: 'index.md', label: '首页', sidebar: null, section: '首页', order: 0 },
  { source: 'website/download.md', route: 'download.md', label: '下载', sidebar: null, section: '首页', order: 1 },
];

/** 投影器发布的全部路由，站点汇总页在前。 */
export const allPages: DocsPage[] = [...sitePages, ...docsPages];

/** 某个侧边栏集合的全部页面，按声明顺序返回。 */
export function orderedPages(collection: DocsSidebar): DocsPage[] {
  return docsPages.filter((page) => page.sidebar === collection).sort((a, b) => a.order - b.order);
}

/** 清单路由转站点链接。 */
export function routeLink(route: string): string {
  return '/' + route.replace(/(?:index)?\.md$/, '');
}

/** 文档索引页的站点链接。 */
export function landingLink(collection: DocsSidebar): string {
  const first = orderedPages(collection)[0];
  if (first === undefined) throw new Error(`Sidebar collection "${collection}" publishes no page.`);
  return routeLink(first.route);
}

export interface LlmsTxtSite {
  title: string;
  description: string;
  base: string;
}

/** 站点文本与根 llms.txt 索引共用的站点标识。 */
export const siteIdentity: Omit<LlmsTxtSite, 'base'> = {
  title: 'NotifyRelay',
  description: '跨设备通知与状态同步：局域网内直连配对，双向同步通知、剪贴板、媒体与音频，数据不经公网服务器。',
};

/** 已发布页面的原始 Markdown 地址索引。 */
export function llmsTxt(site: LlmsTxtSite): string {
  const lines = [
    `# ${site.title}`,
    '',
    `> ${site.description}`,
    '',
    '页面 URL 去掉末尾斜杠再加 `.md` 即为该页原始 Markdown（根路径用 `/index.md`）；下方列表是各页精确地址。',
    '',
  ];
  for (const page of allPages) {
    if (page.route === 'index.md') continue;
    lines.push(`- [${page.label}](${site.base}${page.route})`);
  }
  return `${lines.join('\n')}\n`;
}
