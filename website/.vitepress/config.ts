/** NotifyRelay 文档站配置：从发布清单派生侧边栏与导航，正文全部来自 Docs/。 */
import { writeFileSync } from "node:fs";
import { resolve } from "node:path";
import { defineConfig, type DefaultTheme, type PageData, type SiteConfig } from "vitepress";
import type { ViteDevServer } from "vite";
import {
  allPages, llmsTxt, orderedPages, routeLink, sidebarCollections,
  siteIdentity, type DocsSidebar,
} from "../docs.ts";
import { emitRawMarkdownPages, projectDocs, rawMarkdownRoute } from "../scripts/project-docs.ts";

const base = process.env.DOCS_BASE ?? "/Android/";
const REPO = "https://github.com/NotifyRelay/Android";

projectDocs();

function sidebar(collection: DocsSidebar): DefaultTheme.SidebarItem[] {
  return orderedPages(collection).map((page) => ({
    text: page.label,
    link: routeLink(page.route),
  }));
}

const sidebarByCollection: Record<DocsSidebar, DefaultTheme.SidebarItem[]> = Object.fromEntries(
  sidebarCollections.map((collection) => [collection, sidebar(collection)])
) as Record<DocsSidebar, DefaultTheme.SidebarItem[]>;

function watchCanonicalDocs(server: ViteDevServer): void {
  const sources = allPages.map((page) => resolve(import.meta.dirname, "../..", page.source));
  server.watcher.add(sources);
  server.watcher.on("change", (changed) => {
    if (sources.includes(changed)) projectDocs();
  });
}

function serveRawMarkdown(server: ViteDevServer): void {
  server.middlewares.use((req, res, next) => {
    if (req.url === undefined || (req.method !== "GET" && req.method !== "HEAD")) {
      next();
      return;
    }
    let url: URL;
    try {
      url = new URL(req.url, "http://docs.local");
    } catch {
      next();
      return;
    }
    if (!url.pathname.startsWith(base)) {
      next();
      return;
    }
    const path = url.pathname.slice(base.length);
    const explicit = path.endsWith(".md") && url.searchParams.get("dsh-raw") === "1";
    const destination = req.headers["sec-fetch-dest"];
    if (destination !== undefined && destination !== "document" && !(destination === "empty" && explicit)) {
      next();
      return;
    }
    let decodedPath;
    try {
      decodedPath = decodeURIComponent(path);
    } catch {
      decodedPath = path;
    }
    const content = decodedPath === "llms.txt" ? llmsTxt({ base, ...siteIdentity }) : decodedPath.endsWith(".md") ? rawMarkdownRoute(decodedPath) : undefined;
    if (content === undefined) {
      if (!explicit) {
        next();
        return;
      }
      res.statusCode = 404;
      res.end();
      return;
    }
    res.setHeader("Content-Type", `${path === "llms.txt" ? "text/plain" : "text/markdown"}; charset=utf-8`);
    res.end(req.method === "HEAD" ? undefined : content);
  });
}

export default defineConfig({
  title: siteIdentity.title,
  description: siteIdentity.description,
  lang: "zh-CN",
  base,
  cleanUrls: true,
  srcDir: ".vitepress/src",
  head: [
    ["meta", { name: "color-scheme", content: "light dark" }],
    ["link", { rel: "icon", type: "image/png", href: `${base}logo.png` }],
    ["link", { rel: "preconnect", href: "https://cdn-font.hyperos.mi.com" }],
    ["link", { rel: "stylesheet", href: "https://cdn-font.hyperos.mi.com/font/css?family=MiSans_VF:VF:Chinese_Simplify,Latin&display=swap" }],
  ],
  markdown: {
    image: { lazyLoading: true },
  },
  vite: {
    optimizeDeps: {
      exclude: [
        "@nolebase/vitepress-plugin-enhanced-readabilities/client",
        "vitepress",
        "@nolebase/ui",
      ],
    },
    ssr: {
      noExternal: [
        "@nolebase/vitepress-plugin-enhanced-readabilities",
        "@nolebase/ui",
      ],
    },
    plugins: [
      {
        name: "notifyrelay-doc-projector",
        configureServer(server) {
          watchCanonicalDocs(server);
          serveRawMarkdown(server);
        },
      },
    ],
  },
  themeConfig: {
    logo: "/logo.svg",
    siteTitle: siteIdentity.title,
    socialLinks: [{ icon: "github", link: REPO }],
    search: {
      provider: "local",
      options: {
        translations: {
          button: { buttonText: "搜索文档", buttonAriaLabel: "搜索文档" },
          modal: {
            displayDetails: "显示详细列表",
            resetButtonTitle: "清除搜索",
            backButtonTitle: "关闭搜索",
            noResultsText: "未找到相关结果",
            footer: {
              selectText: "选择",
              selectKeyAriaLabel: "回车键",
              navigateText: "切换",
              navigateUpKeyAriaLabel: "上方向键",
              navigateDownKeyAriaLabel: "下方向键",
              closeText: "关闭",
              closeKeyAriaLabel: "Esc 键",
            },
          },
        },
      },
    },
    outline: { label: "本页目录", level: [2, 3] },
    docFooter: { prev: "上一篇", next: "下一篇" },
    darkModeSwitchLabel: "外观",
    lightModeSwitchTitle: "切换到浅色主题",
    darkModeSwitchTitle: "切换到深色主题",
    sidebarMenuLabel: "菜单",
    returnToTopLabel: "返回顶部",
    langMenuLabel: "切换语言",
    skipToContentLabel: "跳至内容",
    notFound: {
      title: "页面不存在",
      quote: "这里没有你要找的页面。",
      linkLabel: "返回文档索引",
      linkText: "返回文档索引",
    },
    editLink: {
      pattern: ({ frontmatter }: PageData) => {
        const data: unknown = frontmatter;
        const editSource: unknown = typeof data === "object" && data !== null ? Reflect.get(data, "editSource") : undefined;
        if (typeof editSource !== "string") {
          return "https://github.com/NotifyRelay/Android/blob/main/website/index.md";
        }
        return "https://github.com/NotifyRelay/Android/blob/main/" + editSource;
      },
      text: "在 GitHub 上编辑此页",
    },
    nav: [
      { text: "首页", link: "/" },
      { text: "下载", link: "/download" },
      { text: "文档", link: "/Docs/", activeMatch: "/Docs/" },
      { text: "仓库", items: [{ text: "Android 端与桌面端", link: REPO }] },
    ],
    sidebar: sidebarByCollection,
  },
  buildEnd(siteConfig: SiteConfig) {
    emitRawMarkdownPages(siteConfig.outDir);
    writeFileSync(resolve(siteConfig.outDir, "llms.txt"), llmsTxt({ base, ...siteIdentity }), "utf8");
  },
});

