package com.xzyht.notifyrelay.port.device

import android.content.Context
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.State
import com.xzyht.notifyrelay.base.util.IntentUtils
import com.xzyht.notifyrelay.base.util.ToastUtils
import com.xzyht.notifyrelay.shared.ui.pages.devicelist.MainScreenPort
import com.xzyht.notifyrelay.ui.activity.MainActivity

/** 以 [MainActivity] 实现 [MainScreenPort]。 */
class AndroidMainScreenPort(
    private val context: Context,
    private val activity: MainActivity?,
) : MainScreenPort {
    override fun showAutoStartBanner(): State<Boolean> = activity?.showAutoStartBanner ?: NoOpState(false)

    override fun bannerMessage(): State<String?> = activity?.bannerMessage ?: NoOpState(null)

    override fun openAppSettings() {
        IntentUtils.startActivity(
            context,
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
            true,
        )
    }

    override fun finish() {
        activity?.finish()
    }

    override fun showExitHint() {
        ToastUtils.showShortToast(context, "再次返回以退出应用")
    }

    /** 固定值状态，宿主未提供 Activity 时使用。 */
    private class NoOpState<T>(
        override val value: T,
    ) : State<T>
}
