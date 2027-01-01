# Agent Note: Android 加密存储迁移 Tink 与超级岛解析迁移 DTO 序列化

Status: implemented

## Problem

Android 端 `SecureKeyStorage` 自行拼接 IV 长度、IV 与 AES-GCM 密文并管理 AndroidKeyStore 主密钥，密码学细节与持久化格式均由应用维护。`:superislandui` 的解析层在 commonMain 复刻 Android `JSONObject.optXxx` 语义（`JsonCompat.kt`），各模型与解析器逐字段手写类型转换，`optXxx` 调用点分布在 20 余个文件中，升级或新增协议字段需要同步维护取值规则。

## Decision

**加密存储改用 Google Tink。** `:base` 的 `androidMain` 引入 `com.google.crypto.tink:tink-android`，`SecureKeyStorage` 通过 `AndroidKeysetManager`（`AES256_GCM` 模板、主密钥 URI `android-keystore://notifyrelay_tink_master`、独立 keyset SharedPreferences 文件）取得 `Aead`，密文以 Base64 写入原 `secure_key_storage` 文件。读取先走 Tink 解密，失败时回退旧版格式（首字节 IV 长度 + IV + 密文）并使用旧 AndroidKeyStore 主密钥别名解密；解密成功后以 Tink 密文覆盖写回，旧密文只读兼容。

**超级岛解析改用 kotlinx-serialization DTO 与自定义宽松序列化器。** 新增 `SuperIslandJson.kt` 定义 `LooseStringSerializer` / `LooseIntSerializer` / `LooseLongSerializer` / `LooseBooleanSerializer`，分别保持历史 `optString`（JSON null 取字面量 `"null"`）、`optInt`（按 Double 截断）、`optLong`（字符串走 Double）、`optBoolean`（字符串仅 `true` 忽略大小写）语义；新增 `SuperIslandDtos.kt` 为 `ParamV2`、模板与组件模型定义 DTO，字段读取后映射为现有领域模型。字符串 DTO 字段为非空 `String = ""`，由序列化器把缺失与 JSON null 区分开；对象与数组字段保留 `JsonElement?` 并按原 `optObjectOrNull` / `optArrayOrNull` 语义在映射阶段解析。`JsonCompat.kt` 仅保留 `putOpt` 与 `toOrgJsonString`（`/` 转义为 `\/` 的 Android 输出契约）。`SuperIslandParamBuilder` 改为直接访问 `JsonObject` / `JsonPrimitive`。

## Alternatives considered

**在 `SecureKeyStorage` 内继续手写 AES/GCM 并增加版本头。** 能保留单一实现，但主密钥生成、IV 与序列化格式继续由应用维护，也无法获得 Tink 的密钥轮换与封装能力。

**保留 `JsonCompat` 作为薄适配层，只迁移部分模型。** 迁移面小，但 `optXxx` 语义仍是手写基础设施，新字段继续走同一套手写转换，无法收敛。

**用 kotlinx-serialization 默认严格模式直接反序列化。** 会改变历史容错：字符串数字/布尔、缺失 type 默认值、JSON null 转 `"null"`、嵌套别名优先级与非法字段的降级行为都会变化，现有协议报文无法保证兼容。

## Consequences

`:base` 的 `androidMain` 新增 `tink-android` 依赖（版本记录在 `gradle/libs.versions.toml`），旧密文首次读取时产生一次写回。`SecureKeyStorage` 对外 API 不变，调用方 `FcitxClipboardCrypto` 无需改动；旧密文回退分支依赖旧主密钥别名仍存在，若用户清除 AndroidKeyStore 则旧密文无法恢复，返回 null 与原行为一致。

`:superislandui` 的解析语义逐项保持：字段级 try-catch 降级、`islandFirstFloat` 默认 true、`sequence` 负值丢弃、`-1` 哨兵值、A/B 区 `type` 分派与 `picKey` 优先级、`toOrgJsonString` 的 `/` 转义均未改变。`JsonCompat.kt` 的 13 个 `optXxx` 辅助与 `firstNonBlankString` 移除，`JsonObject` 树的别名归一与 `BigIslandArea` / `ParamIslandData` 的递归提取仍在解析层保留。

## Testing

`SuperIslandParseGoldenTest` 在迁移前冻结 5 组行为（完整载荷类型宽松转换、`iconTextInfo` 回退、B 区各分支、空/非法输入、摘要输出），迁移前后均通过。`:base:jvmTest`、`:data:jvmTest`、`:domain:jvmTest`、`:shared:jvmTest`、`:superislandui:jvmTest` 与对应 `ktlintCheck` 通过；`:shared:compileKotlinJvm`、`:desktop:compileKotlinJvm`、`:app:compileDebugKotlin` 编译通过。AndroidKeyStore 与 Fcitx 剪贴板加解密需真机或模拟器验证，宿主测试不覆盖该路径。
