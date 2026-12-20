package com.xzyht.notifyrelay.feature.sync

import android.content.Context
import android.os.Build
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.core.NativeCore
import com.xzyht.notifyrelay.data.database.history.SuperIslandHistoryStore
import com.xzyht.notifyrelay.domain.feature.notification.filter.RemoteFilterPortRegistry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryContent
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryEntry
import com.xzyht.notifyrelay.domain.feature.notification.history.SuperIslandHistoryPortRegistry
import com.xzyht.notifyrelay.feature.appslist.InstalledAppsRepository
import com.xzyht.notifyrelay.feature.notification.superisland.SuperIslandConfigUtils
import com.xzyht.notifyrelay.feature.notification.superisland.notification.LiveUpdatesNotificationManager
import com.xzyht.notifyrelay.feature.notification.superisland.replica.FloatingReplicaManager
import com.xzyht.notifyrelay.feature.notification.superisland.replica.ReplicaDisplayContent
import org.json.JSONObject

/**
 * 超级岛入站报文处理器。
 *
 * 依次执行包名映射、core 入站解析、镜像过滤、ACK 确认、结束包处理、锁屏去重、字段合并与验证码替换，
 * 再交给 [FloatingReplicaManager.showFloating] 展示并写入历史记录。
 * 镜像过滤在 [SuperIslandMirrorFilter]，锁屏去重在 [SuperIslandLockScreenDedup]，
 * 结束包在 [SuperIslandEndPacketHandler]，字段合并在 [SuperIslandInboundContentMerger]。
 */
object SuperIslandProcessor {
    private const val TAG = "SuperIslandProcessor"

    fun process(
        context: Context,
        decrypted: String,
        remoteUuid: String?,
    ): Boolean {
        try {
            if (remoteUuid == null) return false
            val json = JSONObject(decrypted)
            val pkg = json.optString("packageName")

            val installedPkgs = InstalledAppsRepository.getInstalledPackageNamesSync(context)
            val mappedPkg = RemoteFilterPortRegistry.current?.mapToLocalPackage(pkg.orEmpty(), installedPkgs) ?: pkg.orEmpty()

            // 入站解析统一委托 core：字段抽取 + featureId + isEnd + sourceKey 一次完成
            val parsed =
                try {
                    NativeCore.parseSuperIslandInbound(remoteUuid, mappedPkg, decrypted)
                } catch (_: Exception) {
                    null
                }
            val appName = parsed?.appName.orEmpty()
            val title = parsed?.title?.takeIf { it.isNotEmpty() }
            val text = parsed?.text?.takeIf { it.isNotEmpty() }
            val paramV2Raw = parsed?.paramV2Raw?.takeIf { it.isNotBlank() }
            val featureId = parsed?.featureId.orEmpty()
            val sourceKey = parsed?.sourceKey.orEmpty()
            val isEnd = parsed?.isEnd ?: false

            val siType =
                try {
                    json.optString("type", "")
                } catch (_: Exception) {
                    ""
                }

            if (SuperIslandMirrorFilter.shouldSkip(mappedPkg, isEnd)) {
                Logger.i("超级岛", "镜像应用过滤(对称)：跳过远程复刻, pkg=$mappedPkg, remoteUuid=$remoteUuid")
                return true
            }

            // SI_ACK 属于超级岛协议的确认包，仅用于可靠性确认，不应进入通知/聊天管线
            if (siType == "SI_ACK") {
                Logger.i(
                    "超级岛",
                    "收到超级岛ACK: remoteUuid=$remoteUuid, pkg=$pkg, mappedPkg=$mappedPkg, hash=${try {
                        json.optString("hash", "")
                    } catch (_: Exception) {
                        ""
                    }}",
                )
                return true
            }

            // 由于路由层已经按 DATA_SUPERISLAND 分发，这里不再依赖 JSON 内的 type/featureKey 字段。
            val isLocked =
                try {
                    json.optBoolean("isLocked", false)
                } catch (_: Exception) {
                    false
                }
            val contentHash = (title.orEmpty() + text.orEmpty() + (paramV2Raw ?: "")).hashCode()
            val dedupKey = "$remoteUuid|$mappedPkg|$featureId|$contentHash"

            // 结束包判断：存在 terminateValue 或者显式 featureKeyValue 且 terminateValue 标记
            val explicitFeatureKey =
                try {
                    json.optString("featureKeyValue", "")
                } catch (_: Exception) {
                    ""
                }
            if (isEnd) {
                if (SuperIslandEndPacketHandler.handle(context, remoteUuid, mappedPkg, featureId, sourceKey, explicitFeatureKey)) {
                    return true
                }
            }

