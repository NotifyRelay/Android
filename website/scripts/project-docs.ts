/**
 * 构建期把发布清单里的 Docs/ 正文投影为 VitePress 可用的源目录。
 *
 * 生成目录 .vitepress/src/ 为一次性派生物：正文仍只在 Docs/，这里只做
 * 链接改写、frontmatter 注入与按引用拷贝图片，并同时为生产构建输出每个
 * 路由的原始 Markdown 孪生与根 llms.txt。
 */
import {
  copyFileSync, existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, realpathSync,
  rmSync, statSync, writeFileSync,
} from "node:fs";
import { basename, dirname, extname, join, posix, relative, resolve, sep } from "node:path";
import { fromMarkdown } from "mdast-util-from-markdown";
import { gfmFromMarkdown } from "mdast-util-gfm";
import { gfm } from "micromark-extension-gfm";
import { allPages, docsPages, llmsTxt, routeLink, siteIdentity, type DocsPage } from "../docs.ts";

const websiteRoot = resolve(import.meta.dirname, "..");
const repoRoot = resolve(websiteRoot, "..");
const docsRoot = join(repoRoot, "Docs");
const stageRoot = join(websiteRoot, ".vitepress", "src");
const generatedRoot = stageRoot;

const REPO = "https://github.com/NotifyRelay/Android";
const REPO_BLOB = REPO + "/blob/main";
const REPO_TREE = REPO + "/tree/main";

interface Replacement {
  start: number;
  end: number;
  value: string;
}

type RewritableNode = Extract<import("mdast").Nodes, { type: "link" | "image" | "definition" }>;

function repoPath(absPath: string): string {
  return relative(repoRoot, absPath).split(sep).join("/");
}

/** 读取 Markdown 源：去掉 UTF-8 BOM，并把 CRLF/CR 归一为 LF。 */
function normalizeMarkdownSource(markdown: string): string {
  return markdown.replace(/^\uFEFF/, "").replace(/\r\n?/g, "\n");
}

function readMarkdownSource(absPath: string): string {
  return normalizeMarkdownSource(readFileSync(absPath, "utf8"));
}

function decodePath(path: string): string {
  try {
    return decodeURIComponent(path);
  } catch {
    return path;
  }
}

function isExternalOrAbsolute(url: string): boolean {
  return url.startsWith("#")
    || url.startsWith("//")
    || url.startsWith("/")
    || /^[a-zA-Z][a-zA-Z0-9+.-]*:/.test(url);
}

