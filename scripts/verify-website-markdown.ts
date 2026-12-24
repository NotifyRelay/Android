/**
 * 站点门禁：website/ 下只允许白名单内的受版本控制 Markdown。
 * 正文归 Docs/ 所有；站点目录只放配置、展示资源、发布清单与汇总页。
 */
import { execFileSync } from 'node:child_process'
import { repoRoot } from './doc-system.config.ts'

/** website/ 下允许出现的相对路径。 */
const ALLOWED = new Set(['website/AGENTS.md', 'website/index.md', 'website/download.md'])

const tracked = execFileSync('git', ['ls-files', '-z', 'website'], { cwd: repoRoot, encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 })
  .split('\0')
  .filter((path) => path.endsWith('.md'))

const violations = tracked.filter((path) => !ALLOWED.has(path))

if (violations.length > 0) {
  console.error('verify-website-markdown: website/ 下出现白名单外的 Markdown：')
  for (const path of violations) console.error('  ' + path)
  console.error('正文只写入 Docs/，并同步更新 website/docs.ts 发布清单。')
  process.exitCode = 1
} else {
  console.log('verify-website-markdown: ' + ALLOWED.size + ' allowed Markdown file(s) under website/.')
}
