package com.xzyht.notifyrelay.shared.feature.device.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.domain.feature.device.model.DeviceInfo
import com.xzyht.notifyrelay.domain.feature.device.pairing.PairingCorePort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.DevicePairingPort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.HandshakeWaiterPort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** 配对失败原因码：core 版本不兼容。 */
const val REASON_VERSION_MISMATCH = "version_mismatch"

/** 配对失败原因码：对端主动拒绝。 */
const val REASON_REJECTED = "rejected"

/** 配对失败原因码：两端 SPAKE2 未协商出同一密钥，即双方输入的配对码不一致。 */
const val REASON_CODE_MISMATCH = "code_mismatch"

/** 配对失败原因码：两端 SPAKE2 未协商出同一密钥（对端上报的等价原因码）。 */
const val REASON_SPAKE2_FAILED = "spake2_failed"

/** 配对失败原因码：发起方会话缺少会话密钥或对端长期公钥。 */
const val REASON_SESSION_MISSING = "session_missing"

/** 配对码有效期（秒）：与 core 生成配对码的 TTL、配对会话寿命同源。 */
const val PAIRING_CODE_TTL_SECS = 300

/** 配对码有效期文案，由 [PAIRING_CODE_TTL_SECS] 推导，避免文案与真实时限脱节。 */
fun pairingCodeValidityLabel(): String = "${PAIRING_CODE_TTL_SECS / 60} 分钟内有效"

/** 请求方等待配对结果的整体时限：与配对码同寿命，超出后配对码在 core 侧也已失效。 */
private const val PAIRING_WINDOW_MS = PAIRING_CODE_TTL_SECS * 1000L

/** 报文未送出时的重试间隔。 */
private const val RE_HANDOFF_INTERVAL_MS = 3_000L

/** 响应方提交配对码后等待对端 ACCEPT 的时限。 */
private const val SERVER_WAIT_MS = 30_000L

/** `sendPairingResp` 的配对码不一致返回值，与 core 的 `send_pairing_resp` 同口径。 */
private const val PAIRING_RESP_CODE_MISMATCH = -2

/**
 * 配对弹窗的可见状态。
 *
 * [failure] 非 null 表示流程已到终态：弹窗不再等待，只等用户关闭。
 * [hint] 只在等待阶段变化，不结束流程，也不影响已显示的配对码。
 */
data class PairingUiState(
    val displayCode: String? = null,
    val hint: String = "",
    val failure: String? = null,
    val success: Boolean = false,
    /** 是否有一笔配对请求正在等待结果；界面据此显示「配对中」并禁用输入与取消。 */
    val submitting: Boolean = false,
) {
    /** 是否已到终态：成功或失败。等待阶段的提示不改变该值。 */
    val isTerminal: Boolean get() = success || failure != null
}

/**
 * 设备配对流程承载（平台无关）。
 *
 * 电量由调用方注入：Android 侧从系统电池服务取值后传入。
 *
 * 发起与结果等待是两件事：core 的发送接口只表达「本次报文是否已交给传输层」，
 * 配对结果只由 RESULT / ACCEPT / REJECT 回调表达。任何发起阶段的不顺都只改变提示，
 * 不结束流程、不替换配对码。
 */
