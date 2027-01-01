# Agent Note: KMP 基础工具改用 kotlinx-datetime 与 Ksoup

Status: implemented

## Problem

`:base` 的时间戳格式化、时区偏移与 HTML 反转义依赖平台侧 `java.time` 与 commons-lang3，通过 expect/actual 在 `jvmAndAndroidMain` 维护两份实现；`SuperIslandImageUtils` 的 `font` 标签着色由手写扫描器与正则完成。这些实现重复了成熟 KMP 库已有的能力。

## Decision

**时间格式化与时区偏移移入 commonMain。** `TimestampFormatter.format` 用 kotlinx-datetime 的 `FixedOffsetTimeZone` 与 `Instant.toLocalDateTime` 得到本地时间，再经 `LocalDateTime.Format` 格式化 DSL 输出 `yyyy-MM-dd HH:mm:ss`；偏移合法规格与 `java.time` 相同（-18:00 至 +18:00，越界回退时间戳字面量）；`currentZoneOffsetMinutes` 用 `TimeZoneContext.System.currentTimeZone().offsetAt(Clock.System.now()).totalSeconds / 60` 取当前偏移，删除 `TimeZone.kt` 与 `TimestampFormatterImpl.kt`。

**HTML 实体与 font 解析改由 Ksoup 承担。** `TextUtils.unescapeHtml` 先还原 `\\uXXXX` 转义，再调用 Ksoup `Entities.unescape` 解码 HTML 实体；`SuperIslandImageUtils.parseSimpleHtmlToAnnotatedString` 用 `Ksoup.parseBodyFragment` 解析后遍历 DOM，只为 `font` 标签的合法 `color` 压入 `SpanStyle`，其余标签只保留其文本子节点，与原扫描器口径一致。`commons-lang3` 依赖移除。

## Alternatives considered

**保留 `java.time` 的 jvmAndAndroidMain actual。** 只有 JVM/Android 两个目标时也能工作，但后续新增目标要再写一份 actual，且格式化规则分散在平台侧。

**用 Android `Html.fromHtml` 解析 font 标签。** 仅 Android 可用，桌面端要另写一套，无法跨端共享。

**用自行实现的 HTML 实体表替代 commons-lang3。** 实体表需要维护完整 HTML4 集合，等于重复造库。

## Consequences

`base` 新增 kotlinx-datetime 与 Ksoup 两个 commonMain 依赖，版本记录在 `gradle/libs.versions.toml`。行为边界保持不变：越界时区偏移返回字面量、`\\uXXXX` 先于实体还原、非 `font` 标签不产生样式、未闭合 `font` 仍着色且非法颜色忽略。`SuperIslandImageUtilsTest` 锁定 font 着色、嵌套、未闭合、实体与转义还原、非 font 标签文本保留与非法颜色处理。

## Testing

`:base:jvmTest` 与 `:base:testAndroidHostTest` 全部通过；`:shared:compileKotlinJvm` 验证下游编译；`pnpm run test:docs` 通过。
