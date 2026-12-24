/**
 * 把仓库 Docs/ 与 website/ 的汇总页装配成 VitePress 源目录。
 *
 * 站点正文的唯一来源是 Docs/；这里只复制文件并把指向 Docs 外部的相对链接
 * 改写为 GitHub 仓库地址，不修改仓库中的 Docs/ 原件。产物在
 * website/.vitepress/src/，每次运行前清空，属于派生物，不入库。
 */
import { cpSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from "node:fs";
import { dirname, join, relative, resolve, sep } from "node:path";

const websiteRoot = resolve(import.meta.dirname, "..");
const repoRoot = resolve(websiteRoot, "..");
const docsRoot = join(repoRoot, "Docs");
const stageRoot = join(websiteRoot, ".vitepress", "src");

const REPO = "https://github.com/NotifyRelay/Android";
const REPO_BLOB = REPO + "/blob/main";
const REPO_TREE = REPO + "/tree/main";

/**
 * 改写 Docs 内 Markdown 的相对链接。
 *
 * 指向 Docs 外文件的地址改为 GitHub 仓库地址；指向站内目录的链接解析为
 * 该目录在站点中的入口页；指向站内页面的 .md 后缀在 cleanUrls 下去掉，
 * 与 VitePress 路由保持一致；仅剩目录部分且解析到 Docs 自身的链接指向
 * 站点文档索引。
 */
function rewriteLinks(markdown, fileRel) {
  const fromDir = dirname(join(docsRoot, ...fileRel.split("/")));
  return markdown.replace(/\]\(([^)\s]+)\)/g, (whole, url) => {
    if (/^(https?:|mailto:|#|\/)/.test(url)) return whole;
    const hashIndex = url.indexOf("#");
    const fragment = hashIndex >= 0 ? url.slice(hashIndex) : "";
    let target = hashIndex >= 0 ? url.slice(0, hashIndex) : url;
    if (!target) return whole;
    let decoded;
    try {
      decoded = decodeURIComponent(target);
    } catch {
      decoded = target;
    }
    const absolute = resolve(fromDir, decoded);
    const rel = relative(docsRoot, absolute).split(sep).join("/");
    if (rel.startsWith("..")) {
      const repoRel = relative(repoRoot, absolute).split(sep).join("/");
      return "](" + REPO_BLOB + "/" + repoRel + fragment + ")";
    }
    if (rel === "" || rel === ".") {
      return "](" + toSiteUrl(join(docsRoot, "README.md"), docsRoot, fragment) + ")";
    }
    let existsFile = false;
    let existsDir = false;
    try {
      const st = statSync(absolute);
      existsFile = st.isFile();
      existsDir = st.isDirectory();
    } catch {}
    if (existsDir) {
      const entry = dirEntry(absolute, markdown, fileRel);
      if (!entry) return whole;
      return "](" + toSiteUrl(entry, docsRoot, fragment) + ")";
    }
    if (!existsFile) return whole;
    if (rel === "AGENTS.md") {
      return "](" + REPO_BLOB + "/Docs/AGENTS.md" + fragment + ")";
    }
    return "](" + toSiteUrl(absolute, docsRoot, fragment) + ")";
  });
}

/**
 * 目录在站点中的入口页。
 *
 * 站点里目录本身没有页面：优先 README.md / index.md，没有时取同一文档中
 * 随后首次链接到该目录的页面（概览章节列出的第一个条目），再否则取目录
 * 下按中文排序的第一篇，使概览中的目录链接落在站内页面而不是 GitHub。
 */
function dirEntry(dir, markdown, fileRel) {
  for (const candidate of ["README.md", "index.md"]) {
    const file = join(dir, candidate);
    if (existsSync(file)) return file;
  }
  const fromDir = dirname(join(docsRoot, ...fileRel.split("/")));
  const linkRe = /\]\(([^)\s#]+)/g;
  let match;
  while ((match = linkRe.exec(markdown))) {
    const raw = match[1];
    if (/^(https?:|mailto:|\/)/.test(raw)) continue;
    let decoded;
    try {
      decoded = decodeURIComponent(raw);
    } catch {
      decoded = raw;
    }
    const target = resolve(fromDir, decoded);
    const targetRel = relative(dir, target).split(sep).join("/");
    if (!targetRel || targetRel.startsWith("..") || !targetRel.endsWith(".md")) continue;
    try {
      if (statSync(target).isFile()) return target;
    } catch {}
  }
  const collator = new Intl.Collator("zh-Hans-CN");
  const pages = walk(dir).filter((file) => file.endsWith(".md")).sort(collator.compare);
  return pages[0] ?? null;
}

/** 把 Docs 内文件转换为以站点根为基准的地址；index/README 映射为所在目录。 */
function toSiteUrl(file, docsRoot, fragment) {
  let rel = relative(docsRoot, file).split(sep).join("/").replace(/\.md$/, "");
  // 仅 Docs/README.md 被装配为 Docs/index.md，其余 README 保持原名路由。
  if (rel === "README" || rel === "index") rel = "";
  return "/Docs/" + (rel ? rel + (fragment || "") : fragment);
}

function walk(dir) {
  const out = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = join(dir, entry.name);
    if (entry.isDirectory()) out.push(...walk(full));
    else out.push(full);
  }
  return out;
}

rmSync(stageRoot, { recursive: true, force: true });
mkdirSync(stageRoot, { recursive: true });

let pages = 0;
for (const file of walk(docsRoot)) {
  const rel = relative(docsRoot, file).split(sep).join("/");
  if (rel === "AGENTS.md") continue;
  const stagedRel = rel === "README.md" ? "index.md" : rel;
  const dest = join(stageRoot, "Docs", ...stagedRel.split("/"));
  mkdirSync(dirname(dest), { recursive: true });
  if (rel.endsWith(".md")) {
    const source = readFileSync(file, "utf8");
    writeFileSync(dest, rewriteLinks(source, rel), "utf8");
    pages++;
  } else {
    cpSync(file, dest);
  }
}

for (const page of ["index.md", "download.md"]) {
  const src = join(websiteRoot, page);
  if (!existsSync(src)) continue;
  writeFileSync(join(stageRoot, page), readFileSync(src, "utf8"), "utf8");
  pages++;
}

// 站点 logo 直接取自应用自身的原始素材，避免在 website/ 保留第二份副本。
const logoAssets = [
  ["shared/src/commonMain/composeResources/drawable/app_icon_tile.svg", "logo.svg"],
  ["app/src/main/ic_launcher-playstore.png", "logo.png"],
];
for (const [source, name] of logoAssets) {
  const from = join(repoRoot, ...source.split("/"));
  if (!existsSync(from)) throw new Error(`[prepare-docs] missing logo source: ${source}`);
  cpSync(from, join(stageRoot, "public", name));
}

const websitePublic = join(websiteRoot, ".vitepress", "public");
if (existsSync(websitePublic)) cpSync(websitePublic, join(stageRoot, "public"), { recursive: true });

console.log(`[prepare-docs] staged ${pages} pages into ${relative(websiteRoot, stageRoot)}`);