class PairingViewModel(
    private val core: PairingCorePort,
    private val pairingPort: DevicePairingPort,
    private val handshakePort: HandshakeWaiterPort,
    private val platform: String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _state = MutableStateFlow(PairingUiState())
    val state: StateFlow<PairingUiState> = _state.asStateFlow()

    /** 进行中的请求方配对任务；同一时刻只允许一条，取消后不影响新流程。 */
    private var clientJob: Job? = null

    /** 生成请求方配对码；核心未就绪时返回 null。 */
    fun ensureDisplayCode(): String? {
        val existing = _state.value.displayCode
        if (existing != null) return existing
        val code = if (core.isReady()) core.generatePairingCode(PAIRING_CODE_TTL_SECS) else null
        _state.value = _state.value.copy(displayCode = code)
        return code
    }

    /** 把 core 的失败原因码转换为用户可读的终态提示。 */
    fun failureMessage(reason: String?): String =
        when (reason) {
            REASON_VERSION_MISMATCH -> "core 版本不兼容：两端需升级到同一版本（major.minor 一致）"
            REASON_REJECTED -> "对方拒绝了本次配对"
            REASON_CODE_MISMATCH, REASON_SPAKE2_FAILED, REASON_SESSION_MISSING ->
                "配对码不一致：对方输入的配对码与本机显示的不同"
            null, "" -> "对方拒绝了本次配对"
            else -> "配对失败（原因码：$reason）"
        }

    /**
     * 请求方发起配对。
     *
     * 报文一旦送出就不再重发：重发会替换 core 侧本次配对的 SPAKE2 证明者状态，
     * 使先到达的 PAIRING_RESP 与新状态失配，反而把可成功的配对判成失败。
     *
     * @param battery 本机带符号电量（正=充电，负=放电）
     * @param onComplete 终态回调；失败时弹窗仍由调用方决定是否关闭，以便展示真实原因
     */
    fun startClientPairing(
        targetDevice: DeviceInfo,
        battery: Int,
        onComplete: (success: Boolean, message: String) -> Unit,
    ) {
        if (clientJob?.isActive == true) return
        clientJob =
            viewModelScope.launch {
                val displayCode = ensureDisplayCode()
                if (displayCode == null) {
                    settle(false, "配对码生成失败：核心未初始化", onComplete)
                    return@launch
                }
                val uuid = targetDevice.uuid
                _state.value =
                    PairingUiState(
                        displayCode = displayCode,
                        hint = "已向对方发起配对，等待其在设备上输入配对码",
                        submitting = true,
                    )
                val startedAt = TimeSource.Monotonic.markNow()

                fun remainingMs(): Long = PAIRING_WINDOW_MS - startedAt.elapsedNow().inWholeMilliseconds

                val waiter = handshakePort.register(uuid)
                try {
                    // 阶段一：把 PAIRING_INIT 交给传输层。未送出说明本机此刻联系不上对端，
                    // 用同一枚配对码重试即可，不构成配对失败。
                    var handedOff = false
                    while (!handedOff) {
                        if (remainingMs() <= 0L) {
                            settle(false, timeoutMessage(), onComplete)
                            return@launch
                        }
                        handedOff =
                            withContext(dispatcher) {
                                core.isReady() &&
                                    core.sendPairingInit(
                                        pairingPort.localUuid,
                                        uuid,
                                        displayCode,
                                        battery,
                                        platform,
                                    ) == 0
                            }
                        if (!handedOff) {
                            Logger.w("PairingViewModel", "配对请求未送出，重试 target=" + uuid)
                            _state.value = _state.value.copy(hint = "暂时联系不上对方设备，正在重试…")
                            delay(RE_HANDOFF_INTERVAL_MS)
                        }
                    }

                    // 阶段二：只等 core 回调给出的终态。中间态不再由此处产生，
                    // 因此弹窗在这段时间内保持不动，配对码也不变。
                    val result =
                        withTimeoutOrNull(remainingMs().coerceAtLeast(1L).milliseconds) { waiter.await() }
                    when (result) {
                        true -> settle(true, "配对成功", onComplete)
                        false -> settle(false, failureMessage(handshakePort.failureReason(uuid)), onComplete)
                        null -> settle(false, timeoutMessage(), onComplete)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.e("PairingViewModel", "请求方配对异常", e)
                    settle(false, "配对异常：" + (e.message ?: ""), onComplete)
                } finally {
                    handshakePort.cancel(uuid, waiter)
                }
            }
    }

    /**
     * 开始一次新的配对会话。
     *
     * 弹窗每次重新打开时调用：清掉上一次的终态与进行中任务，旋转重建不调用。
     */
    fun beginSession() {
        clientJob?.cancel()
        clientJob = null
        _state.value = PairingUiState()
    }

    /** 用户取消请求方配对：停止等待并释放 core 侧配对码。 */
    fun cancelClientPairing() {
        clientJob?.cancel()
        clientJob = null
        clearCode()
        _state.value = PairingUiState()
    }

    /** 记录终态并回调；配对码到这里已失效，core 侧一并清理。失败时保留界面状态供用户查看原因。 */
    private fun settle(
        success: Boolean,
        message: String,
        onComplete: (success: Boolean, message: String) -> Unit,
    ) {
        if (core.isReady()) core.clearPairingCode()
        _state.value =
            _state.value.copy(
                success = success,
                failure = if (success) null else message,
                hint = "",
                submitting = false,
            )
        onComplete(success, message)
    }

    /** 整体超时的提示：此时代码已过期，重试没有意义。 */
    private fun timeoutMessage(): String = "配对超时：对方未在配对码有效期内回应，请确认两台设备在同一局域网"

    /**
     * 响应方提交配对码。
     *
     * 提交成功只代表 PAIRING_RESP 已送出，配对结果仍由 ACCEPT / RESULT 回调给出。
     *
     * @param battery 本机带符号电量（正=充电，负=放电）
     */
    fun submitServerPairing(
        remoteUuid: String,
        remoteIp: String,
        code: String,
        battery: Int,
        onResult: (message: String, success: Boolean) -> Unit,
    ) {
        _state.value = _state.value.copy(failure = null, hint = "", success = false, submitting = true)
        viewModelScope.launch {
            val deferred = handshakePort.register(remoteUuid)
            try {
                val result =
                    withContext(dispatcher) {
                        try {
                            if (!core.isReady()) {
                                "配对失败：核心未初始化"
                            } else {
                                val ltPubKey = pairingPort.localPublicKey
                                // 首段为本机 uuid：core 用它编码 PAIRING_RESP 的发送方身份，
                                // 发起方据此按对端 uuid 匹配自己的配对会话
                                val sendOk =
                                    core.sendPairingResp(
                                        pairingPort.localUuid,
                                        ltPubKey,
                                        code,
                                        remoteIp,
                                        battery,
                                        platform,
                                    )
                                if (sendOk != 0) {
                                    // -2 是配对码不一致：core 已回带原因的 REJECT，发起方那边同步失败
                                    if (sendOk == PAIRING_RESP_CODE_MISMATCH) {
                                        failureMessage(REASON_CODE_MISMATCH)
                                    } else {
                                        "配对已失效：发起方的配对请求不在 core 中，请让对方重新发起配对"
                                    }
                                } else {
                                    when (withTimeoutOrNull(SERVER_WAIT_MS.milliseconds) { deferred.await() }) {
                                        true -> "配对成功"
                                        false -> failureMessage(handshakePort.failureReason(remoteUuid))
                                        null -> "配对超时：对方未确认配对结果"
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            "配对失败：" + (e.message ?: "")
                        }
                    }
                val ok = result == "配对成功"
                if (ok) {
                    if (core.isReady()) core.clearPairingCode()
                }
                _state.value =
                    _state.value.copy(
                        success = ok,
                        failure = if (ok) null else result,
                        hint = "",
                        submitting = false,
                    )
                onResult(result, ok)
            } catch (e: Exception) {
                _state.value = _state.value.copy(failure = e.message, submitting = false)
                onResult("配对失败：" + (e.message ?: ""), false)
            } finally {
                handshakePort.cancel(remoteUuid, deferred)
            }
        }
    }

    /** 清理核心侧配对码。 */
    fun clearCode() {
        if (core.isReady()) core.clearPairingCode()
        _state.value = _state.value.copy(displayCode = null)
    }
}
