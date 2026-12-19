package com.xzyht.notifyrelay.shared.ui.common.battery

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/**
 * 电池图标组件：以指定尺寸与颜色绘制 [BatteryIconConverter] 给出的 miuix 电池符号。
 *
 * @param symbol 电池符号
 * @param color 图标着色
 * @param size 图标边长
 * @param modifier 施加在图标上的修饰符
 * @param contentDescription 无障碍描述；纯装饰时为 null
 */
@Composable
fun BatteryIcon(
    symbol: VariableSymbol,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Symbol(
        symbol = symbol,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = color,
    )
}
