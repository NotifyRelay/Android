import { readFileSync } from 'node:fs'
import { relative } from 'node:path'
import { scanClones, isSubmodulePath } from './scripts/duplication-report.ts'
const root = process.cwd()
const cache = new Map<string, string>()
const text = (p: string) => { const h = cache.get(p); if (h !== undefined) return h; const v = readFileSync(p,'utf8'); cache.set(p,v); return v }
for (const c of await scanClones()) {
  const a = relative(root, c.duplicationA.sourceId).split('\\').join('/')
  const b = relative(root, c.duplicationB.sourceId).split('\\').join('/')
  if (!isSubmodulePath(a) && !isSubmodulePath(b)) continue
  const fa = Math.min(c.duplicationA.range[0], c.duplicationA.range[1]), ta = Math.max(c.duplicationA.range[0], c.duplicationA.range[1])
  const fb = Math.min(c.duplicationB.range[0], c.duplicationB.range[1]), tb = Math.max(c.duplicationB.range[0], c.duplicationB.range[1])
  const sa = text(a).slice(fa, ta), sb = text(b).slice(fb, tb)
  console.log('A 非声明行:', sa.split('\n').filter(l => { const x=l.trim(); return x && !/^(import |package |\/\/|\/\*|\*)/.test(x) }).length)
  console.log('B 非声明行:', sb.split('\n').filter(l => { const x=l.trim(); return x && !/^(import |package |\/\/|\/\*|\*)/.test(x) }).length)
  console.log('B 片段行数:', c.duplicationB.fragment?.split('\n').length)
  console.log('A 片段尾部:', JSON.stringify(sa.slice(-120)))
  console.log('B 片段尾部:', JSON.stringify(sb.slice(-120)))
}