            val mTitle =
                try {
                    json.optString("title", title.orEmpty())
                } catch (_: Exception) {
                    title.orEmpty()
                }
            val mText =
                try {
                    json.optString("text", text.orEmpty())
                } catch (_: Exception) {
                    text.orEmpty()
                }

            if (isLocked) {
                if (!SuperIslandLockScreenDedup.admitLocked(featureId, sourceKey, dedupKey, mTitle)) {
                    return true
                }
            } else {
                Logger.i("超级岛", "非锁屏状态，正常处理超级岛通知: sourceKey=$sourceKey, title=${mTitle ?: "无标题"}")
            }

            val siPics: Map<String, String> = parsed?.pics.orEmpty()
            val merged = SuperIslandInboundContentMerger.merge(sourceKey, title, text, paramV2Raw, mTitle, mText, siPics)
            val finalTitle = merged.title
            val finalText = merged.text
            val mParam2 = merged.paramV2Raw
            val mPics = merged.pics

            // 初始化 Live Updates 通知管理器（仅第一次调用时初始化）
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    LiveUpdatesNotificationManager.initialize(context)
                }
            } catch (e: Exception) {
                Logger.e(TAG, "初始化 Live Updates 通知管理器失败: ${e.message}")
            }

            try {
                // 仅在有实际可展示内容时才创建浮窗
                val hasContent = finalTitle.isNotBlank() || finalText.isNotBlank() || !mParam2.isNullOrBlank() || mPics.isNotEmpty()
                if (!SuperIslandConfigUtils.isRemoteSuperIslandDisplayEnabled()) {
                    // 「超级岛显示」开关关闭：只跳过展示；解析、远端状态缓存与历史记录照常（历史仍可查）
                    Logger.i("超级岛", "超级岛显示开关已关闭，跳过展示远端超级岛: sourceKey=$sourceKey")
                } else if (hasContent) {
                    // 对于所有类型，都显示传统浮窗
                    // 复合通知将在浮窗创建时由FloatingReplicaManager处理
                    FloatingReplicaManager.showFloating(
                        context,
                        ReplicaDisplayContent(
                            sourceId = sourceKey,
                            title = finalTitle,
                            text = finalText,
                            paramV2Raw = mParam2,
                            picMap = mPics,
                            appName = appName,
                            isLocked = isLocked,
                        ),
                    )
                    Logger.i("超级岛", "使用浮窗显示通知: sourceKey=$sourceKey")
                } else {
                    Logger.i("超级岛", "收到内容为空的超级岛包，跳过创建通知: sourceKey=$sourceKey")
                }
            } catch (e: Exception) {
                Logger.w("超级岛", "显示超级岛通知失败: ${e.message}")
            }

            // 身份字段缺失的全量只用于展示：它来自旧版发送端的差异包，
            // 据此写历史会留下缺包名的「未知应用」条目，等 FULL 重发后再入库。
            val partialState =
                try {
                    json.optBoolean("partialState", false)
                } catch (_: Exception) {
                    false
                }

            // 检查是否为测试数据，如果是则跳过保存到历史记录
            if (partialState) {
                Logger.i("超级岛", "状态不完整（缺身份字段），跳过写入历史: sourceKey=$sourceKey")
            } else if (!pkg.startsWith("test_")) {
                val historyEntry =
                    SuperIslandHistoryEntry(
                        id = System.currentTimeMillis(),
                        content =
                            SuperIslandHistoryContent(
                                sourceDeviceUuid = remoteUuid,
                                originalPackage = pkg,
                                mappedPackage = mappedPkg,
                                appName = appName.takeIf { it.isNotEmpty() },
                                title = finalTitle.takeIf { it.isNotBlank() },
                                text = finalText.takeIf { it.isNotBlank() },
                                paramV2Raw = mParam2?.takeIf { it.isNotBlank() },
                                rawPayload = decrypted,
                                featureId = featureId,
                            ),
                        picMap = mPics.toMap(),
                    )

                SuperIslandHistoryStore.append(historyEntry) {
                    SuperIslandHistoryPortRegistry.current?.notifyHistoryChanged()
                }
            } else {
                Logger.i("超级岛", "跳过保存测试数据到历史记录: pkg=$pkg")
            }

            return true
        } catch (e: Exception) {
            Logger.e(TAG, "SuperIslandProcessor.process 异常: ${e.message}")
            return false
        }
    }
}
