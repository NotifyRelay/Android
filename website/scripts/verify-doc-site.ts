/**
 * 构建后站点校验：解析输出 HTML 校验站内 fragment 目标存在，并确认每个
 * 发布路由的原始 Markdown 孪生与根 llms.txt 都已输出。
 *
 * 用法：tsx scripts/project-docs.ts（由构建入口自动运行）或单独
 * tsx scripts/verify-doc-site.ts。
 */
import { existsSync, globSync, readFileSync } from "node:fs";
import { resolve } from "node:path";
import { JSDOM } from "jsdom";
import { rawMarkdownFiles, compiledPages } from "./project-docs.ts";

const websiteRoot = resolve(import.meta.dirname, "..");
const defaultDist = resolve(websiteRoot, ".vitepress/dist");

interface BrokenFragment {
  source: string;
  href: string;
  target?: string;
  fragment: string;
}

interface BuiltPage {
  file: string;
  route: string;
  ids: Set<string>;
  document: Document;
}

function posixPath(path: string): string {
  return path.split("\\").join("/");
}

function routeFor(file: string): string {
  if (file === "index.html") return "/";
  if (file.endsWith("/index.html")) return "/" + file.slice(0, -"index.html".length);
  return "/" + file.slice(0, -".html".length);
}

function aliasesFor(page: BuiltPage): string[] {
  if (page.route === "/") return ["/", "/index", "/index.html"];
  if (page.route.endsWith("/")) {
    const stem = page.route.slice(0, -1);
    return [page.route, stem, stem + "/index", stem + "/index.html"];
  }
  return [page.route, page.route + ".html"];
}

function decodedFragment(hash: string): string {
  try {
    return decodeURIComponent(hash.slice(1));
  } catch {
    return hash.slice(1);
  }
}

export function inspectSiteFragments(distRoot: string): { checked: number; broken: BrokenFragment[] } {
  const files = globSync("**/*.html", { cwd: distRoot }).map(posixPath).sort();
  if (files.length === 0) throw new Error("verify-doc-site: no HTML files under " + distRoot);
  const pages: BuiltPage[] = files.map((file) => {
    const document = new JSDOM(readFileSync(resolve(distRoot, file), "utf8")).window.document;
    const ids = new Set<string>();
    for (const element of document.querySelectorAll<HTMLElement>("[id]")) ids.add(element.id);
    for (const element of document.querySelectorAll<HTMLAnchorElement>("a[name]")) {
      const name = element.getAttribute("name");
      if (name !== null) ids.add(name);
    }
    return { file, route: routeFor(file), ids, document };
  });
  const byRoute = new Map<string, BuiltPage>();
  for (const page of pages) {
    for (const alias of aliasesFor(page)) {
      const existing = byRoute.get(alias);
      if (existing !== undefined && existing !== page) {
        throw new Error(`verify-doc-site: built pages ${existing.file} and ${page.file} share route ${alias}`);
      }
      byRoute.set(alias, page);
    }
  }
  const origin = "https://notifyrelay.invalid";
  const broken: BrokenFragment[] = [];
  let checked = 0;
  for (const page of pages) {
    for (const anchor of page.document.querySelectorAll<HTMLAnchorElement>("a[href]")) {
      const href = anchor.getAttribute("href");
      if (href === null || !href.includes("#")) continue;
      let targetUrl: URL;
      try {
        targetUrl = new URL(href, origin + page.route);
      } catch {
        throw new Error(`verify-doc-site: ${page.file} has invalid fragment href ${JSON.stringify(href)}`);
      }
      if (targetUrl.origin !== origin || targetUrl.hash === "") continue;
      // 站点部署在 base 前缀下，链接路径带 /Android/；按页面路由去掉 base 后再匹配。
      const pathname = decodeURIComponent(targetUrl.pathname).replace(/^\/Android(?=\/|$)/, "") || "/";
      const fragment = decodedFragment(targetUrl.hash);
      if (fragment === "") continue;
      checked++;
      const target = byRoute.get(pathname);
      if (target === undefined || !target.ids.has(fragment)) {
        broken.push({ source: page.file, href, ...(target === undefined ? {} : { target: target.file }), fragment });
      }
    }
  }
  return { checked, broken };
}

function main(): number {
  const distRoot = process.argv[2] ? resolve(process.argv[2]) : defaultDist;
  const report = inspectSiteFragments(distRoot);
  const missing = missingSiteFiles(distRoot, rawMarkdownFiles(compiledPages));
  const failures: string[] = [];
  for (const item of report.broken) {
    failures.push(`${item.source}: ${item.href} -> ${item.target ?? "(missing route)"}#${item.fragment}`);
  }
  for (const file of missing) failures.push(`missing raw Markdown twin: ${file}`);
  if (!existsSync(resolve(distRoot, "llms.txt"))) failures.push("missing llms.txt");
  if (failures.length > 0) {
    console.error("verify-doc-site: " + failures.length + " failure(s)\n" + failures.map((line) => "  " + line).join("\n"));
    return 1;
  }
  console.log(`verify-doc-site: ${report.checked} fragment link(s) resolve; ${rawMarkdownFiles(compiledPages).length} raw Markdown file(s) and llms.txt present.`);
  return 0;
}

function missingSiteFiles(distRoot: string, expected: readonly string[]): string[] {
  return expected.filter((file) => !existsSync(resolve(distRoot, file)));
}

if (import.meta.url === `file:///${resolve(process.argv[1]).replaceAll("\\", "/")}`) {
  process.exitCode = main();
}
