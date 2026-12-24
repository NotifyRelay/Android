import { defineConfig } from "vitepress";

// 站点只提供框架与汇总页，正文全部来自仓库 Docs/。
// 构建前由 scripts/prepare-docs.mjs 把 Docs/ 与 website/ 汇总页装配到
// .vitepress/src/；配置只负责主题、导航与侧边栏，不承载正文。
const REPO = "https://github.com/NotifyRelay/Android";

export default defineConfig({
  title: "NotifyRelay",
  lang: "zh-CN",
  description: "跨设备通知与状态同步：局域网内直连配对，双向同步通知、剪贴板、媒体与音频，数据不经公网服务器。",
  base: "/Android/",
  cleanUrls: true,
  srcDir: ".vitepress/src",
  head: [
    ["meta", { name: "color-scheme", content: "light dark" }],
    ["link", { rel: "icon", type: "image/png", href: "/Android/logo.png" }],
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
  },
  themeConfig: {
    logo: "/logo.svg",
    siteTitle: "NotifyRelay",
    socialLinks: [{ icon: "github", link: REPO }],
    search: {
      provider: "local",
      options: {
        translations: {
          button: { buttonText: "搜索", buttonAriaLabel: "搜索" },
          modal: {
            noResultsText: "无法找到相关结果",
            resetButtonTitle: "清除查询条件",
            footer: { selectText: "选择", navigateText: "切换", closeText: "关闭" },
          },
        },
      },
    },
    docFooter: { prev: false, next: false },
    editLink: {
      pattern: ({ filePath }) => {
        const repo = "https://github.com/NotifyRelay/Android";
        const rel = filePath.replace(/^Docs\//, "");
        if (rel === "index.md") return repo + "/blob/main/Docs/README.md";
        return repo + "/blob/main/Docs/" + rel;
      },
      text: "在 GitHub 上编辑此页",
    },
    nav: [
      { text: "首页", link: "/" },
      { text: "下载", link: "/download" },
      { text: "文档", link: "/Docs/", activeMatch: "/Docs/" },
      {
        text: "仓库",
        items: [
          { text: "Android 端与桌面端", link: "https://github.com/NotifyRelay/Android" },
        ],
      },
    ],
    sidebar: [
      {
        text: "文档索引",
        items: [{ text: "总览", link: "/Docs/" }],
      },
      {
        text: "工程",
        items: [
          { text: "开发约定", link: "/Docs/工程/开发约定" },
          { text: "构建与验证", link: "/Docs/工程/构建与验证" },
          { text: "KMP 与 Rust 绑定", link: "/Docs/工程/KMP与绑定" },
        ],
      },
      {
        text: "规则与测试",
        items: [
          { text: "缺陷类别规则", link: "/Docs/规则/缺陷类别规则" },
          { text: "测试策略", link: "/Docs/规则/测试策略" },
        ],
      },
      {
        text: "机制",
        items: [
          { text: "模块结构", link: "/Docs/机制/模块结构" },
          { text: "配对", link: "/Docs/机制/配对" },
          { text: "超级岛", link: "/Docs/机制/超级岛" },
          { text: "桌面端", link: "/Docs/机制/桌面端" },
          { text: "大屏适配", link: "/Docs/机制/大屏适配" },
        ],
      },
      {
        text: "模块",
        items: [
          { text: "模块清单", link: "/Docs/模块/README" },
          { text: ":app", link: "/Docs/模块/app" },
          { text: ":base", link: "/Docs/模块/base" },
          { text: ":core", link: "/Docs/模块/core" },
          { text: ":data", link: "/Docs/模块/data" },
          { text: ":desktop", link: "/Docs/模块/desktop" },
          { text: ":domain", link: "/Docs/模块/domain" },
          { text: ":overlay-api", link: "/Docs/模块/overlay-api" },
          { text: ":shared", link: "/Docs/模块/shared" },
          { text: ":superislandui", link: "/Docs/模块/superislandui" },
          { text: ":checkupdata", link: "/Docs/模块/checkupdata" },
          { text: ":lsp（独立仓库）", link: "/Docs/模块/lsp" },
        ],
      },
      {
        text: "参考",
        items: [
          { text: "小米澎湃OS 岛通知开发指南", link: "/Docs/参考/超级岛" },
          { text: "小米超级岛通知模板库", link: "/Docs/参考/超级岛/模板库" },
          { text: "实时更新通知", link: "/Docs/参考/超级岛/实时更新通知" },
          { text: "大屏应用UX设计指南", link: "/Docs/参考/大屏应用UX设计指南" },
        ],
      },
    ],
  },
});
