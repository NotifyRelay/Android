# Agent Note: 桌面端补齐屏幕镜像会话端口

Status: implemented

## Problem

`:shared` 的屏幕镜像界面经 `ScrcpySessionPort` 取连接状态、启动与停止会话、读设备能力和刷新编码器列表。该端口在桌面端没有实现，注入位因此无法提供，高级参数页的「重新获取编码器列表」与「摄像头尺寸」永远是空列表。桌面端的投屏能力是外部 scrcpy 可执行文件加常驻 adb 服务，端口契约里的连接、配对与全屏页在这套能力上没有对应物，照 `:app` 的内置引擎语义实现会伪造不存在的行为。

## Decision

`DesktopScrcpySessionPort` 实现该端口并在 `ProvideDesktopUiPorts` 注入，目标设备取 `GlobalSelectedDeviceHolder` 的当前选中项，不扩展端口签名。

会话启停委托 `DesktopScrcpyLauncher`：`startSession` 先把入参配置写回 `ScrcpySettingsStore`，再按该设备的 UUID、显示名与 IP 拉起进程；`stopSession` 先停本端口记录的序列号，无记录时按设备停止；`isSessionRunning` 在记录失效后回落到该设备登记的序列号。`sessionSnapshot` 的宽高为 0、编解码器名为空串，表示外部进程不提供这两项。

`isAdbConnected` 与 `keepAlive` 读 `DesktopAdbService` 的常驻状态与 `pairedAdbStatus` 设备表，不发起 adb 命令也不建立连接。`deviceCapabilities` 同样以已有 adb 连接为前提，序列号取 `DesktopAdbService.serialOf`，未连接返回 null；再经 `DesktopAdbRunner` 读 `ro.product.model` 与 `ro.build.version.sdk`，判定音频转发要求 API 30、摄像头镜像要求 API 31，任一项读不到即返回 null。

`listEncoders` 与 `listCameraSizes` 执行 `scrcpy --list-encoders` 与 `scrcpy --list-camera-sizes`，按子模块 server 输出的行格式解析编码器标识与 hw/sw 标记、按 `宽x高` 解析分辨率；查询以已有 adb 连接为前提，序列号取 `DesktopAdbService.serialOf`，未连接时直接抛「设备未连接」类的 `IllegalStateException` 而不建立连接；未配置 scrcpy、未选中设备、超时或非零退出码同样抛出，由高级参数页的 `runCatching` 转成提示。

`startSession` 的启动前序列号预解析走只读入口 `DesktopAdbDeviceResolver.resolveOnlineSerial`：只读当前设备表并按已有匹配口径选序列号，不建立无线 adb、不启用 tcpip、不动失败冷却。浏览编码器与摄像头尺寸不经该入口，改取 `DesktopAdbService.serialOf` 的设备表映射。`DesktopScrcpyLauncher` 提供只读的 `registeredSerials`，供判断某设备是否有本进程拉起的进程。

scrcpy 与 adb 的工具路径按 `ScrcpyPreferenceKeys.SCRCPY_EXECUTABLE_PATH` / `ADB_EXECUTABLE_PATH` 写入 scrcpy 偏好集合，读取时回退通用偏好的同名历史键，首次读取后缓存、写入时同步更新。读取前等待数据层注入存储后端，超时抛说明性异常而不返回空串。路径解析接受目录（取其中的 `scrcpy.exe`）、省略的扩展名与包裹引号；未配置与路径无效给出不同提示。

连接、配对端口返回真值或空值：`connect` 返回当前 adb 状态，`disconnect` 不动作，无线调试端口发现返回 null、`pair` 返回 false。全屏入口与快捷方式保持端口默认行为，`ScrcpyDisplayPort` 与 `ScrcpyFullscreenSessionPort` 不实现也不注入。

## Alternatives considered

**扩展 `startSession` 签名以传入设备 UUID、显示名与 IP。** 端口签名会变成两端都要改的公共契约，而 `:app` 的引擎本身不按 UUID 寻址，多出的参数在 Android 侧只能是死参数；页面已经通过 `GlobalSelectedDeviceHolder` 持有同一份选中设备，桌面实现就地读取的改动量更小。

**用 `DesktopScrcpyLauncher.resolveSerialFor` 解析目录查询的序列号。** 该入口在无匹配时会尝试建立无线 adb、必要时执行 `adb tcpip`，而浏览编码器列表不应打断对端 adbd 或触发连接副作用；改取常驻服务设备表里的 UUID → 序列号映射，未连接直接抛错。

**让工具路径每次调用实时读 `Storage` 并跳过缓存。** 读侧来自组合期与 adb 轮询线程，实时读会与数据层初始化时序纠缠并反复走阻塞式存储调用；缓存加写入同步让读侧稳定拿到已配置值，首次读取前等待数据层就绪。

**不实现 `listEncoders` 与 `listCameraSizes`，在 KDoc 里声明桌面端不提供。** 外部 scrcpy 可执行文件本身就支持这两个选项，且解析口径与子模块 server 的输出一致，放弃实现等于在高级参数页永久留一个不可用的刷新入口。

**让 `sessionSnapshot` 从 adb 读屏幕分辨率填入宽高。** 那是设备显示尺寸，不是投屏会话实际编码尺寸，用户缩放窗口或配置 `--max-size` 后两者不等；填一个看似真实但不对的数字比明确标为未知更误导。

**让 `isSessionRunning` 只信本端口记录的序列号。** 桌面端还有设备页与音频转发等多条拉起路径，只信本端口会让在同一设备上由其它入口启动的进程被判定为未运行，进而重复拉起。

## Consequences

高级参数页的编码器与摄像头尺寸刷新在桌面端可用，代价是每次刷新都起一个独立 scrcpy 进程，单次耗时由 adb 与设备响应决定，超时上限 20 秒。

会话状态卡显示「0×0 · 未知」，桌面端拿不到投屏画面尺寸。设备能力依赖 adb 实测，未配 adb 路径或设备不在线时型号为空并回落为 IP。

只读的序列号解析不触发无线 adb 建立，因此设备仅经 USB 在线时编码器列表可用，设备离线时刷新直接提示失败，不会顺带把设备连上。

`ScrcpyDevicePage` 与全屏页仍未挂载，端口里的 `openFullscreen` 调用点在桌面端不会被触达；若将来挂载设备页，其 `LocalScrcpySessionPort` 已能取到实现。

## Testing

`:desktop:compileKotlinJvm`、`:shared:compileKotlinJvm`、`:app:compileDebugKotlin`、`:scrcpy:compileDebugKotlin` 与 `ktlintCheck` 通过，`pnpm run verify-duplication` 未新增超出基线的克隆。

编码器与摄像头尺寸的解析在真机上执行验证：`scrcpy -s <序列号> --list-encoders` 取出 10 个视频编码器与 6 个音频编码器，含带 `[vendor]` 标记与 `(alias for …)` 后缀的行；`--list-camera-sizes` 取出 20 项分辨率。

`Docs/模块/desktop/端口实现.md` 新增 `DesktopScrcpyLauncher.kt` 条目与列表查询前提，词数上限随之上调到 1820，按 5% 余量留空。

未覆盖：外部 scrcpy 版本若改写输出格式，表现为列表为空而不报错。
