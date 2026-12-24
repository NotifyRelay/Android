/** 生产文档站构建：安全清理输出目录，构建后输出 raw Markdown 孪生与 llms.txt。 */
import { lstatSync, realpathSync, rmSync, unlinkSync, writeFileSync } from "node:fs";
import { dirname, isAbsolute, relative, resolve, sep } from "node:path";
import { pathToFileURL } from "node:url";
import { build } from "vitepress";
import { emitRawMarkdownPages, llmsTxt, projectDocs, siteIdentity } from "./scripts/project-docs.ts";

const websiteRoot = resolve(import.meta.dirname);
type DocSiteBuildOptions = NonNullable<Parameters<typeof build>[1]>;

function escapesRoot(root: string, candidate: string): boolean {
  const child = relative(root, candidate);
  return child === ".." || child.startsWith(`..${sep}`) || isAbsolute(child);
}

function nearestExistingAncestor(path: string): string {
  let ancestor = path;
  for (;;) {
    if (lstatSync(ancestor, { throwIfNoEntry: false }) !== undefined) return ancestor;
    const parent = dirname(ancestor);
    if (parent === ancestor) throw new Error(`build: no existing ancestor for ${JSON.stringify(path)}`);
    ancestor = parent;
  }
}

/** 删除站点自己的输出目录；拒绝越出站点根或指向链接的目标。 */
export function cleanDocSiteOutput(siteRoot: string, outDir: string): void {
  const root = resolve(siteRoot);
  const output = resolve(outDir);
  const child = relative(root, output);
  if (child === "" || escapesRoot(root, output)) {
    throw new Error(`build: output directory ${JSON.stringify(output)} must be a child of site root ${JSON.stringify(root)}`);
  }
  const realRoot = realpathSync(root);
  const realParent = realpathSync(nearestExistingAncestor(dirname(output)));
  if (escapesRoot(realRoot, realParent)) {
    throw new Error(`build: output directory ${JSON.stringify(output)} must resolve inside site root ${JSON.stringify(realRoot)}`);
  }
  const outputStats = lstatSync(output, { throwIfNoEntry: false });
  if (outputStats === undefined) return;
  if (outputStats.isSymbolicLink()) {
    unlinkSync(output);
    return;
  }
  if (!outputStats.isDirectory()) {
    throw new Error(`build: output path ${JSON.stringify(output)} is not a directory`);
  }
  rmSync(output, { recursive: true, force: true });
}

/**
 * 生成 VitePress 构建选项：配置解析后清理输出目录，构建完成后写入原始
 * Markdown 孪生与根 llms.txt。
 */
export function docSiteBuildOptions(siteRoot: string, base: string): DocSiteBuildOptions {
  const root = resolve(siteRoot);
  return {
    onAfterConfigResolve(siteConfig) {
      cleanDocSiteOutput(root, siteConfig.outDir);
    },
    buildEnd(siteConfig) {
      emitRawMarkdownPages(siteConfig.outDir);
      writeFileSync(resolve(siteConfig.outDir, "llms.txt"), llmsTxt({ base, ...siteIdentity }), "utf8");
    },
  } as DocSiteBuildOptions;
}

async function buildDocSite(siteRoot: string, base: string): Promise<void> {
  projectDocs();
  await build(siteRoot, docSiteBuildOptions(siteRoot, base));
}

const invokedPath = process.argv[1];
if (invokedPath !== undefined && import.meta.url === pathToFileURL(resolve(invokedPath)).href) {
  const base = process.env.DOCS_BASE ?? "/Android/";
  await buildDocSite(websiteRoot, base);
}