function splitTarget(url: string): { path: string; suffix: string } {
  const boundary = url.search(/[?#]/);
  if (boundary === -1) return { path: url, suffix: "" };
  return { path: url.slice(0, boundary), suffix: url.slice(boundary) };
}

/** 目录入口页：README.md / index.md 优先；没有时取目录下按中文排序的第一篇。 */
function dirEntry(dir: string): string | null {
  for (const candidate of ["README.md", "index.md"]) {
    const file = join(dir, candidate);
    if (existsSync(file) && statSync(file).isFile()) return file;
  }
  const collator = new Intl.Collator("zh-Hans-CN");
  const pages = walk(dir).filter((file) => file.endsWith(".md")).sort(collator.compare);
  return pages[0] ?? null;
}

function walk(dir: string): string[] {
  const out: string[] = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = join(dir, entry.name);
    if (entry.isDirectory()) out.push(...walk(full));
    else out.push(full);
  }
  return out;
}

function markdownDestination(source: string, node: RewritableNode): { start: number; end: number } {
  const startOffset = node.position?.start.offset;
  const endOffset = node.position?.end.offset;
  if (startOffset === undefined || endOffset === undefined) {
    throw new Error(`projection: destination ${JSON.stringify(node.url)} has no source offsets`);
  }
  const raw = source.slice(startOffset, endOffset);
  const open = raw.indexOf("(");
  const close = raw.lastIndexOf(")");
  if (open === -1 || close === -1) throw new Error(`projection: cannot locate inline destination in ${JSON.stringify(raw)}`);
  let start = open + 1;
  while (start < close && /\s/.test(raw[start] ?? "")) start++;
  let end = close;
  while (end > start && /\s/.test(raw[end - 1] ?? "")) end--;
  return { start: startOffset + start, end: startOffset + end };
}

/**
 * 把 Docs 内页面路由解析为站点地址。
 *
 * 站点路由来自发布清单；指向 Docs 目录的链接解析为该目录在清单中的入口页；
 * 指向 Docs 外文件或目录的链接转为 GitHub 仓库地址；图片保持相对地址，由
 * VitePress 打包。只改目标地址，不重排 Markdown 原文。
 */
function rewriteMarkdown(markdown: string, page: DocsPage, placeImage?: (absPath: string) => string): string {
  const sourceAbs = join(repoRoot, page.source);
  const sourceDir = dirname(sourceAbs);
  const tree = fromMarkdown(markdown, { extensions: [gfm()], mdastExtensions: [gfmFromMarkdown()] });
  const replacements: Replacement[] = [];

  const toSiteUrl = (file: string, suffix: string): string => {
    const rel = relative(docsRoot, file).split(sep).join("/");
    // 清单中仅根 README 映射为 Docs/index，其余 README 保持原名路由。
    let route = rel === "README.md" ? "index" : rel.replace(/\.md$/, "");
    let url = route === "index" ? "/Docs/" : "/Docs/" + route;
    return url + suffix;
  };

  const rewrite = (node: RewritableNode): void => {
    if (isExternalOrAbsolute(node.url)) return;
    const { path, suffix } = splitTarget(node.url);
    if (path === "") return;
    const decoded = decodePath(path);
    const absolute = resolve(sourceDir, decoded);
    const rel = relative(docsRoot, absolute).split(sep).join("/");
    let next: string;
    if (rel.startsWith("..")) {
      const repoRel = relative(repoRoot, absolute).split(sep).join("/");
      const kind = existsSync(absolute) && lstatSync(absolute).isDirectory() ? "tree" : "blob";
      next = `${REPO}/${kind}/main/${repoRel}${suffix}`;
    } else if ((rel === "" || rel === ".") && node.type !== "image") {
      // 指向 Docs 根目录自身（.. 或 .）：落到站内文档索引，带锚点时指向索引页对应标题。
      next = "/Docs/" + suffix;
    } else {
      let target = absolute;
      let exists = false;
      try {
        exists = existsSync(target);
      } catch {}
      if (!exists) {
        // 链接目标是 Docs 内但源文件缺失时保留原文，由 VitePress 死链检查报告。
        return;
      }
      if (statSync(target).isDirectory()) {
        const entry = dirEntry(target);
        if (entry === null) return;
        target = entry;
      }
      if (node.type === "image") {
        if (placeImage !== undefined) {
          const real = publishableImage(target);
          if (real === undefined) return;
          next = placeImage(real) + suffix;
        } else {
          next = node.url;
        }
      } else if (repoPath(target) === "Docs/AGENTS.md") {
        next = `${REPO_BLOB}/Docs/AGENTS.md${suffix}`;
      } else if (target.endsWith(".md")) {
        next = toSiteUrl(target, suffix);
      } else {
        next = node.url;
      }
    }
    if (next === node.url) return;
    const destination = markdownDestination(markdown, node);
    replacements.push({ start: destination.start, end: destination.end, value: next });
  };

  const visit = (node: import("mdast").Nodes): void => {
    if ((node.type === "link" || node.type === "image" || node.type === "definition") && "url" in node) {
      rewrite(node as RewritableNode);
    }
    if ("children" in node) {
      for (const child of node.children) visit(child);
    }
  };
  visit(tree);

  let projected = markdown;
  for (const replacement of replacements.sort((a, b) => b.start - a.start)) {
    projected = projected.slice(0, replacement.start) + replacement.value + projected.slice(replacement.end);
  }
  return projected;
}

/** 只允许仓库内真实路径的普通文件作为可发布图片。 */
function publishableImage(absPath: string): string | undefined {
  try {
    const real = realpathSync(absPath);
    const inside = real === repoRoot || real.startsWith(`${repoRoot}${sep}`);
    return inside && statSync(real).isFile() ? real : undefined;
  } catch {
    return undefined;
  }
}

/** 为页面写入投影拥有的 frontmatter 字段。 */
function addProjectionFrontmatter(markdown: string, page: DocsPage): string {
  const normalized = normalizeMarkdownSource(markdown);
  const fields = [
    `editSource: ${JSON.stringify(page.source)}`,
    `rawMarkdownPath: ${JSON.stringify("/" + page.route.replace(/(?:index)?\.md$/, ""))}`,
  ].join("\n");
  if (normalized.startsWith("---\n")) return normalized.replace("---\n", `---\n${fields}\n`);
  return `---\n${fields}\n---\n\n${normalized}`;
}

/** 去掉 YAML frontmatter，原始 Markdown 孪生只保留正文。 */
export function withoutFrontmatter(markdown: string): string {
  const normalized = normalizeMarkdownSource(markdown);
  if (!normalized.startsWith("---\n")) return normalized;
  const closing = normalized.indexOf("\n---\n", 4);
  if (closing === -1) throw new Error("projection: unclosed YAML frontmatter");
  return normalized.slice(closing + "\n---\n".length).replace(/^\n+/, "");
}

/** 原始 Markdown 孪生携带 UTF-8 BOM，静态托管未声明 charset 时浏览器仍按 UTF-8 解码。 */
export function rawMarkdownPageContent(markdown: string): string {
  return withoutFrontmatter(markdown);
}

function rawProjected(page: DocsPage): string {
  const source = readMarkdownSource(join(repoRoot, page.source));
  // 站点汇总首页是 VitePress home 布局，原始 Markdown 只保留正文而不重复 hero 配置。
  if (page.source === "website/index.md") return source;
  return rewriteMarkdown(source, page, (absPath) => `./${encodeURI(basename(absPath))}`);
}

function claim(claimed: Map<string, string>, target: string, sourceAbs: string): void {
  const holder = claimed.get(target);
  if (holder !== undefined && holder !== sourceAbs) {
    throw new Error(`projection: ${repoPath(sourceAbs)} and ${repoPath(holder)} both claim ${target}`);
  }
  if (holder === undefined && existsSync(target)) {
    throw new Error(`projection: ${repoPath(sourceAbs)} would overwrite existing build file ${target}`);
  }
  claimed.set(target, sourceAbs);
}

function projectPagesInto(
  targetRoot: string,
  pageContent: (markdown: string, page: DocsPage) => string,
  entries: DocsPage[] = allPages,
  options: { images?: boolean } = {},
): void {
  const claimed = new Map<string, string>();
  const routes = new Set<string>();
  for (const page of entries) {
    if (routes.has(page.route)) throw new Error(`projection: duplicate route ${JSON.stringify(page.route)}`);
    routes.add(page.route);
    const sourceAbs = join(repoRoot, page.source);
    if (!existsSync(sourceAbs) || !lstatSync(sourceAbs).isFile()) {
      throw new Error(`projection: source ${JSON.stringify(page.source)} does not exist or is not a file`);
    }
    const output = resolve(targetRoot, page.route);
    claim(claimed, output, sourceAbs);
    mkdirSync(dirname(output), { recursive: true });
    const markdown = readMarkdownSource(sourceAbs);
    const projected = rewriteMarkdown(markdown, page, (absPath) => {
      if (options.images === false) return `./${encodeURI(basename(absPath))}`;
      const target = resolve(dirname(output), basename(absPath));
      claim(claimed, target, absPath);
      copyFileSync(absPath, target);
      return `./${encodeURI(basename(absPath))}`;
    });
    writeFileSync(output, pageContent(projected, page), "utf8");
  }
}

/** 清空并重建 VitePress 源目录。 */
export function projectDocs(): void {
  rmSync(generatedRoot, { recursive: true, force: true });
  mkdirSync(generatedRoot, { recursive: true });
  projectPagesInto(generatedRoot, (markdown, page) =>
    addProjectionFrontmatter(page.sidebar === null && page.source.startsWith("website/") ? markdown : markdown, page));

  // 站点 logo 直接取自仓库原始图标，不保留第二份。
  const logoAssets: [string, string][] = [
    ["shared/src/commonMain/composeResources/drawable/app_icon_tile.svg", "logo.svg"],
    ["app/src/main/ic_launcher-playstore.png", "logo.png"],
  ];
  for (const [source, name] of logoAssets) {
    const from = join(repoRoot, ...source.split("/"));
    if (!existsSync(from)) throw new Error(`projection: missing logo source ${source}`);
    mkdirSync(join(generatedRoot, "public"), { recursive: true });
    copyFileSync(from, join(generatedRoot, "public", name));
  }
  const websitePublic = join(websiteRoot, ".vitepress", "public");
  if (existsSync(websitePublic)) {
    mkdirSync(join(generatedRoot, "public"), { recursive: true });
    cpDir(websitePublic, join(generatedRoot, "public"));
  }
}

function cpDir(from: string, to: string): void {
  for (const entry of readdirSync(from, { withFileTypes: true })) {
    const src = join(from, entry.name);
    const dest = join(to, entry.name);
    if (entry.isDirectory()) {
      mkdirSync(dest, { recursive: true });
      cpDir(src, dest);
    } else {
      mkdirSync(dirname(dest), { recursive: true });
      copyFileSync(src, dest);
    }
  }
}

/** raw Markdown 孪生文件：每个路由，加上 index 路由去掉 /index.md 的别名。 */
export function rawMarkdownFiles(pages: DocsPage[] = allPages): string[] {
  const aliases = pages.flatMap((page) => {
    const match = /^(.+)\/index\.md$/.exec(page.route);
    return match?.[1] === undefined ? [] : [`${match[1]}.md`];
  });
  return [...pages.map((page) => page.route), ...aliases];
}

/** 把每个路由的原始 Markdown 孪生输出到构建产物根目录。 */
export function emitRawMarkdownPages(outDir: string, pages: DocsPage[] = allPages): void {
  const aliases: DocsPage[] = pages.flatMap((page) => {
    const match = /^(.+)\/index\.md$/.exec(page.route);
    return match?.[1] === undefined ? [] : [{ ...page, route: `${match[1]}.md`, sourceAliases: undefined }];
  });
  const entries = [...pages, ...aliases];
  const emitted = entries.map((page) => {
    const source = readMarkdownSource(join(repoRoot, page.source));
    const content = page.source === "website/index.md"
      ? source
      : rawMarkdownPageContent(rewriteMarkdown(source, page, (absPath) => `./${encodeURI(basename(absPath))}`));
    return { page, content };
  });
  for (const entry of emitted) {
    const out = resolve(outDir, entry.page.route);
    mkdirSync(dirname(out), { recursive: true });
    writeFileSync(out, '\uFEFF' + entry.content, "utf8");
  }
}

/** 单个路由的原始 Markdown，开发中间件按需读取。 */
export function rawMarkdownRoute(route: string, pages: DocsPage[] = allPages): string | undefined {
  const page = pages.find((candidate) => candidate.route === route);
  if (page === undefined) return undefined;
  return '﻿' + rawMarkdownPageContent(rawProjected(page));
}

export const compiledPages: DocsPage[] = allPages;
export { llmsTxt, siteIdentity, docsPages, routeLink, REPO };
