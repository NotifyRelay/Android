/**
 * 拒绝 `feature/` 包名与包内内容不一致：入口包只装平台接线，特性逻辑落在特性子包。
 *
 * 规则正家：Docs/开发约定.md。
 *
 * @module scripts/verify-package-layering
 */

import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { basename, join, relative } from 'node:path'
import { gateHint } from './gate-hint.ts'
import { repoRoot } from './doc-system.config.ts'

/** 一条包结构违规。 */
interface Violation {
  /** 相对仓库的路径。 */
  readonly path: string
  /** 违规原因。 */
  readonly reason: string
}

/**
 * 一只受约束的入口包：包内只允许出现端口接线与组装入口。
 *
 * `entryPattern` 匹配允许留在该包中的文件名；其余文件必须下沉到特性子包。
 */
interface EntryPackage {
  /** 相对仓库的包目录（斜杠形式）。 */
  readonly dir: string
  /** 允许留在入口包内的文件名正则。 */
  readonly entryPattern: RegExp
}

/** 受约束的入口包清单。 */
const ENTRY_PACKAGES: readonly EntryPackage[] = [
  { dir: 'app/src/main/java/com/xzyht/notifyrelay/port', entryPattern: /^(Android|Provide)/ },
]

/**
 * 列出目录下的全部 Kotlin 文件，递归、跳过子目录之外无内容的情况。
 *
 * @param absDir - 待遍历的绝对目录。
 * @returns 相对仓库的斜杠路径数组。
 */
function kotlinFiles(absDir: string): string[] {
  const out: string[] = []
  if (!existsSync(absDir)) return out
  for (const entry of readdirSync(absDir, { withFileTypes: true })) {
    const abs = join(absDir, entry.name)
    if (entry.isDirectory()) {
      out.push(...kotlinFiles(abs))
      continue
    }
    if (entry.isFile() && entry.name.endsWith('.kt')) out.push(relative(repoRoot, abs).split('\\').join('/'))
  }
  return out
}

/** 检查入口包内是否混入非接线文件。 */
function checkEntryPackages(): Violation[] {
  const out: Violation[] = []
  for (const rule of ENTRY_PACKAGES) {
    for (const path of kotlinFiles(join(repoRoot, rule.dir))) {
      const name = basename(path)
      if (rule.entryPattern.test(name)) continue
      out.push({
        path,
        reason: `${rule.dir} 只放端口接线与组装入口，${name} 属于特性逻辑`,
      })
    }
  }
  return out
}

/** 检查包目录与包声明是否一致。 */
function checkPackageDeclarations(): Violation[] {
  const out: Violation[] = []
  const roots = ['app/src/main/java', 'base/src', 'data/src', 'domain/src', 'shared/src', 'superislandui/src']
  for (const root of roots) {
    const absRoot = join(repoRoot, root)
    const files = kotlinFiles(absRoot)
    for (const path of files) {
      const source = readFileSync(join(repoRoot, path), 'utf8')
      const match = /^package\s+([\w.]+)/m.exec(source)
      if (match === null) continue
      const declared = match[1].split('.').join('/')
      const dir = path.slice(0, path.lastIndexOf('/'))
      if (dir.endsWith(declared)) continue
      out.push({ path, reason: `包声明 ${match[1]} 与目录不符` })
    }
  }
  return out
}

const violations = [...checkEntryPackages(), ...checkPackageDeclarations()]

if (violations.length === 0) {
  console.log('verify-package-layering: 包结构与包声明一致。')
  process.exit(0)
}

console.error('verify-package-layering: 包结构违规：')
for (const v of violations) console.error(`  ${v.path}  ${v.reason}`)
console.error(gateHint('verify-package-layering'))
process.exit(1)
