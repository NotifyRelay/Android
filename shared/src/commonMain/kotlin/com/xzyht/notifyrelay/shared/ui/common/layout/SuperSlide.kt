package com.xzyht.notifyrelay.shared.ui.common.layout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.byValue
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.xzyht.notifyrelay.shared.ui.common.glass.AppDialog
import com.xzyht.notifyrelay.shared.ui.common.theme.UiSpacing
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 带滑杆与手动输入弹窗的数值偏好。
 *
 * 滑杆在预设档位间取值，末端的当前值可点开弹窗直接输入；输入值经 [inputFilter] 过滤后
 * 由 [onInputConfirm] 交给调用方校验与保存，本组件不持有数值状态。
 *
 * @param title 标题
 * @param summary 副标题
 * @param value 滑杆当前位置（档位下标）
 * @param onValueChange 滑杆位置变化
 * @param valueRange 滑杆取值范围
 * @param steps 滑杆中间档位数
 * @param enabled 是否可用
 * @param unit 单位后缀
 * @param zeroStateText 表示「关闭」时显示的文本；null 表示零值按普通数值显示
 * @param showUnitWhenZeroState 零值状态是否仍显示单位
 * @param showKeyPoints 是否在滑杆上标出档位
 * @param keyPoints 档位位置
 * @param displayFormatter 无 [displayText] 时的数值格式化
 * @param displayText 直接指定末端展示文本
 * @param inputTitle 输入弹窗标题
 * @param inputHint 输入框提示
 * @param inputInitialValue 输入框初值
 * @param inputFilter 输入过滤
 * @param inputValueRange 输入值允许范围
 * @param onInputConfirm 确认输入
 */
@Composable
fun SuperSlide(
    title: String,
    summary: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    unit: String = "",
    zeroStateText: String? = null,
    showUnitWhenZeroState: Boolean = false,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float> = emptyList(),
    displayFormatter: (Float) -> String = { it.toInt().toString() },
    displayText: String? = null,
    inputTitle: String = title,
    inputHint: String = unit,
    inputInitialValue: String = displayFormatter(value),
    inputFilter: (String) -> String = { text -> text.filter { it.isDigit() || it == '.' } },
    inputValueRange: ClosedFloatingPointRange<Float>? = null,
    onInputConfirm: (String) -> Unit,
) {
    var showInputDialog by rememberSaveable { mutableStateOf(false) }
    var holdArrow by remember { mutableStateOf(false) }

    ArrowPreference(
        title = title,
        summary = summary,
        onClick = {
            showInputDialog = true
            holdArrow = true
        },
        holdDownState = holdArrow,
        endActions = {
            val isZeroState = value == 0f && zeroStateText != null
            val valueText = if (isZeroState) zeroStateText else (displayText ?: displayFormatter(value))
            val shouldShowUnit = unit.isNotBlank() && (!isZeroState || showUnitWhenZeroState)
            Text(
                text = if (shouldShowUnit) "$valueText $unit" else valueText,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        enabled = enabled,
        bottomAction = {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                showKeyPoints = showKeyPoints,
                keyPoints = keyPoints,
                enabled = enabled,
            )
        },
    )

    if (showInputDialog) {
        // 弹窗内已键入的文本是未提交输入：跨旋转保留，重建后不回到初始值
        var valueText by rememberSaveable(inputInitialValue) { mutableStateOf(inputInitialValue) }
        val valueTextFieldState = rememberTextFieldState(valueText)
        val inputTransformation = remember(inputFilter) { InputTransformation.byValue { _, proposed -> inputFilter(proposed.toString()) } }
        var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
        // 确认按钮读 valueText；输入变化同步回 valueText 并清掉上一次的校验错误
        LaunchedEffect(valueTextFieldState) {
            snapshotFlow { valueTextFieldState.text.toString() }.collect {
                valueText = it
                errorMessage = null
            }
        }
        val activeInputRange = inputValueRange ?: valueRange
        AppDialog(
            show = true,
            title = inputTitle,
            onDismissRequest = {
                showInputDialog = false
                holdArrow = false
                errorMessage = null
            },
            content = {
                Column {
                    TextField(
                        state = valueTextFieldState,
                        label = inputHint,
                        inputTransformation = inputTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth().padding(top = UiSpacing.Large),
                    )
                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            color = MiuixTheme.colorScheme.error,
                            fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                            modifier = Modifier.padding(top = UiSpacing.Small),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = UiSpacing.Large),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                ) {
                    TextButton(
                        text = "取消",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showInputDialog = false
                            holdArrow = false
                            errorMessage = null
                        },
                    )
                    TextButton(
                        text = "确定",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val inputValue = valueText.trim().toFloatOrNull()
                            when {
                                inputValue == null -> errorMessage = "请输入有效的数字"
                                inputValue < activeInputRange.start || inputValue > activeInputRange.endInclusive ->
                                    errorMessage =
                                        "数值需在 " +
                                        activeInputRange.start.toInt() +
                                        " ~ " +
                                        activeInputRange.endInclusive.toInt() +
                                        " 范围内"
                                else -> {
                                    onInputConfirm(valueText.trim())
                                    showInputDialog = false
                                    holdArrow = false
                                    errorMessage = null
                                }
                            }
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            },
        )
    }
}
