package com.xzyht.notifyrelay.shared.feature.device.pairing

import androidx.compose.runtime.staticCompositionLocalOf
import com.xzyht.notifyrelay.domain.feature.device.pairing.PairingCorePort
import com.xzyht.notifyrelay.domain.feature.device.service.contract.HandshakeWaiterPort

/** 配对所需的平台依赖。 */
data class PairingDependencies(
    val core: PairingCorePort,
    val handshakePort: HandshakeWaiterPort,
    /** 带符号电量（正=充电，负=放电）。 */
    val batteryProvider: () -> Int,
    /** 本机平台标识，随配对报文上报（如 `android`、`pc`）。 */
    val platform: String,
)

/** 由宿主在引导页根节点注入。 */
val LocalPairingDependencies = staticCompositionLocalOf<PairingDependencies?> { null }
