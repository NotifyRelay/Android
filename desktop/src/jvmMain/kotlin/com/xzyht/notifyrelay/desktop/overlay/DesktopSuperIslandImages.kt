package com.xzyht.notifyrelay.desktop.overlay

import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.text.sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * 叠加层图片加载：把超级岛载荷里的 http(s) 图片取成字节。
 *
 * 载荷只带远端地址（厂商 CDN），commonMain 无法取网络字节，故由本对象注入给
 * [com.xzyht.notifyrelay.superislandui.ui.island.common.LocalSuperIslandImageLoader]。
 * 内存与磁盘两级缓存按 URL 摘要落盘，避免每次重组重复下载。
 */
internal object DesktopSuperIslandImages {
    private const val TAG = "DesktopSuperIslandImages"

    /** 单张图片大小上限；超过按缺失处理。 */
    private const val MAX_BYTES = 8 * 1024 * 1024

    private val client: HttpClient by lazy {
        HttpClient
            .newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()
    }

    private val cacheDir: Path = Path.of(System.getProperty("user.home"), ".notifyrelay", "cache", "superisland-images")

    private val memory = ConcurrentHashMap<String, ByteArray>()

    /** 取图片字节；命中缓存时不再请求网络。 */
    suspend fun load(url: String): ByteArray? {
        memory[url]?.let { return it }
        return withContext(Dispatchers.IO) {
            memory[url]?.let { return@withContext it }
            val file = cacheDir.resolve(sha256(url).take(32) + ".img")
            val cached = runCatching { Files.readAllBytes(file) }.getOrNull()
            if (cached != null && cached.isNotEmpty()) {
                memory[url] = cached
                return@withContext cached
            }
            val fetched =
                runCatching { fetch(url) }
                    .onFailure { Logger.w(TAG, "下载图片失败: $url", it) }
                    .getOrNull()
            if (fetched != null) {
                runCatching {
                    Files.createDirectories(cacheDir)
                    Files.write(file, fetched)
                }
                memory[url] = fetched
            }
            fetched
        }
    }

    private fun fetch(url: String): ByteArray? {
        val request =
            HttpRequest
                .newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "NotifyRelay/desktop")
                .GET()
                .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() !in 200..299) return null
        val bytes = response.body() ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        return bytes
    }
}
