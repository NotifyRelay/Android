package com.xzyht.notifyrelay.ui.activity

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.feature.share.ShareIntakeParser
import com.xzyht.notifyrelay.feature.share.ShareIntakeRouter

/**
 * 外部分享的入口 Activity。
 *
 * 透明启动，解析 ACTION_SEND / ACTION_SEND_MULTIPLE / ACTION_PROCESS_TEXT 携带的内容，
 * 交给 [ShareIntakeRouter] 分流：剪贴板通道可直接完成，文件通道需由主界面选择目标设备。
 */
class ShareIntakeActivity : AppCompatActivity() {
    private val tag = "ShareIntakeActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        )
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val intake =
            try {
                ShareIntakeParser.parse(intent)
            } catch (e: Exception) {
                Logger.e(tag, "解析分享内容失败", e)
                finish()
                return
            }
        val port = FileSharePortHolder.port
        if (port == null) {
            Logger.w(tag, "文件通道端口未就绪，结束分享")
            finish()
            return
        }
        // 分流在 IO 线程完成，落地后再决定是否拉起主界面：拉起时目标选择弹窗已可见。
        // 本 Activity 声明了 noHistory 与透明主题，回调可能晚于它被回收，故用应用上下文启动。
        val appContext = applicationContext
        ShareIntakeRouter(appContext) { port }.route(intake) { needsTargetPicker ->
            if (needsTargetPicker) {
                appContext.startActivity(
                    Intent(appContext, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            if (!isFinishing) finish()
        }
    }
}
