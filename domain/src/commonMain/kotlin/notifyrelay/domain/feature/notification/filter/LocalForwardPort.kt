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
     * @param entries 启用条目，按「关键词, 包名」成对传入
     * @return 是否转发；核心不可用时返回 null
     */
    fun shouldForward(
        filterSelf: Boolean,
        filterNoTitleOrText: Boolean,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        entries: List<Pair<String, String>>,
    ): Boolean?

    /**
     * 去掉形如 `(xxx)` 的首个串首括注前缀并 trim；核心不可用时返回 null。
     *
     * 占位匹配与被动去重都以此口径比较标题。
     */
    fun normalizeTitle(title: String): String?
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
