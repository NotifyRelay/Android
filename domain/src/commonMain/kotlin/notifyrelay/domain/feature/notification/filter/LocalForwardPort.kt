package notifyrelay.domain.feature.notification.filter

/**
 * 本机通知转发判定端口。
 *
 * 判定实现在 Rust core（`shouldForwardLocalNotification`）；`:data` 不能依赖 `:core`
 * （`:core` 已 `api` 依赖 `:data`，反向会成环），故经本端口注入。
 *
 * 未注册实现或 core 未就绪时调用方按 fail-open 处理：放行。
 */
interface LocalForwardPort {
    /**
     * 本机通知是否应转发给对端。
     *
     * 判定顺序：自身通知 → 启用条目命中 → 标题或正文为空。
     *
     * @param entries 启用条目的扁平序列 `[关键词, 包名, ...]`，由 [toCoreEntries] 展开
     * @return 是否转发；核心不可用时返回 null
     */
    fun shouldForward(
        filterSelf: Boolean,
        filterNoTitleOrText: Boolean,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        entries: List<String>,
    ): Boolean?

    /**
     * 去掉形如 `(xxx)` 的首个串首括注前缀并 trim；核心不可用时返回 null。
     *
     * 占位匹配与被动去重都以此口径比较标题。
     */
    fun normalizeTitle(title: String): String?

    /**
     * 包名或应用名含自身标识即为自身通知。
     *
     * 纯字符串判定，不读核心实例，始终返回值。平台侧需要以同一口径做捷径判定
     * （如包名已命中时跳过应用名查询）时调用本方法，不另存自身标识常量。
     */
    fun isSelfNotification(
        packageName: String,
        appName: String,
    ): Boolean
}

/**
 * 把过滤条目展开为 core 判定入口要求的扁平序列 `[关键词, 包名, ...]`。
 *
 * 两侧均可为空串；条目顺序不影响判定。展开只做一次，调用方直接把结果传给
 * [LocalForwardPort.shouldForward]，不再逐条构造中间对象。
 */
fun Collection<FilterEntry>.toCoreEntries(): List<String> {
    val flat = ArrayList<String>(size * 2)
    forEach { entry ->
        flat.add(entry.keyword)
        flat.add(entry.packageName)
    }
    return flat
}

/** [LocalForwardPort] 的注册点。 */
object LocalForwardPortRegistry {
    @Volatile
    var current: LocalForwardPort? = null
        private set

    fun install(port: LocalForwardPort) {
        current = port
    }
}
