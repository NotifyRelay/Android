/**
 * 把仓库的 git hooks 指向 `.githooks/`。
 *
 * hook 脚本随仓库提交，靠 `core.hooksPath` 生效；`pnpm install` 的 prepare 阶段调用本脚本，
 * 因此克隆后无需额外步骤。已配置成其它值时保留原值：该值可能指向其它工具的钩子目录，
 * 覆盖会让那些钩子静默失效。
 *
 * @returns 无。
 */

import { execFileSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = dirname(dirname(fileURLToPath(import.meta.url)))
const hooksDir = join(root, '.githooks')

if (!existsSync(hooksDir)) {
  console.error(`install-hooks: 未找到 hooks 目录：${hooksDir}`)
  process.exit(1)
}

try {
  execFileSync('git', ['rev-parse', '--git-dir'], { cwd: root, stdio: 'ignore' })
} catch {
  // 不在 git 仓库里（例如从模板复制但未初始化）：静默跳过。
  process.exit(0)
}

const current = (() => {
  try {
    return execFileSync('git', ['config', '--get', 'core.hooksPath'], { cwd: root, encoding: 'utf8' }).trim()
  } catch {
    return ''
  }
})()

if (current === '.githooks') {
  console.log('install-hooks: git hooks 已指向 .githooks')
  process.exit(0)
}

if (current !== '') {
  console.warn(`install-hooks: core.hooksPath 已配置为 ${current}，保留原值，未安装仓库钩子`)
  process.exit(0)
}

execFileSync('git', ['config', 'core.hooksPath', '.githooks'], { cwd: root, stdio: 'inherit' })
console.log('install-hooks: 已把 core.hooksPath 设为 .githooks')
