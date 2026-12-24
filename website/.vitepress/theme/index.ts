/** NotifyRelay 文档站主题：中文化增强阅读、giscus 评论、页面 Markdown 操作、长表格筛选与图片查看器。 */
import {
  NolebaseEnhancedReadabilitiesMenu,
  NolebaseEnhancedReadabilitiesScreenMenu,
  InjectionKey as InjectionKeyEnhancedReadabilities,
} from "@nolebase/vitepress-plugin-enhanced-readabilities/client";
import "@nolebase/vitepress-plugin-enhanced-readabilities/client/style.css";
import giscusTalk from "vitepress-plugin-comment-with-giscus";
import {
  defineComponent, h, onBeforeUnmount, onMounted, watch,
} from "vue";
import { getScrollOffset, onContentUpdated, useData, useRoute, type Theme } from "vitepress";
import DefaultTheme from "vitepress/theme";
import type { ImageViewer } from "./image-viewer.ts";
import type { MediaViewer } from "./media-viewer.ts";
import { PageMarkdownActions } from "./page-markdown-actions.ts";
import { DocumentTables } from "./table-filter.ts";
import "./style/index.css";
import "./media-viewer.css";
import "./page-markdown-actions.css";
import "./table-filter.css";

const zhCN = {
  title: { title: "界面设置", titleAriaLabel: "界面设置菜单" },
  layoutSwitch: {
    title: "布局切换",
    titleAriaLabel: "布局切换菜单",
    titleHelpMessage: "切换不同的页面布局以获得最佳阅读体验",
    titleScreenNavWarningMessage: "在小屏幕上部分布局可能无法正确显示",
    optionFullWidth: "全宽",
    optionFullWidthAriaLabel: "切换为全宽布局",
    optionFullWidthHelpMessage: "内容区域与侧边栏最大宽度",
    optionSidebarWidthAdjustableOnly: "仅调整侧边栏",
    optionSidebarWidthAdjustableOnlyAriaLabel: "切换为仅可调整侧边栏宽度的布局",
    optionSidebarWidthAdjustableOnlyHelpMessage: "内容宽度固定，仅调整侧边栏",
    optionBothWidthAdjustable: "可调内容与侧边栏",
    optionBothWidthAdjustableAriaLabel: "切换为可调整内容和侧边栏的布局",
    optionBothWidthAdjustableHelpMessage: "自定义自由度最大",
    optionOriginalWidth: "原始布局",
    optionOriginalWidthAriaLabel: "恢复为原始布局",
    optionOriginalWidthHelpMessage: "使用默认页面布局设置",
    contentLayoutMaxWidth: {
      title: "内容最大宽度",
      titleAriaLabel: "设置内容最大宽度",
      titleHelpMessage: "调整主要内容区的最大宽度",
      titleScreenNavWarningMessage: "在小屏幕设备上可能无效",
      slider: "内容宽度滑块",
      sliderAriaLabel: "滑动调整内容最大宽度",
      sliderHelpMessage: "单位为 px",
    },
    pageLayoutMaxWidth: {
      title: "页面最大宽度",
      titleAriaLabel: "设置页面最大宽度",
      titleHelpMessage: "控制整个页面容器的最大宽度",
      titleScreenNavWarningMessage: "在小屏幕设备上可能无效",
      slider: "页面宽度滑块",
      sliderAriaLabel: "滑动调整页面最大宽度",
      sliderHelpMessage: "单位为 px",
    },
  },
  spotlight: {
    title: "聚焦模式",
    titleAriaLabel: "聚焦模式切换",
    titleHelpMessage: "开启后将高亮当前阅读区域",
    titleScreenNavWarningMessage: "小屏幕设备上可能无法正常显示",
    optionOn: "开启",
    optionOnAriaLabel: "开启聚焦模式",
    optionOnHelpMessage: "增强段落可读性",
    optionOff: "关闭",
    optionOffAriaLabel: "关闭聚焦模式",
    optionOffHelpMessage: "恢复正常显示",
    styles: {
      title: "聚焦样式",
      titleAriaLabel: "选择聚焦样式",
      titleHelpMessage: "设置聚焦时的显示方式",
      titleScreenNavWarningMessage: "某些样式在移动设备上可能无效",
      optionUnder: "底线高亮",
      optionUnderAriaLabel: "底部高亮样式",
      optionUnderHelpMessage: "在当前段落下方显示一条线",
      optionAside: "边栏高亮",
      optionAsideAriaLabel: "边栏高亮样式",
      optionAsideHelpMessage: "在页面边缘显示聚焦指示器",
    },
  },
};

export default {
  extends: DefaultTheme,
  Layout: defineComponent({
    name: "DocsLayout",
    setup() {
      const { lang, isDark, frontmatter, site, page } = useData();
      const route = useRoute();
      let images: ImageViewer | undefined;
      let media: MediaViewer | undefined;
      let tables: DocumentTables | undefined;
      let initialScroll: number | undefined;
      let disposed = false;

      /* giscus：仅文档页显示，站点汇总页通过 frontmatter.comment=false 关闭 */
      giscusTalk(
        {
          repo: "NotifyRelay/Android",
          repoId: "R_kgDOPKCEBw",
          category: "General-讨论",
          categoryId: "DIC_kwDOPKCEB84Cw4_l",
          mapping: "pathname",
          strict: "0",
          reactionsEnabled: "1",
          emitMetadata: "0",
          inputPosition: "top",
          lang: "zh-CN",
          homePageShowComment: false,
        },
        { frontmatter, route }
      );

      onMounted(async () => {
        tables = new DocumentTables(document, () => lang.value);
        const anchor = document.querySelector(":target");
        if (anchor) initialScroll = window.requestAnimationFrame(() => {
          initialScroll = undefined;
          if (!anchor.isConnected) return;
          const top = window.scrollY + anchor.getBoundingClientRect().top - getScrollOffset();
          window.scrollTo(0, top + parseFloat(window.getComputedStyle(anchor).paddingTop));
        });
        const [{ ImageViewer }, { MediaViewer }] = await Promise.all([
          import("./image-viewer.ts"), import("./media-viewer.ts"),
        ]);
        if (disposed) return;
        media = new MediaViewer(document, () => lang.value);
        images = new ImageViewer(document, () => lang.value, media);
      });
      onContentUpdated(() => { tables?.refresh(); });
      watch([() => route.path, () => lang.value, () => isDark.value], () => {
        images?.refresh();
      }, { flush: "post" });
      onBeforeUnmount(() => {
        disposed = true;
        if (initialScroll !== undefined) window.cancelAnimationFrame(initialScroll);
        tables?.dispose();
        tables = undefined;
        images?.dispose();
        media?.close();
      });

      return () => h(DefaultTheme.Layout, null, {
        "nav-bar-content-after": () => h(NolebaseEnhancedReadabilitiesMenu),
        "nav-screen-content-after": () => h(NolebaseEnhancedReadabilitiesScreenMenu),
        "doc-before": () => {
          const path: unknown = frontmatter.value.rawMarkdownPath;
          return !page.value.isNotFound && typeof path === "string"
            ? h(PageMarkdownActions, { key: `${route.path}:${lang.value}:${path}`, path: `${site.value.base}${(path.startsWith("/") ? path.slice(1) : path)}`, lang: lang.value })
            : null;
        },
      });
    },
  }),
  enhanceApp({ app }: { app: any }) {
    app.provide(InjectionKeyEnhancedReadabilities, { locales: { "zh-CN": zhCN, zh: zhCN } });
  },
} satisfies Theme;
