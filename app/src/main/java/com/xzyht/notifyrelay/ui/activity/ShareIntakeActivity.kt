package com.xzyht.notifyrelay.ui.activity

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.xzyht.notifyrelay.feature.share.FileSharePortHolder
import com.xzyht.notifyrelay.feature.share.ShareIntakeParser
import com.xzyht.notifyrelay.feature.share.ShareIntakeRouter
import notifyrelay.base.log.Logger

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
        try {
            val intake = ShareIntakeParser.parse(intent)
            if (intake.isEmpty) {
                Logger.d(tag, "分享内容为空，直接结束")
                finish()
                return
            }
            val port = FileSharePortHolder.port
            if (port == null) {
                Logger.w(tag, "文件通道端口未就绪，结束分享")
                finish()
                return
            }
            ShareIntakeRouter(applicationContext) { port }.route(intake)
            // 需要选择设备时拉起主界面承载选择弹窗
            if (port.pending.value != null) {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        } catch (e: Exception) {
            Logger.e(tag, "处理外部分享失败", e)
        } finally {
            finish()
        }
    }
}
